package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Multi-industry batch/lot table supporting FEFO stock rotation, manufacturing & expiry tracking,
 * supplier linkage, and recall/quarantine flags for Pharmacy, Cosmetics, Grocery, and Supermarket.
 */
@Serializable
@Entity(
    tableName = "product_batches",
    indices = [Index(value = ["productId"]), Index(value = ["expiryDateMs"])]
)
data class ProductBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productNameSnapshot: String,
    val batchNumber: String,
    val mfgDateMs: Long? = null,
    val expiryDateMs: Long? = null,
    val supplierId: Long? = null,
    val supplierNameSnapshot: String = "",
    val quantityMilli: Long = 0L,
    val unitCostCents: Long = 0L,
    val recallStatus: String = "ACTIVE", // ACTIVE, RECALLED, QUARANTINED
    val recallNotes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Product variants table supporting Size/Color/Style (Clothing), Shade/Scent (Cosmetics),
 * and Config/Variant (Electronics) with independent SKU, barcode, stock, and price.
 */
@Serializable
@Entity(
    tableName = "product_variants",
    indices = [Index(value = ["productId"]), Index(value = ["barcode"])]
)
data class ProductVariantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productNameSnapshot: String,
    val variantLabel: String,
    val sku: String = "",
    val barcode: String = "",
    val size: String = "",
    val colorOrShade: String = "",
    val styleOrModel: String = "",
    val seasonOrLine: String = "",
    val stockQtyMilli: Long = 0L,
    val sellPriceCents: Long = 0L,
    val costPriceCents: Long = 0L,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Individual serialized unit tracking (Serial No. & IMEI) with warranty coverage for Electronics.
 */
@Serializable
@Entity(
    tableName = "serial_units",
    indices = [Index(value = ["productId"]), Index(value = ["serialNumber"])]
)
data class SerialUnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productNameSnapshot: String,
    val serialNumber: String,
    val imei: String = "",
    val warrantyMonths: Int = 12,
    val purchaseDateMs: Long = System.currentTimeMillis(),
    val warrantyEndMs: Long? = null,
    val status: String = "IN_STOCK", // IN_STOCK, SOLD, WARRANTY_CLAIM, RETIRED
    val customerId: Long? = null,
    val customerNameSnapshot: String = "",
    val saleId: Long? = null,
    val specsNote: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Repair & warranty service intake tickets for Electronics stores.
 */
@Serializable
@Entity(
    tableName = "repair_orders",
    indices = [Index(value = ["status"]), Index(value = ["createdAt"])]
)
data class RepairOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticketCode: String,
    val customerId: Long? = null,
    val customerName: String,
    val customerPhone: String = "",
    val deviceName: String,
    val serialNumber: String = "",
    val issueDescription: String,
    val status: String = "RECEIVED", // RECEIVED, DIAGNOSING, REPAIRING, READY, DELIVERED
    val isWarrantyClaim: Boolean = false,
    val estimatedCostCents: Long = 0L,
    val finalCostCents: Long = 0L,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Pharmacy patient profile with privacy masking enabled by default.
 */
@Serializable
@Entity(tableName = "patient_profiles")
data class PatientProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val patientCode: String,
    val fullName: String,
    val phone: String = "",
    val dateOfBirthNote: String = "",
    val allergiesNote: String = "",
    val isPrivacyMasked: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Pharmacy prescription review, dispensing, controlled inventory, and return records.
 * Professional authorization is recorded per operation; no automated AI clinical decisions.
 */
@Serializable
@Entity(
    tableName = "prescription_records",
    indices = [Index(value = ["status"]), Index(value = ["createdAt"])]
)
data class PrescriptionRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rxNumber: String,
    val patientId: Long? = null,
    val patientNameSnapshot: String = "",
    val prescriberName: String = "",
    val productId: Long? = null,
    val medicineNameSnapshot: String,
    val dosageInstructions: String = "",
    val qtyMilli: Long = 1000L,
    val batchId: Long? = null,
    val batchNumberSnapshot: String = "",
    val status: String = "PENDING_REVIEW", // PENDING_REVIEW, APPROVED, DISPENSED, REJECTED, RETURNED
    val reviewedBy: String = "",
    val reviewNotes: String = "",
    val isControlled: Boolean = false,
    val dispensedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Restaurant dining tables.
 */
@Serializable
@Entity(tableName = "restaurant_tables")
data class RestaurantTableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tableNumber: String,
    val label: String,
    val capacity: Int = 4,
    val status: String = "AVAILABLE", // AVAILABLE, OCCUPIED, RESERVED
    val activeOrderCode: String = ""
)

/**
 * Restaurant dine-in & takeaway orders feeding the Kitchen Order Workflow.
 */
@Serializable
@Entity(
    tableName = "kitchen_orders",
    indices = [Index(value = ["status"]), Index(value = ["createdAt"])]
)
data class KitchenOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderNumber: String,
    val orderType: String = "DINE_IN", // DINE_IN, TAKEAWAY
    val tableId: Long? = null,
    val tableLabel: String = "",
    val itemsSummary: String,
    val itemsJson: String = "",
    val subtotalCents: Long = 0L,
    val serviceChargeCents: Long = 0L,
    val taxCents: Long = 0L,
    val totalCents: Long = 0L,
    val status: String = "PENDING", // PENDING, PREPARING, READY, SERVED, CANCELLED
    val cashierName: String = "OWNER",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Restaurant recipe linking a menu dish to an ingredient product and required quantity per serving.
 */
@Serializable
@Entity(
    tableName = "recipe_ingredients",
    indices = [Index(value = ["menuProductId"])]
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val menuProductId: Long,
    val menuProductNameSnapshot: String,
    val ingredientProductId: Long,
    val ingredientNameSnapshot: String,
    val quantityMilli: Long = 1000L,
    val unitId: String = "gram"
)

/**
 * Food waste log for restaurant inventory and cost visibility.
 */
@Serializable
@Entity(
    tableName = "food_waste_logs",
    indices = [Index(value = ["createdAt"])]
)
data class FoodWasteLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long? = null,
    val itemNameSnapshot: String,
    val quantityMilli: Long = 1000L,
    val unitId: String = "piece",
    val estimatedCostCents: Long = 0L,
    val reason: String = "",
    val recordedBy: String = "OWNER",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Cashier shifts & multi-terminal daily reconciliation (Supermarket and optional for other categories).
 */
@Serializable
@Entity(
    tableName = "cashier_shifts",
    indices = [Index(value = ["status"]), Index(value = ["openedAt"])]
)
data class CashierShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val terminalLabel: String = "Terminal 1",
    val cashierName: String,
    val openedAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null,
    val openingCashCents: Long = 0L,
    val expectedCashCents: Long = 0L,
    val countedCashCents: Long = 0L,
    val varianceCents: Long = 0L,
    val status: String = "OPEN", // OPEN, CLOSED
    val notes: String = ""
)

/**
 * Promotional discount rules for Supermarket and optional retail shops.
 */
@Serializable
@Entity(tableName = "promotion_rules")
data class PromotionRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val productId: Long? = null,
    val targetLabel: String = "All Products",
    val discountPercentBps: Int = 500, // 500 = 5%
    val minQtyMilli: Long = 1000L,
    val startMs: Long = System.currentTimeMillis(),
    val endMs: Long? = null,
    val isActive: Boolean = true
)
