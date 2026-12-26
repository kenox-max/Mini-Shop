package com.example.data.local

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class StockCountDraftLine(
    val productId: Long,
    val countedQtyMilli: Long
)

/**
 * Fast transactional repository for Phase 6 daily operations:
 * physical stock counts, write-offs, purchase returns, cash drawer movements, and recurring expenses.
 */
class OperationsRepository(private val db: MiniShopDatabase) {
    private val opsDao = db.operationsDao()
    private val productDao = db.productDao()
    private val stockMovementDao = db.stockMovementDao()
    private val expenseDao = db.expenseDao()
    private val auditDao = db.auditLogDao()

    val stockCounts: Flow<List<StockCountEntity>> = opsDao.observeStockCounts()
    val writeOffs: Flow<List<StockWriteOffEntity>> = opsDao.observeWriteOffs()
    val purchaseReturns: Flow<List<PurchaseReturnEntity>> = opsDao.observePurchaseReturns()
    val cashDrawerMovements: Flow<List<CashDrawerMovementEntity>> = opsDao.observeCashDrawerMovements()
    val recurringExpenses: Flow<List<RecurringExpenseEntity>> = opsDao.observeRecurringExpenses()

    suspend fun getItemsForCount(countId: Long): List<StockCountItemEntity> =
        opsDao.getItemsForCount(countId)

    suspend fun getCashDrawerTotals(businessId: String): CashDrawerTotalsRow =
        opsDao.getCashDrawerTotals(businessId, includeBlank = true)

    /**
     * Atomically creates and optionally finalizes a physical stock count.
     * Applies only non-zero variance deltas to products and appends immutable stock_movements.
     */
    suspend fun recordAndFinalizeStockCount(
        businessId: String,
        branchId: String = "",
        lines: List<StockCountDraftLine>,
        notes: String = "",
        finalizeNow: Boolean = true,
        actorRole: String = "OWNER"
    ): Result<StockCountEntity> = runCatching {
        require(lines.isNotEmpty()) { "Add at least one product to count." }
        db.withTransaction {
            val now = System.currentTimeMillis()
            val code = "SC-${UUID.randomUUID().toString().take(8).uppercase()}"
            val count = StockCountEntity(
                countCode = code,
                businessId = businessId,
                branchId = branchId,
                status = if (finalizeNow) StockCountStatus.FINALIZED else StockCountStatus.DRAFT,
                notes = notes.trim(),
                createdBy = actorRole,
                createdAt = now,
                finalizedAt = if (finalizeNow) now else null
            )
            val countId = opsDao.insertStockCount(count)
            val countItems = mutableListOf<StockCountItemEntity>()
            val movements = mutableListOf<StockMovementEntity>()

            for (line in lines) {
                require(line.countedQtyMilli >= 0L) { "Counted quantity cannot be negative." }
                val product = productDao.getById(line.productId)
                    ?: throw IllegalArgumentException("Product ${line.productId} not found.")
                val systemQty = product.stockQtyMilli
                val variance = line.countedQtyMilli - systemQty
                countItems.add(
                    StockCountItemEntity(
                        countId = countId,
                        productId = product.id,
                        productNameSnapshot = product.name,
                        systemQtyMilli = systemQty,
                        countedQtyMilli = line.countedQtyMilli,
                        varianceQtyMilli = variance,
                        unitCostCents = product.costPriceCents
                    )
                )
                if (finalizeNow && variance != 0L) {
                    val newWhole = (line.countedQtyMilli / 1000L).toInt().coerceAtLeast(0)
                    productDao.upsert(product.copy(stockQty = newWhole, stockQtyMilli = line.countedQtyMilli))
                    movements.add(
                        StockMovementEntity(
                            productId = product.id,
                            productNameSnapshot = product.name,
                            deltaQty = (variance / 1000L).toInt(),
                            balanceAfter = newWhole,
                            deltaQtyMilli = variance,
                            balanceAfterMilli = line.countedQtyMilli,
                            reason = "STOCK_COUNT",
                            referenceId = code,
                            actorRole = actorRole,
                            note = "Counted ${line.countedQtyMilli / 1000.0} vs system ${systemQty / 1000.0}",
                            createdAt = now
                        )
                    )
                }
            }
            opsDao.insertStockCountItems(countItems)
            if (movements.isNotEmpty()) stockMovementDao.insertAll(movements)
            auditDao.insert(
                AuditLogEntity(
                    action = if (finalizeNow) "STOCK_COUNT_FINALIZED" else "STOCK_COUNT_DRAFTED",
                    entityType = "STOCK_COUNT",
                    entityId = code,
                    summary = "${countItems.size} items counted (${movements.size} adjusted)",
                    actorRole = actorRole,
                    createdAt = now
                )
            )
            count.copy(id = countId)
        }
    }

    suspend fun recordWriteOff(
        businessId: String,
        productId: Long,
        qtyMilli: Long,
        reason: String,
        notes: String = "",
        actorRole: String = "OWNER"
    ): Result<StockWriteOffEntity> = runCatching {
        require(qtyMilli > 0L) { "Write-off quantity must be greater than zero." }
        db.withTransaction {
            val product = productDao.getById(productId)
                ?: throw IllegalArgumentException("Product not found.")
            require(product.stockQtyMilli >= qtyMilli) {
                "Insufficient stock (${product.stockQtyMilli / 1000.0}) for write-off of ${qtyMilli / 1000.0}."
            }
            val now = System.currentTimeMillis()
            val newQtyMilli = product.stockQtyMilli - qtyMilli
            val costLoss = ((qtyMilli * product.costPriceCents) / 1000L).coerceAtLeast(0L)
            productDao.upsert(product.copy(stockQty = (newQtyMilli / 1000L).toInt(), stockQtyMilli = newQtyMilli))
            val writeOff = StockWriteOffEntity(
                businessId = businessId,
                productId = product.id,
                productNameSnapshot = product.name,
                qtyMilli = qtyMilli,
                reason = reason,
                costLossCents = costLoss,
                notes = notes.trim(),
                createdBy = actorRole,
                createdAt = now
            )
            val id = opsDao.insertWriteOff(writeOff)
            stockMovementDao.insert(
                StockMovementEntity(
                    productId = product.id,
                    productNameSnapshot = product.name,
                    deltaQty = -(qtyMilli / 1000L).toInt(),
                    balanceAfter = (newQtyMilli / 1000L).toInt(),
                    deltaQtyMilli = -qtyMilli,
                    balanceAfterMilli = newQtyMilli,
                    reason = "WRITE_OFF_$reason",
                    referenceId = "WO-$id",
                    actorRole = actorRole,
                    note = notes.trim(),
                    createdAt = now
                )
            )
            writeOff.copy(id = id)
        }
    }

    suspend fun recordPurchaseReturn(
        businessId: String,
        purchaseOrderId: Long?,
        supplierId: Long?,
        productId: Long,
        returnedQtyMilli: Long,
        creditAmountCents: Long,
        reason: String,
        actorRole: String = "OWNER"
    ): Result<PurchaseReturnEntity> = runCatching {
        require(returnedQtyMilli > 0L) { "Return quantity must be greater than zero." }
        require(creditAmountCents >= 0L) { "Credit amount cannot be negative." }
        db.withTransaction {
            val product = productDao.getById(productId)
                ?: throw IllegalArgumentException("Product not found.")
            require(product.stockQtyMilli >= returnedQtyMilli) {
                "Insufficient stock to return ${returnedQtyMilli / 1000.0}."
            }
            val now = System.currentTimeMillis()
            val newQtyMilli = product.stockQtyMilli - returnedQtyMilli
            productDao.upsert(product.copy(stockQty = (newQtyMilli / 1000L).toInt(), stockQtyMilli = newQtyMilli))
            val ret = PurchaseReturnEntity(
                businessId = businessId,
                purchaseOrderId = purchaseOrderId,
                supplierId = supplierId,
                productId = product.id,
                productNameSnapshot = product.name,
                returnedQtyMilli = returnedQtyMilli,
                creditAmountCents = creditAmountCents,
                reason = reason.trim(),
                createdBy = actorRole,
                createdAt = now
            )
            val id = opsDao.insertPurchaseReturn(ret)
            stockMovementDao.insert(
                StockMovementEntity(
                    productId = product.id,
                    productNameSnapshot = product.name,
                    deltaQty = -(returnedQtyMilli / 1000L).toInt(),
                    balanceAfter = (newQtyMilli / 1000L).toInt(),
                    deltaQtyMilli = -returnedQtyMilli,
                    balanceAfterMilli = newQtyMilli,
                    reason = "PURCHASE_RETURN",
                    referenceId = "PR-$id",
                    actorRole = actorRole,
                    note = reason.trim(),
                    createdAt = now
                )
            )
            ret.copy(id = id)
        }
    }

    suspend fun recordCashDrawerMovement(
        businessId: String,
        movementType: String,
        amountCents: Long,
        reason: String,
        shiftId: Long? = null,
        actorRole: String = "OWNER"
    ): Result<CashDrawerMovementEntity> = runCatching {
        require(movementType == CashDrawerType.CASH_IN || movementType == CashDrawerType.CASH_OUT) {
            "Invalid drawer movement type."
        }
        require(amountCents > 0L) { "Amount must be greater than zero." }
        require(reason.isNotBlank()) { "Reason is required." }
        val item = CashDrawerMovementEntity(
            businessId = businessId,
            shiftId = shiftId,
            movementType = movementType,
            amountCents = amountCents,
            reason = reason.trim(),
            createdBy = actorRole,
            createdAt = System.currentTimeMillis()
        )
        val id = opsDao.insertCashDrawerMovement(item)
        item.copy(id = id)
    }

    suspend fun createRecurringExpense(
        businessId: String,
        category: String,
        description: String,
        amountCents: Long,
        paymentMethod: String,
        frequency: String
    ): Result<RecurringExpenseEntity> = runCatching {
        require(category.isNotBlank() && description.isNotBlank()) { "Category and description are required." }
        require(amountCents > 0L) { "Amount must be greater than zero." }
        val now = System.currentTimeMillis()
        val item = RecurringExpenseEntity(
            businessId = businessId,
            category = category.trim(),
            description = description.trim(),
            amountCents = amountCents,
            paymentMethod = paymentMethod.ifBlank { "CASH" },
            frequency = frequency,
            isActive = true,
            nextDueAt = now,
            createdAt = now
        )
        val id = opsDao.insertRecurringExpense(item)
        item.copy(id = id)
    }

    suspend fun setRecurringExpenseActive(id: Long, active: Boolean) {
        opsDao.setRecurringExpenseActive(id, active)
    }

    /**
     * Batch-generates due recurring expenses inside one transaction and advances nextDueAt.
     */
    suspend fun runDueRecurringExpenses(nowMs: Long = System.currentTimeMillis()): Int {
        return db.withTransaction {
            val due = opsDao.getDueRecurringExpenses(nowMs)
            if (due.isEmpty()) return@withTransaction 0
            val expensesToInsert = mutableListOf<ExpenseEntity>()
            for (rec in due) {
                expensesToInsert.add(
                    ExpenseEntity(
                        businessId = rec.businessId,
                        category = rec.category,
                        description = "${rec.description} (Recurring)",
                        amountCents = rec.amountCents,
                        paymentMethod = rec.paymentMethod,
                        incurredAt = nowMs,
                        notes = "Auto-generated from recurring template #${rec.id}"
                    )
                )
                val stepMs = when (rec.frequency) {
                    RecurrenceFrequency.DAILY -> 86_400_000L
                    RecurrenceFrequency.WEEKLY -> 7L * 86_400_000L
                    else -> 30L * 86_400_000L
                }
                val nextDue = (if (rec.nextDueAt > 0L) rec.nextDueAt else nowMs) + stepMs
                opsDao.advanceRecurringExpense(rec.id, nowMs, nextDue.coerceAtLeast(nowMs + 86_400_000L))
            }
            expenseDao.insertAll(expensesToInsert)
            expensesToInsert.size
        }
    }
}
