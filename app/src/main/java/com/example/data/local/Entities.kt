package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#115E59",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "measurement_units")
data class MeasurementUnitEntity(
    @PrimaryKey val unitId: String,
    val nameEn: String,
    val nameAm: String,
    val nameOm: String,
    val symbol: String = "",
    val isActive: Boolean = true,
    val sortOrder: Int = 100,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun displayName(languageCode: String): String = when (languageCode) {
        "am" -> nameAm.ifBlank { nameEn }
        "om" -> nameOm.ifBlank { nameEn }
        else -> nameEn
    }
}

@Serializable
@Entity(tableName = "shop_types")
data class ShopTypeEntity(
    @PrimaryKey val typeId: String,
    val name: String,
    val isActive: Boolean = true,
    val sortOrder: Int = 100,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "products",
    indices = [
        Index(value = ["barcode"]),
        Index(value = ["sku"])
    ]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "")
    val nameEn: String = "",
    @ColumnInfo(defaultValue = "")
    val nameAm: String = "",
    @ColumnInfo(defaultValue = "")
    val nameOm: String = "",
    val sku: String,
    val barcode: String = "",
    val categoryId: Long? = null,
    val costPriceCents: Long,
    val sellPriceCents: Long,
    val stockQty: Int,
    @ColumnInfo(defaultValue = "0")
    val stockQtyMilli: Long = stockQty.toLong() * 1000L,
    val lowStockThreshold: Int = 5,
    val unit: String = "piece",
    @ColumnInfo(defaultValue = "package")
    val purchaseUnitId: String = "package",
    @ColumnInfo(defaultValue = "1000")
    val piecesPerPackageScaled: Long = 1000L, // milli-scale: 1000 = 1.0, 24000 = 24.0
    @ColumnInfo(defaultValue = "")
    val defaultPortionLabel: String = "",
    @ColumnInfo(defaultValue = "0")
    val defaultPortionQtyMilli: Long = 0L,
    val expiryDateMs: Long? = null,
    @ColumnInfo(defaultValue = "")
    val batchNumber: String = "",
    @ColumnInfo(defaultValue = "")
    val customAttributesJson: String = "",
    val isActive: Boolean = true,
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun displayName(languageCode: String): String = when (languageCode) {
        "am" -> nameAm.ifBlank { name }
        "om" -> nameOm.ifBlank { name }
        else -> nameEn.ifBlank { name }
    }

    fun isLowStock(): Boolean = stockQtyMilli <= lowStockThreshold.toLong() * 1000L
}

@Serializable
@Entity(
    tableName = "inventory_lots",
    indices = [Index(value = ["productId"])]
)
data class InventoryLotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val purchaseId: Long? = null,
    val purchaseUnitId: String = "piece",
    val conversionFactorScaled: Long = 1000L,
    val originalQtyUnits: Int,
    val remainingQtyUnits: Int,
    @ColumnInfo(defaultValue = "0")
    val originalQtyMilli: Long = originalQtyUnits.toLong() * 1000L,
    @ColumnInfo(defaultValue = "0")
    val remainingQtyMilli: Long = remainingQtyUnits.toLong() * 1000L,
    val unitCostCents: Long,
    val totalCostCents: Long,
    val sellingPriceAtPurchaseCents: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "sales",
    indices = [
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["createdAt"])
    ]
)
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receiptNumber: String,
    val idempotencyKey: String,
    val customerId: Long? = null,
    val customerNameSnapshot: String? = null,
    val cashierName: String,
    val subtotalCents: Long,
    val discountCents: Long = 0,
    @ColumnInfo(defaultValue = "0")
    val taxCents: Long = 0,
    val totalCents: Long,
    val totalCostCents: Long,
    val paymentMethod: String, // CASH, TELEBIRR, BANK_TRANSFER, CARD, CREDIT, MIXED
    val paidCents: Long,
    val status: String = "COMPLETED", // COMPLETED, REFUNDED, VOIDED
    @ColumnInfo(defaultValue = "")
    val notes: String = "",
    val creditDueDateMs: Long? = null,
    val refundedAt: Long? = null,
    @ColumnInfo(defaultValue = "")
    val refundReason: String = "",
    @ColumnInfo(defaultValue = "0")
    val hasFlexibleItems: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val hasManualPriceOverride: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val hasUnresolvedItems: Boolean = false,
    @ColumnInfo(defaultValue = "1")
    val profitCalculable: Boolean = true,
    @ColumnInfo(defaultValue = "")
    val actorUid: String = "",
    @ColumnInfo(defaultValue = "")
    val branchId: String = "",
    @ColumnInfo(defaultValue = "")
    val departmentId: String = "",
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "sale_items",
    indices = [Index(value = ["saleId"]), Index(value = ["productId"])]
)
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val productNameSnapshot: String,
    val unitCostCentsSnapshot: Long,
    val unitPriceCentsSnapshot: Long,
    val quantity: Int,
    val lineTotalCents: Long,
    @ColumnInfo(defaultValue = "piece")
    val sellingUnitId: String = "piece",
    @ColumnInfo(defaultValue = "FIFO")
    val costingMethod: String = "FIFO",
    @ColumnInfo(defaultValue = "0")
    val quantityMilli: Long = quantity.toLong() * 1000L,
    @ColumnInfo(defaultValue = "0")
    val standardUnitPriceCentsSnapshot: Long = unitPriceCentsSnapshot,
    @ColumnInfo(defaultValue = "0")
    val lineCostCents: Long = unitCostCentsSnapshot * quantity,
    @ColumnInfo(defaultValue = "0")
    val isFlexibleSale: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isManualPriceOverride: Boolean = false,
    @ColumnInfo(defaultValue = "1")
    val isQuantityKnown: Boolean = true,
    @ColumnInfo(defaultValue = "")
    val portionLabel: String = "",
    @ColumnInfo(defaultValue = "1")
    val costCalculable: Boolean = true,
    @ColumnInfo(defaultValue = "1")
    val profitCalculable: Boolean = true,
    @ColumnInfo(defaultValue = "RESOLVED")
    val reconciliationStatus: String = "RESOLVED",
    val reconciledAt: Long? = null,
    @ColumnInfo(defaultValue = "")
    val reconciledBy: String = ""
)

@Serializable
@Entity(
    tableName = "payments",
    indices = [
        Index(value = ["saleId"]),
        Index(value = ["customerId"]),
        Index(value = ["supplierId"]),
        Index(value = ["direction", "createdAt"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long? = null,
    val customerId: Long? = null,
    val supplierId: Long? = null,
    val purchaseId: Long? = null,
    val direction: String, // INFLOW, OUTFLOW
    val method: String, // CASH, TELEBIRR, BANK_TRANSFER, CARD, CREDIT_REPAYMENT, SUPPLIER_PAYMENT, REFUND
    val amountCents: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "stock_movements",
    indices = [Index(value = ["productId"]), Index(value = ["createdAt"])]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productNameSnapshot: String,
    val deltaQty: Int,
    val balanceAfter: Int,
    @ColumnInfo(defaultValue = "0")
    val deltaQtyMilli: Long = deltaQty.toLong() * 1000L,
    @ColumnInfo(defaultValue = "0")
    val balanceAfterMilli: Long = balanceAfter.toLong() * 1000L,
    val reason: String, // SALE, REFUND, ADJUSTMENT_ADD, ADJUSTMENT_REMOVE, PURCHASE_RECEIVE, BACKUP_RESTORE, FLEXIBLE_RECONCILIATION
    val referenceId: String = "",
    val actorRole: String = "OWNER",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    @ColumnInfo(defaultValue = "")
    val notes: String = "",
    val balanceOwedCents: Long = 0,
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "purchase_orders",
    indices = [
        Index(value = ["supplierId"]),
        Index(value = ["createdAt"])
    ]
)
data class PurchaseOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val poNumber: String,
    val supplierId: Long,
    val supplierNameSnapshot: String,
    val status: String = "ORDERED", // ORDERED, RECEIVED
    val totalCents: Long,
    val paidCents: Long = 0,
    val note: String = "",
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    @ColumnInfo(defaultValue = "")
    val branchId: String = "",
    @ColumnInfo(defaultValue = "")
    val departmentId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val receivedAt: Long? = null
)

@Serializable
@Entity(
    tableName = "purchase_items",
    indices = [Index(value = ["purchaseId"]), Index(value = ["productId"])]
)
data class PurchaseItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    val productId: Long,
    val productNameSnapshot: String,
    val unitCostCents: Long, // cost per purchase unit (e.g., per package)
    val orderedQty: Int,     // qty in purchase units (e.g., 10 packages)
    val receivedQty: Int = 0,
    @ColumnInfo(defaultValue = "piece")
    val purchaseUnitId: String = "piece",
    @ColumnInfo(defaultValue = "1000")
    val piecesPerPackageScaled: Long = 1000L, // 1000 = 1.0 selling unit per purchase unit
    @ColumnInfo(defaultValue = "0")
    val totalBaseUnits: Int = 0,             // orderedQty * piecesPerPackage (in selling units)
    @ColumnInfo(defaultValue = "0")
    val costPerSellingUnitCents: Long = 0L,  // unitCostCents / piecesPerPackage
    @ColumnInfo(defaultValue = "0")
    val expectedProfitCents: Long = 0L       // total expected profit at purchase time
)

@Serializable
@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    @ColumnInfo(defaultValue = "")
    val address: String = "",
    val note: String = "",
    val creditBalanceCents: Long = 0,
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "expenses",
    indices = [Index(value = ["incurredAt"])]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val description: String,
    val amountCents: Long,
    val paymentMethod: String = "CASH",
    @ColumnInfo(defaultValue = "")
    val notes: String = "",
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    @ColumnInfo(defaultValue = "")
    val branchId: String = "",
    @ColumnInfo(defaultValue = "")
    val departmentId: String = "",
    val incurredAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["createdAt"])]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val action: String, // PRICE_CHANGE, STOCK_ADJUSTMENT, SALE_REFUND, BACKUP_RESTORE, SHOP_SETTINGS, PASSWORD_CHANGE, USER_CHANGE
    val entityType: String,
    val entityId: String = "",
    val summary: String,
    val actorRole: String,
    @ColumnInfo(defaultValue = "")
    val actorUid: String = "",
    @ColumnInfo(defaultValue = "")
    val branchId: String = "",
    @ColumnInfo(defaultValue = "")
    val departmentId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "shop_users")
data class ShopUserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val role: String = "CASHIER", // OWNER, CASHIER, or custom role name snapshot
    val isActive: Boolean = true,
    @ColumnInfo(defaultValue = "")
    val email: String = "",
    @ColumnInfo(defaultValue = "")
    val firebaseUid: String = "",
    @ColumnInfo(defaultValue = "")
    val roleId: String = "",
    @ColumnInfo(defaultValue = "ACTIVE")
    val status: String = "ACTIVE", // INVITED, ACTIVE, DEACTIVATED, SUSPENDED
    @ColumnInfo(defaultValue = "")
    val branchId: String = "",
    @ColumnInfo(defaultValue = "")
    val departmentId: String = "",
    @ColumnInfo(defaultValue = "")
    val businessId: String = "",
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "support_tickets",
    indices = [Index(value = ["ticketCode"], unique = true), Index(value = ["updatedAt"])]
)
data class SupportTicketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticketCode: String,
    val deviceId: String,
    val shopName: String,
    val category: String = "BUG",
    val subject: String,
    val message: String,
    val status: String = "SUBMITTED", // SUBMITTED, UNDER_REVIEW, AWAITING_USER_RESPONSE, RESOLVED, CLOSED, OPEN_OFFLINE
    val developerSolution: String = "",
    val portalUrl: String = "",
    @ColumnInfo(defaultValue = "MEDIUM")
    val priority: String = "MEDIUM", // LOW, MEDIUM, HIGH, URGENT
    @ColumnInfo(defaultValue = "")
    val attachmentBase64: String = "",
    @ColumnInfo(defaultValue = "")
    val attachmentName: String = "",
    @ColumnInfo(defaultValue = "")
    val remoteDocId: String = "",
    @ColumnInfo(defaultValue = "")
    val userId: String = "",
    @ColumnInfo(defaultValue = "0")
    val hasUnreadAdminReply: Boolean = false,
    val resolvedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "complaint_messages",
    indices = [Index(value = ["ticketCode"])]
)
data class ComplaintMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticketCode: String,
    val remoteMessageId: String = "",
    val senderRole: String = "USER", // USER, ADMIN
    val senderName: String = "",
    val body: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class MiniShopBackupPayload(
    val formatVersion: Int = 4,
    val schemaVersion: Int = MiniShopDatabase.CURRENT_SCHEMA_VERSION,
    val shopName: String = "Fen Shop",
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val categories: List<CategoryEntity> = emptyList(),
    val measurementUnits: List<MeasurementUnitEntity> = emptyList(),
    val shopTypes: List<ShopTypeEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val sales: List<SaleEntity> = emptyList(),
    val saleItems: List<SaleItemEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val suppliers: List<SupplierEntity> = emptyList(),
    val purchaseOrders: List<PurchaseOrderEntity> = emptyList(),
    val purchaseItems: List<PurchaseItemEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val shopUsers: List<ShopUserEntity> = emptyList(),
    val supportTickets: List<SupportTicketEntity> = emptyList(),
    val complaintMessages: List<ComplaintMessageEntity> = emptyList(),
    val inventoryLots: List<InventoryLotEntity> = emptyList(),
    val shopSettings: com.example.core.security.ShopSettings? = null,
    val productBatches: List<ProductBatchEntity> = emptyList(),
    val productVariants: List<ProductVariantEntity> = emptyList(),
    val serialUnits: List<SerialUnitEntity> = emptyList(),
    val repairOrders: List<RepairOrderEntity> = emptyList(),
    val patientProfiles: List<PatientProfileEntity> = emptyList(),
    val prescriptionRecords: List<PrescriptionRecordEntity> = emptyList(),
    val restaurantTables: List<RestaurantTableEntity> = emptyList(),
    val kitchenOrders: List<KitchenOrderEntity> = emptyList(),
    val recipeIngredients: List<RecipeIngredientEntity> = emptyList(),
    val foodWasteLogs: List<FoodWasteLogEntity> = emptyList(),
    val cashierShifts: List<CashierShiftEntity> = emptyList(),
    val promotionRules: List<PromotionRuleEntity> = emptyList(),
    val customRoles: List<CustomRoleEntity> = emptyList(),
    val branches: List<BranchEntity> = emptyList(),
    val departments: List<DepartmentEntity> = emptyList(),
    val aiConversations: List<AiConversationEntity> = emptyList(),
    val aiMessages: List<AiMessageEntity> = emptyList(),
    val syncOperations: List<SyncOperationEntity> = emptyList(),
    val syncCheckpoints: List<SyncCheckpointEntity> = emptyList(),
    val businesses: List<BusinessEntity> = emptyList(),
    val branchInventory: List<BranchInventoryEntity> = emptyList(),
    val stockTransfers: List<StockTransferEntity> = emptyList(),
    val stockTransferItems: List<StockTransferItemEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val journalLines: List<JournalLineEntity> = emptyList(),
    val accountingPeriods: List<AccountingPeriodEntity> = emptyList(),
    val stockCounts: List<StockCountEntity> = emptyList(),
    val stockCountItems: List<StockCountItemEntity> = emptyList(),
    val stockWriteOffs: List<StockWriteOffEntity> = emptyList(),
    val purchaseReturns: List<PurchaseReturnEntity> = emptyList(),
    val cashDrawerMovements: List<CashDrawerMovementEntity> = emptyList(),
    val recurringExpenses: List<RecurringExpenseEntity> = emptyList()
)
