package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

object SyncStatus {
    const val PENDING = "PENDING"
    const val IN_PROGRESS = "IN_PROGRESS"
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"
    const val CONFLICT = "CONFLICT"
    const val NEEDS_AUTH = "NEEDS_AUTH"
}

object SyncErrorCategory {
    const val NONE = "NONE"
    const val TRANSIENT_NETWORK = "TRANSIENT_NETWORK"
    const val AUTH_REQUIRED = "AUTH_REQUIRED"
    const val PERMISSION_DENIED = "PERMISSION_DENIED"
    const val VALIDATION = "VALIDATION"
    const val CONFLICT = "CONFLICT"
    const val UNKNOWN = "UNKNOWN"
}

object SyncOperationType {
    const val CREATE = "CREATE"
    const val UPDATE = "UPDATE"
    const val ADJUST = "ADJUST"
    const val ARCHIVE = "ARCHIVE"
    const val DELETE = "DELETE"
}

object SyncEntityType {
    const val CATEGORY = "CATEGORY"
    const val PRODUCT = "PRODUCT"
    const val INVENTORY_LOT = "INVENTORY_LOT"
    const val STOCK_MOVEMENT = "STOCK_MOVEMENT"
    const val SALE = "SALE"
    const val PAYMENT = "PAYMENT"
    const val SUPPLIER = "SUPPLIER"
    const val PURCHASE_ORDER = "PURCHASE_ORDER"
    const val CUSTOMER = "CUSTOMER"
    const val EXPENSE = "EXPENSE"
    const val CASHIER_SHIFT = "CASHIER_SHIFT"
    const val BRANCH = "BRANCH"
    const val DEPARTMENT = "DEPARTMENT"
    const val ROLE = "ROLE"
    const val AUDIT_LOG = "AUDIT_LOG"

    val IMMUTABLE_TYPES = setOf(
        SALE,
        PAYMENT,
        STOCK_MOVEMENT,
        INVENTORY_LOT,
        AUDIT_LOG
    )
}

@Serializable
@Entity(
    tableName = "sync_operations",
    indices = [
        Index(value = ["operationId"], unique = true),
        Index(value = ["status", "nextRetryAtMs"]),
        Index(value = ["businessId", "entityType", "entityId"])
    ]
)
data class SyncOperationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operationId: String,
    val businessId: String = "",
    val entityType: String,
    val entityId: String,
    val operationType: String,
    val payloadJson: String,
    @ColumnInfo(defaultValue = "1")
    val entityVersion: Long = 1L,
    @ColumnInfo(defaultValue = "0")
    val baseUpdatedAtMs: Long = 0L,
    @ColumnInfo(defaultValue = "PENDING")
    val status: String = SyncStatus.PENDING,
    @ColumnInfo(defaultValue = "0")
    val retryCount: Int = 0,
    @ColumnInfo(defaultValue = "5")
    val maxRetries: Int = 5,
    @ColumnInfo(defaultValue = "0")
    val nextRetryAtMs: Long = 0L,
    @ColumnInfo(defaultValue = "")
    val lastError: String = "",
    @ColumnInfo(defaultValue = "NONE")
    val errorCategory: String = SyncErrorCategory.NONE,
    @ColumnInfo(defaultValue = "")
    val conflictServerJson: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "sync_checkpoints",
    indices = [
        Index(value = ["businessId", "entityType"])
    ]
)
data class SyncCheckpointEntity(
    @PrimaryKey val checkpointKey: String,
    val businessId: String,
    val entityType: String,
    val lastPulledAtMs: Long = 0L,
    val lastSuccessfulSyncAtMs: Long = 0L
)
