package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.BackupService
import com.example.data.local.AccountingRepository
import com.example.data.local.ExpenseEntity
import com.example.data.local.JournalLineInput
import com.example.data.local.JournalStatus
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import com.example.data.local.SaleEntity
import com.example.data.local.StandardAccounts
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountingReconciliationTest {

    private lateinit var context: Context
    private lateinit var db: MiniShopDatabase
    private lateinit var accountingRepo: AccountingRepository
    private lateinit var miniShopRepo: MiniShopRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        accountingRepo = AccountingRepository(db)
        miniShopRepo = MiniShopRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `rejects unbalanced negative both-sided and closed-period entries`() = runTest {
        val now = 1_735_689_600_000L // 2025-01-01
        val biz = "biz_1"

        // Unbalanced
        val unbalanced = accountingRepo.postJournalEntry(
            businessId = biz,
            entryDateMs = now,
            description = "Bad entry",
            lines = listOf(
                JournalLineInput(StandardAccounts.CASH_AND_BANK, debitCents = 10_000L),
                JournalLineInput(StandardAccounts.OWNERS_EQUITY, creditCents = 9_500L)
            )
        )
        assertTrue(unbalanced.isFailure)

        // Both debit & credit on same line
        val bothSides = accountingRepo.postJournalEntry(
            businessId = biz,
            entryDateMs = now,
            description = "Both sides",
            lines = listOf(
                JournalLineInput(StandardAccounts.CASH_AND_BANK, debitCents = 100L, creditCents = 100L),
                JournalLineInput(StandardAccounts.OWNERS_EQUITY, creditCents = 100L)
            )
        )
        assertTrue(bothSides.isFailure)

        // Negative amount
        val negative = accountingRepo.postJournalEntry(
            businessId = biz,
            entryDateMs = now,
            description = "Negative",
            lines = listOf(
                JournalLineInput(StandardAccounts.CASH_AND_BANK, debitCents = -100L),
                JournalLineInput(StandardAccounts.OWNERS_EQUITY, creditCents = -100L)
            )
        )
        assertTrue(negative.isFailure)

        // Close period and verify posting is blocked
        val periodKey = AccountingRepository.periodKeyFor(now)
        assertTrue(accountingRepo.closePeriod(biz, periodKey, "Month closed").isSuccess)
        val closedPost = accountingRepo.postJournalEntry(
            businessId = biz,
            entryDateMs = now,
            description = "Post into closed period",
            lines = listOf(
                JournalLineInput(StandardAccounts.CASH_AND_BANK, debitCents = 5_000L),
                JournalLineInput(StandardAccounts.OWNERS_EQUITY, creditCents = 5_000L)
            )
        )
        assertTrue(closedPost.isFailure)

        // Reopen and verify posting succeeds
        assertTrue(accountingRepo.reopenPeriod(biz, periodKey, "Audit adjustment").isSuccess)
        val reopenedPost = accountingRepo.postJournalEntry(
            businessId = biz,
            entryDateMs = now,
            description = "Opening capital",
            lines = listOf(
                JournalLineInput(StandardAccounts.CASH_AND_BANK, debitCents = 5_000L),
                JournalLineInput(StandardAccounts.OWNERS_EQUITY, creditCents = 5_000L)
            )
        )
        assertTrue(reopenedPost.isSuccess)
    }

    @Test
    fun `reversal swaps debits and credits and marks original REVERSED`() = runTest {
        val biz = "biz_rev"
        val orig = accountingRepo.postJournalEntry(
            businessId = biz,
            entryDateMs = System.currentTimeMillis(),
            description = "Capital injection",
            lines = listOf(
                JournalLineInput(StandardAccounts.CASH_AND_BANK, debitCents = 50_000L),
                JournalLineInput(StandardAccounts.OWNERS_EQUITY, creditCents = 50_000L)
            )
        ).getOrThrow()

        val rev = accountingRepo.reverseEntry(orig.id, "Posted in error").getOrThrow()
        assertEquals(orig.id, rev.reversalOfEntryId)

        val updatedOrig = db.accountingDao().getEntryById(orig.id)!!
        assertEquals(JournalStatus.REVERSED, updatedOrig.status)

        // Cannot reverse twice
        assertTrue(accountingRepo.reverseEntry(orig.id, "Duplicate").isFailure)

        // Net balance returns to zero
        val tb = accountingRepo.computeTrialBalance(biz)
        assertTrue(tb.isBalanced)
        assertEquals(0L, tb.totalDebitsCents)
        assertEquals(0L, tb.totalCreditsCents)
    }

    @Test
    fun `POS sync is idempotent and reconciles sales discounts tax credit refunds and expenses cent-for-cent`() = runTest {
        val biz = "biz_pos"
        val now = 1_740_000_000_000L

        // Sale 1: Cash sale with discount and tax (subtotal=10000, discount=1000, tax=1350 -> total=10350, cost=6000)
        db.saleDao().insertSale(
            SaleEntity(
                receiptNumber = "R-1001",
                idempotencyKey = "idem_1001",
                businessId = biz,
                subtotalCents = 10_000L,
                discountCents = 1_000L,
                taxCents = 1_350L,
                totalCents = 10_350L,
                paidCents = 10_350L,
                totalCostCents = 6_000L,
                paymentMethod = "CASH",
                cashierName = "Owner",
                status = "COMPLETED",
                createdAt = now
            )
        )
        // Sale 2: Partial credit sale (subtotal=20000, total=20000, paid=5000, AR=15000, cost=12000)
        db.saleDao().insertSale(
            SaleEntity(
                receiptNumber = "R-1002",
                idempotencyKey = "idem_1002",
                businessId = biz,
                subtotalCents = 20_000L,
                discountCents = 0L,
                taxCents = 0L,
                totalCents = 20_000L,
                paidCents = 5_000L,
                totalCostCents = 12_000L,
                paymentMethod = "CREDIT",
                cashierName = "Owner",
                status = "COMPLETED",
                createdAt = now + 1000
            )
        )
        // Sale 3: Refunded sale (must net to 0 across revenue, tax, COGS, cash!)
        db.saleDao().insertSale(
            SaleEntity(
                receiptNumber = "R-1003",
                idempotencyKey = "idem_1003",
                businessId = biz,
                subtotalCents = 8_000L,
                discountCents = 500L,
                taxCents = 1_125L,
                totalCents = 8_625L,
                paidCents = 8_625L,
                totalCostCents = 4_000L,
                paymentMethod = "CASH",
                cashierName = "Owner",
                status = "REFUNDED",
                refundReason = "Damaged",
                refundedAt = now + 5000,
                createdAt = now + 2000
            )
        )
        // Operating expense
        db.expenseDao().insert(
            ExpenseEntity(
                businessId = biz,
                category = "Rent",
                description = "Shop rent",
                amountCents = 4_500L,
                paymentMethod = "CASH",
                incurredAt = now + 3000
            )
        )

        val firstSync = accountingRepo.reconcileWithPos(biz, isDefaultBusiness = false)
        assertEquals(5, firstSync.entriesSyncedCount) // 3 sales + 1 refund + 1 expense
        assertTrue(firstSync.isReconciled)
        assertEquals(29_000L, firstSync.posNetRevenueCents) // (10000-1000) + 20000
        assertEquals(29_000L, firstSync.ledgerNetRevenueCents)
        assertEquals(18_000L, firstSync.posCogsCents)
        assertEquals(18_000L, firstSync.ledgerCogsCents)
        assertEquals(4_500L, firstSync.posExpensesCents)
        assertEquals(4_500L, firstSync.ledgerExpensesCents)

        // Running sync a second time creates zero duplicates
        val secondSync = accountingRepo.reconcileWithPos(biz, isDefaultBusiness = false)
        assertEquals(0, secondSync.entriesSyncedCount)
        assertTrue(secondSync.isReconciled)

        // Verify Trial Balance, Balance Sheet, Cash Flow
        val tb = accountingRepo.computeTrialBalance(biz)
        assertTrue(tb.isBalanced)

        val bs = accountingRepo.computeBalanceSheet(biz)
        assertTrue(bs.isBalanced)
        assertEquals(bs.totalAssetsCents, bs.totalLiabilitiesCents + bs.totalEquityWithIncomeCents)

        val cf = accountingRepo.computeCashFlow(biz)
        assertEquals(23_975L, cf.cashInflowCents) // 10350 + 5000 + 8625
        assertEquals(13_125L, cf.cashOutflowCents) // 8625 refund + 4500 expense
        assertEquals(10_850L, cf.netCashChangeCents)
    }

    @Test
    fun `SQL-aggregated trial balance and balance sheet stay fast for 250 entries`() = runTest {
        val biz = "biz_perf"
        val baseTime = 1_740_000_000_000L
        repeat(250) { idx ->
            accountingRepo.postJournalEntry(
                businessId = biz,
                entryDateMs = baseTime + idx * 1000L,
                description = "Entry #$idx",
                lines = listOf(
                    JournalLineInput(StandardAccounts.CASH_AND_BANK, debitCents = 1_000L + idx),
                    JournalLineInput(StandardAccounts.SALES_REVENUE, creditCents = 1_000L + idx)
                ),
                sourceId = "perf_$idx"
            ).getOrThrow()
        }

        val startMs = System.currentTimeMillis()
        val tb = accountingRepo.computeTrialBalance(biz)
        val bs = accountingRepo.computeBalanceSheet(biz)
        val cf = accountingRepo.computeCashFlow(biz)
        val elapsedMs = System.currentTimeMillis() - startMs

        assertTrue(tb.isBalanced)
        assertTrue(bs.isBalanced)
        assertTrue("Expected SQL report aggregation under 1000ms, took ${elapsedMs}ms", elapsedMs < 1000L)
        assertEquals(tb.totalDebitsCents, cf.cashInflowCents)
    }

    @Test
    fun `45-table backup export and restore preserves accounting tables`() = runTest {
        val biz = "biz_backup"
        val entry = accountingRepo.postJournalEntry(
            businessId = biz,
            entryDateMs = 1_740_000_000_000L,
            description = "Seeded capital",
            lines = listOf(
                JournalLineInput(StandardAccounts.CASH_AND_BANK, debitCents = 100_000L),
                JournalLineInput(StandardAccounts.OWNERS_EQUITY, creditCents = 100_000L)
            )
        ).getOrThrow()
        val periodKey = AccountingRepository.periodKeyFor(1_740_000_000_000L)
        accountingRepo.closePeriod(biz, periodKey, "Closed for backup test").getOrThrow()

        val payload = miniShopRepo.exportBackupSnapshot()
        assertEquals(10, payload.accounts.size)
        assertEquals(1, payload.journalEntries.size)
        assertEquals(2, payload.journalLines.size)
        assertEquals(1, payload.accountingPeriods.size)

        val counts = BackupService.tableCounts(payload)
        assertEquals(51, counts.size)
        assertEquals(10, counts["accounts"])
        assertEquals(1, counts["journal_entries"])
        assertEquals(2, counts["journal_lines"])
        assertEquals(1, counts["accounting_periods"])

        // Wipe and restore into a fresh DB
        val targetDb = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val targetRepo = MiniShopRepository(targetDb)
        val result = targetRepo.restoreBackupSnapshotTransactional(payload)
        assertTrue(result.verified)
        assertFalse(result.tableMismatches.isNotEmpty())
        assertEquals(entry.entryNumber, targetDb.accountingDao().getAllEntries().single().entryNumber)
        assertEquals(2, targetDb.accountingDao().getAllLines().size)
        assertEquals("CLOSED", targetDb.accountingDao().getAllPeriods().single().status)
        targetDb.close()
    }
}
