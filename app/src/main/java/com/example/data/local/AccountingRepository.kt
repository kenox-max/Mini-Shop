package com.example.data.local

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class JournalLineInput(
    val accountCode: String,
    val debitCents: Long = 0L,
    val creditCents: Long = 0L,
    val memo: String = ""
)

data class TrialBalanceLine(
    val accountCode: String,
    val accountName: String,
    val accountType: String,
    val debitBalanceCents: Long,
    val creditBalanceCents: Long
)

data class TrialBalanceReport(
    val asOfMs: Long,
    val lines: List<TrialBalanceLine>,
    val totalDebitsCents: Long,
    val totalCreditsCents: Long
) {
    val isBalanced: Boolean get() = totalDebitsCents == totalCreditsCents
}

data class BalanceSheetLine(
    val accountCode: String,
    val accountName: String,
    val balanceCents: Long
)

data class BalanceSheetReport(
    val asOfMs: Long,
    val assets: List<BalanceSheetLine>,
    val liabilities: List<BalanceSheetLine>,
    val equity: List<BalanceSheetLine>,
    val retainedNetIncomeCents: Long,
    val totalAssetsCents: Long,
    val totalLiabilitiesCents: Long,
    val totalEquityWithIncomeCents: Long
) {
    val isBalanced: Boolean get() = totalAssetsCents == (totalLiabilitiesCents + totalEquityWithIncomeCents)
}

data class CashFlowReport(
    val startMs: Long,
    val endMs: Long,
    val cashInflowCents: Long,
    val cashOutflowCents: Long,
    val netCashChangeCents: Long
)

data class PosReconciliationReport(
    val businessId: String,
    val posNetRevenueCents: Long,
    val ledgerNetRevenueCents: Long,
    val posCogsCents: Long,
    val ledgerCogsCents: Long,
    val posExpensesCents: Long,
    val ledgerExpensesCents: Long,
    val entriesSyncedCount: Int
) {
    val isReconciled: Boolean
        get() = posNetRevenueCents == ledgerNetRevenueCents &&
            posCogsCents == ledgerCogsCents &&
            posExpensesCents == ledgerExpensesCents
}

/**
 * Fast, double-entry accounting engine backed by SQLite composite indexes and integer cents.
 * Preserves existing POS calculations and reconciles against them cent-for-cent.
 */
class AccountingRepository(private val db: MiniShopDatabase) {
    private val accDao = db.accountingDao()
    private val saleDao = db.saleDao()
    private val expenseDao = db.expenseDao()
    private val auditDao = db.auditLogDao()

    companion object {
        val DEFAULT_CHART_OF_ACCOUNTS = listOf(
            AccountEntity(StandardAccounts.CASH_AND_BANK, "Cash & Bank", AccountType.ASSET, NormalBalance.DEBIT, isSystemAccount = true, description = "Cash drawer, bank transfers, and mobile money"),
            AccountEntity(StandardAccounts.ACCOUNTS_RECEIVABLE, "Accounts Receivable", AccountType.ASSET, NormalBalance.DEBIT, isSystemAccount = true, description = "Customer credit balances owed"),
            AccountEntity(StandardAccounts.INVENTORY, "Inventory", AccountType.ASSET, NormalBalance.DEBIT, isSystemAccount = true, description = "Merchandise stock on hand at cost"),
            AccountEntity(StandardAccounts.ACCOUNTS_PAYABLE, "Accounts Payable", AccountType.LIABILITY, NormalBalance.CREDIT, isSystemAccount = true, description = "Balances owed to suppliers"),
            AccountEntity(StandardAccounts.TAX_PAYABLE, "Tax Payable", AccountType.LIABILITY, NormalBalance.CREDIT, isSystemAccount = true, description = "Collected sales tax owed"),
            AccountEntity(StandardAccounts.OWNERS_EQUITY, "Owner's Equity", AccountType.EQUITY, NormalBalance.CREDIT, isSystemAccount = true, description = "Capital and retained earnings"),
            AccountEntity(StandardAccounts.SALES_REVENUE, "Sales Revenue", AccountType.REVENUE, NormalBalance.CREDIT, isSystemAccount = true, description = "Gross sales revenue"),
            AccountEntity(StandardAccounts.SALES_RETURNS_DISCOUNTS, "Sales Returns & Discounts", AccountType.REVENUE, NormalBalance.DEBIT, isSystemAccount = true, description = "Contra-revenue for discounts and refunds"),
            AccountEntity(StandardAccounts.COST_OF_GOODS_SOLD, "Cost of Goods Sold", AccountType.EXPENSE, NormalBalance.DEBIT, isSystemAccount = true, description = "FIFO/weighted cost of items sold"),
            AccountEntity(StandardAccounts.OPERATING_EXPENSES, "Operating Expenses", AccountType.EXPENSE, NormalBalance.DEBIT, isSystemAccount = true, description = "Rent, salaries, utilities, and daily expenses")
        )

        fun periodKeyFor(epochMs: Long): String =
            SimpleDateFormat("yyyy-MM", Locale.US).format(Date(epochMs))

        fun scopedPeriodKey(businessId: String, periodKey: String): String =
            "${businessId.ifBlank { "default" }}:$periodKey"
    }

    val accounts: Flow<List<AccountEntity>> = accDao.observeAccounts()

    fun observeRecentEntries(businessId: String, limit: Int = 100): Flow<List<JournalEntryEntity>> =
        accDao.observeRecentEntries(businessId, limit)

    fun observePeriods(businessId: String): Flow<List<AccountingPeriodEntity>> =
        accDao.observePeriods(businessId)

    suspend fun ensureDefaultAccountsSeeded() {
        val existing = accDao.getAllAccounts()
        if (existing.isEmpty()) {
            accDao.upsertAccounts(DEFAULT_CHART_OF_ACCOUNTS)
        }
    }

    suspend fun postJournalEntry(
        businessId: String,
        entryDateMs: Long,
        description: String,
        lines: List<JournalLineInput>,
        sourceType: String = JournalSourceType.MANUAL,
        sourceId: String = "manual_${UUID.randomUUID()}",
        branchId: String = "",
        departmentId: String = "",
        reversalOfEntryId: Long? = null,
        actorRole: String = "OWNER"
    ): Result<JournalEntryEntity> = runCatching {
        ensureDefaultAccountsSeeded()
        require(description.isNotBlank()) { "Journal entry description is required." }
        require(lines.size >= 2) { "Double-entry requires at least 2 lines." }
        var totalDebits = 0L
        var totalCredits = 0L
        for (line in lines) {
            require(line.debitCents >= 0L && line.creditCents >= 0L) { "Line amounts cannot be negative." }
            require(!(line.debitCents > 0L && line.creditCents > 0L)) { "A line cannot have both debit and credit." }
            require(line.debitCents > 0L || line.creditCents > 0L) { "Each line must have a positive debit or credit." }
            totalDebits += line.debitCents
            totalCredits += line.creditCents
        }
        require(totalDebits == totalCredits && totalDebits > 0L) {
            "Unbalanced entry: debits ($totalDebits) must equal credits ($totalCredits)."
        }

        val period = periodKeyFor(entryDateMs)
        val periodDocKey = scopedPeriodKey(businessId, period)

        db.withTransaction {
            val periodRecord = accDao.getPeriod(periodDocKey)
            require(periodRecord?.status != PeriodStatus.CLOSED) {
                "Accounting period $period is CLOSED. Reopen it before posting."
            }
            val now = System.currentTimeMillis()
            val entryNo = "JE-${period.replace("-", "")}-${UUID.randomUUID().toString().take(6).uppercase()}"
            val entry = JournalEntryEntity(
                entryNumber = entryNo,
                businessId = businessId,
                branchId = branchId,
                departmentId = departmentId,
                entryDateMs = entryDateMs,
                periodKey = period,
                description = description.trim(),
                sourceType = sourceType,
                sourceId = sourceId,
                status = JournalStatus.POSTED,
                reversalOfEntryId = reversalOfEntryId,
                createdBy = actorRole,
                createdAt = now
            )
            val entryId = accDao.insertEntry(entry)
            val lineEntities = lines.map { line ->
                JournalLineEntity(
                    entryId = entryId,
                    accountCode = line.accountCode,
                    debitCents = line.debitCents,
                    creditCents = line.creditCents,
                    memo = line.memo.trim()
                )
            }
            accDao.insertLines(lineEntities)
            if (periodRecord == null) {
                accDao.upsertPeriod(
                    AccountingPeriodEntity(
                        periodKey = periodDocKey,
                        businessId = businessId,
                        status = PeriodStatus.OPEN
                    )
                )
            }
            entry.copy(id = entryId)
        }
    }

    suspend fun reverseEntry(
        entryId: Long,
        reason: String,
        actorRole: String = "OWNER"
    ): Result<JournalEntryEntity> = runCatching {
        val cleanReason = reason.trim()
        require(cleanReason.isNotBlank()) { "Reversal reason is required." }
        db.withTransaction {
            val original = accDao.getEntryById(entryId)
                ?: throw IllegalArgumentException("Journal entry not found.")
            require(original.status == JournalStatus.POSTED) {
                "Entry ${original.entryNumber} is already reversed."
            }
            val lines = accDao.getLinesForEntry(entryId)
            val reversedLines = lines.map { line ->
                JournalLineInput(
                    accountCode = line.accountCode,
                    debitCents = line.creditCents,
                    creditCents = line.debitCents,
                    memo = "Reversal of ${original.entryNumber}: ${line.memo}"
                )
            }
            val now = System.currentTimeMillis()
            val period = periodKeyFor(now)
            val periodDocKey = scopedPeriodKey(original.businessId, period)
            require(accDao.getPeriod(periodDocKey)?.status != PeriodStatus.CLOSED) {
                "Current period $period is CLOSED. Reopen it before reversing."
            }

            val revEntry = JournalEntryEntity(
                entryNumber = "REV-${period.replace("-", "")}-${UUID.randomUUID().toString().take(6).uppercase()}",
                businessId = original.businessId,
                branchId = original.branchId,
                departmentId = original.departmentId,
                entryDateMs = now,
                periodKey = period,
                description = "Reversal of ${original.entryNumber}: $cleanReason",
                sourceType = JournalSourceType.REVERSAL,
                sourceId = "rev_${original.id}",
                status = JournalStatus.POSTED,
                reversalOfEntryId = original.id,
                createdBy = actorRole,
                createdAt = now
            )
            val revId = accDao.insertEntry(revEntry)
            accDao.insertLines(
                reversedLines.map { l ->
                    JournalLineEntity(entryId = revId, accountCode = l.accountCode, debitCents = l.debitCents, creditCents = l.creditCents, memo = l.memo)
                }
            )
            accDao.updateEntryStatus(original.id, JournalStatus.REVERSED)
            auditDao.insert(
                AuditLogEntity(
                    action = "JOURNAL_REVERSED",
                    entityType = "JOURNAL_ENTRY",
                    entityId = original.entryNumber,
                    summary = "Reversed ${original.entryNumber} -> ${revEntry.entryNumber}: $cleanReason",
                    actorRole = actorRole,
                    createdAt = now
                )
            )
            revEntry.copy(id = revId)
        }
    }

    suspend fun closePeriod(businessId: String, periodKey: String, notes: String = "", actorRole: String = "OWNER"): Result<Unit> = runCatching {
        val docKey = scopedPeriodKey(businessId, periodKey)
        val now = System.currentTimeMillis()
        accDao.upsertPeriod(
            AccountingPeriodEntity(
                periodKey = docKey,
                businessId = businessId,
                status = PeriodStatus.CLOSED,
                closedAt = now,
                closedBy = actorRole,
                notes = notes.trim()
            )
        )
        auditDao.insert(
            AuditLogEntity(
                action = "PERIOD_CLOSED",
                entityType = "ACCOUNTING_PERIOD",
                entityId = periodKey,
                summary = "Closed accounting period $periodKey",
                actorRole = actorRole,
                createdAt = now
            )
        )
    }

    suspend fun reopenPeriod(businessId: String, periodKey: String, reason: String, actorRole: String = "OWNER"): Result<Unit> = runCatching {
        require(reason.isNotBlank()) { "Reason required to reopen a closed period." }
        val docKey = scopedPeriodKey(businessId, periodKey)
        val now = System.currentTimeMillis()
        accDao.upsertPeriod(
            AccountingPeriodEntity(
                periodKey = docKey,
                businessId = businessId,
                status = PeriodStatus.OPEN,
                closedAt = null,
                closedBy = "",
                notes = "Reopened by $actorRole: ${reason.trim()}"
            )
        )
        auditDao.insert(
            AuditLogEntity(
                action = "PERIOD_REOPENED",
                entityType = "ACCOUNTING_PERIOD",
                entityId = periodKey,
                summary = "Reopened accounting period $periodKey: ${reason.trim()}",
                actorRole = actorRole,
                createdAt = now
            )
        )
    }

    /**
     * Batch-idempotently syncs existing POS sales, refunds, and expenses into the double-entry ledger.
     * Pre-fetches already-posted sourceIds in 3 fast indexed queries (zero N+1 checks).
     */
    suspend fun syncFromPosTransactions(businessId: String, isDefaultBusiness: Boolean = true): Int {
        ensureDefaultAccountsSeeded()
        fun belongs(rowBizId: String): Boolean = rowBizId == businessId || (isDefaultBusiness && rowBizId.isBlank())

        val postedSales = accDao.getPostedSourceIds(businessId, JournalSourceType.SALE).toHashSet()
        val postedRefunds = accDao.getPostedSourceIds(businessId, JournalSourceType.REFUND).toHashSet()
        val postedExpenses = accDao.getPostedSourceIds(businessId, JournalSourceType.EXPENSE).toHashSet()

        val allSales = saleDao.getAllSales().filter { belongs(it.businessId) }
        val allExpenses = expenseDao.getAll().filter { belongs(it.businessId) }

        var inserted = 0
        db.withTransaction {
            val allLinesToInsert = mutableListOf<JournalLineEntity>()

            for (sale in allSales) {
                val srcId = sale.idempotencyKey.ifBlank { sale.id.toString() }
                if (srcId !in postedSales && (sale.status == "COMPLETED" || sale.status == "REFUNDED")) {
                    val paid = sale.paidCents.coerceIn(0L, sale.totalCents)
                    val ar = (sale.totalCents - paid).coerceAtLeast(0L)
                    val grossRevenue = (sale.subtotalCents).coerceAtLeast(0L)
                    val discounts = sale.discountCents.coerceAtLeast(0L)
                    val tax = sale.taxCents.coerceAtLeast(0L)

                    val draftLines = mutableListOf<JournalLineInput>()
                    if (paid > 0L) draftLines.add(JournalLineInput(StandardAccounts.CASH_AND_BANK, debitCents = paid, memo = sale.paymentMethod))
                    if (ar > 0L) draftLines.add(JournalLineInput(StandardAccounts.ACCOUNTS_RECEIVABLE, debitCents = ar, memo = "Credit sale"))
                    if (discounts > 0L) draftLines.add(JournalLineInput(StandardAccounts.SALES_RETURNS_DISCOUNTS, debitCents = discounts, memo = "Discount"))
                    if (grossRevenue > 0L) draftLines.add(JournalLineInput(StandardAccounts.SALES_REVENUE, creditCents = grossRevenue, memo = sale.receiptNumber))
                    if (tax > 0L) draftLines.add(JournalLineInput(StandardAccounts.TAX_PAYABLE, creditCents = tax, memo = "Sales tax"))
                    if (sale.totalCostCents > 0L) {
                        draftLines.add(JournalLineInput(StandardAccounts.COST_OF_GOODS_SOLD, debitCents = sale.totalCostCents, memo = "COGS"))
                        draftLines.add(JournalLineInput(StandardAccounts.INVENTORY, creditCents = sale.totalCostCents, memo = "Inventory out"))
                    }

                    val debSum = draftLines.sumOf { it.debitCents }
                    val credSum = draftLines.sumOf { it.creditCents }
                    if (draftLines.size >= 2 && debSum == credSum && debSum > 0L) {
                        val period = periodKeyFor(sale.createdAt)
                        val entryId = accDao.insertEntry(
                            JournalEntryEntity(
                                entryNumber = "SALE-${sale.receiptNumber.take(16)}-${sale.id}",
                                businessId = businessId,
                                branchId = sale.branchId,
                                departmentId = sale.departmentId,
                                entryDateMs = sale.createdAt,
                                periodKey = period,
                                description = "POS Sale ${sale.receiptNumber}",
                                sourceType = JournalSourceType.SALE,
                                sourceId = srcId,
                                createdBy = sale.cashierName
                            )
                        )
                        draftLines.forEach { l ->
                            allLinesToInsert.add(JournalLineEntity(entryId = entryId, accountCode = l.accountCode, debitCents = l.debitCents, creditCents = l.creditCents, memo = l.memo))
                        }
                        inserted++
                    }
                }

                if (sale.status == "REFUNDED" && srcId !in postedRefunds) {
                    val refundAt = sale.refundedAt ?: sale.createdAt
                    val paid = sale.paidCents.coerceIn(0L, sale.totalCents)
                    val ar = (sale.totalCents - paid).coerceAtLeast(0L)
                    val netSaleNoTax = (sale.totalCents - sale.taxCents).coerceAtLeast(0L)
                    val revLines = mutableListOf<JournalLineInput>()
                    if (netSaleNoTax > 0L) revLines.add(JournalLineInput(StandardAccounts.SALES_RETURNS_DISCOUNTS, debitCents = netSaleNoTax, memo = "Refund ${sale.receiptNumber}"))
                    if (sale.taxCents > 0L) revLines.add(JournalLineInput(StandardAccounts.TAX_PAYABLE, debitCents = sale.taxCents, memo = "Tax reversal"))
                    if (paid > 0L) revLines.add(JournalLineInput(StandardAccounts.CASH_AND_BANK, creditCents = paid, memo = "Refund outflow"))
                    if (ar > 0L) revLines.add(JournalLineInput(StandardAccounts.ACCOUNTS_RECEIVABLE, creditCents = ar, memo = "AR reversal"))
                    if (sale.totalCostCents > 0L) {
                        revLines.add(JournalLineInput(StandardAccounts.INVENTORY, debitCents = sale.totalCostCents, memo = "Restocked"))
                        revLines.add(JournalLineInput(StandardAccounts.COST_OF_GOODS_SOLD, creditCents = sale.totalCostCents, memo = "COGS reversal"))
                    }
                    val debSum = revLines.sumOf { it.debitCents }
                    val credSum = revLines.sumOf { it.creditCents }
                    if (revLines.size >= 2 && debSum == credSum && debSum > 0L) {
                        val period = periodKeyFor(refundAt)
                        val entryId = accDao.insertEntry(
                            JournalEntryEntity(
                                entryNumber = "REF-${sale.receiptNumber.take(16)}-${sale.id}",
                                businessId = businessId,
                                branchId = sale.branchId,
                                departmentId = sale.departmentId,
                                entryDateMs = refundAt,
                                periodKey = period,
                                description = "POS Refund ${sale.receiptNumber}: ${sale.refundReason}",
                                sourceType = JournalSourceType.REFUND,
                                sourceId = srcId,
                                createdBy = sale.cashierName
                            )
                        )
                        revLines.forEach { l ->
                            allLinesToInsert.add(JournalLineEntity(entryId = entryId, accountCode = l.accountCode, debitCents = l.debitCents, creditCents = l.creditCents, memo = l.memo))
                        }
                        inserted++
                    }
                }
            }

            for (exp in allExpenses) {
                val srcId = exp.id.toString()
                if (srcId !in postedExpenses && exp.amountCents > 0L) {
                    val period = periodKeyFor(exp.incurredAt)
                    val entryId = accDao.insertEntry(
                        JournalEntryEntity(
                            entryNumber = "EXP-${exp.id}",
                            businessId = businessId,
                            branchId = exp.branchId,
                            departmentId = exp.departmentId,
                            entryDateMs = exp.incurredAt,
                            periodKey = period,
                            description = "${exp.category}: ${exp.description}",
                            sourceType = JournalSourceType.EXPENSE,
                            sourceId = srcId,
                            createdBy = "OWNER"
                        )
                    )
                    allLinesToInsert.add(JournalLineEntity(entryId = entryId, accountCode = StandardAccounts.OPERATING_EXPENSES, debitCents = exp.amountCents, memo = exp.category))
                    allLinesToInsert.add(JournalLineEntity(entryId = entryId, accountCode = StandardAccounts.CASH_AND_BANK, creditCents = exp.amountCents, memo = exp.paymentMethod))
                    inserted++
                }
            }

            if (allLinesToInsert.isNotEmpty()) {
                accDao.insertLines(allLinesToInsert)
            }
        }
        return inserted
    }

    suspend fun computeTrialBalance(businessId: String, asOfMs: Long = Long.MAX_VALUE): TrialBalanceReport {
        ensureDefaultAccountsSeeded()
        val accountsByCode = accDao.getAllAccounts().associateBy { it.accountCode }
        val aggs = accDao.getAccountBalanceAggregates(businessId, asOfMs)

        var totalDr = 0L
        var totalCr = 0L
        val lines = aggs.map { row ->
            val acc = accountsByCode[row.accountCode]
            val net = row.totalDebitCents - row.totalCreditCents
            val drBal = if (net > 0L) net else 0L
            val crBal = if (net < 0L) -net else 0L
            totalDr += drBal
            totalCr += crBal
            TrialBalanceLine(
                accountCode = row.accountCode,
                accountName = acc?.name ?: row.accountCode,
                accountType = acc?.accountType ?: AccountType.ASSET,
                debitBalanceCents = drBal,
                creditBalanceCents = crBal
            )
        }
        return TrialBalanceReport(asOfMs, lines, totalDr, totalCr)
    }

    suspend fun computeBalanceSheet(businessId: String, asOfMs: Long = Long.MAX_VALUE): BalanceSheetReport {
        ensureDefaultAccountsSeeded()
        val accountsByCode = accDao.getAllAccounts().associateBy { it.accountCode }
        val aggs = accDao.getAccountBalanceAggregates(businessId, asOfMs)

        val assets = mutableListOf<BalanceSheetLine>()
        val liabilities = mutableListOf<BalanceSheetLine>()
        val equity = mutableListOf<BalanceSheetLine>()
        var revenueNetCredit = 0L
        var expenseNetDebit = 0L

        for (row in aggs) {
            val acc = accountsByCode[row.accountCode] ?: continue
            when (acc.accountType) {
                AccountType.ASSET -> {
                    val bal = row.totalDebitCents - row.totalCreditCents
                    if (bal != 0L) assets.add(BalanceSheetLine(acc.accountCode, acc.name, bal))
                }
                AccountType.LIABILITY -> {
                    val bal = row.totalCreditCents - row.totalDebitCents
                    if (bal != 0L) liabilities.add(BalanceSheetLine(acc.accountCode, acc.name, bal))
                }
                AccountType.EQUITY -> {
                    val bal = row.totalCreditCents - row.totalDebitCents
                    if (bal != 0L) equity.add(BalanceSheetLine(acc.accountCode, acc.name, bal))
                }
                AccountType.REVENUE -> revenueNetCredit += (row.totalCreditCents - row.totalDebitCents)
                AccountType.EXPENSE -> expenseNetDebit += (row.totalDebitCents - row.totalCreditCents)
            }
        }
        val netIncome = revenueNetCredit - expenseNetDebit
        val totalAssets = assets.sumOf { it.balanceCents }
        val totalLiab = liabilities.sumOf { it.balanceCents }
        val totalEqWithIncome = equity.sumOf { it.balanceCents } + netIncome

        return BalanceSheetReport(
            asOfMs = asOfMs,
            assets = assets,
            liabilities = liabilities,
            equity = equity,
            retainedNetIncomeCents = netIncome,
            totalAssetsCents = totalAssets,
            totalLiabilitiesCents = totalLiab,
            totalEquityWithIncomeCents = totalEqWithIncome
        )
    }

    suspend fun computeCashFlow(businessId: String, startMs: Long = 0L, endMs: Long = Long.MAX_VALUE): CashFlowReport {
        val agg = accDao.getCashFlowAggregate(businessId, StandardAccounts.CASH_AND_BANK, startMs, endMs)
        return CashFlowReport(
            startMs = startMs,
            endMs = endMs,
            cashInflowCents = agg.totalInflowCents,
            cashOutflowCents = agg.totalOutflowCents,
            netCashChangeCents = agg.totalInflowCents - agg.totalOutflowCents
        )
    }

    suspend fun reconcileWithPos(businessId: String, isDefaultBusiness: Boolean = true): PosReconciliationReport {
        val synced = syncFromPosTransactions(businessId, isDefaultBusiness)
        fun belongs(rowBizId: String): Boolean = rowBizId == businessId || (isDefaultBusiness && rowBizId.isBlank())

        val completedSales = saleDao.getAllSales().filter { it.status == "COMPLETED" && belongs(it.businessId) }
        val posNetRev = completedSales.sumOf { (it.subtotalCents - it.discountCents).coerceAtLeast(0L) }
        val posCogs = completedSales.sumOf { it.totalCostCents }
        val posExp = expenseDao.getAll().filter { belongs(it.businessId) }.sumOf { it.amountCents }

        val aggs = accDao.getAccountBalanceAggregates(businessId, Long.MAX_VALUE).associateBy { it.accountCode }
        val salesRev = aggs[StandardAccounts.SALES_REVENUE]?.let { it.totalCreditCents - it.totalDebitCents } ?: 0L
        val salesReturns = aggs[StandardAccounts.SALES_RETURNS_DISCOUNTS]?.let { it.totalDebitCents - it.totalCreditCents } ?: 0L
        val ledgerNetRev = salesRev - salesReturns
        val ledgerCogs = aggs[StandardAccounts.COST_OF_GOODS_SOLD]?.let { it.totalDebitCents - it.totalCreditCents } ?: 0L
        val ledgerExp = aggs[StandardAccounts.OPERATING_EXPENSES]?.let { it.totalDebitCents - it.totalCreditCents } ?: 0L

        return PosReconciliationReport(
            businessId = businessId,
            posNetRevenueCents = posNetRev,
            ledgerNetRevenueCents = ledgerNetRev,
            posCogsCents = posCogs,
            ledgerCogsCents = ledgerCogs,
            posExpensesCents = posExp,
            ledgerExpensesCents = ledgerExp,
            entriesSyncedCount = synced
        )
    }
}
