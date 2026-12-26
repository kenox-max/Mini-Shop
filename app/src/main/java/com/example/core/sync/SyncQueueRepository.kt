package com.example.core.sync

import com.example.data.local.SyncCheckpointEntity
import com.example.data.local.SyncDao
import com.example.data.local.SyncErrorCategory
import com.example.data.local.SyncOperationEntity
import com.example.data.local.SyncOperationType
import com.example.data.local.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class SyncStatusSummary(
    val pendingCount: Int = 0,
    val inProgressCount: Int = 0,
    val syncedCount: Int = 0,
    val failedCount: Int = 0,
    val conflictCount: Int = 0,
    val needsAuthCount: Int = 0,
    val lastSyncedAtMs: Long = 0L
) {
    val totalActionable: Int get() = pendingCount + failedCount + conflictCount + needsAuthCount
}

data class SyncDrainReport(
    val processed: Int = 0,
    val synced: Int = 0,
    val skippedDuplicate: Int = 0,
    val retriedLater: Int = 0,
    val failedPermanent: Int = 0,
    val conflicts: Int = 0,
    val needsAuth: Int = 0
)

interface SyncTransport {
    suspend fun fetchRemoteMeta(op: SyncOperationEntity): RemoteSnapshotMeta
    suspend fun pushOperation(op: SyncOperationEntity, forceOverwrite: Boolean = false)
}

/**
 * Durable Room-backed outbox queue for offline-first Firestore synchronization.
 * Never drops failed operations silently; tracks retries, conflicts, and error categories.
 */
class SyncQueueRepository(
    private val syncDao: SyncDao,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    fun observeStatusSummary(): Flow<SyncStatusSummary> =
        syncDao.observeSummaryCounts().map { row ->
            SyncStatusSummary(
                pendingCount = row.pendingCount,
                inProgressCount = row.inProgressCount,
                syncedCount = row.syncedCount,
                failedCount = row.failedCount,
                conflictCount = row.conflictCount,
                needsAuthCount = row.needsAuthCount,
                lastSyncedAtMs = row.lastSyncedAtMs
            )
        }

    fun observeRecentOperations(): Flow<List<SyncOperationEntity>> =
        syncDao.observeRecentOperations()

    suspend fun enqueueOperation(
        businessId: String,
        entityType: String,
        entityId: String,
        operationType: String,
        payloadJson: String,
        entityVersion: Long = 1L,
        baseUpdatedAtMs: Long = nowProvider(),
        operationId: String = UUID.randomUUID().toString()
    ): Long {
        val now = nowProvider()

        // Idempotency check by explicit operationId
        val existingByOpId = syncDao.getByOperationId(operationId)
        if (existingByOpId != null) {
            return existingByOpId.id
        }

        // Coalesce repeated pending UPDATE operations for the same entity to avoid duplicate network writes
        if (operationType == SyncOperationType.UPDATE) {
            val pending = syncDao.findPendingForEntity(businessId, entityType, entityId, operationType)
            if (pending != null) {
                syncDao.coalescePendingOperation(
                    id = pending.id,
                    payloadJson = payloadJson,
                    entityVersion = maxOf(pending.entityVersion, entityVersion),
                    baseUpdatedAtMs = pending.baseUpdatedAtMs,
                    nextRetryAtMs = now,
                    updatedAt = now
                )
                return pending.id
            }
        }

        val entity = SyncOperationEntity(
            operationId = operationId,
            businessId = businessId,
            entityType = entityType,
            entityId = entityId,
            operationType = operationType,
            payloadJson = payloadJson,
            entityVersion = entityVersion,
            baseUpdatedAtMs = baseUpdatedAtMs,
            status = SyncStatus.PENDING,
            retryCount = 0,
            maxRetries = 5,
            nextRetryAtMs = now,
            lastError = "",
            errorCategory = SyncErrorCategory.NONE,
            conflictServerJson = "",
            createdAt = now,
            updatedAt = now
        )
        return syncDao.insertOperationIgnore(entity)
    }

    suspend fun processPendingOperations(
        transport: SyncTransport,
        batchLimit: Int = 50
    ): SyncDrainReport {
        val now = nowProvider()
        val ready = syncDao.getReadyPendingOperations(now, batchLimit)
        if (ready.isEmpty()) return SyncDrainReport()

        var synced = 0
        var skipped = 0
        var retried = 0
        var failed = 0
        var conflicts = 0
        var needsAuth = 0

        for (op in ready) {
            val stepNow = nowProvider()
            syncDao.updateOperationState(
                id = op.id,
                status = SyncStatus.IN_PROGRESS,
                retryCount = op.retryCount,
                nextRetryAtMs = op.nextRetryAtMs,
                lastError = "",
                errorCategory = SyncErrorCategory.NONE,
                conflictServerJson = "",
                updatedAt = stepNow
            )

            try {
                val remoteMeta = transport.fetchRemoteMeta(op)
                when (ConflictResolutionPolicy.evaluate(op, remoteMeta)) {
                    ConflictDecision.SKIP_IDEMPOTENT_DUPLICATE -> {
                        syncDao.updateOperationState(
                            id = op.id,
                            status = SyncStatus.SYNCED,
                            retryCount = op.retryCount,
                            nextRetryAtMs = 0L,
                            lastError = "",
                            errorCategory = SyncErrorCategory.NONE,
                            conflictServerJson = "",
                            updatedAt = stepNow
                        )
                        updateCheckpoint(op.businessId, op.entityType, stepNow)
                        skipped++
                    }
                    ConflictDecision.FLAG_CONFLICT -> {
                        syncDao.updateOperationState(
                            id = op.id,
                            status = SyncStatus.CONFLICT,
                            retryCount = op.retryCount,
                            nextRetryAtMs = 0L,
                            lastError = "A newer version exists in the cloud. Choose Keep Local or Accept Server.",
                            errorCategory = SyncErrorCategory.CONFLICT,
                            conflictServerJson = remoteMeta.snapshotJson,
                            updatedAt = stepNow
                        )
                        conflicts++
                    }
                    ConflictDecision.PROCEED_WRITE -> {
                        transport.pushOperation(op, forceOverwrite = false)
                        syncDao.updateOperationState(
                            id = op.id,
                            status = SyncStatus.SYNCED,
                            retryCount = op.retryCount,
                            nextRetryAtMs = 0L,
                            lastError = "",
                            errorCategory = SyncErrorCategory.NONE,
                            conflictServerJson = "",
                            updatedAt = stepNow
                        )
                        updateCheckpoint(op.businessId, op.entityType, stepNow)
                        synced++
                    }
                }
            } catch (t: Throwable) {
                val classified = ConflictResolutionPolicy.classifyError(t)
                val nextRetries = op.retryCount + 1
                when {
                    classified.category == SyncErrorCategory.AUTH_REQUIRED -> {
                        syncDao.updateOperationState(
                            id = op.id,
                            status = SyncStatus.NEEDS_AUTH,
                            retryCount = nextRetries,
                            nextRetryAtMs = 0L,
                            lastError = classified.userMessage,
                            errorCategory = classified.category,
                            conflictServerJson = "",
                            updatedAt = stepNow
                        )
                        needsAuth++
                    }
                    !classified.isRetryable || nextRetries >= op.maxRetries -> {
                        syncDao.updateOperationState(
                            id = op.id,
                            status = SyncStatus.FAILED,
                            retryCount = nextRetries,
                            nextRetryAtMs = 0L,
                            lastError = classified.userMessage,
                            errorCategory = classified.category,
                            conflictServerJson = "",
                            updatedAt = stepNow
                        )
                        failed++
                    }
                    else -> {
                        val backoffAt = ConflictResolutionPolicy.calculateNextRetryAtMs(stepNow, op.retryCount)
                        syncDao.updateOperationState(
                            id = op.id,
                            status = SyncStatus.PENDING,
                            retryCount = nextRetries,
                            nextRetryAtMs = backoffAt,
                            lastError = classified.userMessage,
                            errorCategory = classified.category,
                            conflictServerJson = "",
                            updatedAt = stepNow
                        )
                        retried++
                    }
                }
            }
        }

        return SyncDrainReport(
            processed = ready.size,
            synced = synced,
            skippedDuplicate = skipped,
            retriedLater = retried,
            failedPermanent = failed,
            conflicts = conflicts,
            needsAuth = needsAuth
        )
    }

    suspend fun retryOperation(id: Long) {
        syncDao.resetOperationToPending(id, nowProvider())
    }

    suspend fun retryAllFailed(): Int = syncDao.resetRetryableFailures(nowProvider())

    suspend fun resolveConflictKeepLocal(
        operationId: Long,
        transport: SyncTransport
    ): Result<Unit> = runCatching {
        val op = syncDao.getOperationById(operationId)
            ?: throw IllegalArgumentException("Sync operation not found")
        require(op.status == SyncStatus.CONFLICT) { "Operation is not in conflict state" }
        val now = nowProvider()
        transport.pushOperation(op, forceOverwrite = true)
        syncDao.updateOperationState(
            id = op.id,
            status = SyncStatus.SYNCED,
            retryCount = op.retryCount,
            nextRetryAtMs = 0L,
            lastError = "",
            errorCategory = SyncErrorCategory.NONE,
            conflictServerJson = "",
            updatedAt = now
        )
        updateCheckpoint(op.businessId, op.entityType, now)
    }

    suspend fun resolveConflictAcceptServer(
        operationId: Long,
        onApplyServerSnapshot: suspend (entityType: String, entityId: String, serverJson: String) -> Unit
    ): Result<Unit> = runCatching {
        val op = syncDao.getOperationById(operationId)
            ?: throw IllegalArgumentException("Sync operation not found")
        require(op.status == SyncStatus.CONFLICT) { "Operation is not in conflict state" }
        onApplyServerSnapshot(op.entityType, op.entityId, op.conflictServerJson)
        syncDao.updateOperationState(
            id = op.id,
            status = SyncStatus.SYNCED,
            retryCount = op.retryCount,
            nextRetryAtMs = 0L,
            lastError = "",
            errorCategory = SyncErrorCategory.NONE,
            conflictServerJson = "",
            updatedAt = nowProvider()
        )
    }

    suspend fun clearSyncedHistory(): Int = syncDao.clearAllSynced()

    suspend fun pruneOldSynced(olderThanDays: Int = 14): Int {
        val cutoff = nowProvider() - olderThanDays.toLong() * 24L * 60L * 60L * 1000L
        return syncDao.pruneSyncedBefore(cutoff)
    }

    private suspend fun updateCheckpoint(businessId: String, entityType: String, nowMs: Long) {
        val key = "$businessId:$entityType"
        val existing = syncDao.getCheckpoint(key)
        syncDao.upsertCheckpoint(
            SyncCheckpointEntity(
                checkpointKey = key,
                businessId = businessId,
                entityType = entityType,
                lastPulledAtMs = existing?.lastPulledAtMs ?: 0L,
                lastSuccessfulSyncAtMs = nowMs
            )
        )
    }
}
