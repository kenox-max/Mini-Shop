package com.example.data.local

import androidx.room.withTransaction
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.MeasurementUnitsCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

data class CartRequestItem(
    val productId: Long,
    val quantity: Int = 1,
    val quantityMilli: Long? = quantity.toLong() * 1000L,
    val isFlexibleSale: Boolean = false,
    val customTotalPriceCents: Long? = null,
    val isQuantityKnown: Boolean = true,
    val portionLabel: String = ""
)

data class PaymentLeg(
    val method: String, // CASH, TELEBIRR, BANK_TRANSFER, CARD
    val amountCents: Long
)

data class CompletedSaleReceipt(
    val sale: SaleEntity,
    val items: List<SaleItemEntity>,
    val payments: List<PaymentEntity> = emptyList()
)

data class PurchaseOrderDraftItem(
    val productId: Long,
    val orderedQty: Int, // qty in purchaseUnitId (e.g., 10 packages)
    val unitCostCents: Long, // cost per purchase unit (e.g., 240 ETB = 24000 cents per package)
    val purchaseUnitId: String = "piece",
    val piecesPerPackageScaled: Long = 1000L, // 1000 = 1.0 selling unit per purchase unit
    val sellingPricePerUnitCents: Long? = null
)

data class ProductProfitSummary(
    val productId: Long,
    val productName: String,
    val unitsSold: Int,
    val revenueCents: Long,
    val cogsCents: Long,
    val sellingUnitId: String = "piece",
    val unitsSoldMilli: Long = unitsSold.toLong() * 1000L,
    val unresolvedRevenueCents: Long = 0L,
    val unresolvedCount: Int = 0
) {
    val calculableRevenueCents: Long get() = (revenueCents - unresolvedRevenueCents).coerceAtLeast(0L)
    val profitCents: Long get() = calculableRevenueCents - cogsCents
    val marginPercent: Double get() = if (calculableRevenueCents > 0) (profitCents * 100.0) / calculableRevenueCents else 0.0
    val isProfitComplete: Boolean get() = unresolvedCount == 0
}

data class ExpenseCategorySummary(
    val category: String,
    val totalCents: Long
)

data class CustomerStatement(
    val customer: CustomerEntity,
    val creditSales: List<SaleEntity>,
    val repayments: List<PaymentEntity>
)

data class RestoreVerificationReport(
    val verified: Boolean,
    val expectedProducts: Int,
    val actualProducts: Int,
    val expectedSales: Int,
    val actualSales: Int,
    val expectedPayments: Int,
    val actualPayments: Int,
    val expectedTotalRecords: Int,
    val actualTotalRecords: Int,
    val tableMismatches: Map<String, Pair<Int, Int>> = emptyMap(),
    val schemaVersion: Int = MiniShopDatabase.CURRENT_SCHEMA_VERSION,
    val sourceFormatVersion: Int = com.example.core.backup.BackupMigrator.CURRENT_FORMAT_VERSION
)

data class ReportSnapshot(
    val startMs: Long,
    val endMs: Long,
    val grossSalesCents: Long,
    val totalDiscountsCents: Long,
    val taxCollectedCents: Long,
    val netSalesCents: Long,
    val cogsCents: Long,
    val grossProfitCents: Long, // Realized gross profit from cost-resolved sales net of discounts/tax/refunds
    val expensesCents: Long,
    val netProfitCents: Long,   // Realized net profit (realized gross profit - operating expenses)
    val expectedInventoryProfitCents: Long = 0L, // Potential unrealized profit from active stock lots/inventory
    val completedSalesCount: Int,
    val refundedSalesCount: Int,
    val lowStockCount: Int,
    val expiringSoonCount: Int,
    val expiredCount: Int,
    val inventoryCostValuationCents: Long,
    val inventoryRetailValuationCents: Long,
    val purchasesCount: Int,
    val purchasesTotalCents: Long,
    val purchasesPaidCents: Long,
    val customerReceivablesCents: Long,
    val supplierPayablesCents: Long,
    val paymentMethodTotals: Map<String, Long>,
    val productProfits: List<ProductProfitSummary>,
    val expenseByCategory: List<ExpenseCategorySummary>,
    val lowStockProducts: List<ProductEntity>,
    val expiringProducts: List<ProductEntity>,
    val normalSalesRevenueCents: Long = 0L,
    val flexibleSalesRevenueCents: Long = 0L,
    val flexibleSalesCount: Int = 0,
    val manualPriceOverrideCount: Int = 0,
    val unresolvedSalesCount: Int = 0,
    val unresolvedItemsCount: Int = 0,
    val unresolvedRevenueCents: Long = 0L,
    val stockMovementsCount: Int = 0,
    val stockInMilli: Long = 0L,
    val stockOutMilli: Long = 0L,
    val recentMovements: List<StockMovementEntity> = emptyList()
) {
    val hasUnresolvedProfit: Boolean get() = unresolvedItemsCount > 0
}

class InsufficientStockException(
    val productName: String,
    val available: Int,
    val requested: Int,
    val availableMilli: Long = available.toLong() * 1000L,
    val requestedMilli: Long = requested.toLong() * 1000L
) : IllegalStateException(
    "Insufficient stock for $productName: available=${UnitConversionCalculator.formatScaledMilli(availableMilli)}, requested=${UnitConversionCalculator.formatScaledMilli(requestedMilli)}"
)

class MiniShopRepository(private val db: MiniShopDatabase) {
    private val categoryDao = db.categoryDao()
    private val measurementUnitDao = db.measurementUnitDao()
    private val shopTypeDao = db.shopTypeDao()
    private val productDao = db.productDao()
    private val inventoryLotDao = db.inventoryLotDao()
    private val saleDao = db.saleDao()
    private val paymentDao = db.paymentDao()
    private val stockMovementDao = db.stockMovementDao()
    private val supplierDao = db.supplierDao()
    private val purchaseDao = db.purchaseDao()
    private val customerDao = db.customerDao()
    private val expenseDao = db.expenseDao()
    private val auditLogDao = db.auditLogDao()
    private val shopUserDao = db.shopUserDao()
    private val supportTicketDao = db.supportTicketDao()

    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val measurementUnits: Flow<List<MeasurementUnitEntity>> = measurementUnitDao.observeActive()
    val shopTypes: Flow<List<ShopTypeEntity>> = shopTypeDao.observeActive()
    val activeProducts: Flow<List<ProductEntity>> = productDao.observeActive()
    val activeProductCount: Flow<Int> = productDao.observeActiveCount()
    val allProducts: Flow<List<ProductEntity>> = productDao.observeAll()
    val sales: Flow<List<SaleEntity>> = saleDao.observeAllSales()
    val recentSales: Flow<List<SaleEntity>> = saleDao.observeRecentSales(20)
    val payments: Flow<List<PaymentEntity>> = paymentDao.observeAll()
    val stockMovements: Flow<List<StockMovementEntity>> = stockMovementDao.observeRecent()
    val suppliers: Flow<List<SupplierEntity>> = supplierDao.observeAll()
    val purchaseOrders: Flow<List<PurchaseOrderEntity>> = purchaseDao.observeAllOrders()
    val purchaseItems: Flow<List<PurchaseItemEntity>> = purchaseDao.observeAllItems()
    val customers: Flow<List<CustomerEntity>> = customerDao.observeAll()
    val expenses: Flow<List<ExpenseEntity>> = expenseDao.observeAll()
    val auditLogs: Flow<List<AuditLogEntity>> = auditLogDao.observeRecent()
    val shopUsers: Flow<List<ShopUserEntity>> = shopUserDao.observeAll()
    val supportTickets: Flow<List<SupportTicketEntity>> = supportTicketDao.observeAll()
    val unreadSupportCount: Flow<Int> = supportTicketDao.observeUnreadReplyCount()
    val complaintMessages: Flow<List<ComplaintMessageEntity>> = supportTicketDao.observeAllMessages()
    val pendingReconciliationItems: Flow<List<PendingReconciliationItem>> = saleDao.observePendingReconciliationItems()

    suspend fun ensureDefaultCatalogsSeeded() {
        val existingUnits = measurementUnitDao.getAll()
        if (existingUnits.isEmpty()) {
            val now = System.currentTimeMillis()
            measurementUnitDao.upsertAll(
                MeasurementUnitsCatalog.defaultUnits.map { spec ->
                    MeasurementUnitEntity(
                        unitId = spec.unitId,
                        nameEn = spec.nameEn,
                        nameAm = spec.nameAm,
                        nameOm = spec.nameOm,
                        symbol = spec.symbol,
                        isActive = true,
                        sortOrder = spec.sortOrder,
                        updatedAt = now
                    )
                }
            )
        }
        val existingTypes = shopTypeDao.getAll()
        if (existingTypes.isEmpty()) {
            val now = System.currentTimeMillis()
            shopTypeDao.upsertAll(
                MeasurementUnitsCatalog.defaultShopTypes.mapIndexed { idx, name ->
                    val typeId = name.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                    ShopTypeEntity(
                        typeId = typeId,
                        name = name,
                        isActive = true,
                        sortOrder = idx + 1,
                        updatedAt = now
                    )
                }
            )
        }
    }

    suspend fun syncMeasurementUnitsFromCloud(units: List<MeasurementUnitEntity>) {
        if (units.isNotEmpty()) {
            measurementUnitDao.upsertAll(units)
        }
    }

    suspend fun syncShopTypesFromCloud(types: List<ShopTypeEntity>) {
        if (types.isNotEmpty()) {
            shopTypeDao.upsertAll(types)
        }
    }

    suspend fun getProductAndSalesCount(): Pair<Int, Int> = coroutineScope {
        val productsDeferred = async { productDao.getTotalCount() }
        val salesDeferred = async { saleDao.getTotalCount() }
        productsDeferred.await() to salesDeferred.await()
    }

    suspend fun findProductByCode(code: String): ProductEntity? =
        productDao.findByBarcodeOrSku(code.trim())

    suspend fun upsertCategory(category: CategoryEntity): Long = categoryDao.upsert(category)
    suspend fun deleteCategory(id: Long) = categoryDao.deleteById(id)

    suspend fun logAudit(
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
        actorRole: String
    ) {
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

    suspend fun upsertShopUser(user: ShopUserEntity, actorRole: String): Long {
        require(user.name.isNotBlank()) { "User name required" }
        return db.withTransaction {
            val id = shopUserDao.upsert(user)
            logAudit(
                action = "USER_CHANGE",
                entityType = "SHOP_USER",
                entityId = id.toString(),
                summary = "${user.name} (${user.role}, active=${user.isActive})",
                actorRole = actorRole
            )
            id
        }
    }

    suspend fun upsertProduct(product: ProductEntity, actorRole: String = "OWNER"): Long {
        require(product.name.isNotBlank()) { "Product name required" }
        require(product.costPriceCents >= 0 && product.sellPriceCents >= 0) { "Prices cannot be negative" }
        val effectiveStockMilli = if (product.stockQtyMilli == 0L && product.stockQty != 0) {
            product.stockQty.toLong() * 1000L
        } else {
            product.stockQtyMilli
        }
        require(effectiveStockMilli >= 0L) { "Stock cannot be negative" }
        val existingUnits = measurementUnitDao.getAll().map {
            com.example.core.i18n.LocalizedUnitSpec(
                unitId = it.unitId,
                nameEn = it.nameEn,
                nameAm = it.nameAm,
                nameOm = it.nameOm,
                symbol = it.symbol,
                sortOrder = it.sortOrder
            )
        }
        val normalizedSellingUnit = MeasurementUnitsCatalog.normalizeToUnitId(product.unit, existingUnits)
        val normalizedPurchaseUnit = MeasurementUnitsCatalog.normalizeToUnitId(product.purchaseUnitId, existingUnits)
        val safeConversion = if (normalizedPurchaseUnit.equals(normalizedSellingUnit, ignoreCase = true)) {
            1000L
        } else {
            product.piecesPerPackageScaled.coerceAtLeast(1L)
        }

        return db.withTransaction {
            val existing = if (product.id > 0) productDao.getById(product.id) else null
            val now = System.currentTimeMillis()
            val prepared = product.copy(
                stockQty = UnitConversionCalculator.toCompatInt(effectiveStockMilli),
                stockQtyMilli = effectiveStockMilli,
                unit = normalizedSellingUnit,
                purchaseUnitId = normalizedPurchaseUnit,
                piecesPerPackageScaled = safeConversion,
                defaultPortionLabel = product.defaultPortionLabel.trim(),
                defaultPortionQtyMilli = product.defaultPortionQtyMilli.coerceAtLeast(0L),
                updatedAt = now
            )
            val savedId = productDao.upsert(prepared)
            if (existing == null && effectiveStockMilli > 0L) {
                val totalCostCents = BigDecimal(prepared.costPriceCents)
                    .multiply(BigDecimal(effectiveStockMilli))
                    .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                    .toLong()
                inventoryLotDao.insert(
                    InventoryLotEntity(
                        productId = savedId,
                        purchaseId = null,
                        purchaseUnitId = normalizedPurchaseUnit,
                        conversionFactorScaled = safeConversion,
                        originalQtyUnits = UnitConversionCalculator.toCompatInt(effectiveStockMilli),
                        remainingQtyUnits = UnitConversionCalculator.toCompatInt(effectiveStockMilli),
                        originalQtyMilli = effectiveStockMilli,
                        remainingQtyMilli = effectiveStockMilli,
                        unitCostCents = prepared.costPriceCents,
                        totalCostCents = totalCostCents,
                        sellingPriceAtPurchaseCents = prepared.sellPriceCents,
                        createdAt = now
                    )
                )
            }
            if (existing != null && effectiveStockMilli != existing.stockQtyMilli) {
                val deltaMilli = effectiveStockMilli - existing.stockQtyMilli
                stockMovementDao.insert(
                    StockMovementEntity(
                        productId = savedId,
                        productNameSnapshot = prepared.name,
                        deltaQty = UnitConversionCalculator.toCompatInt(deltaMilli),
                        balanceAfter = UnitConversionCalculator.toCompatInt(effectiveStockMilli),
                        deltaQtyMilli = deltaMilli,
                        balanceAfterMilli = effectiveStockMilli,
                        reason = if (deltaMilli >= 0L) "ADJUSTMENT_ADD" else "ADJUSTMENT_REMOVE",
                        referenceId = savedId.toString(),
                        note = "Edited stock quantity directly",
                        actorRole = actorRole,
                        createdAt = now
                    )
                )
            }
            if (existing != null &&
                (existing.costPriceCents != prepared.costPriceCents || existing.sellPriceCents != prepared.sellPriceCents)
            ) {
                logAudit(
                    action = "PRICE_CHANGE",
                    entityType = "PRODUCT",
                    entityId = savedId.toString(),
                    summary = "${prepared.name}: cost ${existing.costPriceCents}->${prepared.costPriceCents}, sell ${existing.sellPriceCents}->${prepared.sellPriceCents}",
                    actorRole = actorRole
                )
            }
            savedId
        }
    }

    suspend fun setProductActive(productId: Long, isActive: Boolean, actorRole: String) {
        db.withTransaction {
            val product = productDao.getById(productId) ?: return@withTransaction
            productDao.setActive(productId, isActive, System.currentTimeMillis())
            logAudit(
                action = "PRODUCT_STATUS",
                entityType = "PRODUCT",
                entityId = productId.toString(),
                summary = "${product.name} active=$isActive",
                actorRole = actorRole
            )
        }
    }

    suspend fun deleteProduct(productId: Long, actorRole: String): Boolean = db.withTransaction {
        val product = productDao.getById(productId) ?: return@withTransaction false
        productDao.deleteById(productId)
        logAudit(
            action = "PRODUCT_DELETED",
            entityType = "PRODUCT",
            entityId = productId.toString(),
            summary = "Deleted product: ${product.name} (SKU: ${product.sku})",
            actorRole = actorRole
        )
        true
    }

    suspend fun updateProductTranslations(
        productId: Long,
        nameEn: String,
        nameAm: String,
        nameOm: String
    ) {
        val current = productDao.getById(productId) ?: return
        productDao.upsert(
            current.copy(
                nameEn = nameEn.trim().ifBlank { current.nameEn },
                nameAm = nameAm.trim().ifBlank { current.nameAm },
                nameOm = nameOm.trim().ifBlank { current.nameOm },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun adjustStock(
        productId: Long,
        deltaQty: Int,
        actorRole: String,
        note: String,
        reasonLabel: String = if (deltaQty > 0) "ADJUSTMENT_ADD" else "ADJUSTMENT_REMOVE",
        allowNegativeStock: Boolean = false
    ) {
        adjustStockMilli(
            productId = productId,
            deltaQtyMilli = deltaQty.toLong() * 1000L,
            actorRole = actorRole,
            note = note,
            reasonLabel = reasonLabel,
            allowNegativeStock = allowNegativeStock
        )
    }

    suspend fun adjustStockMilli(
        productId: Long,
        deltaQtyMilli: Long,
        actorRole: String,
        note: String,
        reasonLabel: String = if (deltaQtyMilli > 0L) "ADJUSTMENT_ADD" else "ADJUSTMENT_REMOVE",
        allowNegativeStock: Boolean = false,
        businessId: String = "",
        branchId: String = "",
        isMainBranch: Boolean = true,
        multiBranchEnabled: Boolean = false
    ) {
        require(deltaQtyMilli != 0L) { "Adjustment quantity must be non-zero" }
        db.withTransaction {
            val product = productDao.getById(productId)
                ?: throw IllegalArgumentException("Product not found")
            val orgDao = db.organizationDao()
            val useBranchStock = multiBranchEnabled && branchId.isNotBlank() && businessId.isNotBlank()
            val existingBi = if (useBranchStock) orgDao.getBranchProductStock(businessId, branchId, productId) else null
            val currentMilli = when {
                !useBranchStock -> product.stockQtyMilli
                existingBi != null -> existingBi.stockQtyMilli
                isMainBranch -> product.stockQtyMilli
                else -> 0L
            }
            val nextMilli = currentMilli + deltaQtyMilli
            if (nextMilli < 0L && !allowNegativeStock) {
                throw InsufficientStockException(
                    productName = product.name,
                    available = UnitConversionCalculator.toCompatInt(currentMilli),
                    requested = UnitConversionCalculator.toCompatInt(-deltaQtyMilli),
                    availableMilli = currentMilli,
                    requestedMilli = -deltaQtyMilli
                )
            }
            val nextCompat = UnitConversionCalculator.toCompatInt(nextMilli)
            val now = System.currentTimeMillis()
            if (useBranchStock) {
                orgDao.upsertBranchInventory(
                    BranchInventoryEntity(
                        id = existingBi?.id ?: 0L,
                        businessId = businessId,
                        branchKey = branchId,
                        productId = productId,
                        productNameSnapshot = product.name,
                        stockQtyMilli = nextMilli,
                        lowStockThresholdMilli = existingBi?.lowStockThresholdMilli ?: (product.lowStockThreshold.toLong() * 1000L),
                        updatedAt = now
                    )
                )
                if (isMainBranch) {
                    productDao.updateStock(productId, nextCompat, nextMilli, now)
                }
            } else {
                productDao.updateStock(productId, nextCompat, nextMilli, now)
            }
            if (deltaQtyMilli > 0L) {
                val deltaCompat = UnitConversionCalculator.toCompatInt(deltaQtyMilli)
                val lotTotalCost = BigDecimal(product.costPriceCents)
                    .multiply(BigDecimal(deltaQtyMilli))
                    .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                    .toLong()
                inventoryLotDao.insert(
                    InventoryLotEntity(
                        productId = productId,
                        purchaseId = null,
                        purchaseUnitId = product.unit,
                        conversionFactorScaled = 1000L,
                        originalQtyUnits = deltaCompat,
                        remainingQtyUnits = deltaCompat,
                        originalQtyMilli = deltaQtyMilli,
                        remainingQtyMilli = deltaQtyMilli,
                        unitCostCents = product.costPriceCents,
                        totalCostCents = lotTotalCost,
                        sellingPriceAtPurchaseCents = product.sellPriceCents,
                        createdAt = now
                    )
                )
            } else {
                consumeFromLotsFifoMilli(productId, -deltaQtyMilli, product.costPriceCents)
            }
            val deltaCompat = UnitConversionCalculator.toCompatInt(deltaQtyMilli)
            stockMovementDao.insert(
                StockMovementEntity(
                    productId = productId,
                    productNameSnapshot = product.name,
                    deltaQty = deltaCompat,
                    balanceAfter = nextCompat,
                    deltaQtyMilli = deltaQtyMilli,
                    balanceAfterMilli = nextMilli,
                    reason = reasonLabel,
                    referenceId = "ADJ-$now",
                    actorRole = actorRole,
                    note = note,
                    createdAt = now
                )
            )
            logAudit(
                action = "STOCK_ADJUSTMENT",
                entityType = "PRODUCT",
                entityId = productId.toString(),
                summary = "${product.name}: ${UnitConversionCalculator.formatScaledMilli(deltaQtyMilli)} ($reasonLabel) -> bal ${UnitConversionCalculator.formatScaledMilli(nextMilli)}",
                actorRole = actorRole
            )
        }
    }

    private suspend fun consumeFromLotsFifoMilli(
        productId: Long,
        qtyToConsumeMilli: Long,
        fallbackUnitCostCents: Long
    ): Long {
        if (qtyToConsumeMilli <= 0L) return 0L
        val openLots = inventoryLotDao.getAvailableLotsForProduct(productId)
        if (openLots.isEmpty()) {
            return BigDecimal(fallbackUnitCostCents)
                .multiply(BigDecimal(qtyToConsumeMilli))
                .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                .toLong()
        }
        var remainingToConsume = qtyToConsumeMilli
        var cogsAccumulator = 0L
        for (lot in openLots) {
            if (remainingToConsume <= 0L) break
            val lotAvail = lot.remainingQtyMilli
            if (lotAvail <= 0L) continue
            val take = remainingToConsume.coerceAtMost(lotAvail)
            val lotCost = if (take == lot.originalQtyMilli && lot.totalCostCents >= 0L) {
                lot.totalCostCents
            } else if (lot.originalQtyMilli > 0L && lot.totalCostCents > 0L) {
                BigDecimal(lot.totalCostCents)
                    .multiply(BigDecimal(take))
                    .divide(BigDecimal(lot.originalQtyMilli), 0, RoundingMode.HALF_UP)
                    .toLong()
            } else {
                BigDecimal(lot.unitCostCents)
                    .multiply(BigDecimal(take))
                    .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                    .toLong()
            }
            cogsAccumulator += lotCost
            val nextLotRem = lotAvail - take
            inventoryLotDao.updateRemaining(lot.id, UnitConversionCalculator.toCompatInt(nextLotRem), nextLotRem)
            remainingToConsume -= take
        }
        if (remainingToConsume > 0L) {
            cogsAccumulator += BigDecimal(fallbackUnitCostCents)
                .multiply(BigDecimal(remainingToConsume))
                .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                .toLong()
        }
        return cogsAccumulator
    }

    private suspend fun computeLineCostMilli(
        product: ProductEntity,
        qtyMilli: Long,
        costingMethod: String
    ): Long {
        if (qtyMilli <= 0L) return 0L
        return if (costingMethod == "FIFO") {
            consumeFromLotsFifoMilli(product.id, qtyMilli, product.costPriceCents)
        } else {
            val openLots = inventoryLotDao.getAvailableLotsForProduct(product.id)
            val weightedUnitCost = if (openLots.isNotEmpty()) {
                val lotMilli = openLots.sumOf { it.remainingQtyMilli }
                if (lotMilli > 0L) {
                    val totalLotValScaled = openLots.sumOf {
                        BigDecimal(it.unitCostCents).multiply(BigDecimal(it.remainingQtyMilli))
                    }
                    totalLotValScaled.divide(BigDecimal(lotMilli), 0, RoundingMode.HALF_UP).toLong()
                } else product.costPriceCents
            } else product.costPriceCents
            consumeFromLotsFifoMilli(product.id, qtyMilli, weightedUnitCost)
            BigDecimal(weightedUnitCost)
                .multiply(BigDecimal(qtyMilli))
                .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                .toLong()
        }
    }

    private data class ResolvedCartLine(
        val product: ProductEntity,
        val qtyMilli: Long,
        val isFlexibleSale: Boolean,
        val isManualPriceOverride: Boolean,
        val isQuantityKnown: Boolean,
        val portionLabel: String,
        val unitCostCentsSnapshot: Long,
        val unitPriceCentsSnapshot: Long,
        val standardUnitPriceCentsSnapshot: Long,
        val lineTotalCents: Long,
        val lineCostCents: Long,
        val costCalculable: Boolean,
        val profitCalculable: Boolean,
        val reconciliationStatus: String
    )

    suspend fun completeSale(
        items: List<CartRequestItem>,
        discountCents: Long,
        paymentMethod: String,
        paidCents: Long,
        customerId: Long?,
        cashierName: String,
        idempotencyKey: String = UUID.randomUUID().toString(),
        taxRateBps: Int = 0,
        taxInclusive: Boolean = false,
        notes: String = "",
        creditDueDateMs: Long? = null,
        paymentLegs: List<PaymentLeg> = emptyList(),
        allowNegativeStock: Boolean = false,
        costingMethod: String = "FIFO",
        allowFlexibleOverride: Boolean = true,
        actorUid: String = "",
        branchId: String = "",
        departmentId: String = "",
        businessId: String = "",
        isMainBranch: Boolean = true,
        multiBranchEnabled: Boolean = false
    ): CompletedSaleReceipt {
        require(items.isNotEmpty()) { "Cart is empty" }
        require(discountCents >= 0) { "Discount cannot be negative" }

        return db.withTransaction {
            val existingSale = saleDao.getByIdempotencyKey(idempotencyKey)
            if (existingSale != null) {
                val existingItems = saleDao.getItemsForSale(existingSale.id)
                val existingPayments = paymentDao.getForSale(existingSale.id)
                return@withTransaction CompletedSaleReceipt(existingSale, existingItems, existingPayments)
            }

            val now = System.currentTimeMillis()
            var subtotalCents = 0L
            var totalCostCents = 0L
            val resolvedLines = mutableListOf<ResolvedCartLine>()
            val pendingQtyByProduct = mutableMapOf<Long, Long>()

            val orgDao = db.organizationDao()
            val useBranchStock = multiBranchEnabled && branchId.isNotBlank() && businessId.isNotBlank()

            for (cartItem in items) {
                val product = productDao.getById(cartItem.productId)
                    ?: throw IllegalArgumentException("Product ${cartItem.productId} not found")
                val alreadyPending = pendingQtyByProduct[product.id] ?: 0L
                val branchStockRow = if (useBranchStock) {
                    orgDao.getBranchProductStock(businessId, branchId, product.id)
                } else null
                val availableMilli = when {
                    !useBranchStock -> product.stockQtyMilli
                    branchStockRow != null -> branchStockRow.stockQtyMilli
                    isMainBranch -> product.stockQtyMilli
                    else -> 0L
                }

                if (!cartItem.isFlexibleSale) {
                    val qtyMilli = cartItem.quantityMilli ?: (cartItem.quantity.toLong() * 1000L)
                    require(qtyMilli > 0L) { "Quantity must be positive" }
                    if (availableMilli - alreadyPending < qtyMilli && !allowNegativeStock) {
                        throw InsufficientStockException(
                            productName = product.name,
                            available = UnitConversionCalculator.toCompatInt(availableMilli),
                            requested = UnitConversionCalculator.toCompatInt(alreadyPending + qtyMilli),
                            availableMilli = availableMilli,
                            requestedMilli = alreadyPending + qtyMilli
                        )
                    }
                    pendingQtyByProduct[product.id] = alreadyPending + qtyMilli
                    val itemCogs = computeLineCostMilli(product, qtyMilli, costingMethod)
                    val effectiveUnitCost = BigDecimal(itemCogs)
                        .multiply(BigDecimal(1000L))
                        .divide(BigDecimal(qtyMilli), 0, RoundingMode.HALF_UP)
                        .toLong()
                    val lineTotal = BigDecimal(product.sellPriceCents)
                        .multiply(BigDecimal(qtyMilli))
                        .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                        .toLong()

                    subtotalCents += lineTotal
                    totalCostCents += itemCogs
                    resolvedLines += ResolvedCartLine(
                        product = product,
                        qtyMilli = qtyMilli,
                        isFlexibleSale = false,
                        isManualPriceOverride = false,
                        isQuantityKnown = true,
                        portionLabel = "",
                        unitCostCentsSnapshot = effectiveUnitCost,
                        unitPriceCentsSnapshot = product.sellPriceCents,
                        standardUnitPriceCentsSnapshot = product.sellPriceCents,
                        lineTotalCents = lineTotal,
                        lineCostCents = itemCogs,
                        costCalculable = true,
                        profitCalculable = true,
                        reconciliationStatus = "RESOLVED"
                    )
                } else {
                    if (!allowFlexibleOverride) {
                        throw SecurityException("Owner permission required for flexible pricing override")
                    }
                    val customLineTotal = cartItem.customTotalPriceCents
                        ?: throw IllegalArgumentException("Custom selling price required for flexible sale")
                    require(customLineTotal > 0L) { "Custom selling price must be greater than zero" }

                    val qtyMilli = cartItem.quantityMilli?.takeIf { it > 0L }
                        ?: (cartItem.quantity.toLong() * 1000L)
                    require(qtyMilli > 0L) { "Quantity must be positive for flexible sale" }
                    if (availableMilli - alreadyPending < qtyMilli && !allowNegativeStock) {
                        throw InsufficientStockException(
                            productName = product.name,
                            available = UnitConversionCalculator.toCompatInt(availableMilli),
                            requested = UnitConversionCalculator.toCompatInt(alreadyPending + qtyMilli),
                            availableMilli = availableMilli,
                            requestedMilli = alreadyPending + qtyMilli
                        )
                    }
                    pendingQtyByProduct[product.id] = alreadyPending + qtyMilli

                    val itemCogs = computeLineCostMilli(product, qtyMilli, costingMethod)
                    val effectiveUnitCost = BigDecimal(itemCogs)
                        .multiply(BigDecimal(1000L))
                        .divide(BigDecimal(qtyMilli), 0, RoundingMode.HALF_UP)
                        .toLong()
                    val effectiveUnitPrice = BigDecimal(customLineTotal)
                        .multiply(BigDecimal(1000L))
                        .divide(BigDecimal(qtyMilli), 0, RoundingMode.HALF_UP)
                        .toLong()
                    val standardLineTotal = BigDecimal(product.sellPriceCents)
                        .multiply(BigDecimal(qtyMilli))
                        .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                        .toLong()
                    val isOverride = customLineTotal != standardLineTotal

                    subtotalCents += customLineTotal
                    totalCostCents += itemCogs
                    resolvedLines += ResolvedCartLine(
                        product = product,
                        qtyMilli = qtyMilli,
                        isFlexibleSale = true,
                        isManualPriceOverride = isOverride,
                        isQuantityKnown = true,
                        portionLabel = "",
                        unitCostCentsSnapshot = effectiveUnitCost,
                        unitPriceCentsSnapshot = effectiveUnitPrice,
                        standardUnitPriceCentsSnapshot = product.sellPriceCents,
                        lineTotalCents = customLineTotal,
                        lineCostCents = itemCogs,
                        costCalculable = true,
                        profitCalculable = true,
                        reconciliationStatus = "RESOLVED"
                    )
                }
            }

            val boundedDiscount = discountCents.coerceAtMost(subtotalCents)
            val afterDiscount = subtotalCents - boundedDiscount
            val taxCents = if (taxRateBps > 0) {
                if (taxInclusive) {
                    (afterDiscount * taxRateBps) / (10_000L + taxRateBps)
                } else {
                    (afterDiscount * taxRateBps) / 10_000L
                }
            } else {
                0L
            }
            val totalCents = if (taxInclusive) afterDiscount else afterDiscount + taxCents

            val customer = if (customerId != null) customerDao.getById(customerId) else null
            val activeLegs = paymentLegs.filter { it.amountCents > 0L }
            val effectivePaid = when {
                activeLegs.isNotEmpty() -> activeLegs.sumOf { it.amountCents }.coerceAtMost(totalCents)
                paymentMethod == "CREDIT" -> paidCents.coerceIn(0L, totalCents)
                else -> totalCents
            }
            val unpaidBalance = (totalCents - effectivePaid).coerceAtLeast(0L)

            if ((paymentMethod == "CREDIT" || unpaidBalance > 0) && customer == null) {
                throw IllegalArgumentException("Credit or partial payment requires a selected customer")
            }

            val resolvedMethod = if (activeLegs.size > 1 || (activeLegs.isNotEmpty() && unpaidBalance > 0)) {
                "MIXED"
            } else if (activeLegs.size == 1) {
                activeLegs.first().method
            } else {
                paymentMethod
            }

            val hasFlexible = resolvedLines.any { it.isFlexibleSale }
            val hasOverride = resolvedLines.any { it.isManualPriceOverride }
            val hasUnresolved = resolvedLines.any { !it.profitCalculable }

            val receiptNo = "MS-${(now / 1000L) % 1000000L}-${(100..999).random()}"
            val saleId = saleDao.insertSale(
                SaleEntity(
                    receiptNumber = receiptNo,
                    idempotencyKey = idempotencyKey,
                    customerId = customer?.id,
                    customerNameSnapshot = customer?.name,
                    cashierName = cashierName,
                    subtotalCents = subtotalCents,
                    discountCents = boundedDiscount,
                    taxCents = taxCents,
                    totalCents = totalCents,
                    totalCostCents = totalCostCents,
                    paymentMethod = resolvedMethod,
                    paidCents = effectivePaid,
                    status = "COMPLETED",
                    notes = notes.trim(),
                    creditDueDateMs = if (unpaidBalance > 0) creditDueDateMs else null,
                    hasFlexibleItems = hasFlexible,
                    hasManualPriceOverride = hasOverride,
                    hasUnresolvedItems = hasUnresolved,
                    profitCalculable = !hasUnresolved,
                    actorUid = actorUid,
                    businessId = businessId,
                    branchId = branchId,
                    departmentId = departmentId,
                    createdAt = now
                )
            )

            val saleItems = mutableListOf<SaleItemEntity>()
            for (line in resolvedLines) {
                val freshProd = productDao.getById(line.product.id) ?: line.product
                val qtyCompat = if (line.isQuantityKnown) UnitConversionCalculator.toCompatInt(line.qtyMilli) else 0
                if (line.isQuantityKnown && line.qtyMilli > 0L) {
                    val nextStockMilli: Long
                    if (useBranchStock) {
                        val existingBi = orgDao.getBranchProductStock(businessId, branchId, freshProd.id)
                        val curBiMilli = existingBi?.stockQtyMilli ?: if (isMainBranch) freshProd.stockQtyMilli else 0L
                        nextStockMilli = curBiMilli - line.qtyMilli
                        orgDao.upsertBranchInventory(
                            BranchInventoryEntity(
                                id = existingBi?.id ?: 0L,
                                businessId = businessId,
                                branchKey = branchId,
                                productId = freshProd.id,
                                productNameSnapshot = freshProd.name,
                                stockQtyMilli = nextStockMilli,
                                lowStockThresholdMilli = existingBi?.lowStockThresholdMilli ?: (freshProd.lowStockThreshold.toLong() * 1000L),
                                updatedAt = now
                            )
                        )
                        if (isMainBranch) {
                            val nextStockCompat = UnitConversionCalculator.toCompatInt(nextStockMilli)
                            productDao.updateStock(freshProd.id, nextStockCompat, nextStockMilli, now)
                        }
                    } else {
                        nextStockMilli = freshProd.stockQtyMilli - line.qtyMilli
                        val nextStockCompat = UnitConversionCalculator.toCompatInt(nextStockMilli)
                        productDao.updateStock(freshProd.id, nextStockCompat, nextStockMilli, now)
                    }
                    val nextStockCompat = UnitConversionCalculator.toCompatInt(nextStockMilli)
                    stockMovementDao.insert(
                        StockMovementEntity(
                            productId = freshProd.id,
                            productNameSnapshot = freshProd.name,
                            deltaQty = -qtyCompat,
                            balanceAfter = nextStockCompat,
                            deltaQtyMilli = -line.qtyMilli,
                            balanceAfterMilli = nextStockMilli,
                            reason = "SALE",
                            referenceId = receiptNo,
                            actorRole = cashierName,
                            note = if (line.isFlexibleSale) {
                                "Flexible POS Sale $receiptNo (${UnitConversionCalculator.formatScaledMilli(line.qtyMilli)} ${freshProd.unit})"
                            } else {
                                "POS Sale $receiptNo"
                            },
                            createdAt = now
                        )
                    )
                }

                saleItems += SaleItemEntity(
                    saleId = saleId,
                    productId = freshProd.id,
                    productNameSnapshot = freshProd.name,
                    unitCostCentsSnapshot = line.unitCostCentsSnapshot,
                    unitPriceCentsSnapshot = line.unitPriceCentsSnapshot,
                    quantity = qtyCompat,
                    lineTotalCents = line.lineTotalCents,
                    sellingUnitId = freshProd.unit,
                    costingMethod = costingMethod,
                    quantityMilli = line.qtyMilli,
                    standardUnitPriceCentsSnapshot = line.standardUnitPriceCentsSnapshot,
                    lineCostCents = line.lineCostCents,
                    isFlexibleSale = line.isFlexibleSale,
                    isManualPriceOverride = line.isManualPriceOverride,
                    isQuantityKnown = line.isQuantityKnown,
                    portionLabel = line.portionLabel,
                    costCalculable = line.costCalculable,
                    profitCalculable = line.profitCalculable,
                    reconciliationStatus = line.reconciliationStatus
                )
            }
            saleDao.insertSaleItems(saleItems)

            val insertedPayments = mutableListOf<PaymentEntity>()
            if (activeLegs.isNotEmpty()) {
                var remainingToApply = effectivePaid
                for (leg in activeLegs) {
                    if (remainingToApply <= 0) break
                    val applied = leg.amountCents.coerceAtMost(remainingToApply)
                    remainingToApply -= applied
                    val p = PaymentEntity(
                        saleId = saleId,
                        customerId = customer?.id,
                        direction = "INFLOW",
                        method = leg.method,
                        amountCents = applied,
                        note = "Sale $receiptNo (${leg.method})",
                        createdAt = now
                    )
                    val pId = paymentDao.insert(p)
                    insertedPayments += p.copy(id = pId)
                }
            } else if (effectivePaid > 0) {
                val p = PaymentEntity(
                    saleId = saleId,
                    customerId = customer?.id,
                    direction = "INFLOW",
                    method = if (paymentMethod == "CREDIT") "CASH" else paymentMethod,
                    amountCents = effectivePaid,
                    note = "Sale $receiptNo",
                    createdAt = now
                )
                val pId = paymentDao.insert(p)
                insertedPayments += p.copy(id = pId)
            }

            if (unpaidBalance > 0 && customer != null) {
                customerDao.adjustCreditBalance(customer.id, unpaidBalance)
            }

            if (hasFlexible) {
                val summaryParts = resolvedLines.filter { it.isFlexibleSale }.joinToString("; ") { l ->
                    val qtyPart = if (l.isQuantityKnown) {
                        "${UnitConversionCalculator.formatScaledMilli(l.qtyMilli)} ${l.product.unit}"
                    } else {
                        "qty pending (${l.portionLabel})"
                    }
                    "${l.product.name}: $qtyPart for ${l.lineTotalCents}c (std=${l.standardUnitPriceCentsSnapshot}c/${l.product.unit})"
                }
                logAudit(
                    action = "FLEXIBLE_SALE",
                    entityType = "SALE",
                    entityId = receiptNo,
                    summary = summaryParts,
                    actorRole = cashierName
                )
            }

            val savedSale = saleDao.getById(saleId)!!
            val savedItems = saleDao.getItemsForSale(saleId)
            CompletedSaleReceipt(savedSale, savedItems, insertedPayments)
        }
    }

    suspend fun reconcileFlexibleSaleItem(
        saleItemId: Long,
        actualQtyMilli: Long,
        actorRole: String = "OWNER",
        allowNegativeStock: Boolean = false,
        costingMethod: String = "FIFO"
    ): SaleItemEntity {
        require(actualQtyMilli > 0L) { "Dispensed quantity must be positive" }
        return db.withTransaction {
            val item = saleDao.getSaleItemById(saleItemId)
                ?: throw IllegalArgumentException("Sale item not found")
            val sale = saleDao.getById(item.saleId)
                ?: throw IllegalArgumentException("Parent sale not found")
            require(sale.status == "COMPLETED") { "Only completed sales can be reconciled" }
            require(item.reconciliationStatus == "NEEDS_RECONCILIATION") { "Sale item is already resolved" }

            val product = productDao.getById(item.productId)
                ?: throw IllegalArgumentException("Product ${item.productNameSnapshot} not found")
            if (product.stockQtyMilli < actualQtyMilli && !allowNegativeStock) {
                throw InsufficientStockException(
                    productName = product.name,
                    available = product.stockQty,
                    requested = UnitConversionCalculator.toCompatInt(actualQtyMilli),
                    availableMilli = product.stockQtyMilli,
                    requestedMilli = actualQtyMilli
                )
            }

            val now = System.currentTimeMillis()
            val itemCogs = computeLineCostMilli(product, actualQtyMilli, costingMethod)
            val effectiveUnitCost = BigDecimal(itemCogs)
                .multiply(BigDecimal(1000L))
                .divide(BigDecimal(actualQtyMilli), 0, RoundingMode.HALF_UP)
                .toLong()
            val nextStockMilli = product.stockQtyMilli - actualQtyMilli
            val nextStockCompat = UnitConversionCalculator.toCompatInt(nextStockMilli)
            val qtyCompat = UnitConversionCalculator.toCompatInt(actualQtyMilli)

            productDao.updateStock(product.id, nextStockCompat, nextStockMilli, now)
            stockMovementDao.insert(
                StockMovementEntity(
                    productId = product.id,
                    productNameSnapshot = product.name,
                    deltaQty = -qtyCompat,
                    balanceAfter = nextStockCompat,
                    deltaQtyMilli = -actualQtyMilli,
                    balanceAfterMilli = nextStockMilli,
                    reason = "FLEXIBLE_RECONCILIATION",
                    referenceId = sale.receiptNumber,
                    actorRole = actorRole,
                    note = "Reconciled ${sale.receiptNumber}: ${UnitConversionCalculator.formatScaledMilli(actualQtyMilli)} ${product.unit}",
                    createdAt = now
                )
            )

            val updatedItem = item.copy(
                quantity = qtyCompat,
                quantityMilli = actualQtyMilli,
                unitCostCentsSnapshot = effectiveUnitCost,
                lineCostCents = itemCogs,
                isQuantityKnown = true,
                costCalculable = true,
                profitCalculable = true,
                reconciliationStatus = "RECONCILED",
                reconciledAt = now,
                reconciledBy = actorRole
            )
            saleDao.updateSaleItem(updatedItem)

            val allSaleItems = saleDao.getItemsForSale(sale.id)
            val newTotalCost = allSaleItems.sumOf { it.lineCostCents }
            val stillUnresolved = allSaleItems.any { it.reconciliationStatus == "NEEDS_RECONCILIATION" }
            saleDao.updateSale(
                sale.copy(
                    totalCostCents = newTotalCost,
                    hasUnresolvedItems = stillUnresolved,
                    profitCalculable = !stillUnresolved
                )
            )

            logAudit(
                action = "FLEXIBLE_RECONCILE",
                entityType = "SALE_ITEM",
                entityId = "${sale.receiptNumber}#${item.id}",
                summary = "Reconciled ${product.name}: qty=${UnitConversionCalculator.formatScaledMilli(actualQtyMilli)} ${product.unit}, COGS=$itemCogs",
                actorRole = actorRole
            )
            updatedItem
        }
    }

    suspend fun refundSale(saleId: Long, reason: String, actorRole: String) {
        db.withTransaction {
            val sale = saleDao.getById(saleId) ?: throw IllegalArgumentException("Sale not found")
            if (sale.status != "COMPLETED") {
                throw IllegalStateException("Only completed sales can be refunded")
            }
            val now = System.currentTimeMillis()
            val items = saleDao.getItemsForSale(saleId)
            val orgDao = db.organizationDao()
            val allBranches = db.accessControlDao().getAllBranches().sortedBy { it.createdAt }
            val mainBranchKey = allBranches.firstOrNull()?.branchKey.orEmpty()
            val saleIsMainBranch = sale.branchId.isBlank() || mainBranchKey.isBlank() || sale.branchId == mainBranchKey
            for (item in items) {
                val prod = productDao.getById(item.productId)
                val restoreMilli = if (item.isQuantityKnown) item.quantityMilli else 0L
                if (prod != null && restoreMilli > 0L) {
                    val existingBi = if (sale.businessId.isNotBlank() && sale.branchId.isNotBlank()) {
                        orgDao.getBranchProductStock(sale.businessId, sale.branchId, prod.id)
                    } else null
                    val restoredMilli = if (existingBi != null) {
                        val nextBiMilli = existingBi.stockQtyMilli + restoreMilli
                        orgDao.upsertBranchInventory(
                            existingBi.copy(stockQtyMilli = nextBiMilli, updatedAt = now)
                        )
                        if (saleIsMainBranch) {
                            productDao.updateStock(prod.id, UnitConversionCalculator.toCompatInt(nextBiMilli), nextBiMilli, now)
                        }
                        nextBiMilli
                    } else {
                        val nextMilli = prod.stockQtyMilli + restoreMilli
                        productDao.updateStock(prod.id, UnitConversionCalculator.toCompatInt(nextMilli), nextMilli, now)
                        nextMilli
                    }
                    val restoredCompat = UnitConversionCalculator.toCompatInt(restoredMilli)
                    val deltaCompat = UnitConversionCalculator.toCompatInt(restoreMilli)
                    inventoryLotDao.insert(
                        InventoryLotEntity(
                            productId = prod.id,
                            purchaseId = null,
                            purchaseUnitId = item.sellingUnitId,
                            conversionFactorScaled = 1000L,
                            originalQtyUnits = deltaCompat,
                            remainingQtyUnits = deltaCompat,
                            originalQtyMilli = restoreMilli,
                            remainingQtyMilli = restoreMilli,
                            unitCostCents = item.unitCostCentsSnapshot,
                            totalCostCents = item.lineCostCents,
                            sellingPriceAtPurchaseCents = item.unitPriceCentsSnapshot,
                            createdAt = now
                        )
                    )
                    stockMovementDao.insert(
                        StockMovementEntity(
                            productId = prod.id,
                            productNameSnapshot = prod.name,
                            deltaQty = deltaCompat,
                            balanceAfter = restoredCompat,
                            deltaQtyMilli = restoreMilli,
                            balanceAfterMilli = restoredMilli,
                            reason = "REFUND",
                            referenceId = sale.receiptNumber,
                            actorRole = actorRole,
                            note = reason.ifBlank { "Refund ${sale.receiptNumber}" },
                            createdAt = now
                        )
                    )
                }
            }

            if (sale.paidCents > 0) {
                paymentDao.insert(
                    PaymentEntity(
                        saleId = sale.id,
                        customerId = sale.customerId,
                        direction = "OUTFLOW",
                        method = "REFUND",
                        amountCents = sale.paidCents,
                        note = "Refund ${sale.receiptNumber}: $reason",
                        createdAt = now
                    )
                )
            }

            val unpaidCredit = (sale.totalCents - sale.paidCents).coerceAtLeast(0L)
            if (unpaidCredit > 0 && sale.customerId != null) {
                val cust = customerDao.getById(sale.customerId)
                if (cust != null) {
                    val reversal = unpaidCredit.coerceAtMost(cust.creditBalanceCents)
                    if (reversal > 0) {
                        customerDao.adjustCreditBalance(cust.id, -reversal)
                    }
                }
            }

            saleDao.updateSale(
                sale.copy(
                    status = "REFUNDED",
                    refundedAt = now,
                    refundReason = reason.trim()
                )
            )
            logAudit(
                action = "SALE_REFUND",
                entityType = "SALE",
                entityId = sale.receiptNumber,
                summary = "Refunded ${sale.receiptNumber} (${sale.totalCents}): ${reason.trim()}",
                actorRole = actorRole
            )
        }
    }

    suspend fun getSaleReceipt(saleId: Long): CompletedSaleReceipt? {
        val sale = saleDao.getById(saleId) ?: return null
        val items = saleDao.getItemsForSale(saleId)
        val pays = paymentDao.getForSale(saleId)
        return CompletedSaleReceipt(sale, items, pays)
    }

    suspend fun upsertSupplier(supplier: SupplierEntity): Long {
        require(supplier.name.isNotBlank()) { "Supplier name required" }
        return supplierDao.upsert(supplier)
    }

    suspend fun createPurchaseOrder(
        supplierId: Long,
        items: List<PurchaseOrderDraftItem>,
        note: String
    ): Long {
        require(items.isNotEmpty()) { "Purchase order requires at least one item" }
        return db.withTransaction {
            val supplier = supplierDao.getById(supplierId)
                ?: throw IllegalArgumentException("Supplier not found")
            val now = System.currentTimeMillis()
            val totalCents = items.sumOf { it.unitCostCents * it.orderedQty }
            val poNumber = "PO-${(now / 1000L) % 1000000L}"
            val orderId = purchaseDao.insertOrder(
                PurchaseOrderEntity(
                    poNumber = poNumber,
                    supplierId = supplierId,
                    supplierNameSnapshot = supplier.name,
                    status = "ORDERED",
                    totalCents = totalCents,
                    paidCents = 0,
                    note = note,
                    createdAt = now
                )
            )
            val resolvedItems = items.map { item ->
                require(item.orderedQty > 0) { "Ordered quantity must be positive" }
                require(item.unitCostCents >= 0) { "Cost cannot be negative" }
                val product = productDao.getById(item.productId)
                    ?: throw IllegalArgumentException("Product not found")
                val normalizedPurchaseUnit = MeasurementUnitsCatalog.normalizeToUnitId(item.purchaseUnitId)
                val normalizedSellingUnit = MeasurementUnitsCatalog.normalizeToUnitId(product.unit)
                val safeScale = if (normalizedPurchaseUnit.equals(normalizedSellingUnit, ignoreCase = true)) {
                    1000L
                } else {
                    item.piecesPerPackageScaled.coerceAtLeast(1L)
                }
                val pcsPerPkgBd = BigDecimal(safeScale).divide(BigDecimal(1000), 3, RoundingMode.HALF_UP)
                val sellingPriceCents = item.sellingPricePerUnitCents ?: product.sellPriceCents
                val calc = UnitConversionCalculator.calculate(
                    packageQuantity = BigDecimal(item.orderedQty),
                    piecesPerPackage = pcsPerPkgBd,
                    purchasePricePerPackageCents = item.unitCostCents,
                    sellingPricePerPieceCents = sellingPriceCents
                )
                PurchaseItemEntity(
                    purchaseId = orderId,
                    productId = product.id,
                    productNameSnapshot = product.name,
                    unitCostCents = item.unitCostCents,
                    orderedQty = item.orderedQty,
                    receivedQty = 0,
                    purchaseUnitId = normalizedPurchaseUnit,
                    piecesPerPackageScaled = safeScale,
                    totalBaseUnits = calc.totalSellingUnitsRounded.coerceAtLeast(1),
                    costPerSellingUnitCents = calc.costPerPieceCentsRounded,
                    expectedProfitCents = calc.expectedTotalProfitCents
                )
            }
            purchaseDao.insertItems(resolvedItems)
            orderId
        }
    }

    suspend fun receivePurchaseOrder(
        purchaseId: Long,
        paidNowCents: Long,
        paymentMethod: String,
        actorRole: String,
        costingMethod: String = "FIFO"
    ) {
        require(paidNowCents >= 0) { "Paid amount cannot be negative" }
        db.withTransaction {
            val order = purchaseDao.getOrderById(purchaseId)
                ?: throw IllegalArgumentException("Purchase order not found")
            if (order.status == "RECEIVED") {
                throw IllegalStateException("Purchase order already received")
            }
            val items = purchaseDao.getItemsForOrder(purchaseId)
            val now = System.currentTimeMillis()

            for (item in items) {
                val product = productDao.getById(item.productId)
                    ?: throw IllegalArgumentException("Product ${item.productNameSnapshot} not found")
                val addedSellingUnits = if (item.totalBaseUnits > 0) item.totalBaseUnits else item.orderedQty
                val addedMilli = addedSellingUnits.toLong() * 1000L
                val costPerSellingUnit = if (item.costPerSellingUnitCents > 0L || item.piecesPerPackageScaled != 1000L) {
                    item.costPerSellingUnitCents
                } else {
                    item.unitCostCents
                }
                val totalLineCost = item.unitCostCents * item.orderedQty
                val nextMilli = product.stockQtyMilli + addedMilli
                val nextQty = UnitConversionCalculator.toCompatInt(nextMilli)

                val updatedProductCost = if (costingMethod == "WEIGHTED_AVG" && nextMilli > 0L) {
                    val existingVal = BigDecimal(product.costPriceCents)
                        .multiply(BigDecimal(product.stockQtyMilli.coerceAtLeast(0L)))
                        .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                        .toLong()
                    BigDecimal(existingVal + totalLineCost)
                        .multiply(BigDecimal(1000L))
                        .divide(BigDecimal(nextMilli), 0, RoundingMode.HALF_UP)
                        .toLong()
                } else {
                    costPerSellingUnit
                }

                productDao.upsert(
                    product.copy(
                        stockQty = nextQty,
                        stockQtyMilli = nextMilli,
                        costPriceCents = updatedProductCost,
                        purchaseUnitId = item.purchaseUnitId,
                        piecesPerPackageScaled = item.piecesPerPackageScaled,
                        updatedAt = now
                    )
                )
                inventoryLotDao.insert(
                    InventoryLotEntity(
                        productId = product.id,
                        purchaseId = order.id,
                        purchaseUnitId = item.purchaseUnitId,
                        conversionFactorScaled = item.piecesPerPackageScaled,
                        originalQtyUnits = addedSellingUnits,
                        remainingQtyUnits = addedSellingUnits,
                        originalQtyMilli = addedMilli,
                        remainingQtyMilli = addedMilli,
                        unitCostCents = costPerSellingUnit,
                        totalCostCents = totalLineCost,
                        sellingPriceAtPurchaseCents = product.sellPriceCents,
                        createdAt = now
                    )
                )
                purchaseDao.updateItemReceivedQty(item.id, item.orderedQty)
                stockMovementDao.insert(
                    StockMovementEntity(
                        productId = product.id,
                        productNameSnapshot = product.name,
                        deltaQty = addedSellingUnits,
                        balanceAfter = nextQty,
                        deltaQtyMilli = addedMilli,
                        balanceAfterMilli = nextMilli,
                        reason = "PURCHASE_RECEIVE",
                        referenceId = order.poNumber,
                        actorRole = actorRole,
                        note = "Received ${order.poNumber} (${item.orderedQty} ${item.purchaseUnitId} -> $addedSellingUnits ${product.unit})",
                        createdAt = now
                    )
                )
            }

            val cappedPaid = paidNowCents.coerceAtMost(order.totalCents)
            val remainingOwed = order.totalCents - cappedPaid
            if (cappedPaid > 0) {
                paymentDao.insert(
                    PaymentEntity(
                        supplierId = order.supplierId,
                        purchaseId = order.id,
                        direction = "OUTFLOW",
                        method = paymentMethod,
                        amountCents = cappedPaid,
                        note = "PO ${order.poNumber} receiving payment",
                        createdAt = now
                    )
                )
            }
            if (remainingOwed > 0) {
                supplierDao.adjustBalanceOwed(order.supplierId, remainingOwed)
            }
            purchaseDao.updateOrder(
                order.copy(
                    status = "RECEIVED",
                    paidCents = cappedPaid,
                    receivedAt = now
                )
            )
        }
    }

    suspend fun recordSupplierPayment(
        supplierId: Long,
        amountCents: Long,
        method: String,
        note: String
    ) {
        require(amountCents > 0) { "Payment amount must be positive" }
        db.withTransaction {
            val supplier = supplierDao.getById(supplierId)
                ?: throw IllegalArgumentException("Supplier not found")
            val applied = amountCents.coerceAtMost(supplier.balanceOwedCents)
            require(applied > 0) { "Supplier has no unpaid balance" }
            supplierDao.adjustBalanceOwed(supplierId, -applied)
            paymentDao.insert(
                PaymentEntity(
                    supplierId = supplierId,
                    direction = "OUTFLOW",
                    method = "SUPPLIER_PAYMENT",
                    amountCents = applied,
                    note = note.ifBlank { "Supplier payment ($method)" },
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun upsertCustomer(customer: CustomerEntity): Long {
        require(customer.name.isNotBlank()) { "Customer name required" }
        return customerDao.upsert(customer)
    }

    suspend fun getCustomerStatement(customerId: Long): CustomerStatement? {
        val customer = customerDao.getById(customerId) ?: return null
        val sales = saleDao.getSalesForCustomer(customerId)
        val repayments = paymentDao.getForCustomer(customerId)
        return CustomerStatement(customer, sales, repayments)
    }

    suspend fun recordCustomerRepayment(
        customerId: Long,
        amountCents: Long,
        method: String,
        note: String
    ) {
        require(amountCents > 0) { "Repayment amount must be positive" }
        db.withTransaction {
            val customer = customerDao.getById(customerId)
                ?: throw IllegalArgumentException("Customer not found")
            val capped = amountCents.coerceAtMost(customer.creditBalanceCents)
            require(capped > 0) { "Customer has no outstanding credit balance" }
            customerDao.adjustCreditBalance(customerId, -capped)
            paymentDao.insert(
                PaymentEntity(
                    customerId = customerId,
                    direction = "INFLOW",
                    method = "CREDIT_REPAYMENT",
                    amountCents = capped,
                    note = note.ifBlank { "Credit repayment ($method)" },
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun addExpense(expense: ExpenseEntity): Long {
        require(expense.category.isNotBlank() && expense.amountCents > 0) {
            "Category and positive amount required"
        }
        return expenseDao.insert(expense)
    }

    suspend fun deleteExpense(id: Long) = expenseDao.deleteById(id)

    suspend fun computeReportSnapshot(
        startMs: Long,
        endMs: Long,
        businessId: String = "",
        isDefaultBusiness: Boolean = true,
        branchId: String = "",
        isMainBranch: Boolean = true,
        multiBranchEnabled: Boolean = false
    ): ReportSnapshot = coroutineScope {
        val allSalesDeferred = async { saleDao.getSalesBetween(startMs, endMs) }
        val saleItemsDeferred = async { saleDao.getCompletedSaleItemsBetween(startMs, endMs) }
        val inflowsDeferred = async { paymentDao.getInflowsBetween(startMs, endMs) }
        val expensesDeferred = async { expenseDao.getBetween(startMs, endMs) }
        val purchasesDeferred = async { purchaseDao.getOrdersBetween(startMs, endMs) }
        val productsDeferred = async { productDao.getAll().filter { it.isActive } }
        val openLotsDeferred = async { inventoryLotDao.getAllOpenLots() }
        val customersDeferred = async { customerDao.getAll() }
        val suppliersDeferred = async { supplierDao.getAll() }
        val movementsDeferred = async { stockMovementDao.getBetween(startMs, endMs) }
        val branchInvDeferred = async {
            if (multiBranchEnabled && branchId.isNotBlank() && businessId.isNotBlank()) {
                db.organizationDao().getAllBranchInventory().filter {
                    it.businessId == businessId && it.branchKey == branchId
                }
            } else emptyList()
        }

        fun matchesBiz(rowBizId: String): Boolean =
            businessId.isBlank() || rowBizId == businessId || (isDefaultBusiness && rowBizId.isBlank())

        fun matchesBranch(rowBranchId: String): Boolean =
            !multiBranchEnabled || branchId.isBlank() || rowBranchId == branchId || (isMainBranch && rowBranchId.isBlank())

        val allSalesInPeriod = allSalesDeferred.await().filter { matchesBiz(it.businessId) && matchesBranch(it.branchId) }
        val completedSales = allSalesInPeriod.filter { it.status == "COMPLETED" }
        val completedSaleIds = completedSales.map { it.id }.toSet()
        val refundedCount = allSalesInPeriod.count { it.status == "REFUNDED" }
        val saleItems = saleItemsDeferred.await().filter { it.saleId in completedSaleIds }
        val inflows = inflowsDeferred.await().filter { it.saleId == null || it.saleId in completedSaleIds }
        val expenses = expensesDeferred.await().filter { matchesBiz(it.businessId) && matchesBranch(it.branchId) }
        val purchases = purchasesDeferred.await().filter { matchesBiz(it.businessId) && matchesBranch(it.branchId) }
        val branchStockMap = branchInvDeferred.await().associateBy { it.productId }
        val products = productsDeferred.await()
            .filter { matchesBiz(it.businessId) }
            .map { p ->
                if (multiBranchEnabled && branchId.isNotBlank()) {
                    val bi = branchStockMap[p.id]
                    val qtyMilli = bi?.stockQtyMilli ?: if (isMainBranch) p.stockQtyMilli else 0L
                    p.copy(stockQtyMilli = qtyMilli, stockQty = UnitConversionCalculator.toCompatInt(qtyMilli))
                } else p
            }
        val openLots = openLotsDeferred.await()
        val customers = customersDeferred.await().filter { matchesBiz(it.businessId) }
        val suppliers = suppliersDeferred.await().filter { matchesBiz(it.businessId) }
        val movements = movementsDeferred.await()

        val grossSales = completedSales.sumOf { it.subtotalCents }
        val discounts = completedSales.sumOf { it.discountCents }
        val taxCollected = completedSales.sumOf { it.taxCents }
        val netSales = completedSales.sumOf { it.totalCents }

        val saleItemsBySaleId = saleItems.groupBy { it.saleId }
        var calculableRevenueExTax = 0L
        var calculableCogs = 0L
        var unresolvedSalesCount = 0
        var unresolvedItemsCount = 0
        var unresolvedRevenueCents = 0L

        for (sale in completedSales) {
            val itemsInSale = saleItemsBySaleId[sale.id].orEmpty()
            val unresolvedInSale = itemsInSale.filter { !it.profitCalculable }
            if (unresolvedInSale.isEmpty() && !sale.hasUnresolvedItems) {
                calculableRevenueExTax += (sale.totalCents - sale.taxCents)
                calculableCogs += sale.totalCostCents
            } else {
                unresolvedSalesCount++
                unresolvedItemsCount += unresolvedInSale.size
                unresolvedRevenueCents += unresolvedInSale.sumOf { it.lineTotalCents }
                val resolvedItems = itemsInSale.filter { it.profitCalculable }
                if (resolvedItems.isNotEmpty()) {
                    val resolvedRawRev = resolvedItems.sumOf { it.lineTotalCents }
                    val scaledResolvedNet = if (sale.subtotalCents > 0L) {
                        BigDecimal(sale.totalCents - sale.taxCents)
                            .multiply(BigDecimal(resolvedRawRev))
                            .divide(BigDecimal(sale.subtotalCents), 0, RoundingMode.HALF_UP)
                            .toLong()
                    } else resolvedRawRev
                    calculableRevenueExTax += scaledResolvedNet
                    calculableCogs += resolvedItems.sumOf { it.lineCostCents }
                }
            }
        }

        // Realized gross profit strictly excludes items whose quantity/cost is unknown (never fabricated)
        val grossProfit = calculableRevenueExTax - calculableCogs
        val totalExpenses = expenses.sumOf { it.amountCents }
        val netProfit = grossProfit - totalExpenses

        val normalSalesRevenue = saleItems.filter { !it.isFlexibleSale }.sumOf { it.lineTotalCents }
        val flexibleSalesRevenue = saleItems.filter { it.isFlexibleSale }.sumOf { it.lineTotalCents }
        val flexibleSalesCount = completedSales.count { it.hasFlexibleItems }
        val manualPriceOverrideCount = saleItems.count { it.isManualPriceOverride }

        val now = System.currentTimeMillis()
        val thirtyDaysAhead = now + 30L * 86_400_000L
        val lowStockProducts = products.filter { it.isLowStock() }
        val expiredProducts = products.filter { it.expiryDateMs != null && it.expiryDateMs <= now }
        val expiringSoonProducts = products.filter {
            it.expiryDateMs != null && it.expiryDateMs > now && it.expiryDateMs <= thirtyDaysAhead
        }

        val lotsByProduct = openLots.groupBy { it.productId }
        val invCost = products.sumOf { p ->
            val lots = lotsByProduct[p.id].orEmpty()
            val lotMilli = lots.sumOf { it.remainingQtyMilli }
            if (lotMilli > 0L && p.stockQtyMilli >= lotMilli) {
                val lotCostVal = lots.sumOf { lot ->
                    if (lot.originalQtyMilli > 0L && lot.totalCostCents > 0L) {
                        BigDecimal(lot.totalCostCents)
                            .multiply(BigDecimal(lot.remainingQtyMilli))
                            .divide(BigDecimal(lot.originalQtyMilli), 0, RoundingMode.HALF_UP)
                            .toLong()
                    } else {
                        BigDecimal(lot.unitCostCents)
                            .multiply(BigDecimal(lot.remainingQtyMilli))
                            .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                            .toLong()
                    }
                }
                val remMilli = p.stockQtyMilli - lotMilli
                val remCost = BigDecimal(p.costPriceCents)
                    .multiply(BigDecimal(remMilli))
                    .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                    .toLong()
                lotCostVal + remCost
            } else {
                BigDecimal(p.costPriceCents)
                    .multiply(BigDecimal(p.stockQtyMilli.coerceAtLeast(0L)))
                    .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                    .toLong()
            }
        }
        val invRetail = products.sumOf { p ->
            BigDecimal(p.sellPriceCents)
                .multiply(BigDecimal(p.stockQtyMilli.coerceAtLeast(0L)))
                .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                .toLong()
        }
        val expectedInvProfit = invRetail - invCost
        val receivables = customers.sumOf { it.creditBalanceCents }
        val payables = suppliers.sumOf { it.balanceOwedCents }

        val methodTotals = inflows.groupBy { it.method }.mapValues { (_, list) -> list.sumOf { it.amountCents } }

        val productProfits = saleItems
            .groupBy { it.productId }
            .map { (productId, items) ->
                val name = items.first().productNameSnapshot
                val unitId = items.first().sellingUnitId
                val unitsMilli = items.sumOf { it.quantityMilli }
                val unitsCompat = UnitConversionCalculator.toCompatInt(unitsMilli)
                val revenue = items.sumOf { it.lineTotalCents }
                val itemCogs = items.filter { it.costCalculable }.sumOf { it.lineCostCents }
                val unresolvedRev = items.filter { !it.profitCalculable }.sumOf { it.lineTotalCents }
                val unresolvedCnt = items.count { !it.profitCalculable }
                ProductProfitSummary(
                    productId = productId,
                    productName = name,
                    unitsSold = unitsCompat,
                    revenueCents = revenue,
                    cogsCents = itemCogs,
                    sellingUnitId = unitId,
                    unitsSoldMilli = unitsMilli,
                    unresolvedRevenueCents = unresolvedRev,
                    unresolvedCount = unresolvedCnt
                )
            }
            .sortedByDescending { it.profitCents }

        val expenseByCategory = expenses
            .groupBy { it.category }
            .map { (cat, list) -> ExpenseCategorySummary(cat, list.sumOf { it.amountCents }) }
            .sortedByDescending { it.totalCents }

        val stockInMilli = movements.filter { it.deltaQtyMilli > 0L }.sumOf { it.deltaQtyMilli }
        val stockOutMilli = movements.filter { it.deltaQtyMilli < 0L }.sumOf { -it.deltaQtyMilli }

        ReportSnapshot(
            startMs = startMs,
            endMs = endMs,
            grossSalesCents = grossSales,
            totalDiscountsCents = discounts,
            taxCollectedCents = taxCollected,
            netSalesCents = netSales,
            cogsCents = calculableCogs,
            grossProfitCents = grossProfit,
            expensesCents = totalExpenses,
            netProfitCents = netProfit,
            expectedInventoryProfitCents = expectedInvProfit,
            completedSalesCount = completedSales.size,
            refundedSalesCount = refundedCount,
            lowStockCount = lowStockProducts.size,
            expiringSoonCount = expiringSoonProducts.size,
            expiredCount = expiredProducts.size,
            inventoryCostValuationCents = invCost,
            inventoryRetailValuationCents = invRetail,
            purchasesCount = purchases.size,
            purchasesTotalCents = purchases.sumOf { it.totalCents },
            purchasesPaidCents = purchases.sumOf { it.paidCents },
            customerReceivablesCents = receivables,
            supplierPayablesCents = payables,
            paymentMethodTotals = methodTotals,
            productProfits = productProfits,
            expenseByCategory = expenseByCategory,
            lowStockProducts = lowStockProducts,
            expiringProducts = (expiredProducts + expiringSoonProducts).distinctBy { it.id },
            normalSalesRevenueCents = normalSalesRevenue,
            flexibleSalesRevenueCents = flexibleSalesRevenue,
            flexibleSalesCount = flexibleSalesCount,
            manualPriceOverrideCount = manualPriceOverrideCount,
            unresolvedSalesCount = unresolvedSalesCount,
            unresolvedItemsCount = unresolvedItemsCount,
            unresolvedRevenueCents = unresolvedRevenueCents,
            stockMovementsCount = movements.size,
            stockInMilli = stockInMilli,
            stockOutMilli = stockOutMilli,
            recentMovements = movements.take(20)
        )
    }

    suspend fun getLargestExpensesBetween(
        startMs: Long,
        endMs: Long,
        limit: Int = 10
    ): List<ExpenseEntity> {
        return expenseDao.getBetween(startMs, endMs)
            .sortedByDescending { it.amountCents }
            .take(limit.coerceIn(1, 50))
    }

    suspend fun getDailySalesTotalsBetween(
        startMs: Long,
        endMs: Long
    ): List<Pair<Long, Long>> {
        val sales = saleDao.getSalesBetween(startMs, endMs).filter { it.status == "COMPLETED" }
        val cal = java.util.Calendar.getInstance()
        return sales
            .groupBy { sale ->
                cal.timeInMillis = sale.createdAt
                cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
                cal.set(java.util.Calendar.MINUTE, 0)
                cal.set(java.util.Calendar.SECOND, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            .map { (dayMs, list) -> dayMs to list.sumOf { it.totalCents } }
            .sortedBy { it.first }
    }

    suspend fun getUnsoldActiveProductsSince(sinceMs: Long): List<ProductEntity> = coroutineScope {
        val activeDeferred = async { productDao.getAll().filter { it.isActive } }
        val soldIdsDeferred = async {
            saleDao.getCompletedSaleItemsBetween(sinceMs, System.currentTimeMillis())
                .map { it.productId }
                .toSet()
        }
        val soldIds = soldIdsDeferred.await()
        activeDeferred.await().filter { it.id !in soldIds }
    }

    suspend fun findActiveProductsByQuery(rawQuery: String, limit: Int = 5): List<ProductEntity> {
        val q = rawQuery.trim().lowercase()
        if (q.isBlank()) return emptyList()
        val active = productDao.getAll().filter { it.isActive }
        val exact = active.filter {
            it.barcode.equals(q, ignoreCase = true) ||
                it.sku.equals(q, ignoreCase = true) ||
                it.name.equals(q, ignoreCase = true) ||
                it.nameEn.equals(q, ignoreCase = true) ||
                it.nameAm.equals(q, ignoreCase = true) ||
                it.nameOm.equals(q, ignoreCase = true)
        }
        if (exact.isNotEmpty()) return exact.take(limit)
        val tokens = q.split(Regex("\\s+")).filter { it.length >= 2 }
        return active.filter { p ->
            val hay = "${p.name} ${p.nameEn} ${p.nameAm} ${p.nameOm} ${p.sku} ${p.barcode}".lowercase()
            hay.contains(q) || (tokens.isNotEmpty() && tokens.any { hay.contains(it) })
        }.take(limit)
    }

    suspend fun hasAnyBusinessData(): Boolean {
        return db.withTransaction {
            productDao.getAll().isNotEmpty() ||
                saleDao.getAllSales().isNotEmpty() ||
                customerDao.getAll().isNotEmpty() ||
                supplierDao.getAll().isNotEmpty() ||
                expenseDao.getAll().isNotEmpty()
        }
    }

    suspend fun exportBackupSnapshot(
        shopName: String = "Fen Shop",
        shopSettings: com.example.core.security.ShopSettings? = null
    ): MiniShopBackupPayload {
        return db.withTransaction {
            val mDao = db.moduleOperationsDao()
            val acDao = db.accessControlDao()
            val aiDao = db.aiConversationDao()
            val syncDao = db.syncDao()
            MiniShopBackupPayload(
                formatVersion = com.example.core.backup.BackupMigrator.CURRENT_FORMAT_VERSION,
                schemaVersion = MiniShopDatabase.CURRENT_SCHEMA_VERSION,
                shopName = shopName,
                exportedAtEpochMs = System.currentTimeMillis(),
                categories = categoryDao.getAll(),
                measurementUnits = measurementUnitDao.getAll(),
                shopTypes = shopTypeDao.getAll(),
                products = productDao.getAll(),
                sales = saleDao.getAllSales(),
                saleItems = saleDao.getAllSaleItems(),
                payments = paymentDao.getAll(),
                stockMovements = stockMovementDao.getAll(),
                suppliers = supplierDao.getAll(),
                purchaseOrders = purchaseDao.getAllOrders(),
                purchaseItems = purchaseDao.getAllItems(),
                customers = customerDao.getAll(),
                expenses = expenseDao.getAll(),
                auditLogs = auditLogDao.getAll(),
                shopUsers = shopUserDao.getAll(),
                supportTickets = supportTicketDao.getAll(),
                complaintMessages = supportTicketDao.getAllMessages(),
                inventoryLots = inventoryLotDao.getAll(),
                shopSettings = shopSettings,
                productBatches = mDao.getAllBatches(),
                productVariants = mDao.getAllVariants(),
                serialUnits = mDao.getAllSerialUnits(),
                repairOrders = mDao.getAllRepairOrders(),
                patientProfiles = mDao.getAllPatients(),
                prescriptionRecords = mDao.getAllPrescriptions(),
                restaurantTables = mDao.getAllTables(),
                kitchenOrders = mDao.getAllKitchenOrders(),
                recipeIngredients = mDao.getAllRecipes(),
                foodWasteLogs = mDao.getAllFoodWaste(),
                cashierShifts = mDao.getAllShifts(),
                promotionRules = mDao.getAllPromotions(),
                customRoles = acDao.getAllRoles(),
                branches = acDao.getAllBranches(),
                departments = acDao.getAllDepartments(),
                aiConversations = aiDao.getAllConversations(),
                aiMessages = aiDao.getAllMessages(),
                syncOperations = syncDao.getAllOperations(),
                syncCheckpoints = syncDao.getAllCheckpoints(),
                businesses = db.organizationDao().getAllBusinesses(),
                branchInventory = db.organizationDao().getAllBranchInventory(),
                stockTransfers = db.organizationDao().getAllTransfers(),
                stockTransferItems = db.organizationDao().getAllTransferItems(),
                accounts = db.accountingDao().getAllAccounts(),
                journalEntries = db.accountingDao().getAllEntries(),
                journalLines = db.accountingDao().getAllLines(),
                accountingPeriods = db.accountingDao().getAllPeriods(),
                stockCounts = db.operationsDao().getAllStockCounts(),
                stockCountItems = db.operationsDao().getAllStockCountItems(),
                stockWriteOffs = db.operationsDao().getAllWriteOffs(),
                purchaseReturns = db.operationsDao().getAllPurchaseReturns(),
                cashDrawerMovements = db.operationsDao().getAllCashDrawerMovements(),
                recurringExpenses = db.operationsDao().getAllRecurringExpenses()
            )
        }
    }

    suspend fun restoreBackupSnapshotTransactional(
        payload: MiniShopBackupPayload,
        actorRole: String = "OWNER"
    ): RestoreVerificationReport {
        val migrationResult = com.example.core.backup.BackupMigrator.migrate(payload)
        val migrated = migrationResult.payload

        db.withTransaction {
            val mDao = db.moduleOperationsDao()
            val acDao = db.accessControlDao()
            val aiDao = db.aiConversationDao()
            val syncDao = db.syncDao()

            // Delete child/dependent tables before parents to satisfy foreign key constraints
            saleDao.deleteAllSaleItems()
            saleDao.deleteAllSales()
            purchaseDao.deleteAllItems()
            purchaseDao.deleteAllOrders()
            paymentDao.deleteAll()
            stockMovementDao.deleteAll()
            inventoryLotDao.deleteAll()
            productDao.deleteAll()
            categoryDao.deleteAll()
            measurementUnitDao.deleteAll()
            shopTypeDao.deleteAll()
            supplierDao.deleteAll()
            customerDao.deleteAll()
            expenseDao.deleteAll()
            auditLogDao.deleteAll()
            shopUserDao.deleteAll()
            supportTicketDao.deleteAllMessages()
            supportTicketDao.deleteAllTickets()
            aiDao.deleteAllMessages()
            aiDao.deleteAllConversations()
            syncDao.deleteAllOperations()
            syncDao.deleteAllCheckpoints()
            val orgDao = db.organizationDao()
            orgDao.deleteAllTransferItems()
            orgDao.deleteAllTransfers()
            orgDao.deleteAllBranchInventory()
            orgDao.deleteAllBusinesses()
            val accDao = db.accountingDao()
            accDao.deleteAllLines()
            accDao.deleteAllEntries()
            accDao.deleteAllPeriods()
            accDao.deleteAllAccounts()
            val opsDao = db.operationsDao()
            opsDao.deleteAllStockCountItems()
            opsDao.deleteAllStockCounts()
            opsDao.deleteAllWriteOffs()
            opsDao.deleteAllPurchaseReturns()
            opsDao.deleteAllCashDrawerMovements()
            opsDao.deleteAllRecurringExpenses()

            if (migrated.categories.isNotEmpty()) categoryDao.insertAll(migrated.categories)
            if (migrated.measurementUnits.isNotEmpty()) measurementUnitDao.upsertAll(migrated.measurementUnits)
            if (migrated.shopTypes.isNotEmpty()) shopTypeDao.upsertAll(migrated.shopTypes)
            if (migrated.products.isNotEmpty()) productDao.insertAll(migrated.products)
            if (migrated.inventoryLots.isNotEmpty()) inventoryLotDao.insertAll(migrated.inventoryLots)
            if (migrated.suppliers.isNotEmpty()) supplierDao.insertAll(migrated.suppliers)
            if (migrated.customers.isNotEmpty()) customerDao.insertAll(migrated.customers)
            if (migrated.sales.isNotEmpty()) saleDao.insertAllSales(migrated.sales)
            if (migrated.saleItems.isNotEmpty()) saleDao.insertSaleItems(migrated.saleItems)
            if (migrated.purchaseOrders.isNotEmpty()) purchaseDao.insertAllOrders(migrated.purchaseOrders)
            if (migrated.purchaseItems.isNotEmpty()) purchaseDao.insertItems(migrated.purchaseItems)
            if (migrated.payments.isNotEmpty()) paymentDao.insertAll(migrated.payments)
            if (migrated.stockMovements.isNotEmpty()) stockMovementDao.insertAll(migrated.stockMovements)
            if (migrated.expenses.isNotEmpty()) expenseDao.insertAll(migrated.expenses)
            if (migrated.auditLogs.isNotEmpty()) auditLogDao.insertAll(migrated.auditLogs)
            if (migrated.shopUsers.isNotEmpty()) shopUserDao.insertAll(migrated.shopUsers)
            if (migrated.supportTickets.isNotEmpty()) supportTicketDao.insertAllTickets(migrated.supportTickets)
            if (migrated.complaintMessages.isNotEmpty()) supportTicketDao.insertAllMessages(migrated.complaintMessages)
            if (migrated.aiConversations.isNotEmpty()) aiDao.insertAllConversations(migrated.aiConversations)
            if (migrated.aiMessages.isNotEmpty()) aiDao.insertAllMessages(migrated.aiMessages)
            if (migrated.syncOperations.isNotEmpty()) syncDao.insertAllOperations(migrated.syncOperations)
            if (migrated.syncCheckpoints.isNotEmpty()) syncDao.insertAllCheckpoints(migrated.syncCheckpoints)
            if (migrated.businesses.isNotEmpty()) orgDao.insertAllBusinesses(migrated.businesses)
            if (migrated.branchInventory.isNotEmpty()) orgDao.insertAllBranchInventory(migrated.branchInventory)
            if (migrated.stockTransfers.isNotEmpty()) orgDao.insertAllTransfers(migrated.stockTransfers)
            if (migrated.stockTransferItems.isNotEmpty()) orgDao.insertTransferItems(migrated.stockTransferItems)
            if (migrated.accounts.isNotEmpty()) accDao.upsertAccounts(migrated.accounts)
            if (migrated.accountingPeriods.isNotEmpty()) accDao.insertAllPeriods(migrated.accountingPeriods)
            if (migrated.journalEntries.isNotEmpty()) accDao.insertAllEntries(migrated.journalEntries)
            if (migrated.journalLines.isNotEmpty()) accDao.insertLines(migrated.journalLines)
            if (migrated.stockCounts.isNotEmpty()) opsDao.insertAllStockCounts(migrated.stockCounts)
            if (migrated.stockCountItems.isNotEmpty()) opsDao.insertStockCountItems(migrated.stockCountItems)
            if (migrated.stockWriteOffs.isNotEmpty()) opsDao.insertAllWriteOffs(migrated.stockWriteOffs)
            if (migrated.purchaseReturns.isNotEmpty()) opsDao.insertAllPurchaseReturns(migrated.purchaseReturns)
            if (migrated.cashDrawerMovements.isNotEmpty()) opsDao.insertAllCashDrawerMovements(migrated.cashDrawerMovements)
            if (migrated.recurringExpenses.isNotEmpty()) opsDao.insertAllRecurringExpenses(migrated.recurringExpenses)

            mDao.deleteAllBatches()
            mDao.deleteAllVariants()
            mDao.deleteAllSerialUnits()
            mDao.deleteAllRepairOrders()
            mDao.deleteAllPatients()
            mDao.deleteAllPrescriptions()
            mDao.deleteAllTables()
            mDao.deleteAllKitchenOrders()
            mDao.deleteAllRecipes()
            mDao.deleteAllFoodWaste()
            mDao.deleteAllShifts()
            mDao.deleteAllPromotions()
            migrated.productBatches.forEach { mDao.upsertBatch(it) }
            migrated.productVariants.forEach { mDao.upsertVariant(it) }
            migrated.serialUnits.forEach { mDao.upsertSerialUnit(it) }
            migrated.repairOrders.forEach { mDao.upsertRepairOrder(it) }
            migrated.patientProfiles.forEach { mDao.upsertPatient(it) }
            migrated.prescriptionRecords.forEach { mDao.upsertPrescription(it) }
            migrated.restaurantTables.forEach { mDao.upsertTable(it) }
            migrated.kitchenOrders.forEach { mDao.upsertKitchenOrder(it) }
            migrated.recipeIngredients.forEach { mDao.upsertRecipe(it) }
            migrated.foodWasteLogs.forEach { mDao.insertFoodWaste(it) }
            migrated.cashierShifts.forEach { mDao.upsertShift(it) }
            migrated.promotionRules.forEach { mDao.upsertPromotion(it) }

            acDao.deleteAllRoles()
            acDao.deleteAllBranches()
            acDao.deleteAllDepartments()
            migrated.customRoles.forEach { acDao.upsertRole(it) }
            migrated.branches.forEach { acDao.upsertBranch(it) }
            migrated.departments.forEach { acDao.upsertDepartment(it) }
        }

        // Verify EVERY table count before appending the BACKUP_RESTORE audit entry so audit_logs matches exactly
        val expectedCounts = com.example.core.backup.BackupService.tableCounts(migrated)
        val mDao = db.moduleOperationsDao()
        val acDao = db.accessControlDao()
        val aiDao = db.aiConversationDao()
        val syncDao = db.syncDao()

        val actualCounts = linkedMapOf(
            "categories" to categoryDao.getAll().size,
            "measurement_units" to measurementUnitDao.getAll().size,
            "shop_types" to shopTypeDao.getAll().size,
            "products" to productDao.getAll().size,
            "inventory_lots" to inventoryLotDao.getAll().size,
            "sales" to saleDao.getAllSales().size,
            "sale_items" to saleDao.getAllSaleItems().size,
            "payments" to paymentDao.getAll().size,
            "stock_movements" to stockMovementDao.getAll().size,
            "suppliers" to supplierDao.getAll().size,
            "purchase_orders" to purchaseDao.getAllOrders().size,
            "purchase_items" to purchaseDao.getAllItems().size,
            "customers" to customerDao.getAll().size,
            "expenses" to expenseDao.getAll().size,
            "audit_logs" to auditLogDao.getAll().size,
            "shop_users" to shopUserDao.getAll().size,
            "support_tickets" to supportTicketDao.getAll().size,
            "complaint_messages" to supportTicketDao.getAllMessages().size,
            "product_batches" to mDao.getAllBatches().size,
            "product_variants" to mDao.getAllVariants().size,
            "serial_units" to mDao.getAllSerialUnits().size,
            "repair_orders" to mDao.getAllRepairOrders().size,
            "patient_profiles" to mDao.getAllPatients().size,
            "prescription_records" to mDao.getAllPrescriptions().size,
            "restaurant_tables" to mDao.getAllTables().size,
            "kitchen_orders" to mDao.getAllKitchenOrders().size,
            "recipe_ingredients" to mDao.getAllRecipes().size,
            "food_waste_logs" to mDao.getAllFoodWaste().size,
            "cashier_shifts" to mDao.getAllShifts().size,
            "promotion_rules" to mDao.getAllPromotions().size,
            "custom_roles" to acDao.getAllRoles().size,
            "branches" to acDao.getAllBranches().size,
            "departments" to acDao.getAllDepartments().size,
            "ai_conversations" to aiDao.getAllConversations().size,
            "ai_messages" to aiDao.getAllMessages().size,
            "sync_operations" to syncDao.getAllOperations().size,
            "sync_checkpoints" to syncDao.getAllCheckpoints().size,
            "businesses" to db.organizationDao().getAllBusinesses().size,
            "branch_inventory" to db.organizationDao().getAllBranchInventory().size,
            "stock_transfers" to db.organizationDao().getAllTransfers().size,
            "stock_transfer_items" to db.organizationDao().getAllTransferItems().size,
            "accounts" to db.accountingDao().getAllAccounts().size,
            "journal_entries" to db.accountingDao().getAllEntries().size,
            "journal_lines" to db.accountingDao().getAllLines().size,
            "accounting_periods" to db.accountingDao().getAllPeriods().size,
            "stock_counts" to db.operationsDao().getAllStockCounts().size,
            "stock_count_items" to db.operationsDao().getAllStockCountItems().size,
            "stock_write_offs" to db.operationsDao().getAllWriteOffs().size,
            "purchase_returns" to db.operationsDao().getAllPurchaseReturns().size,
            "cash_drawer_movements" to db.operationsDao().getAllCashDrawerMovements().size,
            "recurring_expenses" to db.operationsDao().getAllRecurringExpenses().size
        )

        val mismatches = linkedMapOf<String, Pair<Int, Int>>()
        for ((table, expectedCount) in expectedCounts) {
            val actualCount = actualCounts[table] ?: 0
            if (actualCount != expectedCount) {
                mismatches[table] = expectedCount to actualCount
            }
        }

        val expectedTotal = expectedCounts.values.sum()
        val actualTotal = actualCounts.values.sum()

        logAudit(
            action = "BACKUP_RESTORE",
            entityType = "DATABASE",
            entityId = "FULL",
            summary = "Restored archive v${migrationResult.sourceFormatVersion} from ${migrated.shopName} ($actualTotal/$expectedTotal records, ${mismatches.size} mismatches)",
            actorRole = actorRole
        )

        return RestoreVerificationReport(
            verified = mismatches.isEmpty(),
            expectedProducts = expectedCounts["products"] ?: 0,
            actualProducts = actualCounts["products"] ?: 0,
            expectedSales = expectedCounts["sales"] ?: 0,
            actualSales = actualCounts["sales"] ?: 0,
            expectedPayments = expectedCounts["payments"] ?: 0,
            actualPayments = actualCounts["payments"] ?: 0,
            expectedTotalRecords = expectedTotal,
            actualTotalRecords = actualTotal,
            tableMismatches = mismatches,
            schemaVersion = MiniShopDatabase.CURRENT_SCHEMA_VERSION,
            sourceFormatVersion = migrationResult.sourceFormatVersion
        )
    }

    suspend fun loadSampleShopData(businessId: String = "") {
        ensureDefaultCatalogsSeeded()
        db.withTransaction {
            val existingInBiz = productDao.getAll().any {
                businessId.isBlank() || it.businessId == businessId || it.businessId.isBlank()
            }
            if (existingInBiz) return@withTransaction
            val catBev = categoryDao.upsert(CategoryEntity(name = "Beverages", colorHex = "#0D9488"))
            val catGroc = categoryDao.upsert(CategoryEntity(name = "Groceries", colorHex = "#D97706"))
            val catHouse = categoryDao.upsert(CategoryEntity(name = "Household", colorHex = "#4F46E5"))

            val nextWeek = System.currentTimeMillis() + 7L * 86_400_000L
            val p1 = productDao.upsert(
                ProductEntity(
                    name = "Roast Coffee 250g",
                    nameEn = "Roast Coffee 250g",
                    nameAm = "የተቆላ ቡና 250g",
                    nameOm = "Buna Akaawame 250g",
                    sku = "COF-250",
                    barcode = "890100100101",
                    categoryId = catBev,
                    costPriceCents = 42000,
                    sellPriceCents = 65000,
                    stockQty = 24,
                    stockQtyMilli = 24_000L,
                    lowStockThreshold = 6,
                    unit = "package",
                    purchaseUnitId = "carton",
                    piecesPerPackageScaled = 12000L,
                    businessId = businessId
                )
            )
            val p2 = productDao.upsert(
                ProductEntity(
                    name = "Whole Milk 1L",
                    nameEn = "Whole Milk 1L",
                    nameAm = "ሙሉ ወተት 1L",
                    nameOm = "Aannan Qulqulluu 1L",
                    sku = "MLK-1L",
                    barcode = "890100100102",
                    categoryId = catBev,
                    costPriceCents = 8500,
                    sellPriceCents = 12000,
                    stockQty = 4,
                    stockQtyMilli = 4_000L,
                    lowStockThreshold = 8,
                    unit = "bottle",
                    purchaseUnitId = "box",
                    piecesPerPackageScaled = 12000L,
                    expiryDateMs = nextWeek,
                    businessId = businessId
                )
            )
            val p3 = productDao.upsert(
                ProductEntity(
                    name = "Teff Flour 2kg",
                    nameEn = "Teff Flour 2kg",
                    nameAm = "የጤፍ ዱቄት 2kg",
                    nameOm = "Daakuu Xaafii 2kg",
                    sku = "TFF-2KG",
                    barcode = "890100100103",
                    categoryId = catGroc,
                    costPriceCents = 24000,
                    sellPriceCents = 33000,
                    stockQty = 18,
                    stockQtyMilli = 18_000L,
                    lowStockThreshold = 5,
                    unit = "bag",
                    purchaseUnitId = "bag",
                    piecesPerPackageScaled = 1000L,
                    businessId = businessId
                )
            )
            val p4 = productDao.upsert(
                ProductEntity(
                    name = "Dish Soap 500ml",
                    nameEn = "Dish Soap 500ml",
                    nameAm = "የእቃ ሳሙና 500ml",
                    nameOm = "Saamunaa Mi'aa 500ml",
                    sku = "SOP-500",
                    barcode = "890100100104",
                    categoryId = catHouse,
                    costPriceCents = 9500,
                    sellPriceCents = 15000,
                    stockQty = 30,
                    stockQtyMilli = 30_000L,
                    lowStockThreshold = 6,
                    unit = "bottle",
                    purchaseUnitId = "package",
                    piecesPerPackageScaled = 24000L,
                    businessId = businessId
                )
            )
            val now = System.currentTimeMillis()
            inventoryLotDao.insertAll(
                listOf(
                    InventoryLotEntity(productId = p1, purchaseUnitId = "package", originalQtyUnits = 24, remainingQtyUnits = 24, originalQtyMilli = 24_000L, remainingQtyMilli = 24_000L, unitCostCents = 42000, totalCostCents = 42000L * 24, sellingPriceAtPurchaseCents = 65000, createdAt = now),
                    InventoryLotEntity(productId = p2, purchaseUnitId = "bottle", originalQtyUnits = 4, remainingQtyUnits = 4, originalQtyMilli = 4_000L, remainingQtyMilli = 4_000L, unitCostCents = 8500, totalCostCents = 8500L * 4, sellingPriceAtPurchaseCents = 12000, createdAt = now),
                    InventoryLotEntity(productId = p3, purchaseUnitId = "bag", originalQtyUnits = 18, remainingQtyUnits = 18, originalQtyMilli = 18_000L, remainingQtyMilli = 18_000L, unitCostCents = 24000, totalCostCents = 24000L * 18, sellingPriceAtPurchaseCents = 33000, createdAt = now),
                    InventoryLotEntity(productId = p4, purchaseUnitId = "bottle", originalQtyUnits = 30, remainingQtyUnits = 30, originalQtyMilli = 30_000L, remainingQtyMilli = 30_000L, unitCostCents = 9500, totalCostCents = 9500L * 30, sellingPriceAtPurchaseCents = 15000, createdAt = now)
                )
            )
            supplierDao.upsert(
                SupplierEntity(
                    name = "Highland Wholesale",
                    phone = "+251 911 223 344",
                    address = "Merkato Zone 3",
                    notes = "Weekly coffee & grain delivery",
                    businessId = businessId
                )
            )
            customerDao.upsert(
                CustomerEntity(
                    name = "Abebe Bekele",
                    phone = "+251 922 445 566",
                    address = "Bole Sub-city",
                    note = "Neighborhood regular",
                    businessId = businessId
                )
            )
            shopUserDao.upsert(ShopUserEntity(name = "Main Owner", role = "OWNER"))
            shopUserDao.upsert(ShopUserEntity(name = "Front Counter Cashier", role = "CASHIER"))
            stockMovementDao.insertAll(
                listOf(
                    StockMovementEntity(
                        productId = p1, productNameSnapshot = "Roast Coffee 250g",
                        deltaQty = 24, balanceAfter = 24, reason = "ADJUSTMENT_ADD",
                        referenceId = "INIT", actorRole = "OWNER", note = "Opening stock"
                    ),
                    StockMovementEntity(
                        productId = p2, productNameSnapshot = "Whole Milk 1L",
                        deltaQty = 4, balanceAfter = 4, reason = "ADJUSTMENT_ADD",
                        referenceId = "INIT", actorRole = "OWNER", note = "Opening stock"
                    ),
                    StockMovementEntity(
                        productId = p3, productNameSnapshot = "Teff Flour 2kg",
                        deltaQty = 18, balanceAfter = 18, reason = "ADJUSTMENT_ADD",
                        referenceId = "INIT", actorRole = "OWNER", note = "Opening stock"
                    ),
                    StockMovementEntity(
                        productId = p4, productNameSnapshot = "Dish Soap 500ml",
                        deltaQty = 30, balanceAfter = 30, reason = "ADJUSTMENT_ADD",
                        referenceId = "INIT", actorRole = "OWNER", note = "Opening stock"
                    )
                )
            )
        }
    }

    suspend fun upsertSupportTicket(ticket: SupportTicketEntity): Long {
        require(ticket.subject.isNotBlank()) { "Subject is required" }
        require(ticket.message.isNotBlank()) { "Problem description is required" }
        val existing = supportTicketDao.getByTicketCode(ticket.ticketCode)
        val merged = if (existing != null && ticket.id == 0L) {
            ticket.copy(id = existing.id, updatedAt = maxOf(ticket.updatedAt, System.currentTimeMillis()))
        } else {
            ticket.copy(updatedAt = maxOf(ticket.updatedAt, System.currentTimeMillis()))
        }
        return supportTicketDao.upsert(merged)
    }

    suspend fun addComplaintMessage(msg: ComplaintMessageEntity): Long {
        require(msg.body.isNotBlank()) { "Message body required" }
        return supportTicketDao.insertMessage(msg)
    }

    suspend fun syncRemoteMessagesForTicket(ticketCode: String, messages: List<ComplaintMessageEntity>) {
        db.withTransaction {
            supportTicketDao.deleteMessagesForTicket(ticketCode)
            messages.forEach { supportTicketDao.insertMessage(it) }
        }
    }

    suspend fun markTicketRead(ticketCode: String) {
        val existing = supportTicketDao.getByTicketCode(ticketCode) ?: return
        if (existing.hasUnreadAdminReply) {
            supportTicketDao.upsert(existing.copy(hasUnreadAdminReply = false))
        }
    }

    suspend fun applyDeveloperReply(
        ticketCode: String,
        status: String,
        developerSolution: String,
        updatedAt: Long = System.currentTimeMillis(),
        priority: String? = null,
        hasUnreadReply: Boolean = false,
        resolvedAt: Long? = null
    ) {
        val existing = supportTicketDao.getByTicketCode(ticketCode) ?: return
        supportTicketDao.upsert(
            existing.copy(
                status = status.ifBlank { existing.status },
                developerSolution = developerSolution.ifBlank { existing.developerSolution },
                priority = priority ?: existing.priority,
                hasUnreadAdminReply = hasUnreadReply || existing.hasUnreadAdminReply,
                resolvedAt = resolvedAt ?: existing.resolvedAt,
                updatedAt = updatedAt
            )
        )
    }

    suspend fun deleteSupportTicket(id: Long) {
        supportTicketDao.deleteById(id)
    }
}
