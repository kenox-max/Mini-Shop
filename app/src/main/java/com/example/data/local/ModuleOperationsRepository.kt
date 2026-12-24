package com.example.data.local

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToLong

data class ModuleDashboardCounters(
    val batchExpiringSoonCount: Int = 0,
    val batchExpiredCount: Int = 0,
    val batchRecalledCount: Int = 0,
    val pendingRxCount: Int = 0,
    val controlledRxCount: Int = 0,
    val variantCount: Int = 0,
    val lowStockVariantCount: Int = 0,
    val serialInStockCount: Int = 0,
    val warrantyExpiringSoonCount: Int = 0,
    val openRepairCount: Int = 0,
    val occupiedTableCount: Int = 0,
    val totalTableCount: Int = 0,
    val pendingKitchenCount: Int = 0,
    val activeOrderCount: Int = 0,
    val wasteTodayCents: Long = 0L,
    val openShiftCount: Int = 0,
    val activePromoCount: Int = 0
)

/**
 * Pure domain helpers shared by repository and JVM unit tests.
 */
object ModuleBusinessRules {
    private const val MS_PER_DAY = 86_400_000L

    fun isBatchExpired(expiryDateMs: Long?, nowMs: Long = System.currentTimeMillis()): Boolean =
        expiryDateMs != null && expiryDateMs > 0L && expiryDateMs < nowMs

    fun canDispenseBatch(batch: ProductBatchEntity, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (batch.recallStatus != "ACTIVE") return false
        if (batch.quantityMilli <= 0L) return false
        if (isBatchExpired(batch.expiryDateMs, nowMs)) return false
        return true
    }

    fun sortBatchesFefo(batches: List<ProductBatchEntity>): List<ProductBatchEntity> =
        batches.sortedWith(
            compareBy<ProductBatchEntity>(
                { it.expiryDateMs == null || it.expiryDateMs <= 0L },
                { it.expiryDateMs ?: Long.MAX_VALUE },
                { it.id }
            )
        )

    fun computeShiftVariance(expectedCashCents: Long, countedCashCents: Long): Long =
        countedCashCents - expectedCashCents

    fun computeServiceChargeCents(subtotalCents: Long, serviceChargeBps: Int): Long {
        if (subtotalCents <= 0L || serviceChargeBps <= 0) return 0L
        return ((subtotalCents.toDouble() * serviceChargeBps.coerceIn(0, 5000)) / 10_000.0).roundToLong()
    }

    fun computePromoDiscountCents(lineTotalCents: Long, discountPercentBps: Int): Long {
        if (lineTotalCents <= 0L || discountPercentBps <= 0) return 0L
        return ((lineTotalCents.toDouble() * discountPercentBps.coerceIn(0, 9000)) / 10_000.0).roundToLong()
    }

    fun computeWarrantyEndMs(purchaseDateMs: Long, warrantyMonths: Int): Long? {
        if (warrantyMonths <= 0) return null
        return purchaseDateMs + warrantyMonths.toLong() * 30L * MS_PER_DAY
    }

    fun maskPatientName(name: String, masked: Boolean): String {
        if (!masked) return name
        return name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.joinToString(" ") { part ->
            if (part.length <= 2) "${part.first()}*" else "${part.first()}${"*".repeat((part.length - 1).coerceAtMost(4))}"
        }
    }

    fun calculateRecipeDeductionMilli(qtyPerServingMilli: Long, servingsMilli: Long): Long =
        (qtyPerServingMilli * servingsMilli) / 1000L
}

class ModuleOperationsRepository(private val db: MiniShopDatabase) {
    private val dao = db.moduleOperationsDao()
    private val auditLogDao = db.auditLogDao()
    private val productDao = db.productDao()
    private val stockMovementDao = db.stockMovementDao()

    val batches: Flow<List<ProductBatchEntity>> = dao.observeBatchesFefo()
    val variants: Flow<List<ProductVariantEntity>> = dao.observeVariants()
    val serialUnits: Flow<List<SerialUnitEntity>> = dao.observeSerialUnits()
    val repairOrders: Flow<List<RepairOrderEntity>> = dao.observeRepairOrders()
    val patients: Flow<List<PatientProfileEntity>> = dao.observePatients()
    val prescriptions: Flow<List<PrescriptionRecordEntity>> = dao.observePrescriptions()
    val tables: Flow<List<RestaurantTableEntity>> = dao.observeTables()
    val kitchenOrders: Flow<List<KitchenOrderEntity>> = dao.observeKitchenOrders()
    val recipes: Flow<List<RecipeIngredientEntity>> = dao.observeRecipes()
    val foodWasteLogs: Flow<List<FoodWasteLogEntity>> = dao.observeFoodWaste()
    val shifts: Flow<List<CashierShiftEntity>> = dao.observeShifts()
    val promotions: Flow<List<PromotionRuleEntity>> = dao.observePromotions()

    private suspend fun logAudit(action: String, entityType: String, entityId: String, summary: String, actorRole: String) {
        auditLogDao.insert(
            AuditLogEntity(
                action = action,
                entityType = entityType,
                entityId = entityId,
                summary = summary,
                actorRole = actorRole
            )
        )
    }

    // --- Batches & FEFO ---
    suspend fun saveBatch(batch: ProductBatchEntity, actorRole: String): Long = db.withTransaction {
        val id = dao.upsertBatch(batch)
        logAudit(
            action = if (batch.recallStatus != "ACTIVE") "BATCH_RECALL_UPDATE" else "BATCH_UPSERT",
            entityType = "PRODUCT_BATCH",
            entityId = id.toString(),
            summary = "Batch ${batch.batchNumber} (${batch.productNameSnapshot}) status=${batch.recallStatus}",
            actorRole = actorRole
        )
        id
    }

    suspend fun deleteBatch(id: Long, actorRole: String) {
        dao.deleteBatch(id)
        logAudit("BATCH_DELETE", "PRODUCT_BATCH", id.toString(), "Deleted batch #$id", actorRole)
    }

    // --- Variants ---
    suspend fun saveVariant(variant: ProductVariantEntity, actorRole: String): Long {
        val id = dao.upsertVariant(variant)
        logAudit("VARIANT_UPSERT", "PRODUCT_VARIANT", id.toString(), "Saved variant ${variant.variantLabel} for ${variant.productNameSnapshot}", actorRole)
        return id
    }

    suspend fun deleteVariant(id: Long, actorRole: String) {
        dao.deleteVariant(id)
        logAudit("VARIANT_DELETE", "PRODUCT_VARIANT", id.toString(), "Deleted variant #$id", actorRole)
    }

    // --- Electronics Serials & Repairs ---
    suspend fun saveSerialUnit(unit: SerialUnitEntity, actorRole: String): Long {
        val computedEnd = unit.warrantyEndMs ?: ModuleBusinessRules.computeWarrantyEndMs(unit.purchaseDateMs, unit.warrantyMonths)
        val id = dao.upsertSerialUnit(unit.copy(warrantyEndMs = computedEnd))
        logAudit("SERIAL_UPSERT", "SERIAL_UNIT", id.toString(), "Serial ${unit.serialNumber} (${unit.productNameSnapshot}) status=${unit.status}", actorRole)
        return id
    }

    suspend fun deleteSerialUnit(id: Long, actorRole: String) {
        dao.deleteSerialUnit(id)
        logAudit("SERIAL_DELETE", "SERIAL_UNIT", id.toString(), "Deleted serial unit #$id", actorRole)
    }

    suspend fun saveRepairOrder(order: RepairOrderEntity, actorRole: String): Long {
        val updated = order.copy(updatedAt = System.currentTimeMillis())
        val id = dao.upsertRepairOrder(updated)
        logAudit("REPAIR_UPDATE", "REPAIR_ORDER", id.toString(), "Repair ${order.ticketCode} (${order.deviceName}) status=${order.status}", actorRole)
        return id
    }

    suspend fun deleteRepairOrder(id: Long, actorRole: String) {
        dao.deleteRepairOrder(id)
        logAudit("REPAIR_DELETE", "REPAIR_ORDER", id.toString(), "Deleted repair order #$id", actorRole)
    }

    // --- Pharmacy Patients & Prescriptions ---
    suspend fun savePatient(patient: PatientProfileEntity, actorRole: String): Long {
        val id = dao.upsertPatient(patient)
        logAudit("PATIENT_UPSERT", "PATIENT", id.toString(), "Saved patient profile ${patient.patientCode}", actorRole)
        return id
    }

    suspend fun deletePatient(id: Long, actorRole: String) {
        dao.deletePatient(id)
        logAudit("PATIENT_DELETE", "PATIENT", id.toString(), "Deleted patient profile #$id", actorRole)
    }

    suspend fun savePrescription(rx: PrescriptionRecordEntity, actorRole: String): Long {
        val id = dao.upsertPrescription(rx)
        logAudit(
            action = if (rx.isControlled) "PHARMACY_CONTROLLED_RX" else "PHARMACY_RX_RECORD",
            entityType = "PRESCRIPTION",
            entityId = id.toString(),
            summary = "Rx ${rx.rxNumber} (${rx.medicineNameSnapshot}) status=${rx.status}",
            actorRole = actorRole
        )
        return id
    }

    /**
     * Reviews & optionally dispenses a prescription with strict safety checks:
     * 1. Requires OWNER authorization for approving/dispensing Rx-only or controlled items.
     * 2. Blocks dispensing from expired or recalled/quarantined batches.
     * 3. Records a permanent audit trail entry.
     */
    suspend fun transitionPrescriptionStatus(
        rx: PrescriptionRecordEntity,
        nextStatus: String,
        actorRole: String,
        reviewerName: String,
        reviewNotes: String,
        requiresProfessionalAuth: Boolean
    ): Result<Unit> = runCatching {
        if (nextStatus in setOf("APPROVED", "DISPENSED") && requiresProfessionalAuth && actorRole != "OWNER") {
            throw SecurityException("Owner / authorized pharmacist approval is required to approve or dispense Rx medicines.")
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (nextStatus == "DISPENSED" && rx.batchId != null) {
                val batch = dao.getBatchById(rx.batchId)
                    ?: throw IllegalArgumentException("Selected batch not found.")
                if (batch.recallStatus != "ACTIVE") {
                    throw IllegalStateException("Blocked: Batch ${batch.batchNumber} is ${batch.recallStatus}.")
                }
                if (ModuleBusinessRules.isBatchExpired(batch.expiryDateMs, now)) {
                    throw IllegalStateException("Blocked: Batch ${batch.batchNumber} is expired and cannot be dispensed.")
                }
                if (batch.quantityMilli < rx.qtyMilli) {
                    throw IllegalStateException("Insufficient stock in batch ${batch.batchNumber}.")
                }
                dao.upsertBatch(batch.copy(quantityMilli = batch.quantityMilli - rx.qtyMilli))
            }
            dao.updatePrescription(
                rx.copy(
                    status = nextStatus,
                    reviewedBy = reviewerName.ifBlank { actorRole },
                    reviewNotes = reviewNotes,
                    dispensedAt = if (nextStatus == "DISPENSED") now else rx.dispensedAt
                )
            )
            logAudit(
                action = if (rx.isControlled) "PHARMACY_CONTROLLED_$nextStatus" else "PHARMACY_RX_$nextStatus",
                entityType = "PRESCRIPTION",
                entityId = rx.id.toString(),
                summary = "Rx ${rx.rxNumber} -> $nextStatus by ${reviewerName.ifBlank { actorRole }}${if (reviewNotes.isNotBlank()) ": $reviewNotes" else ""}",
                actorRole = actorRole
            )
        }
    }

    // --- Restaurant Tables, Kitchen Orders, Recipes & Waste ---
    suspend fun saveTable(table: RestaurantTableEntity, actorRole: String): Long {
        val id = dao.upsertTable(table)
        logAudit("TABLE_UPSERT", "RESTAURANT_TABLE", id.toString(), "Table ${table.tableNumber} status=${table.status}", actorRole)
        return id
    }

    suspend fun deleteTable(id: Long, actorRole: String) {
        dao.deleteTable(id)
        logAudit("TABLE_DELETE", "RESTAURANT_TABLE", id.toString(), "Deleted table #$id", actorRole)
    }

    suspend fun createOrUpdateKitchenOrder(order: KitchenOrderEntity, actorRole: String): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val id = dao.upsertKitchenOrder(order.copy(updatedAt = now))
        if (order.orderType == "DINE_IN" && order.tableId != null) {
            val tbl = dao.getAllTables().firstOrNull { it.id == order.tableId }
            if (tbl != null) {
                val tblStatus = if (order.status in setOf("SERVED", "CANCELLED")) "AVAILABLE" else "OCCUPIED"
                val code = if (tblStatus == "OCCUPIED") order.orderNumber else ""
                dao.upsertTable(tbl.copy(status = tblStatus, activeOrderCode = code))
            }
        }
        logAudit("KITCHEN_ORDER", "KITCHEN_ORDER", id.toString(), "Order ${order.orderNumber} (${order.orderType}) status=${order.status}", actorRole)
        id
    }

    suspend fun advanceKitchenOrderStatus(order: KitchenOrderEntity, nextStatus: String, actorRole: String) = db.withTransaction {
        val now = System.currentTimeMillis()
        dao.updateKitchenOrderStatus(order.id, nextStatus, now)
        if (order.orderType == "DINE_IN" && order.tableId != null && nextStatus in setOf("SERVED", "CANCELLED")) {
            val tbl = dao.getAllTables().firstOrNull { it.id == order.tableId }
            if (tbl != null) {
                dao.upsertTable(tbl.copy(status = "AVAILABLE", activeOrderCode = ""))
            }
        }
        logAudit("KITCHEN_STATUS", "KITCHEN_ORDER", order.id.toString(), "Order ${order.orderNumber} -> $nextStatus", actorRole)
    }

    suspend fun saveRecipe(recipe: RecipeIngredientEntity, actorRole: String): Long {
        val id = dao.upsertRecipe(recipe)
        logAudit("RECIPE_UPSERT", "RECIPE", id.toString(), "${recipe.menuProductNameSnapshot} uses ${recipe.ingredientNameSnapshot}", actorRole)
        return id
    }

    suspend fun deleteRecipe(id: Long, actorRole: String) {
        dao.deleteRecipe(id)
        logAudit("RECIPE_DELETE", "RECIPE", id.toString(), "Deleted recipe link #$id", actorRole)
    }

    suspend fun consumeIngredientsForDish(menuProductId: Long, servingsMilli: Long, actorRole: String) = db.withTransaction {
        val lines = dao.getRecipesForMenuItem(menuProductId)
        val now = System.currentTimeMillis()
        for (line in lines) {
            val deductMilli = ModuleBusinessRules.calculateRecipeDeductionMilli(line.quantityMilli, servingsMilli)
            if (deductMilli <= 0L) continue
            val ing = productDao.getById(line.ingredientProductId) ?: continue
            val nextMilli = (ing.stockQtyMilli - deductMilli).coerceAtLeast(0L)
            val nextCompat = (nextMilli / 1000L).toInt()
            productDao.updateStock(ing.id, nextCompat, nextMilli, now)
            stockMovementDao.insert(
                StockMovementEntity(
                    productId = ing.id,
                    productNameSnapshot = ing.name,
                    deltaQty = -((deductMilli / 1000L).toInt()),
                    balanceAfter = nextCompat,
                    deltaQtyMilli = -deductMilli,
                    balanceAfterMilli = nextMilli,
                    reason = "RECIPE_CONSUMPTION",
                    referenceId = "MENU-$menuProductId",
                    actorRole = actorRole,
                    note = "Consumed for ${line.menuProductNameSnapshot}"
                )
            )
        }
    }

    suspend fun recordFoodWaste(log: FoodWasteLogEntity, actorRole: String): Long = db.withTransaction {
        val id = dao.insertFoodWaste(log)
        if (log.productId != null && log.quantityMilli > 0L) {
            val product = productDao.getById(log.productId)
            if (product != null) {
                val nextMilli = (product.stockQtyMilli - log.quantityMilli).coerceAtLeast(0L)
                val nextCompat = (nextMilli / 1000L).toInt()
                productDao.updateStock(product.id, nextCompat, nextMilli, System.currentTimeMillis())
                stockMovementDao.insert(
                    StockMovementEntity(
                        productId = product.id,
                        productNameSnapshot = product.name,
                        deltaQty = -((log.quantityMilli / 1000L).toInt()),
                        balanceAfter = nextCompat,
                        deltaQtyMilli = -log.quantityMilli,
                        balanceAfterMilli = nextMilli,
                        reason = "FOOD_WASTE",
                        referenceId = "WASTE-$id",
                        actorRole = actorRole,
                        note = log.reason
                    )
                )
            }
        }
        logAudit("FOOD_WASTE", "FOOD_WASTE", id.toString(), "Waste logged: ${log.itemNameSnapshot} (${log.reason})", actorRole)
        id
    }

    suspend fun deleteFoodWaste(id: Long, actorRole: String) {
        dao.deleteFoodWaste(id)
        logAudit("FOOD_WASTE_DELETE", "FOOD_WASTE", id.toString(), "Deleted food waste log #$id", actorRole)
    }

    // --- Cashier Shifts & Promotions ---
    suspend fun saveShift(shift: CashierShiftEntity, actorRole: String): Long {
        val variance = if (shift.status == "CLOSED") {
            ModuleBusinessRules.computeShiftVariance(shift.expectedCashCents, shift.countedCashCents)
        } else 0L
        val id = dao.upsertShift(shift.copy(varianceCents = variance))
        logAudit("SHIFT_${shift.status}", "CASHIER_SHIFT", id.toString(), "${shift.terminalLabel} (${shift.cashierName}) variance=${variance}", actorRole)
        return id
    }

    suspend fun savePromotion(promo: PromotionRuleEntity, actorRole: String): Long {
        val id = dao.upsertPromotion(promo)
        logAudit("PROMO_UPSERT", "PROMOTION", id.toString(), "Promo ${promo.name} (${promo.discountPercentBps / 100.0}%)", actorRole)
        return id
    }

    suspend fun deletePromotion(id: Long, actorRole: String) {
        dao.deletePromotion(id)
        logAudit("PROMO_DELETE", "PROMOTION", id.toString(), "Deleted promo #$id", actorRole)
    }
}
