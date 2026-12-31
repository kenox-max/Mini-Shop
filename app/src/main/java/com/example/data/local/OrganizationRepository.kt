package com.example.data.local

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class TransferDraftLine(
    val productId: Long,
    val productNameSnapshot: String,
    val requestedQtyMilli: Long,
    val unitId: String = "piece",
    val unitCostCents: Long = 0L
)

data class BranchComparisonRow(
    val branchKey: String,
    val branchName: String,
    val salesCount: Int,
    val revenueCents: Long,
    val expensesCents: Long,
    val netCents: Long,
    val skuCount: Int,
    val lowStockCount: Int,
    val totalStockMilli: Long
)

data class DepartmentPerformanceRow(
    val departmentKey: String,
    val departmentName: String,
    val branchKey: String,
    val salesCount: Int,
    val revenueCents: Long,
    val expensesCents: Long,
    val revenueSharePercent: Double
)

data class ConsolidatedBusinessSummary(
    val businessId: String,
    val businessName: String,
    val totalSalesCount: Int,
    val totalRevenueCents: Long,
    val totalExpensesCents: Long,
    val totalNetCents: Long,
    val totalBranchSkus: Int,
    val branches: List<BranchComparisonRow>,
    val departments: List<DepartmentPerformanceRow>
)

/**
 * Manages multiple businesses, branch-scoped inventory, inter-branch stock transfers
 * (DRAFT -> DISPATCHED -> PARTIALLY_RECEIVED / RECEIVED / REJECTED), and consolidated
 * branch/department reporting with zero double-counting.
 */
class OrganizationRepository(private val db: MiniShopDatabase) {
    private val orgDao = db.organizationDao()
    private val accessDao = db.accessControlDao()
    private val saleDao = db.saleDao()
    private val expenseDao = db.expenseDao()
    private val auditDao = db.auditLogDao()

    val activeBusinesses: Flow<List<BusinessEntity>> = orgDao.observeActiveBusinesses()

    fun observeBranchInventory(businessId: String): Flow<List<BranchInventoryEntity>> =
        orgDao.observeBranchInventory(businessId)

    fun observeTransfers(businessId: String): Flow<List<StockTransferEntity>> =
        orgDao.observeTransfers(businessId)

    val allTransferItems: Flow<List<StockTransferItemEntity>> = orgDao.observeAllTransferItems()

    suspend fun ensureDefaultBusiness(
        businessId: String,
        name: String,
        shopType: String,
        currency: String,
        ownerUid: String
    ): BusinessEntity {
        val cleanId = businessId.trim().ifBlank { "default_business" }
        val existing = orgDao.getBusinessById(cleanId)
        if (existing != null) return existing
        val now = System.currentTimeMillis()
        val created = BusinessEntity(
            businessId = cleanId,
            name = name.trim().ifBlank { "Fen Shop" },
            shopType = shopType.ifBlank { "general" },
            currency = currency.ifBlank { "ETB" },
            ownerUid = ownerUid,
            isActive = true,
            isDefault = true,
            createdAt = now,
            updatedAt = now
        )
        orgDao.upsertBusiness(created)
        return created
    }

    suspend fun createBusiness(
        name: String,
        shopType: String,
        currency: String,
        ownerUid: String,
        actorRole: String = "OWNER",
        forcedBusinessId: String? = null
    ): Result<BusinessEntity> = runCatching {
        val cleanName = name.trim()
        require(cleanName.length >= 2) { "Business name must be at least 2 characters." }
        val now = System.currentTimeMillis()
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24).ifBlank { "biz" }
        val id = forcedBusinessId?.trim()?.takeIf { it.isNotBlank() } ?: "${slug}_${UUID.randomUUID().toString().take(8)}"
        val entity = BusinessEntity(
            businessId = id,
            name = cleanName,
            shopType = shopType.ifBlank { "general" },
            currency = currency.ifBlank { "ETB" },
            ownerUid = ownerUid,
            isActive = true,
            isDefault = false,
            createdAt = now,
            updatedAt = now
        )
        db.withTransaction {
            orgDao.upsertBusiness(entity)
            auditDao.insert(
                AuditLogEntity(
                    action = "BUSINESS_CREATED",
                    entityType = "BUSINESS",
                    entityId = id,
                    summary = "Created business '$cleanName' ($shopType, $currency)",
                    actorRole = actorRole,
                    actorUid = ownerUid,
                    createdAt = now
                )
            )
        }
        entity
    }

    suspend fun setBranchStock(
        businessId: String,
        branchKey: String,
        productId: Long,
        productName: String,
        qtyMilli: Long,
        lowStockThresholdMilli: Long = 5_000L,
        actorRole: String = "OWNER"
    ): Result<BranchInventoryEntity> = runCatching {
        require(businessId.isNotBlank()) { "Business ID is required." }
        require(branchKey.isNotBlank()) { "Branch is required." }
        require(qtyMilli >= 0L) { "Branch stock cannot be negative." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = orgDao.getBranchProductStock(businessId, branchKey, productId)
            val saved = BranchInventoryEntity(
                id = existing?.id ?: 0L,
                businessId = businessId,
                branchKey = branchKey,
                productId = productId,
                productNameSnapshot = productName.ifBlank { existing?.productNameSnapshot.orEmpty() },
                stockQtyMilli = qtyMilli,
                lowStockThresholdMilli = lowStockThresholdMilli,
                updatedAt = now
            )
            val id = orgDao.upsertBranchInventory(saved)
            auditDao.insert(
                AuditLogEntity(
                    action = "BRANCH_STOCK_SET",
                    entityType = "BRANCH_INVENTORY",
                    entityId = "$branchKey:$productId",
                    summary = "Set $productName stock in $branchKey to ${qtyMilli / 1000.0}",
                    actorRole = actorRole,
                    branchId = branchKey,
                    createdAt = now
                )
            )
            saved.copy(id = if (saved.id > 0L) saved.id else id)
        }
    }

    suspend fun createTransferDraft(
        businessId: String,
        fromBranchKey: String,
        fromBranchName: String,
        toBranchKey: String,
        toBranchName: String,
        items: List<TransferDraftLine>,
        notes: String = "",
        createdBy: String = "OWNER"
    ): Result<StockTransferEntity> = runCatching {
        require(businessId.isNotBlank()) { "Business ID is required." }
        require(fromBranchKey.isNotBlank() && toBranchKey.isNotBlank()) { "Both source and destination branches are required." }
        require(fromBranchKey != toBranchKey) { "Source and destination branches must be different." }
        require(items.isNotEmpty()) { "Add at least one product to transfer." }
        require(items.all { it.requestedQtyMilli > 0L }) { "Transfer quantities must be greater than zero." }

        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
        val code = "TR-$stamp-${UUID.randomUUID().toString().take(4).uppercase()}"

        db.withTransaction {
            val transfer = StockTransferEntity(
                transferCode = code,
                businessId = businessId,
                fromBranchKey = fromBranchKey,
                fromBranchName = fromBranchName.ifBlank { fromBranchKey },
                toBranchKey = toBranchKey,
                toBranchName = toBranchName.ifBlank { toBranchKey },
                status = TransferStatus.DRAFT,
                notes = notes.trim(),
                createdBy = createdBy,
                createdAt = now,
                updatedAt = now
            )
            val transferId = orgDao.insertTransfer(transfer)
            val lineEntities = items.map { line ->
                StockTransferItemEntity(
                    transferId = transferId,
                    productId = line.productId,
                    productNameSnapshot = line.productNameSnapshot,
                    requestedQtyMilli = line.requestedQtyMilli,
                    dispatchedQtyMilli = 0L,
                    receivedQtyMilli = 0L,
                    unitId = line.unitId,
                    unitCostCents = line.unitCostCents
                )
            }
            orgDao.insertTransferItems(lineEntities)
            auditDao.insert(
                AuditLogEntity(
                    action = "TRANSFER_CREATED",
                    entityType = "STOCK_TRANSFER",
                    entityId = code,
                    summary = "Created transfer $code ($fromBranchName -> $toBranchName, ${items.size} items)",
                    actorRole = createdBy,
                    branchId = fromBranchKey,
                    createdAt = now
                )
            )
            transfer.copy(id = transferId)
        }
    }

    /**
     * Same-business inter-branch borrow request. Does not move stock until the owner approves it.
     */
    suspend fun createBorrowRequest(
        businessId: String,
        fromBranchKey: String,
        fromBranchName: String,
        toBranchKey: String,
        toBranchName: String,
        items: List<TransferDraftLine>,
        notes: String = "",
        requestedBy: String = "BRANCH"
    ): Result<StockTransferEntity> = runCatching {
        require(businessId.isNotBlank()) { "Business ID is required." }
        require(fromBranchKey.isNotBlank() && toBranchKey.isNotBlank()) { "Select both lending and borrowing branches." }
        require(fromBranchKey != toBranchKey) { "Borrowing and lending branches must be different." }
        require(items.isNotEmpty()) { "Select at least one product to borrow." }
        require(items.all { it.requestedQtyMilli > 0L }) { "Borrow quantities must be greater than zero." }

        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
        val code = "BR-$stamp-${UUID.randomUUID().toString().take(4).uppercase()}"

        db.withTransaction {
            val request = StockTransferEntity(
                transferCode = code,
                businessId = businessId,
                fromBranchKey = fromBranchKey,
                fromBranchName = fromBranchName.ifBlank { fromBranchKey },
                toBranchKey = toBranchKey,
                toBranchName = toBranchName.ifBlank { toBranchKey },
                status = TransferStatus.REQUESTED,
                notes = notes.trim(),
                createdBy = requestedBy,
                createdAt = now,
                updatedAt = now
            )
            val transferId = orgDao.insertTransfer(request)
            val lineEntities = items.map { line ->
                StockTransferItemEntity(
                    transferId = transferId,
                    productId = line.productId,
                    productNameSnapshot = line.productNameSnapshot,
                    requestedQtyMilli = line.requestedQtyMilli,
                    dispatchedQtyMilli = 0L,
                    receivedQtyMilli = 0L,
                    unitId = line.unitId,
                    unitCostCents = line.unitCostCents
                )
            }
            orgDao.insertTransferItems(lineEntities)
            auditDao.insert(
                AuditLogEntity(
                    action = "BORROW_REQUESTED",
                    entityType = "STOCK_TRANSFER",
                    entityId = code,
                    summary = "$toBranchName requested to borrow ${items.size} item(s) from $fromBranchName",
                    actorRole = requestedBy,
                    branchId = toBranchKey,
                    createdAt = now
                )
            )
            request.copy(id = transferId)
        }
    }

    /**
     * Owner approves a borrow request and atomically transfers stock from lending branch to borrowing branch.
     */
    suspend fun approveBorrowRequest(
        transferId: Long,
        approverRole: String = "OWNER"
    ): Result<StockTransferEntity> = runCatching {
        val now = System.currentTimeMillis()
        val productDao = db.productDao()
        db.withTransaction {
            val transfer = orgDao.getTransferById(transferId)
                ?: throw IllegalArgumentException("Borrow request not found.")
            require(transfer.status == TransferStatus.REQUESTED) {
                "Only pending borrow requests can be approved."
            }
            val items = orgDao.getItemsForTransfer(transferId)
            require(items.isNotEmpty()) { "Borrow request has no items." }

            val allBranches = accessDao.getAllBranches().sortedBy { it.createdAt }
            val mainBranchKey = allBranches.firstOrNull()?.branchKey.orEmpty()

            for (item in items) {
                var src = orgDao.getBranchProductStock(transfer.businessId, transfer.fromBranchKey, item.productId)
                if (src == null && transfer.fromBranchKey == mainBranchKey) {
                    val product = productDao.getById(item.productId)
                    if (product != null) {
                        src = BranchInventoryEntity(
                            businessId = transfer.businessId,
                            branchKey = transfer.fromBranchKey,
                            productId = item.productId,
                            productNameSnapshot = item.productNameSnapshot,
                            stockQtyMilli = product.stockQtyMilli,
                            lowStockThresholdMilli = product.lowStockThreshold.toLong() * 1000L,
                            updatedAt = now
                        )
                    }
                }
                val available = src?.stockQtyMilli ?: 0L
                require(available >= item.requestedQtyMilli) {
                    "Not enough stock in ${transfer.fromBranchName} for ${item.productNameSnapshot} (have ${available / 1000.0}, need ${item.requestedQtyMilli / 1000.0})."
                }
                orgDao.upsertBranchInventory(
                    src!!.copy(
                        stockQtyMilli = available - item.requestedQtyMilli,
                        updatedAt = now
                    )
                )
                val dest = orgDao.getBranchProductStock(transfer.businessId, transfer.toBranchKey, item.productId)
                orgDao.upsertBranchInventory(
                    BranchInventoryEntity(
                        id = dest?.id ?: 0L,
                        businessId = transfer.businessId,
                        branchKey = transfer.toBranchKey,
                        productId = item.productId,
                        productNameSnapshot = item.productNameSnapshot,
                        stockQtyMilli = (dest?.stockQtyMilli ?: 0L) + item.requestedQtyMilli,
                        lowStockThresholdMilli = dest?.lowStockThresholdMilli ?: 5_000L,
                        updatedAt = now
                    )
                )
                orgDao.updateTransferItem(
                    item.copy(
                        dispatchedQtyMilli = item.requestedQtyMilli,
                        receivedQtyMilli = item.requestedQtyMilli
                    )
                )
            }

            val updated = transfer.copy(
                status = TransferStatus.RECEIVED,
                dispatchedBy = approverRole,
                receivedBy = approverRole,
                dispatchedAt = now,
                receivedAt = now,
                updatedAt = now
            )
            orgDao.updateTransfer(updated)
            auditDao.insert(
                AuditLogEntity(
                    action = "BORROW_APPROVED",
                    entityType = "STOCK_TRANSFER",
                    entityId = transfer.transferCode,
                    summary = "Owner approved borrow ${transfer.transferCode}: ${transfer.fromBranchName} -> ${transfer.toBranchName}",
                    actorRole = approverRole,
                    branchId = transfer.toBranchKey,
                    createdAt = now
                )
            )
            updated
        }
    }

    suspend fun dispatchTransfer(transferId: Long, actorRole: String = "OWNER"): Result<StockTransferEntity> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val transfer = orgDao.getTransferById(transferId)
                ?: throw IllegalArgumentException("Transfer not found.")
            require(transfer.status == TransferStatus.DRAFT) { "Only DRAFT transfers can be dispatched." }
            val items = orgDao.getItemsForTransfer(transferId)
            require(items.isNotEmpty()) { "Transfer has no line items." }

            for (item in items) {
                val src = orgDao.getBranchProductStock(transfer.businessId, transfer.fromBranchKey, item.productId)
                val available = src?.stockQtyMilli ?: 0L
                require(available >= item.requestedQtyMilli) {
                    "Insufficient stock in ${transfer.fromBranchName} for ${item.productNameSnapshot} (have ${available / 1000.0}, need ${item.requestedQtyMilli / 1000.0})."
                }
                orgDao.upsertBranchInventory(
                    src!!.copy(
                        stockQtyMilli = available - item.requestedQtyMilli,
                        updatedAt = now
                    )
                )
                orgDao.updateTransferItem(item.copy(dispatchedQtyMilli = item.requestedQtyMilli))
            }

            val updated = transfer.copy(
                status = TransferStatus.DISPATCHED,
                dispatchedBy = actorRole,
                dispatchedAt = now,
                updatedAt = now
            )
            orgDao.updateTransfer(updated)
            auditDao.insert(
                AuditLogEntity(
                    action = "TRANSFER_DISPATCHED",
                    entityType = "STOCK_TRANSFER",
                    entityId = transfer.transferCode,
                    summary = "Dispatched ${transfer.transferCode} from ${transfer.fromBranchName} to ${transfer.toBranchName}",
                    actorRole = actorRole,
                    branchId = transfer.fromBranchKey,
                    createdAt = now
                )
            )
            updated
        }
    }

    /**
     * Supports partial and full receipts without ever double-crediting previously received quantities.
     */
    suspend fun receiveTransfer(
        transferId: Long,
        receiveDeltaMilliByItemId: Map<Long, Long>,
        actorRole: String = "OWNER"
    ): Result<StockTransferEntity> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val transfer = orgDao.getTransferById(transferId)
                ?: throw IllegalArgumentException("Transfer not found.")
            require(transfer.status == TransferStatus.DISPATCHED || transfer.status == TransferStatus.PARTIALLY_RECEIVED) {
                "Only DISPATCHED or PARTIALLY_RECEIVED transfers can be received."
            }
            val items = orgDao.getItemsForTransfer(transferId)
            var totalNewReceived = 0L
            var allComplete = true

            for (item in items) {
                val delta = receiveDeltaMilliByItemId[item.id] ?: 0L
                require(delta >= 0L) { "Received quantity cannot be negative." }
                val remaining = (item.dispatchedQtyMilli - item.receivedQtyMilli).coerceAtLeast(0L)
                require(delta <= remaining) {
                    "Cannot receive more than remaining dispatched qty for ${item.productNameSnapshot}."
                }
                if (delta > 0L) {
                    val dest = orgDao.getBranchProductStock(transfer.businessId, transfer.toBranchKey, item.productId)
                    orgDao.upsertBranchInventory(
                        BranchInventoryEntity(
                            id = dest?.id ?: 0L,
                            businessId = transfer.businessId,
                            branchKey = transfer.toBranchKey,
                            productId = item.productId,
                            productNameSnapshot = item.productNameSnapshot,
                            stockQtyMilli = (dest?.stockQtyMilli ?: 0L) + delta,
                            lowStockThresholdMilli = dest?.lowStockThresholdMilli ?: 5_000L,
                            updatedAt = now
                        )
                    )
                    orgDao.updateTransferItem(item.copy(receivedQtyMilli = item.receivedQtyMilli + delta))
                    totalNewReceived += delta
                }
                val afterReceived = item.receivedQtyMilli + delta
                if (afterReceived < item.dispatchedQtyMilli) {
                    allComplete = false
                }
            }
            require(totalNewReceived > 0L) { "Enter at least one positive quantity to receive." }

            val newStatus = if (allComplete) TransferStatus.RECEIVED else TransferStatus.PARTIALLY_RECEIVED
            val updated = transfer.copy(
                status = newStatus,
                receivedBy = actorRole,
                receivedAt = if (allComplete) now else transfer.receivedAt,
                updatedAt = now
            )
            orgDao.updateTransfer(updated)
            auditDao.insert(
                AuditLogEntity(
                    action = if (allComplete) "TRANSFER_RECEIVED" else "TRANSFER_PARTIALLY_RECEIVED",
                    entityType = "STOCK_TRANSFER",
                    entityId = transfer.transferCode,
                    summary = "Received stock for ${transfer.transferCode} at ${transfer.toBranchName} ($newStatus)",
                    actorRole = actorRole,
                    branchId = transfer.toBranchKey,
                    createdAt = now
                )
            )
            updated
        }
    }

    suspend fun rejectTransfer(
        transferId: Long,
        reason: String,
        actorRole: String = "OWNER"
    ): Result<StockTransferEntity> = runCatching {
        val cleanReason = reason.trim()
        require(cleanReason.isNotBlank()) { "Please enter a rejection reason." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val transfer = orgDao.getTransferById(transferId)
                ?: throw IllegalArgumentException("Transfer not found.")
            require(
                transfer.status == TransferStatus.DRAFT ||
                    transfer.status == TransferStatus.REQUESTED ||
                    transfer.status == TransferStatus.DISPATCHED ||
                    transfer.status == TransferStatus.PARTIALLY_RECEIVED
            ) { "Completed or rejected transfers cannot be rejected again." }

            // Return any unreceived dispatched stock back to source branch atomically
            if (transfer.status == TransferStatus.DISPATCHED || transfer.status == TransferStatus.PARTIALLY_RECEIVED) {
                val items = orgDao.getItemsForTransfer(transferId)
                for (item in items) {
                    val unreceived = (item.dispatchedQtyMilli - item.receivedQtyMilli).coerceAtLeast(0L)
                    if (unreceived > 0L) {
                        val src = orgDao.getBranchProductStock(transfer.businessId, transfer.fromBranchKey, item.productId)
                        orgDao.upsertBranchInventory(
                            BranchInventoryEntity(
                                id = src?.id ?: 0L,
                                businessId = transfer.businessId,
                                branchKey = transfer.fromBranchKey,
                                productId = item.productId,
                                productNameSnapshot = item.productNameSnapshot,
                                stockQtyMilli = (src?.stockQtyMilli ?: 0L) + unreceived,
                                lowStockThresholdMilli = src?.lowStockThresholdMilli ?: 5_000L,
                                updatedAt = now
                            )
                        )
                    }
                }
            }

            val updated = transfer.copy(
                status = TransferStatus.REJECTED,
                rejectionReason = cleanReason,
                updatedAt = now
            )
            orgDao.updateTransfer(updated)
            auditDao.insert(
                AuditLogEntity(
                    action = "TRANSFER_REJECTED",
                    entityType = "STOCK_TRANSFER",
                    entityId = transfer.transferCode,
                    summary = "Rejected ${transfer.transferCode}: $cleanReason",
                    actorRole = actorRole,
                    branchId = transfer.toBranchKey,
                    createdAt = now
                )
            )
            updated
        }
    }

    /**
     * Computes consolidated, non-double-counting metrics across branches & departments for ONE business.
     * Rows with blank businessId belong to the default business for seamless legacy compatibility.
     */
    suspend fun computeConsolidatedSummary(businessId: String): ConsolidatedBusinessSummary {
        val business = orgDao.getBusinessById(businessId)
        val isDefaultBiz = business?.isDefault == true
        fun belongsToBusiness(rowBizId: String): Boolean =
            rowBizId == businessId || (isDefaultBiz && rowBizId.isBlank())

        val allCompletedSales = saleDao.getAllSales().filter { it.status == "COMPLETED" && belongsToBusiness(it.businessId) }
        val allExpenses = expenseDao.getAll().filter { belongsToBusiness(it.businessId) }
        val allBranches = accessDao.getAllBranches()
        val allDepartments = accessDao.getAllDepartments()
        val branchInv = orgDao.getAllBranchInventory().filter { it.businessId == businessId }

        // Consolidated totals summed directly from unique business records (NEVER summed across overlapping branch+dept views)
        val totalSalesCount = allCompletedSales.size
        val totalRevenueCents = allCompletedSales.sumOf { it.totalCents }
        val totalExpensesCents = allExpenses.sumOf { it.amountCents }

        val salesByBranch = allCompletedSales.groupBy { it.branchId.ifBlank { "unassigned" } }
        val expByBranch = allExpenses.groupBy { it.branchId.ifBlank { "unassigned" } }
        val invByBranch = branchInv.groupBy { it.branchKey }

        val branchKeys = (allBranches.map { it.branchKey } + salesByBranch.keys + expByBranch.keys + invByBranch.keys)
            .distinct()
            .sorted()

        val branchRows = branchKeys.map { key ->
            val bName = allBranches.firstOrNull { it.branchKey == key }?.name
                ?: if (key == "unassigned") "Main / Unassigned" else key
            val bSales = salesByBranch[key].orEmpty()
            val bRev = bSales.sumOf { it.totalCents }
            val bExp = expByBranch[key].orEmpty().sumOf { it.amountCents }
            val bInv = invByBranch[key].orEmpty()
            BranchComparisonRow(
                branchKey = key,
                branchName = bName,
                salesCount = bSales.size,
                revenueCents = bRev,
                expensesCents = bExp,
                netCents = bRev - bExp,
                skuCount = bInv.size,
                lowStockCount = bInv.count { it.stockQtyMilli <= it.lowStockThresholdMilli },
                totalStockMilli = bInv.sumOf { it.stockQtyMilli }
            )
        }

        val salesByDept = allCompletedSales.groupBy { it.departmentId.ifBlank { "unassigned" } }
        val expByDept = allExpenses.groupBy { it.departmentId.ifBlank { "unassigned" } }
        val deptKeys = (allDepartments.map { it.departmentKey } + salesByDept.keys + expByDept.keys)
            .distinct()
            .sorted()

        val deptRows = deptKeys.map { key ->
            val dept = allDepartments.firstOrNull { it.departmentKey == key }
            val dSales = salesByDept[key].orEmpty()
            val dRev = dSales.sumOf { it.totalCents }
            val dExp = expByDept[key].orEmpty().sumOf { it.amountCents }
            val share = if (totalRevenueCents > 0L) (dRev * 100.0) / totalRevenueCents else 0.0
            DepartmentPerformanceRow(
                departmentKey = key,
                departmentName = dept?.name ?: if (key == "unassigned") "General / Unassigned" else key,
                branchKey = dept?.branchKey.orEmpty(),
                salesCount = dSales.size,
                revenueCents = dRev,
                expensesCents = dExp,
                revenueSharePercent = share
            )
        }

        return ConsolidatedBusinessSummary(
            businessId = businessId,
            businessName = business?.name ?: "Fen Shop",
            totalSalesCount = totalSalesCount,
            totalRevenueCents = totalRevenueCents,
            totalExpensesCents = totalExpensesCents,
            totalNetCents = totalRevenueCents - totalExpensesCents,
            totalBranchSkus = branchInv.size,
            branches = branchRows,
            departments = deptRows
        )
    }
}
