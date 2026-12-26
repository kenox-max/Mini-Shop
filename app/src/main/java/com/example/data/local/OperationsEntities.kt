package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

object StockCountStatus {
    const val DRAFT = "DRAFT"
    const val FINALIZED = "FINALIZED"
}

object WriteOffReason {
    const val DAMAGED = "DAMAGED"
    const val EXPIRED = "EXPIRED"
    const val LOSS = "LOSS"
    const val THEFT = "THEFT"
}

object CashDrawerType {
    const val CASH_IN = "CASH_IN"
    const val CASH_OUT = "CASH_OUT"
}

object RecurrenceFrequency {
    const val DAILY = "DAILY"
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"
}

@Serializable
@Entity(
    tableName = "stock_counts",
    indices = [
        Index(value = ["countCode"], unique = true),
        Index(value = ["businessId", "status"]),
        Index(value = ["createdAt"])
    ]
)
data class StockCountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val countCode: String,
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    @ColumnInfo(defaultValue = "")
    val branchId: String = "",
    val status: String = StockCountStatus.DRAFT,
    @ColumnInfo(defaultValue = "")
    val notes: String = "",
    val createdBy: String = "OWNER",
    val createdAt: Long = System.currentTimeMillis(),
    val finalizedAt: Long? = null
)

@Serializable
@Entity(
    tableName = "stock_count_items",
    foreignKeys = [
        ForeignKey(
            entity = StockCountEntity::class,
            parentColumns = ["id"],
            childColumns = ["countId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["countId"]),
        Index(value = ["productId"])
    ]
)
data class StockCountItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val countId: Long,
    val productId: Long,
    val productNameSnapshot: String,
    val systemQtyMilli: Long,
    val countedQtyMilli: Long,
    val varianceQtyMilli: Long,
    val unitCostCents: Long = 0L
)

@Serializable
@Entity(
    tableName = "stock_write_offs",
    indices = [
        Index(value = ["businessId", "createdAt"]),
        Index(value = ["productId"])
    ]
)
data class StockWriteOffEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    val productId: Long,
    val productNameSnapshot: String,
    val qtyMilli: Long,
    val reason: String = WriteOffReason.DAMAGED,
    val costLossCents: Long = 0L,
    @ColumnInfo(defaultValue = "")
    val notes: String = "",
    val createdBy: String = "OWNER",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "purchase_returns",
    indices = [
        Index(value = ["businessId", "createdAt"]),
        Index(value = ["purchaseOrderId"]),
        Index(value = ["productId"])
    ]
)
data class PurchaseReturnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    val purchaseOrderId: Long? = null,
    val supplierId: Long? = null,
    val productId: Long,
    val productNameSnapshot: String,
    val returnedQtyMilli: Long,
    val creditAmountCents: Long = 0L,
    @ColumnInfo(defaultValue = "")
    val reason: String = "",
    val createdBy: String = "OWNER",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "cash_drawer_movements",
    indices = [
        Index(value = ["businessId", "createdAt"]),
        Index(value = ["shiftId"])
    ]
)
data class CashDrawerMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    val shiftId: Long? = null,
    val movementType: String = CashDrawerType.CASH_IN,
    val amountCents: Long,
    @ColumnInfo(defaultValue = "")
    val reason: String = "",
    val createdBy: String = "OWNER",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "recurring_expenses",
    indices = [
        Index(value = ["businessId", "isActive"])
    ]
)
data class RecurringExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    val category: String,
    val description: String,
    val amountCents: Long,
    val paymentMethod: String = "CASH",
    val frequency: String = RecurrenceFrequency.MONTHLY,
    val isActive: Boolean = true,
    val lastGeneratedAt: Long? = null,
    val nextDueAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)
