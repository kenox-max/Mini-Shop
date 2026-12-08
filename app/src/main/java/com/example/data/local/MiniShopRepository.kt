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
    val quantity: Int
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
    val cogsCents: Long
) {
    val profitCents: Long get() = revenueCents - cogsCents
    val marginPercent: Double get() = if (revenueCents > 0) (profitCents * 100.0) / revenueCents else 0.0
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
    val actualTotalRecords: Int
)

data class ReportSnapshot(
    val startMs: Long,
    val endMs: Long,
    val grossSalesCents: Long,
    val totalDiscountsCents: Long,
    val taxCollectedCents: Long,
    val netSalesCents: Long,
    val cogsCents: Long,
    val grossProfitCents: Long, // Realized gross profit from completed sales net of discounts/tax/refunds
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
    val expiringProducts: List<ProductEntity>
)

class InsufficientStockException(val productName: String, val available: Int, val requested: Int) :
    IllegalStateException("Insufficient stock for $productName: available=$available, requested=$requested")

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
        require(product.stockQty >= 0) { "Stock cannot be negative" }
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
        val safeConversion = product.piecesPerPackageScaled.coerceAtLeast(1L)

        return db.withTransaction {
            val existing = if (product.id > 0) productDao.getById(product.id) else null
            val now = System.currentTimeMillis()
            val prepared = product.copy(
                unit = normalizedSellingUnit,
                purchaseUnitId = normalizedPurchaseUnit,
                piecesPerPackageScaled = safeConversion,
                updatedAt = now
            )
            val savedId = productDao.upsert(prepared)
            if (existing == null && prepared.stockQty > 0) {
                inventoryLotDao.insert(
                    InventoryLotEntity(
                        productId = savedId,
                        purchaseId = null,
                        purchaseUnitId = normalizedSellingUnit,
                        conversionFactorScaled = 1000L,
                        originalQtyUnits = prepared.stockQty,
                        remainingQtyUnits = prepared.stockQty,
                        unitCostCents = prepared.costPriceCents,
                        totalCostCents = prepared.costPriceCents * prepared.stockQty,
                        sellingPriceAtPurchaseCents = prepared.sellPriceCents,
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
        require(deltaQty != 0) { "Adjustment quantity must be non-zero" }
        db.withTransaction {
            val product = productDao.getById(productId)
                ?: throw IllegalArgumentException("Product not found")
            val nextQty = product.stockQty + deltaQty
            if (nextQty < 0 && !allowNegativeStock) {
                throw InsufficientStockException(product.name, product.stockQty, -deltaQty)
            }
            val now = System.currentTimeMillis()
            productDao.updateStock(productId, nextQty, now)
            if (deltaQty > 0) {
                inventoryLotDao.insert(
                    InventoryLotEntity(
                        productId = productId,
                        purchaseId = null,
                        purchaseUnitId = product.unit,
                        conversionFactorScaled = 1000L,
                        originalQtyUnits = deltaQty,
                        remainingQtyUnits = deltaQty,
                        unitCostCents = product.costPriceCents,
                        totalCostCents = product.costPriceCents * deltaQty,
                        sellingPriceAtPurchaseCents = product.sellPriceCents,
                        createdAt = now
                    )
                )
            } else {
                consumeFromLotsFifo(productId, -deltaQty, product.costPriceCents)
            }
            stockMovementDao.insert(
                StockMovementEntity(
                    productId = productId,
                    productNameSnapshot = product.name,
                    deltaQty = deltaQty,
                    balanceAfter = nextQty,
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
                summary = "${product.name}: $deltaQty ($reasonLabel) -> bal $nextQty",
                actorRole = actorRole
            )
        }
    }

    private suspend fun consumeFromLotsFifo(
        productId: Long,
        qtyToConsume: Int,
        fallbackUnitCostCents: Long
    ): Long {
        val openLots = inventoryLotDao.getAvailableLotsForProduct(productId)
        if (openLots.isEmpty()) {
            return fallbackUnitCostCents * qtyToConsume
        }
        var remainingToConsume = qtyToConsume
        var cogsAccumulator = 0L
        for (lot in openLots) {
            if (remainingToConsume <= 0) break
            val take = remainingToConsume.coerceAtMost(lot.remainingQtyUnits)
            // Compute proportional exact cost if lot has totalCostCents and originalQtyUnits > 0
            val lotCost = if (take == lot.originalQtyUnits && lot.totalCostCents >= 0L) {
                lot.totalCostCents
            } else {
                lot.unitCostCents * take
            }
            cogsAccumulator += lotCost
            inventoryLotDao.updateRemaining(lot.id, lot.remainingQtyUnits - take)
            remainingToConsume -= take
        }
        if (remainingToConsume > 0) {
            cogsAccumulator += fallbackUnitCostCents * remainingToConsume
        }
        return cogsAccumulator
    }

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
        costingMethod: String = "FIFO"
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
            val resolvedProducts = mutableListOf<Triple<ProductEntity, Int, Long>>()

            for (cartItem in items) {
                require(cartItem.quantity > 0) { "Quantity must be positive" }
                val product = productDao.getById(cartItem.productId)
                    ?: throw IllegalArgumentException("Product ${cartItem.productId} not found")
                if (product.stockQty < cartItem.quantity && !allowNegativeStock) {
                    throw InsufficientStockException(product.name, product.stockQty, cartItem.quantity)
                }
                val itemCogs = if (costingMethod == "FIFO") {
                    consumeFromLotsFifo(product.id, cartItem.quantity, product.costPriceCents)
                } else {
                    val openLots = inventoryLotDao.getAvailableLotsForProduct(product.id)
                    val weightedUnitCost = if (openLots.isNotEmpty()) {
                        val lotUnits = openLots.sumOf { it.remainingQtyUnits }
                        if (lotUnits > 0) {
                            val totalLotVal = openLots.sumOf { it.unitCostCents * it.remainingQtyUnits }
                            BigDecimal(totalLotVal).divide(BigDecimal(lotUnits), 0, RoundingMode.HALF_UP).toLong()
                        } else product.costPriceCents
                    } else product.costPriceCents
                    consumeFromLotsFifo(product.id, cartItem.quantity, weightedUnitCost)
                    weightedUnitCost * cartItem.quantity
                }
                val effectiveUnitCost = if (cartItem.quantity > 0) {
                    BigDecimal(itemCogs).divide(BigDecimal(cartItem.quantity), 0, RoundingMode.HALF_UP).toLong()
                } else product.costPriceCents

                subtotalCents += product.sellPriceCents * cartItem.quantity
                totalCostCents += itemCogs
                resolvedProducts += Triple(product, cartItem.quantity, effectiveUnitCost)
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
                    createdAt = now
                )
            )

            val saleItems = mutableListOf<SaleItemEntity>()
            for ((product, qty, unitCostApplied) in resolvedProducts) {
                val nextStock = product.stockQty - qty
                productDao.updateStock(product.id, nextStock, now)
                saleItems += SaleItemEntity(
                    saleId = saleId,
                    productId = product.id,
                    productNameSnapshot = product.name,
                    unitCostCentsSnapshot = unitCostApplied,
                    unitPriceCentsSnapshot = product.sellPriceCents,
                    quantity = qty,
                    lineTotalCents = product.sellPriceCents * qty,
                    sellingUnitId = product.unit,
                    costingMethod = costingMethod
                )
                stockMovementDao.insert(
                    StockMovementEntity(
                        productId = product.id,
                        productNameSnapshot = product.name,
                        deltaQty = -qty,
                        balanceAfter = nextStock,
                        reason = "SALE",
                        referenceId = receiptNo,
                        actorRole = cashierName,
                        note = "POS Sale $receiptNo",
                        createdAt = now
                    )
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

            val savedSale = saleDao.getById(saleId)!!
            CompletedSaleReceipt(savedSale, saleItems, insertedPayments)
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
            for (item in items) {
                val prod = productDao.getById(item.productId)
                if (prod != null) {
                    val restoredQty = prod.stockQty + item.quantity
                    productDao.updateStock(prod.id, restoredQty, now)
                    inventoryLotDao.insert(
                        InventoryLotEntity(
                            productId = prod.id,
                            purchaseId = null,
                            purchaseUnitId = item.sellingUnitId,
                            conversionFactorScaled = 1000L,
                            originalQtyUnits = item.quantity,
                            remainingQtyUnits = item.quantity,
                            unitCostCents = item.unitCostCentsSnapshot,
                            totalCostCents = item.unitCostCentsSnapshot * item.quantity,
                            sellingPriceAtPurchaseCents = item.unitPriceCentsSnapshot,
                            createdAt = now
                        )
                    )
                    stockMovementDao.insert(
                        StockMovementEntity(
                            productId = prod.id,
                            productNameSnapshot = prod.name,
                            deltaQty = item.quantity,
                            balanceAfter = restoredQty,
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
                val safeScale = item.piecesPerPackageScaled.coerceAtLeast(1L)
                val pcsPerPkgBd = BigDecimal(safeScale).divide(BigDecimal(1000), 3, RoundingMode.HALF_UP)
                val sellingPriceCents = item.sellingPricePerUnitCents ?: product.sellPriceCents
                val calc = UnitConversionCalculator.calculate(
                    packageQuantity = BigDecimal(item.orderedQty),
                    piecesPerPackage = pcsPerPkgBd,
                    purchasePricePerPackageCents = item.unitCostCents,
                    sellingPricePerPieceCents = sellingPriceCents
                )
                val normalizedPurchaseUnit = MeasurementUnitsCatalog.normalizeToUnitId(item.purchaseUnitId)
                PurchaseItemEntity(
                    purchaseId = orderId,
                    productId = product.id,
                    productNameSnapshot = product.name,
                    unitCostCents = item.unitCostCents,
                    orderedQty = item.orderedQty,
                    receivedQty = 0,
                    purchaseUnitId = normalizedPurchaseUnit,
                    piecesPerPackageScaled = safeScale,
                    totalBaseUnits = calc.totalSellingUnitsRounded.coerceAtLeast(item.orderedQty),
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
                val costPerSellingUnit = if (item.costPerSellingUnitCents > 0L || item.piecesPerPackageScaled != 1000L) {
                    item.costPerSellingUnitCents
                } else {
                    item.unitCostCents
                }
                val totalLineCost = item.unitCostCents * item.orderedQty
                val nextQty = product.stockQty + addedSellingUnits

                val updatedProductCost = if (costingMethod == "WEIGHTED_AVG" && nextQty > 0) {
                    val existingVal = product.costPriceCents * product.stockQty.coerceAtLeast(0)
                    BigDecimal(existingVal + totalLineCost)
                        .divide(BigDecimal(nextQty), 0, RoundingMode.HALF_UP)
                        .toLong()
                } else {
                    costPerSellingUnit
                }

                productDao.upsert(
                    product.copy(
                        stockQty = nextQty,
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

    suspend fun computeReportSnapshot(startMs: Long, endMs: Long): ReportSnapshot = coroutineScope {
        val allSalesDeferred = async { saleDao.getSalesBetween(startMs, endMs) }
        val saleItemsDeferred = async { saleDao.getCompletedSaleItemsBetween(startMs, endMs) }
        val inflowsDeferred = async { paymentDao.getInflowsBetween(startMs, endMs) }
        val expensesDeferred = async { expenseDao.getBetween(startMs, endMs) }
        val purchasesDeferred = async { purchaseDao.getOrdersBetween(startMs, endMs) }
        val productsDeferred = async { productDao.getAll().filter { it.isActive } }
        val openLotsDeferred = async { inventoryLotDao.getAllOpenLots() }
        val customersDeferred = async { customerDao.getAll() }
        val suppliersDeferred = async { supplierDao.getAll() }

        val allSalesInPeriod = allSalesDeferred.await()
        val completedSales = allSalesInPeriod.filter { it.status == "COMPLETED" }
        val refundedCount = allSalesInPeriod.count { it.status == "REFUNDED" }
        val saleItems = saleItemsDeferred.await()
        val inflows = inflowsDeferred.await()
        val expenses = expensesDeferred.await()
        val purchases = purchasesDeferred.await()
        val products = productsDeferred.await()
        val openLots = openLotsDeferred.await()
        val customers = customersDeferred.await()
        val suppliers = suppliersDeferred.await()

        val grossSales = completedSales.sumOf { it.subtotalCents }
        val discounts = completedSales.sumOf { it.discountCents }
        val taxCollected = completedSales.sumOf { it.taxCents }
        val netSales = completedSales.sumOf { it.totalCents }
        val cogs = completedSales.sumOf { it.totalCostCents }
        // Realized gross profit accounts for actual sales, discounts, tax, and excludes refunded sales
        val grossProfit = (netSales - taxCollected) - cogs
        val totalExpenses = expenses.sumOf { it.amountCents }
        val netProfit = grossProfit - totalExpenses

        val now = System.currentTimeMillis()
        val thirtyDaysAhead = now + 30L * 86_400_000L
        val lowStockProducts = products.filter { it.stockQty <= it.lowStockThreshold }
        val expiredProducts = products.filter { it.expiryDateMs != null && it.expiryDateMs <= now }
        val expiringSoonProducts = products.filter {
            it.expiryDateMs != null && it.expiryDateMs > now && it.expiryDateMs <= thirtyDaysAhead
        }

        // Exact inventory cost using open lots if present, else product cost * stock
        val lotsByProduct = openLots.groupBy { it.productId }
        val invCost = products.sumOf { p ->
            val lots = lotsByProduct[p.id].orEmpty()
            val lotQty = lots.sumOf { it.remainingQtyUnits }
            if (lotQty > 0 && p.stockQty >= lotQty) {
                lots.sumOf { it.unitCostCents * it.remainingQtyUnits } + (p.stockQty - lotQty) * p.costPriceCents
            } else {
                p.costPriceCents * p.stockQty.coerceAtLeast(0)
            }
        }
        val invRetail = products.sumOf { it.sellPriceCents * it.stockQty.coerceAtLeast(0) }
        val expectedInvProfit = invRetail - invCost
        val receivables = customers.sumOf { it.creditBalanceCents }
        val payables = suppliers.sumOf { it.balanceOwedCents }

        val methodTotals = inflows.groupBy { it.method }.mapValues { (_, list) -> list.sumOf { it.amountCents } }

        val productProfits = saleItems
            .groupBy { it.productId }
            .map { (productId, items) ->
                val name = items.first().productNameSnapshot
                val units = items.sumOf { it.quantity }
                val revenue = items.sumOf { it.lineTotalCents }
                val itemCogs = items.sumOf { it.unitCostCentsSnapshot * it.quantity }
                ProductProfitSummary(productId, name, units, revenue, itemCogs)
            }
            .sortedByDescending { it.profitCents }

        val expenseByCategory = expenses
            .groupBy { it.category }
            .map { (cat, list) -> ExpenseCategorySummary(cat, list.sumOf { it.amountCents }) }
            .sortedByDescending { it.totalCents }

        ReportSnapshot(
            startMs = startMs,
            endMs = endMs,
            grossSalesCents = grossSales,
            totalDiscountsCents = discounts,
            taxCollectedCents = taxCollected,
            netSalesCents = netSales,
            cogsCents = cogs,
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
            expiringProducts = (expiredProducts + expiringSoonProducts).distinctBy { it.id }
        )
    }

    suspend fun exportBackupSnapshot(shopName: String = "Mini Shop"): MiniShopBackupPayload {
        return db.withTransaction {
            MiniShopBackupPayload(
                formatVersion = 3,
                schemaVersion = 7,
                shopName = shopName,
                exportedAtEpochMs = System.currentTimeMillis(),
                categories = categoryDao.getAll(),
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
                inventoryLots = inventoryLotDao.getAll()
            )
        }
    }

    suspend fun restoreBackupSnapshotTransactional(
        payload: MiniShopBackupPayload,
        actorRole: String = "OWNER"
    ): RestoreVerificationReport {
        db.withTransaction {
            saleDao.deleteAllSaleItems()
            saleDao.deleteAllSales()
            purchaseDao.deleteAllItems()
            purchaseDao.deleteAllOrders()
            paymentDao.deleteAll()
            stockMovementDao.deleteAll()
            inventoryLotDao.deleteAll()
            productDao.deleteAll()
            categoryDao.deleteAll()
            supplierDao.deleteAll()
            customerDao.deleteAll()
            expenseDao.deleteAll()
            auditLogDao.deleteAll()
            shopUserDao.deleteAll()

            if (payload.categories.isNotEmpty()) categoryDao.insertAll(payload.categories)
            if (payload.products.isNotEmpty()) productDao.insertAll(payload.products)
            if (payload.inventoryLots.isNotEmpty()) inventoryLotDao.insertAll(payload.inventoryLots)
            if (payload.suppliers.isNotEmpty()) supplierDao.insertAll(payload.suppliers)
            if (payload.customers.isNotEmpty()) customerDao.insertAll(payload.customers)
            if (payload.sales.isNotEmpty()) saleDao.insertAllSales(payload.sales)
            if (payload.saleItems.isNotEmpty()) saleDao.insertSaleItems(payload.saleItems)
            if (payload.purchaseOrders.isNotEmpty()) purchaseDao.insertAllOrders(payload.purchaseOrders)
            if (payload.purchaseItems.isNotEmpty()) purchaseDao.insertItems(payload.purchaseItems)
            if (payload.payments.isNotEmpty()) paymentDao.insertAll(payload.payments)
            if (payload.stockMovements.isNotEmpty()) stockMovementDao.insertAll(payload.stockMovements)
            if (payload.expenses.isNotEmpty()) expenseDao.insertAll(payload.expenses)
            if (payload.auditLogs.isNotEmpty()) auditLogDao.insertAll(payload.auditLogs)
            if (payload.shopUsers.isNotEmpty()) shopUserDao.insertAll(payload.shopUsers)

            logAudit(
                action = "BACKUP_RESTORE",
                entityType = "DATABASE",
                entityId = "FULL",
                summary = "Restored archive from ${payload.shopName} (${payload.products.size} products, ${payload.sales.size} sales)",
                actorRole = actorRole
            )
        }

        val actualProducts = productDao.getAll().size
        val actualSales = saleDao.getAllSales().size
        val actualPayments = paymentDao.getAll().size
        val actualTotal = categoryDao.getAll().size +
            actualProducts +
            actualSales +
            saleDao.getAllSaleItems().size +
            actualPayments +
            stockMovementDao.getAll().size +
            supplierDao.getAll().size +
            purchaseDao.getAllOrders().size +
            purchaseDao.getAllItems().size +
            customerDao.getAll().size +
            expenseDao.getAll().size

        val expectedTotal = payload.categories.size +
            payload.products.size +
            payload.sales.size +
            payload.saleItems.size +
            payload.payments.size +
            payload.stockMovements.size +
            payload.suppliers.size +
            payload.purchaseOrders.size +
            payload.purchaseItems.size +
            payload.customers.size +
            payload.expenses.size

        val verified = actualProducts == payload.products.size &&
            actualSales == payload.sales.size &&
            actualPayments == payload.payments.size &&
            actualTotal == expectedTotal

        return RestoreVerificationReport(
            verified = verified,
            expectedProducts = payload.products.size,
            actualProducts = actualProducts,
            expectedSales = payload.sales.size,
            actualSales = actualSales,
            expectedPayments = payload.payments.size,
            actualPayments = actualPayments,
            expectedTotalRecords = expectedTotal,
            actualTotalRecords = actualTotal
        )
    }

    suspend fun loadSampleShopData() {
        ensureDefaultCatalogsSeeded()
        db.withTransaction {
            if (productDao.getAll().isNotEmpty()) return@withTransaction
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
                    lowStockThreshold = 6,
                    unit = "package",
                    purchaseUnitId = "carton",
                    piecesPerPackageScaled = 12000L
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
                    lowStockThreshold = 8,
                    unit = "bottle",
                    purchaseUnitId = "box",
                    piecesPerPackageScaled = 12000L,
                    expiryDateMs = nextWeek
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
                    lowStockThreshold = 5,
                    unit = "bag",
                    purchaseUnitId = "bag",
                    piecesPerPackageScaled = 1000L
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
                    lowStockThreshold = 6,
                    unit = "bottle",
                    purchaseUnitId = "package",
                    piecesPerPackageScaled = 24000L
                )
            )
            val now = System.currentTimeMillis()
            inventoryLotDao.insertAll(
                listOf(
                    InventoryLotEntity(productId = p1, purchaseUnitId = "package", originalQtyUnits = 24, remainingQtyUnits = 24, unitCostCents = 42000, totalCostCents = 42000L * 24, sellingPriceAtPurchaseCents = 65000, createdAt = now),
                    InventoryLotEntity(productId = p2, purchaseUnitId = "bottle", originalQtyUnits = 4, remainingQtyUnits = 4, unitCostCents = 8500, totalCostCents = 8500L * 4, sellingPriceAtPurchaseCents = 12000, createdAt = now),
                    InventoryLotEntity(productId = p3, purchaseUnitId = "bag", originalQtyUnits = 18, remainingQtyUnits = 18, unitCostCents = 24000, totalCostCents = 24000L * 18, sellingPriceAtPurchaseCents = 33000, createdAt = now),
                    InventoryLotEntity(productId = p4, purchaseUnitId = "bottle", originalQtyUnits = 30, remainingQtyUnits = 30, unitCostCents = 9500, totalCostCents = 9500L * 30, sellingPriceAtPurchaseCents = 15000, createdAt = now)
                )
            )
            supplierDao.upsert(
                SupplierEntity(
                    name = "Highland Wholesale",
                    phone = "+251 911 223 344",
                    address = "Merkato Zone 3",
                    notes = "Weekly coffee & grain delivery"
                )
            )
            customerDao.upsert(
                CustomerEntity(
                    name = "Abebe Bekele",
                    phone = "+251 922 445 566",
                    address = "Bole Sub-city",
                    note = "Neighborhood regular"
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
