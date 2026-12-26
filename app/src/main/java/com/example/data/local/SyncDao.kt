package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class SyncStatusCountsRow(
    val pendingCount: Int = 0,
    val inProgressCount: Int = 0,
    val syncedCount: Int = 0,
    val failedCount: Int = 0,
    val conflictCount: Int = 0,
    val needsAuthCount: Int = 0,
    val lastSyncedAtMs: Long = 0L
)

@Dao
interface SyncDao {
    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pendingCount,
            COALESCE(SUM(CASE WHEN status = 'IN_PROGRESS' THEN 1 ELSE 0 END), 0) AS inProgressCount,
            COALESCE(SUM(CASE WHEN status = 'SYNCED' THEN 1 ELSE 0 END), 0) AS syncedCount,
            COALESCE(SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END), 0) AS failedCount,
            COALESCE(SUM(CASE WHEN status = 'CONFLICT' THEN 1 ELSE 0 END), 0) AS conflictCount,
            COALESCE(SUM(CASE WHEN status = 'NEEDS_AUTH' THEN 1 ELSE 0 END), 0) AS needsAuthCount,
            COALESCE(MAX(CASE WHEN status = 'SYNCED' THEN updatedAt ELSE 0 END), 0) AS lastSyncedAtMs
        FROM sync_operations
        """
    )
    fun observeSummaryCounts(): Flow<SyncStatusCountsRow>

    @Query("SELECT * FROM sync_operations ORDER BY updatedAt DESC, id DESC LIMIT 300")
    fun observeRecentOperations(): Flow<List<SyncOperationEntity>>

    @Query("SELECT * FROM sync_operations ORDER BY id ASC")
    suspend fun getAllOperations(): List<SyncOperationEntity>

    @Query("SELECT * FROM sync_operations WHERE id = :id LIMIT 1")
    suspend fun getOperationById(id: Long): SyncOperationEntity?

    @Query("SELECT * FROM sync_operations WHERE operationId = :operationId LIMIT 1")
    suspend fun getByOperationId(operationId: String): SyncOperationEntity?

    @Query(
        """
        SELECT * FROM sync_operations
        WHERE businessId = :businessId
          AND entityType = :entityType
          AND entityId = :entityId
          AND status = 'PENDING'
          AND operationType = :operationType
        ORDER BY id DESC
        LIMIT 1
        """
    )
    suspend fun findPendingForEntity(
        businessId: String,
        entityType: String,
        entityId: String,
        operationType: String
    ): SyncOperationEntity?

    @Query(
        """
        SELECT * FROM sync_operations
        WHERE status = 'PENDING' AND nextRetryAtMs <= :nowMs
        ORDER BY createdAt ASC, id ASC
        LIMIT :limit
        """
    )
    suspend fun getReadyPendingOperations(nowMs: Long, limit: Int = 50): List<SyncOperationEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOperationIgnore(op: SyncOperationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllOperations(items: List<SyncOperationEntity>)

    @Query(
        """
        UPDATE sync_operations
        SET payloadJson = :payloadJson,
            entityVersion = :entityVersion,
            baseUpdatedAtMs = :baseUpdatedAtMs,
            nextRetryAtMs = :nextRetryAtMs,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun coalescePendingOperation(
        id: Long,
        payloadJson: String,
        entityVersion: Long,
        baseUpdatedAtMs: Long,
        nextRetryAtMs: Long,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE sync_operations
        SET status = :status,
            retryCount = :retryCount,
            nextRetryAtMs = :nextRetryAtMs,
            lastError = :lastError,
            errorCategory = :errorCategory,
            conflictServerJson = :conflictServerJson,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateOperationState(
        id: Long,
        status: String,
        retryCount: Int,
        nextRetryAtMs: Long,
        lastError: String,
        errorCategory: String,
        conflictServerJson: String,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE sync_operations
        SET status = 'PENDING',
            nextRetryAtMs = :nowMs,
            lastError = '',
            errorCategory = 'NONE',
            updatedAt = :nowMs
        WHERE status IN ('FAILED', 'NEEDS_AUTH')
        """
    )
    suspend fun resetRetryableFailures(nowMs: Long): Int

    @Query(
        """
        UPDATE sync_operations
        SET status = 'PENDING',
            nextRetryAtMs = :nowMs,
            lastError = '',
            errorCategory = 'NONE',
            updatedAt = :nowMs
        WHERE id = :id
        """
    )
    suspend fun resetOperationToPending(id: Long, nowMs: Long)

    @Query("DELETE FROM sync_operations WHERE status = 'SYNCED' AND updatedAt < :olderThanMs")
    suspend fun pruneSyncedBefore(olderThanMs: Long): Int

    @Query("DELETE FROM sync_operations WHERE status = 'SYNCED'")
    suspend fun clearAllSynced(): Int

    @Query("DELETE FROM sync_operations")
    suspend fun deleteAllOperations()

    @Query("SELECT * FROM sync_checkpoints ORDER BY checkpointKey ASC")
    suspend fun getAllCheckpoints(): List<SyncCheckpointEntity>

    @Query("SELECT * FROM sync_checkpoints WHERE checkpointKey = :key LIMIT 1")
    suspend fun getCheckpoint(key: String): SyncCheckpointEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckpoint(checkpoint: SyncCheckpointEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCheckpoints(items: List<SyncCheckpointEntity>)

    @Query("DELETE FROM sync_checkpoints")
    suspend fun deleteAllCheckpoints()
}
