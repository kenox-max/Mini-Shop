package com.example.core.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.security.ShopSettings
import com.example.data.local.ComplaintMessageEntity
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.ShopTypeEntity
import com.example.data.local.SupportTicketEntity
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Collections

data class AccountBootstrapState(
    val uid: String,
    val email: String,
    val account: CloudUserAccount?,
    val shopProfile: CloudShopProfile?,
    val isAdmin: Boolean,
    val accountStatus: String = "ACTIVE",
    val isDeactivated: Boolean = false,
    val isSuspended: Boolean = false,
    val statusReason: String = "",
    val onboardingCompleted: Boolean = false
) {
    val isRestricted: Boolean get() = !isAdmin && (isDeactivated || isSuspended)
}

class FirestoreSyncRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val activeListeners = Collections.synchronizedList(mutableListOf<ListenerRegistration>())

    companion object {
        private const val TAG = "FirestoreSyncRepo"
        private val ESTIMATE = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

        fun isPermissionDenied(t: Throwable): Boolean =
            (t as? FirebaseFirestoreException ?: t.cause as? FirebaseFirestoreException)?.code ==
                FirebaseFirestoreException.Code.PERMISSION_DENIED
    }

    private fun firestoreOrNull(): FirebaseFirestore? {
        if (!GoogleAuthHelper.isFirebaseReady(appContext)) return null
        return runCatching {
            val dbId = appContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
        }.getOrNull()
    }

    fun removeAllListeners() {
        synchronized(activeListeners) {
            activeListeners.forEach { reg -> runCatching { reg.remove() } }
            activeListeners.clear()
        }
    }

    private fun trackListener(reg: ListenerRegistration): ListenerRegistration {
        synchronized(activeListeners) { activeListeners.add(reg) }
        return reg
    }

    private fun handleFirestoreError(e: Exception, contextLabel: String): String {
        if (e is FirebaseFirestoreException) {
            return when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    Log.e(TAG, "Permission denied in $contextLabel", e)
                    "Access denied for $contextLabel. Please check your account status or permissions."
                }
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> {
                    Log.w(TAG, "Network unavailable in $contextLabel", e)
                    "Network unavailable during $contextLabel. Changes saved locally and will sync when online."
                }
                else -> {
                    Log.e(TAG, "Firestore error (${e.code}) in $contextLabel", e)
                    e.localizedMessage ?: "Cloud sync error (${e.code}) in $contextLabel"
                }
            }
        }
        Log.e(TAG, "Firestore error in $contextLabel", e)
        return e.localizedMessage ?: "Cloud sync error in $contextLabel"
    }

    private fun sanitizeDocId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(128).ifBlank { "doc_${System.currentTimeMillis()}" }

    suspend fun fetchAccountBootstrapState(
        uid: String,
        email: String,
        emailVerified: Boolean
    ): Result<AccountBootstrapState> {
        val db = firestoreOrNull()
            ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val userSnap = db.collection("users").document(uid).get().await()
            val adminSnap = runCatching { db.collection("admins").document(uid).get().await() }.getOrNull()

            val account = userSnap.toObject(CloudUserAccount::class.java, ESTIMATE)
            val isBootstrapAdmin = email.equals(GoogleAuthHelper.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && emailVerified
            val isAdmin = isBootstrapAdmin || (adminSnap?.exists() == true)
            val rawStatus = account?.status?.uppercase()?.takeIf { it in setOf("ACTIVE", "INACTIVE", "SUSPENDED") } ?: "ACTIVE"
            val effectiveStatus = if (isAdmin) "ACTIVE" else rawStatus
            val isDeactivated = effectiveStatus == "INACTIVE"
            val isSuspended = effectiveStatus == "SUSPENDED"
            val shopSnap = if (effectiveStatus == "ACTIVE") {
                runCatching { db.collection("shop_profiles").document(uid).get().await() }.getOrNull()
            } else null
            val shopProfile = shopSnap?.toObject(CloudShopProfile::class.java, ESTIMATE)
            val onboardingDone = account?.onboardingCompleted == true &&
                !account.shopName.isBlank() &&
                !account.ownerName.isBlank() &&
                !account.shopType.isBlank() &&
                !account.city.isBlank()

            if (userSnap.exists() && effectiveStatus == "ACTIVE" && onboardingDone) {
                runCatching {
                    db.collection("users").document(uid).update(
                        mapOf(
                            "updatedAt" to FieldValue.serverTimestamp(),
                            "lastActiveAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }.onFailure { err ->
                    Log.w(TAG, "Failed to refresh lastActiveAt for $uid", err)
                }
            }

            Result.success(
                AccountBootstrapState(
                    uid = uid,
                    email = email,
                    account = account,
                    shopProfile = shopProfile,
                    isAdmin = isAdmin,
                    accountStatus = effectiveStatus,
                    isDeactivated = isDeactivated,
                    isSuspended = isSuspended,
                    statusReason = account?.statusReason.orEmpty(),
                    onboardingCompleted = onboardingDone
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "fetchAccountBootstrapState"), e))
        }
    }

    fun observeAccountStatus(uid: String): Flow<CloudUserAccount?> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || uid.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = trackListener(
            db.collection("users").document(uid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "user account listener error", err)
                        return@addSnapshotListener
                    }
                    trySend(snap?.toObject(CloudUserAccount::class.java, ESTIMATE))
                }
        )
        awaitClose { reg.remove() }
    }

    suspend fun registerSignedInUserIfNeeded(
        uid: String,
        email: String
    ): Result<Boolean> {
        val db = firestoreOrNull()
            ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("Signed-in Google account email is empty"))
        }
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get(Source.SERVER).await()
            if (snap.exists()) {
                return Result.success(false)
            }
            userRef.set(
                mapOf(
                    "email" to cleanEmail.take(200),
                    "ownerName" to "",
                    "shopName" to "",
                    "shopType" to "",
                    "city" to "",
                    "phone" to "",
                    "status" to "ACTIVE",
                    "onboardingCompleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastActiveAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "registerSignedInUserIfNeeded"), e))
        }
    }

    suspend fun saveOnboardingAndShopProfile(
        uid: String,
        email: String,
        settings: ShopSettings
    ): Result<Unit> {
        val db = firestoreOrNull()
            ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        val cleanEmail = email.trim().take(200)
        if (cleanEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("Signed-in Google account email is missing"))
        }
        var stage = "saveOnboardingAndShopProfile:read"
        return try {
            val userRef = db.collection("users").document(uid)
            val shopRef = db.collection("shop_profiles").document(uid)
            val existingUserSnap = userRef.get(Source.SERVER).await()
            val userExists = existingUserSnap.exists()
            val existingCompleted = existingUserSnap.getBoolean("onboardingCompleted") == true
            val shopExists = shopRef.get(Source.SERVER).await().exists()

            val cleanShop = settings.shopName.trim().ifBlank { "Fen Shop" }.take(120)
            val cleanOwner = settings.ownerName.trim()
                .ifBlank { cleanEmail.substringBefore("@").ifBlank { "Owner" } }
                .take(120)
            val cleanType = settings.shopType.trim().ifBlank { "General Store" }.take(80)
            val cleanCity = settings.city.trim().ifBlank { "Addis Ababa" }.take(120)
            val cleanPhone = settings.phone.trim().take(40)
            val cleanCurrency = settings.currency.trim().ifBlank { "ETB" }.take(8)
            val agentId = settings.referredByAgentId.trim().take(128)
            val agentCode = settings.referredByAgentCode.trim().take(64)
            val agentName = settings.referredByAgentName.trim().take(120)

            if (!userExists) {
                stage = "saveOnboardingAndShopProfile:users.create"
                val createUserMap = mutableMapOf<String, Any>(
                    "email" to cleanEmail,
                    "ownerName" to cleanOwner,
                    "shopName" to cleanShop,
                    "shopType" to cleanType,
                    "city" to cleanCity,
                    "phone" to cleanPhone,
                    "status" to "ACTIVE",
                    "onboardingCompleted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastActiveAt" to FieldValue.serverTimestamp()
                )
                if (agentId.isNotBlank() || agentCode.isNotBlank() || agentName.isNotBlank()) {
                    createUserMap["referredByAgentId"] = agentId
                    createUserMap["referredByAgentCode"] = agentCode
                    createUserMap["referredByAgentName"] = agentName
                }
                userRef.set(createUserMap).await()
            } else {
                stage = "saveOnboardingAndShopProfile:users.update"
                val updateUserMap = mutableMapOf<String, Any>(
                    "ownerName" to cleanOwner,
                    "shopName" to cleanShop,
                    "shopType" to cleanType,
                    "city" to cleanCity,
                    "phone" to cleanPhone,
                    "onboardingCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastActiveAt" to FieldValue.serverTimestamp()
                )
                if (!existingCompleted && (agentId.isNotBlank() || agentCode.isNotBlank() || agentName.isNotBlank())) {
                    updateUserMap["referredByAgentId"] = agentId
                    updateUserMap["referredByAgentCode"] = agentCode
                    updateUserMap["referredByAgentName"] = agentName
                }
                userRef.update(updateUserMap).await()
            }

            val cleanBranchCount = if (settings.hasMultipleBranches) settings.branchCount.coerceIn(2, 50) else 1
            val cleanExtraTypes = if (settings.hasMultipleBusinesses) {
                settings.selectedBusinessTypes.map { it.trim().take(80) }.filter { it.isNotBlank() }.distinct().take(20)
            } else {
                emptyList()
            }

            if (!shopExists) {
                stage = "saveOnboardingAndShopProfile:shop_profiles.create"
                val createShopMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "shopName" to cleanShop,
                    "ownerName" to cleanOwner,
                    "shopType" to cleanType,
                    "city" to cleanCity,
                    "phone" to cleanPhone,
                    "currency" to cleanCurrency,
                    "taxRateBps" to settings.taxRateBps.coerceIn(0, 5000),
                    "costingMethod" to (if (settings.costingMethod == "WEIGHTED_AVG") "WEIGHTED_AVG" else "FIFO"),
                    "allowNegativeStock" to settings.allowNegativeStock,
                    "hasMultipleBusinesses" to settings.hasMultipleBusinesses,
                    "selectedBusinessTypes" to cleanExtraTypes,
                    "hasMultipleBranches" to settings.hasMultipleBranches,
                    "branchCount" to cleanBranchCount,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (agentId.isNotBlank() || agentCode.isNotBlank() || agentName.isNotBlank()) {
                    createShopMap["referredByAgentId"] = agentId
                    createShopMap["referredByAgentCode"] = agentCode
                    createShopMap["referredByAgentName"] = agentName
                }
                shopRef.set(createShopMap).await()
            } else {
                stage = "saveOnboardingAndShopProfile:shop_profiles.update"
                val updateShopMap = mapOf(
                    "shopName" to cleanShop,
                    "ownerName" to cleanOwner,
                    "shopType" to cleanType,
                    "city" to cleanCity,
                    "phone" to cleanPhone,
                    "currency" to cleanCurrency,
                    "taxRateBps" to settings.taxRateBps.coerceIn(0, 5000),
                    "costingMethod" to (if (settings.costingMethod == "WEIGHTED_AVG") "WEIGHTED_AVG" else "FIFO"),
                    "allowNegativeStock" to settings.allowNegativeStock,
                    "hasMultipleBusinesses" to settings.hasMultipleBusinesses,
                    "selectedBusinessTypes" to cleanExtraTypes,
                    "hasMultipleBranches" to settings.hasMultipleBranches,
                    "branchCount" to cleanBranchCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                shopRef.update(updateShopMap).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, stage), e))
        }
    }

    suspend fun fetchActiveAgents(): Result<List<CloudAgent>> {
        val db = firestoreOrNull() ?: return Result.success(emptyList())
        return try {
            val snap = db.collection("agents").get().await()
            val agents = snap.documents.mapNotNull { it.toObject(CloudAgent::class.java, ESTIMATE) }
                .filter { it.active && it.name.isNotBlank() }
                .sortedBy { it.name.lowercase() }
            Result.success(agents)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "fetchActiveAgents"), e))
        }
    }

    suspend fun fetchAllAgentsForAdmin(): Result<List<CloudAgent>> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val snap = db.collection("agents").get().await()
            val agents = snap.documents.mapNotNull { it.toObject(CloudAgent::class.java, ESTIMATE) }
                .sortedBy { it.name.lowercase() }
            Result.success(agents)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "fetchAllAgentsForAdmin"), e))
        }
    }

    suspend fun upsertAgentForAdmin(
        agent: CloudAgent,
        adminEmail: String
    ): Result<Unit> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val cleanName = agent.name.trim()
            val cleanCode = agent.agentCode.trim().uppercase()
            require(cleanName.isNotBlank()) { "Agent name is required" }
            require(cleanCode.matches(Regex("^[A-Z0-9_-]{2,32}$"))) {
                "Agent code must be 2–32 letters, numbers, '-' or '_'"
            }
            val docId = sanitizeDocId(agent.id.ifBlank { "agent_${cleanCode.lowercase()}" })

            val existingAgents = db.collection("agents").get().await().documents
                .mapNotNull { it.toObject(CloudAgent::class.java, ESTIMATE) }
            val duplicateCode = existingAgents.any {
                it.id != docId && it.agentCode.equals(cleanCode, ignoreCase = true)
            }
            require(!duplicateCode) { "Agent code $cleanCode is already assigned to another agent" }

            val docRef = db.collection("agents").document(docId)
            val exists = docRef.get().await().exists()
            if (!exists) {
                docRef.set(
                    mapOf(
                        "agentCode" to cleanCode,
                        "name" to cleanName.take(120),
                        "phone" to agent.phone.trim().take(40),
                        "notes" to agent.notes.trim().take(500),
                        "active" to agent.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "agentCode" to cleanCode,
                        "name" to cleanName.take(120),
                        "phone" to agent.phone.trim().take(40),
                        "notes" to agent.notes.trim().take(500),
                        "active" to agent.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            writeAdminAuditLog(db, adminEmail, "AGENT_UPSERT", docId, "Saved agent $cleanCode ($cleanName, active=${agent.active})")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "upsertAgentForAdmin"), e))
        }
    }

    fun observeShopTypes(): Flow<List<ShopTypeEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null) {
            close()
            return@callbackFlow
        }
        val reg = trackListener(
            db.collection("shop_types")
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "shop_types listener error", err)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents?.mapNotNull { doc ->
                        val dto = doc.toObject(CloudShopType::class.java, ESTIMATE) ?: return@mapNotNull null
                        if (!dto.active || dto.name.isBlank()) return@mapNotNull null
                        ShopTypeEntity(
                            typeId = doc.id,
                            name = dto.name,
                            isActive = dto.active,
                            sortOrder = dto.sortOrder,
                            updatedAt = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }.orEmpty()
                    trySend(list)
                }
        )
        awaitClose { reg.remove() }
    }

    fun observeMeasurementUnits(): Flow<List<MeasurementUnitEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null) {
            close()
            return@callbackFlow
        }
        val reg = trackListener(
            db.collection("measurement_units")
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "measurement_units listener error", err)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents?.mapNotNull { doc ->
                        val dto = doc.toObject(CloudMeasurementUnit::class.java, ESTIMATE) ?: return@mapNotNull null
                        val id = dto.unitId.ifBlank { doc.id }
                        if (!dto.active || id.isBlank()) return@mapNotNull null
                        MeasurementUnitEntity(
                            unitId = id,
                            nameEn = dto.nameEn,
                            nameAm = dto.nameAm,
                            nameOm = dto.nameOm,
                            symbol = dto.symbol,
                            isActive = dto.active,
                            sortOrder = dto.sortOrder,
                            updatedAt = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }.orEmpty()
                    trySend(list)
                }
        )
        awaitClose { reg.remove() }
    }

    fun observeContactConfig(): Flow<ContactConfig> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null) {
            close()
            return@callbackFlow
        }
        val reg = trackListener(
            db.collection("app_config").document("contact")
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "contact config listener error", err)
                        return@addSnapshotListener
                    }
                    val dto = snap?.toObject(CloudContactConfig::class.java, ESTIMATE) ?: return@addSnapshotListener
                    trySend(
                        ContactConfig(
                            officialEmail = dto.officialEmail,
                            supportPhone = dto.supportPhone,
                            websiteUrl = dto.websiteUrl,
                            telegramUrl = dto.telegramUrl,
                            facebookUrl = dto.facebookUrl,
                            tiktokUrl = dto.tiktokUrl,
                            xUrl = dto.xUrl,
                            instagramUrl = dto.instagramUrl,
                            youtubeUrl = dto.youtubeUrl
                        )
                    )
                }
        )
        awaitClose { reg.remove() }
    }

    suspend fun submitComplaintToCloud(
        uid: String,
        userEmail: String,
        ticket: SupportTicketEntity
    ): Result<String> {
        val db = firestoreOrNull()
            ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val docId = sanitizeDocId(ticket.remoteDocId.ifBlank { ticket.ticketCode })
            val payload = mapOf(
                "ticketCode" to ticket.ticketCode,
                "userId" to uid,
                "userEmail" to userEmail,
                "shopName" to ticket.shopName.ifBlank { "Fen Shop" },
                "deviceId" to ticket.deviceId,
                "category" to ticket.category,
                "subject" to ticket.subject.take(200),
                "description" to ticket.message.take(4000),
                "attachmentBase64" to ticket.attachmentBase64.take(350_000),
                "attachmentName" to ticket.attachmentName.take(160),
                "status" to "SUBMITTED",
                "priority" to ticket.priority,
                "adminResponse" to "",
                "hasUnreadAdminReply" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("complaints").document(docId).set(payload).await()
            Result.success(docId)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "submitComplaintToCloud"), e))
        }
    }

    fun observeUserComplaints(uid: String): Flow<List<CloudComplaintTicket>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || uid.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = trackListener(
            db.collection("complaints")
                .whereEqualTo("userId", uid)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "complaints listener error", err)
                        return@addSnapshotListener
                    }
                    val list = snap?.documents?.mapNotNull { doc ->
                        doc.toObject(CloudComplaintTicket::class.java, ESTIMATE)
                    }.orEmpty().sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    trySend(list)
                }
        )
        awaitClose { reg.remove() }
    }

    fun observeComplaintMessages(
        ticketDocId: String,
        uid: String,
        isAdmin: Boolean
    ): Flow<List<ComplaintMessageEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || ticketDocId.isBlank() || uid.isBlank()) {
            close()
            return@callbackFlow
        }
        val baseRef = db.collection("complaints").document(ticketDocId).collection("messages")
        val queryRef = if (isAdmin) baseRef else baseRef.whereEqualTo("userId", uid)
        val reg = trackListener(
            queryRef.addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "complaint messages listener error", err)
                    return@addSnapshotListener
                }
                val msgs = snap?.documents?.mapNotNull { doc ->
                    val dto = doc.toObject(CloudComplaintMessage::class.java, ESTIMATE) ?: return@mapNotNull null
                    ComplaintMessageEntity(
                        ticketCode = ticketDocId,
                        remoteMessageId = doc.id,
                        senderRole = dto.senderRole,
                        senderName = dto.senderName,
                        body = dto.body,
                        createdAt = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }.orEmpty().sortedBy { it.createdAt }
                trySend(msgs)
            }
        )
        awaitClose { reg.remove() }
    }

    suspend fun sendComplaintMessage(
        ticketDocId: String,
        ticketOwnerUid: String,
        senderUid: String,
        senderName: String,
        senderRole: String,
        body: String
    ): Result<Unit> {
        val db = firestoreOrNull()
            ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val msgId = "msg_${System.currentTimeMillis()}"
            val msgMap = mapOf(
                "ticketId" to ticketDocId,
                "userId" to ticketOwnerUid,
                "senderId" to senderUid,
                "senderName" to senderName.take(120).ifBlank { "User" },
                "senderRole" to senderRole,
                "body" to body.take(2000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("complaints")
                .document(ticketDocId)
                .collection("messages")
                .document(msgId)
                .set(msgMap)
                .await()

            val ticketUpdate = if (senderRole == "ADMIN") {
                mapOf(
                    "adminResponse" to body.take(2000),
                    "status" to "AWAITING_USER_RESPONSE",
                    "hasUnreadAdminReply" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "status" to "UNDER_REVIEW",
                    "hasUnreadAdminReply" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            runCatching {
                db.collection("complaints").document(ticketDocId).update(ticketUpdate).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "sendComplaintMessage"), e))
        }
    }

    suspend fun markAdminReplyRead(ticketDocId: String): Result<Unit> {
        val db = firestoreOrNull() ?: return Result.success(Unit)
        if (ticketDocId.isBlank()) return Result.success(Unit)
        return try {
            db.collection("complaints").document(ticketDocId).update(
                mapOf(
                    "hasUnreadAdminReply" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "markAdminReplyRead"), e))
        }
    }

    // --- Admin Management Operations (Authorized Admin Only) ---

    suspend fun fetchAllUsersForAdmin(): Result<List<CloudUserAccount>> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val snap = db.collection("users").get().await()
            val users = snap.documents.mapNotNull { it.toObject(CloudUserAccount::class.java, ESTIMATE) }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            Result.success(users)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "fetchAllUsersForAdmin"), e))
        }
    }

    fun observeAllUsersForAdmin(): Flow<List<CloudUserAccount>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null) {
            close()
            return@callbackFlow
        }
        val reg = trackListener(
            db.collection("users").addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "admin users listener error", err)
                    return@addSnapshotListener
                }
                val users = snap?.documents?.mapNotNull { it.toObject(CloudUserAccount::class.java, ESTIMATE) }
                    .orEmpty()
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(users)
            }
        )
        awaitClose { reg.remove() }
    }

    fun observeAllComplaintsForAdmin(): Flow<List<CloudComplaintTicket>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null) {
            close()
            return@callbackFlow
        }
        val reg = trackListener(
            db.collection("complaints").addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "admin complaints listener error", err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(CloudComplaintTicket::class.java, ESTIMATE) }
                    .orEmpty()
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        )
        awaitClose { reg.remove() }
    }

    suspend fun setUserStatusForAdmin(
        targetUid: String,
        newStatus: String,
        reason: String,
        adminEmail: String
    ): Result<Unit> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val normalized = newStatus.trim().uppercase()
            require(normalized in setOf("ACTIVE", "INACTIVE", "SUSPENDED")) {
                "Unsupported account status: $newStatus"
            }
            val targetSnap = db.collection("users").document(targetUid).get().await()
            val targetEmail = targetSnap.getString("email").orEmpty()
            val adminAllowSnap = runCatching { db.collection("admins").document(targetUid).get().await() }.getOrNull()
            val isTargetAdmin = targetEmail.equals(GoogleAuthHelper.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) ||
                (adminAllowSnap?.exists() == true)
            require(!isTargetAdmin || normalized == "ACTIVE") {
                "Administrator accounts are protected and cannot be suspended or deactivated."
            }

            val cleanReason = reason.trim().take(300)
            db.collection("users").document(targetUid).update(
                mapOf(
                    "status" to normalized,
                    "statusChangedAt" to FieldValue.serverTimestamp(),
                    "statusChangedBy" to adminEmail.take(200),
                    "statusReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val actionName = when (normalized) {
                "SUSPENDED" -> "USER_SUSPENDED"
                "INACTIVE" -> "USER_DEACTIVATED"
                else -> "USER_ACTIVATED"
            }
            val summarySuffix = if (cleanReason.isNotBlank()) " — Reason: $cleanReason" else ""
            writeAdminAuditLog(db, adminEmail, actionName, targetUid, "Set user status to $normalized$summarySuffix")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "setUserStatusForAdmin"), e))
        }
    }

    suspend fun fetchAllComplaintsForAdmin(): Result<List<CloudComplaintTicket>> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val snap = db.collection("complaints").get().await()
            val list = snap.documents.mapNotNull { it.toObject(CloudComplaintTicket::class.java, ESTIMATE) }
                .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "fetchAllComplaintsForAdmin"), e))
        }
    }

    suspend fun updateComplaintForAdmin(
        ticketDocId: String,
        status: String,
        priority: String,
        adminResponse: String,
        adminEmail: String
    ): Result<Unit> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "priority" to priority,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (adminResponse.isNotBlank()) {
                updates["adminResponse"] = adminResponse.take(2000)
                updates["hasUnreadAdminReply"] = true
            }
            if (status == "RESOLVED" || status == "CLOSED") {
                updates["resolvedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("complaints").document(ticketDocId).update(updates).await()
            writeAdminAuditLog(db, adminEmail, "COMPLAINT_UPDATE", ticketDocId, "Updated $ticketDocId to $status ($priority)")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "updateComplaintForAdmin"), e))
        }
    }

    suspend fun upsertMeasurementUnitForAdmin(
        unit: MeasurementUnitEntity,
        adminEmail: String
    ): Result<Unit> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val id = sanitizeDocId(unit.unitId)
            val data = mapOf(
                "unitId" to id,
                "nameEn" to unit.nameEn.trim(),
                "nameAm" to unit.nameAm.trim(),
                "nameOm" to unit.nameOm.trim(),
                "symbol" to unit.symbol.trim(),
                "active" to unit.isActive,
                "sortOrder" to unit.sortOrder,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("measurement_units").document(id).set(data).await()
            writeAdminAuditLog(db, adminEmail, "UNIT_UPSERT", id, "Updated unit $id (${unit.nameEn})")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "upsertMeasurementUnitForAdmin"), e))
        }
    }

    suspend fun upsertShopTypeForAdmin(
        typeId: String,
        name: String,
        active: Boolean,
        sortOrder: Int,
        adminEmail: String
    ): Result<Unit> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val id = sanitizeDocId(typeId.ifBlank { name.lowercase() })
            val data = mapOf(
                "name" to name.trim(),
                "active" to active,
                "sortOrder" to sortOrder,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("shop_types").document(id).set(data).await()
            writeAdminAuditLog(db, adminEmail, "SHOP_TYPE_UPSERT", id, "Updated shop category $name")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "upsertShopTypeForAdmin"), e))
        }
    }

    suspend fun saveContactConfigForAdmin(
        config: ContactConfig,
        adminEmail: String
    ): Result<Unit> {
        val db = firestoreOrNull() ?: return Result.failure(IllegalStateException("Cloud database not initialized"))
        return try {
            val data = mapOf(
                "officialEmail" to config.officialEmail.trim(),
                "supportPhone" to config.supportPhone.trim(),
                "websiteUrl" to config.websiteUrl.trim(),
                "telegramUrl" to config.telegramUrl.trim(),
                "facebookUrl" to config.facebookUrl.trim(),
                "tiktokUrl" to config.tiktokUrl.trim(),
                "xUrl" to config.xUrl.trim(),
                "instagramUrl" to config.instagramUrl.trim(),
                "youtubeUrl" to config.youtubeUrl.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config").document("contact").set(data).await()
            writeAdminAuditLog(db, adminEmail, "CONTACT_CONFIG_UPDATE", "contact", "Updated Contact Us & social links")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, "saveContactConfigForAdmin"), e))
        }
    }

    suspend fun seedCloudCatalogsIfEmpty(adminEmail: String) {
        val db = firestoreOrNull() ?: return
        runCatching {
            val typesSnap = db.collection("shop_types").limit(1).get().await()
            if (typesSnap.isEmpty) {
                com.example.core.i18n.MeasurementUnitsCatalog.defaultShopTypes.forEachIndexed { idx, name ->
                    val id = sanitizeDocId(name.lowercase())
                    db.collection("shop_types").document(id).set(
                        mapOf(
                            "name" to name,
                            "active" to true,
                            "sortOrder" to idx + 1,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val unitsSnap = db.collection("measurement_units").limit(1).get().await()
            if (unitsSnap.isEmpty) {
                com.example.core.i18n.MeasurementUnitsCatalog.defaultUnits.forEach { spec ->
                    db.collection("measurement_units").document(spec.unitId).set(
                        mapOf(
                            "unitId" to spec.unitId,
                            "nameEn" to spec.nameEn,
                            "nameAm" to spec.nameAm,
                            "nameOm" to spec.nameOm,
                            "symbol" to spec.symbol,
                            "active" to true,
                            "sortOrder" to spec.sortOrder,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val contactSnap = db.collection("app_config").document("contact").get().await()
            if (!contactSnap.exists()) {
                db.collection("app_config").document("contact").set(
                    mapOf(
                        "officialEmail" to adminEmail,
                        "supportPhone" to "",
                        "websiteUrl" to "",
                        "telegramUrl" to "",
                        "facebookUrl" to "",
                        "tiktokUrl" to "",
                        "xUrl" to "",
                        "instagramUrl" to "",
                        "youtubeUrl" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    private suspend fun writeAdminAuditLog(
        db: FirebaseFirestore,
        adminEmail: String,
        action: String,
        targetId: String,
        summary: String
    ) {
        val logId = "log_${System.currentTimeMillis()}"
        runCatching {
            db.collection("admin_audit_logs").document(logId).set(
                mapOf(
                    "adminEmail" to adminEmail,
                    "action" to action,
                    "targetId" to targetId,
                    "summary" to summary,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }
}
