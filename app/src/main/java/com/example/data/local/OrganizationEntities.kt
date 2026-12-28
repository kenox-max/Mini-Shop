package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

object TransferStatus {
    const val DRAFT = "DRAFT"
    const val REQUESTED = "REQUESTED"
    const val APPROVED = "APPROVED"
    const val DISPATCHED = "DISPATCHED"
    const val PARTIALLY_RECEIVED = "PARTIALLY_RECEIVED"
    const val RECEIVED = "RECEIVED"
    const val REJECTED = "REJECTED"
    const val CANCELLED = "CANCELLED"
}

/**
 * Represents a distinct business owned or operated under this account.
 * Existing single-shop installs map seamlessly to a single default BusinessEntity.
 */
@Serializable
@Entity(
    tableName = "businesses",
    indices = [
        Index(value = ["ownerUid"]),
        Index(value = ["isActive"])
    ]
)
data class BusinessEntity(
    @PrimaryKey val businessId: String,
    val name: String,
    val shopType: String = "general",
    val currency: String = "ETB",
    @ColumnInfo(defaultValue = "")
    val ownerUid: String = "",
    @ColumnInfo(defaultValue = "1")
    val isActive: Boolean = true,
    @ColumnInfo(defaultValue = "0")
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Tracks stock quantity separately per (business, branch, product) without double-counting.
 */
@Serializable
@Entity(
    tableName = "branch_inventory",
    indices = [
        Index(value = ["businessId", "branchKey", "productId"], unique = true),
        Index(value = ["businessId", "branchKey"]),
        Index(value = ["productId"])
    ]
)
data class BranchInventoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: String,
    val branchKey: String,
    val productId: Long,
    val productNameSnapshot: String = "",
    val stockQtyMilli: Long = 0L,
    val lowStockThresholdMilli: Long = 5_000L,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Header record for an inter-branch stock transfer supporting:
 * DRAFT -> DISPATCHED -> PARTIALLY_RECEIVED -> RECEIVED (or REJECTED / CANCELLED).
 */
@Serializable
@Entity(
    tableName = "stock_transfers",
    indices = [
        Index(value = ["transferCode"], unique = true),
        Index(value = ["businessId", "status"]),
        Index(value = ["createdAt"])
    ]
)
data class StockTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transferCode: String,
    val businessId: String,
    val fromBranchKey: String,
    val fromBranchName: String = "",
    val toBranchKey: String,
    val toBranchName: String = "",
    val status: String = TransferStatus.DRAFT,
    @ColumnInfo(defaultValue = "")
    val notes: String = "",
    @ColumnInfo(defaultValue = "")
    val rejectionReason: String = "",
    val createdBy: String = "",
    @ColumnInfo(defaultValue = "")
    val dispatchedBy: String = "",
    @ColumnInfo(defaultValue = "")
    val receivedBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val dispatchedAt: Long? = null,
    val receivedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Line items for a branch-to-branch stock transfer.
 */
@Serializable
@Entity(
    tableName = "stock_transfer_items",
    foreignKeys = [
        ForeignKey(
            entity = StockTransferEntity::class,
            parentColumns = ["id"],
            childColumns = ["transferId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["transferId"]),
        Index(value = ["productId"])
    ]
)
data class StockTransferItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transferId: Long,
    val productId: Long,
    val productNameSnapshot: String,
    val requestedQtyMilli: Long,
    val dispatchedQtyMilli: Long = 0L,
    val receivedQtyMilli: Long = 0L,
    val unitId: String = "piece",
    val unitCostCents: Long = 0L
)
