package com.example.core.sync

import com.example.data.local.SyncEntityType
import com.example.data.local.SyncErrorCategory
import com.example.data.local.SyncOperationEntity
import com.example.data.local.SyncOperationType
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class ConflictDecision {
    PROCEED_WRITE,
    SKIP_IDEMPOTENT_DUPLICATE,
    FLAG_CONFLICT
}

data class RemoteSnapshotMeta(
    val exists: Boolean,
    val version: Long = 0L,
    val updatedAtMs: Long = 0L,
    val lastOperationId: String = "",
    val snapshotJson: String = ""
)

data class ClassifiedSyncError(
    val category: String,
    val isRetryable: Boolean,
    val userMessage: String
)

/**
 * Explicit, deterministic conflict resolution & retry policy for Fen Shop offline sync.
 *
 * Rules:
 * 1. Financial and inventory history records (SALE, PAYMENT, STOCK_MOVEMENT, INVENTORY_LOT, AUDIT_LOG)
 *    are immutable/append-only. Duplicate operationIds are safely skipped; attempts to overwrite
 *    an existing record with a different operation are flagged as CONFLICT (must use reversal/adjustment).
 * 2. Master/catalog records (PRODUCT, CUSTOMER, SUPPLIER, EXPENSE, BRANCH, DEPARTMENT, ROLE, etc.)
 *    use optimistic concurrency comparing baseUpdatedAtMs/entityVersion against server state.
 *    If the server record is newer than the client's base snapshot, the write is flagged as CONFLICT
 *    with the server snapshot preserved for explicit user review (Keep Local vs Accept Server).
 */
object ConflictResolutionPolicy {
    const val BASE_BACKOFF_MS = 30_000L
    const val MAX_BACKOFF_MS = 30L * 60L * 1000L

    fun evaluate(op: SyncOperationEntity, remote: RemoteSnapshotMeta): ConflictDecision {
        if (!remote.exists) {
            return ConflictDecision.PROCEED_WRITE
        }
        if (remote.lastOperationId.isNotBlank() && remote.lastOperationId == op.operationId) {
            return ConflictDecision.SKIP_IDEMPOTENT_DUPLICATE
        }

        if (op.entityType in SyncEntityType.IMMUTABLE_TYPES) {
            return when (op.operationType) {
                SyncOperationType.CREATE -> ConflictDecision.SKIP_IDEMPOTENT_DUPLICATE
                else -> ConflictDecision.FLAG_CONFLICT
            }
        }

        // Master/mutable record: detect concurrent remote edit since client's base snapshot
        val serverHasNewerVersion = remote.version > 0L && op.entityVersion > 0L && remote.version > op.entityVersion
        val serverHasNewerTimestamp = remote.updatedAtMs > 0L && op.baseUpdatedAtMs > 0L && remote.updatedAtMs > op.baseUpdatedAtMs

        return if (serverHasNewerVersion || serverHasNewerTimestamp) {
            ConflictDecision.FLAG_CONFLICT
        } else {
            ConflictDecision.PROCEED_WRITE
        }
    }

    fun calculateNextRetryAtMs(nowMs: Long, retryCount: Int): Long {
        val shift = retryCount.coerceIn(0, 6)
        val delayMs = (BASE_BACKOFF_MS shl shift).coerceAtMost(MAX_BACKOFF_MS)
        return nowMs + delayMs
    }

    fun classifyError(error: Throwable): ClassifiedSyncError {
        val firestoreEx = error as? FirebaseFirestoreException
        if (firestoreEx != null) {
            return when (firestoreEx.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                FirebaseFirestoreException.Code.ABORTED,
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
                FirebaseFirestoreException.Code.INTERNAL -> ClassifiedSyncError(
                    category = SyncErrorCategory.TRANSIENT_NETWORK,
                    isRetryable = true,
                    userMessage = "Cloud service temporarily unavailable. Will retry automatically."
                )
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> ClassifiedSyncError(
                    category = SyncErrorCategory.AUTH_REQUIRED,
                    isRetryable = false,
                    userMessage = "Please sign in again to sync this record."
                )
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> ClassifiedSyncError(
                    category = SyncErrorCategory.PERMISSION_DENIED,
                    isRetryable = false,
                    userMessage = "Your account does not have permission to sync this record."
                )
                FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                FirebaseFirestoreException.Code.OUT_OF_RANGE,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION -> ClassifiedSyncError(
                    category = SyncErrorCategory.VALIDATION,
                    isRetryable = false,
                    userMessage = firestoreEx.message ?: "Record failed cloud validation."
                )
                else -> ClassifiedSyncError(
                    category = SyncErrorCategory.UNKNOWN,
                    isRetryable = true,
                    userMessage = firestoreEx.message ?: "Sync failed unexpectedly."
                )
            }
        }

        return when (error) {
            is UnknownHostException,
            is SocketTimeoutException,
            is IOException -> ClassifiedSyncError(
                category = SyncErrorCategory.TRANSIENT_NETWORK,
                isRetryable = true,
                userMessage = "No internet connection. Saved safely in queue and will retry."
            )
            is IllegalArgumentException -> ClassifiedSyncError(
                category = SyncErrorCategory.VALIDATION,
                isRetryable = false,
                userMessage = error.message ?: "Invalid sync payload."
            )
            else -> ClassifiedSyncError(
                category = SyncErrorCategory.UNKNOWN,
                isRetryable = true,
                userMessage = error.message ?: "Sync failed unexpectedly."
            )
        }
    }
}
