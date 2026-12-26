package com.example.core.sync

import android.content.Context
import com.example.R
import com.example.core.firebase.GoogleAuthHelper
import com.example.data.local.SyncEntityType
import com.example.data.local.SyncOperationEntity
import com.example.data.local.SyncOperationType
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/**
 * Firestore implementation of [SyncTransport] mapping local outbox operations
 * to scoped subcollections under `shop_profiles/{businessId}/...`.
 */
class FirestoreSyncTransport(
    context: Context,
    private val actorUidProvider: () -> String
) : SyncTransport {
    private val appContext = context.applicationContext

    private fun firestoreOrThrow(): FirebaseFirestore {
        check(GoogleAuthHelper.isFirebaseReady(appContext)) { "Cloud sync is not configured." }
        val dbId = appContext.getString(R.string.firestore_database_id)
        return FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
    }

    private fun safeId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120).ifBlank { "item_${System.currentTimeMillis()}" }

    private fun collectionNameFor(entityType: String): String = when (entityType) {
        SyncEntityType.CATEGORY -> "categories"
        SyncEntityType.PRODUCT -> "products"
        SyncEntityType.INVENTORY_LOT -> "inventory_lots"
        SyncEntityType.STOCK_MOVEMENT -> "stock_movements"
        SyncEntityType.SALE -> "sales"
        SyncEntityType.PAYMENT -> "payments"
        SyncEntityType.SUPPLIER -> "suppliers"
        SyncEntityType.PURCHASE_ORDER -> "purchase_orders"
        SyncEntityType.CUSTOMER -> "customers"
        SyncEntityType.EXPENSE -> "expenses"
        SyncEntityType.CASHIER_SHIFT -> "cashier_shifts"
        SyncEntityType.BRANCH -> "branches"
        SyncEntityType.DEPARTMENT -> "departments"
        SyncEntityType.ROLE -> "roles"
        SyncEntityType.AUDIT_LOG -> "audit_logs"
        else -> throw IllegalArgumentException("Unsupported sync entity type: $entityType")
    }

    override suspend fun fetchRemoteMeta(op: SyncOperationEntity): RemoteSnapshotMeta {
        val db = firestoreOrThrow()
        require(op.businessId.isNotBlank()) { "Missing businessId on sync operation." }
        val col = collectionNameFor(op.entityType)
        val snap = db.collection("shop_profiles")
            .document(op.businessId)
            .collection(col)
            .document(safeId(op.entityId))
            .get()
            .await()

        if (!snap.exists()) {
            return RemoteSnapshotMeta(exists = false)
        }

        val data = snap.data.orEmpty()
        val version = (data["syncVersion"] as? Number)?.toLong() ?: 0L
        val updatedAtMs = (data["clientUpdatedAtMs"] as? Number)?.toLong()
            ?: (snap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L)
        val lastOpId = data["lastOperationId"] as? String ?: ""
        val snapshotJson = runCatching { JSONObject(data).toString() }.getOrDefault("{}")

        return RemoteSnapshotMeta(
            exists = true,
            version = version,
            updatedAtMs = updatedAtMs,
            lastOperationId = lastOpId,
            snapshotJson = snapshotJson
        )
    }

    override suspend fun pushOperation(op: SyncOperationEntity, forceOverwrite: Boolean) {
        val db = firestoreOrThrow()
        require(op.businessId.isNotBlank()) { "Missing businessId on sync operation." }
        val actorUid = actorUidProvider()
        require(actorUid.isNotBlank()) { "Sign in required before syncing." }

        val col = collectionNameFor(op.entityType)
        val docRef = db.collection("shop_profiles")
            .document(op.businessId)
            .collection(col)
            .document(safeId(op.entityId))

        if (op.operationType == SyncOperationType.DELETE && op.entityType !in SyncEntityType.IMMUTABLE_TYPES) {
            docRef.delete().await()
            return
        }

        val payloadMap = jsonObjectToMap(JSONObject(op.payloadJson)).toMutableMap()
        payloadMap["actorUid"] = actorUid
        payloadMap["businessId"] = op.businessId
        payloadMap["lastOperationId"] = op.operationId
        payloadMap["syncVersion"] = op.entityVersion
        payloadMap["clientUpdatedAtMs"] = op.updatedAt
        payloadMap["updatedAt"] = FieldValue.serverTimestamp()
        if (!payloadMap.containsKey("createdAt")) {
            payloadMap["createdAt"] = FieldValue.serverTimestamp()
        }
        if (forceOverwrite) {
            payloadMap["conflictResolution"] = "KEEP_LOCAL"
        }

        docRef.set(payloadMap, SetOptions.merge()).await()
    }

    suspend fun pullDeltasSince(
        businessId: String,
        entityType: String,
        sinceMs: Long,
        limit: Long = 200L
    ): List<Map<String, Any?>> {
        val db = firestoreOrThrow()
        val col = collectionNameFor(entityType)
        val snap = db.collection("shop_profiles")
            .document(businessId)
            .collection(col)
            .whereGreaterThan("clientUpdatedAtMs", sinceMs)
            .orderBy("clientUpdatedAtMs")
            .limit(limit)
            .get()
            .await()
        return snap.documents.map { doc ->
            doc.data.orEmpty() + ("_docId" to doc.id)
        }
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> {
        val result = linkedMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            result[key] = jsonValueToKotlin(obj.opt(key))
        }
        return result
    }

    private fun jsonValueToKotlin(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> jsonObjectToMap(value)
        is JSONArray -> List(value.length()) { idx -> jsonValueToKotlin(value.opt(idx)) }
        else -> value
    }
}
