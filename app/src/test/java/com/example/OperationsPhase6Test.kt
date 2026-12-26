package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.BackupService
import com.example.data.local.CashDrawerType
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import com.example.data.local.OperationsRepository
import com.example.data.local.ProductEntity
import com.example.data.local.RecurrenceFrequency
import com.example.data.local.StockCountDraftLine
import com.example.data.local.StockCountStatus
import com.example.data.local.WriteOffReason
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
class OperationsPhase6Test {

    private lateinit var context: Context
    private lateinit var db: MiniShopDatabase
    private lateinit var opsRepo: OperationsRepository
    private lateinit var miniShopRepo: MiniShopRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        opsRepo = OperationsRepository(db)
        miniShopRepo = MiniShopRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seedProduct(name: String, sku: String, qty: Int, costCents: Long): Long {
        return db.productDao().upsert(
            ProductEntity(
                name = name,
                sku = sku,
                costPriceCents = costCents,
                sellPriceCents = costCents + 2_000L,
                stockQty = qty,
                stockQtyMilli = qty.toLong() * 1000L
            )
        )
    }

    @Test
    fun `recordAndFinalizeStockCount computes variance updates stock and logs movement`() = runTest {
        val sugarId = seedProduct("Sugar", "SKU-SUG", 20, 8_000L)
        val flourId = seedProduct("Flour", "SKU-FLR", 10, 5_000L)

        val count = opsRepo.recordAndFinalizeStockCount(
            businessId = "biz_ops",
            branchId = "br_main",
            lines = listOf(
                StockCountDraftLine(productId = sugarId, countedQtyMilli = 17_500L), // -2.5 variance
                StockCountDraftLine(productId = flourId, countedQtyMilli = 10_000L)  // 0 variance
            ),
            notes = "Monthly shelf count",
            finalizeNow = true
        ).getOrThrow()

        assertEquals(StockCountStatus.FINALIZED, count.status)
        val items = opsRepo.getItemsForCount(count.id)
        assertEquals(2, items.size)
        val sugarLine = items.first { it.productId == sugarId }
        assertEquals(20_000L, sugarLine.systemQtyMilli)
        assertEquals(17_500L, sugarLine.countedQtyMilli)
        assertEquals(-2_500L, sugarLine.varianceQtyMilli)

        val updatedSugar = db.productDao().getById(sugarId)!!
        assertEquals(17_500L, updatedSugar.stockQtyMilli)
        assertEquals(17, updatedSugar.stockQty)

        val updatedFlour = db.productDao().getById(flourId)!!
        assertEquals(10_000L, updatedFlour.stockQtyMilli)

        // Only non-zero variance creates a stock movement
        val movements = db.stockMovementDao().getAll()
        assertEquals(1, movements.size)
        assertEquals("STOCK_COUNT", movements.single().reason)
        assertEquals(-2_500L, movements.single().deltaQtyMilli)
    }

    @Test
    fun `recordWriteOff deducts stock computes cost loss and rejects over-deduction`() = runTest {
        val oilId = seedProduct("Cooking Oil", "SKU-OIL", 5, 12_000L)

        val tooHigh = opsRepo.recordWriteOff(
            businessId = "biz_ops",
            productId = oilId,
            qtyMilli = 6_000L,
            reason = WriteOffReason.DAMAGED,
            notes = "Exceeds stock"
        )
        assertTrue(tooHigh.isFailure)
        assertEquals(5_000L, db.productDao().getById(oilId)!!.stockQtyMilli)

        val wo = opsRepo.recordWriteOff(
            businessId = "biz_ops",
            productId = oilId,
            qtyMilli = 1_500L,
            reason = WriteOffReason.EXPIRED,
            notes = "Leaked bottle"
        ).getOrThrow()

        assertEquals(18_000L, wo.costLossCents) // 1.5 * 12000
        assertEquals(3_500L, db.productDao().getById(oilId)!!.stockQtyMilli)

        val movement = db.stockMovementDao().getAll().single()
        assertEquals("WRITE_OFF_EXPIRED", movement.reason)
        assertEquals(-1_500L, movement.deltaQtyMilli)
    }

    @Test
    fun `recordPurchaseReturn deducts stock validates qty and logs movement`() = runTest {
        val soapId = seedProduct("Soap Box", "SKU-SOAP", 12, 3_000L)

        assertTrue(
            opsRepo.recordPurchaseReturn(
                businessId = "biz_ops",
                purchaseOrderId = 10L,
                supplierId = 3L,
                productId = soapId,
                returnedQtyMilli = 0L,
                creditAmountCents = 0L,
                reason = "Invalid zero qty"
            ).isFailure
        )
        assertTrue(
            opsRepo.recordPurchaseReturn(
                businessId = "biz_ops",
                purchaseOrderId = 10L,
                supplierId = 3L,
                productId = soapId,
                returnedQtyMilli = 15_000L,
                creditAmountCents = 45_000L,
                reason = "More than stock"
            ).isFailure
        )

        val ret = opsRepo.recordPurchaseReturn(
            businessId = "biz_ops",
            purchaseOrderId = 10L,
            supplierId = 3L,
            productId = soapId,
            returnedQtyMilli = 4_000L,
            creditAmountCents = 12_000L,
            reason = "Defective batch"
        ).getOrThrow()

        assertEquals(12_000L, ret.creditAmountCents)
        assertEquals(8_000L, db.productDao().getById(soapId)!!.stockQtyMilli)

        val movement = db.stockMovementDao().getAll().single()
        assertEquals("PURCHASE_RETURN", movement.reason)
        assertEquals(-4_000L, movement.deltaQtyMilli)
    }

    @Test
    fun `cash drawer movements aggregate accurately via SQL`() = runTest {
        val biz = "biz_drawer"
        opsRepo.recordCashDrawerMovement(biz, CashDrawerType.CASH_IN, 50_000L, "Opening float").getOrThrow()
        opsRepo.recordCashDrawerMovement(biz, CashDrawerType.CASH_IN, 15_000L, "Change added").getOrThrow()
        opsRepo.recordCashDrawerMovement(biz, CashDrawerType.CASH_OUT, 20_000L, "Safe drop").getOrThrow()
        // Blank businessId legacy row is included when includeBlank=true
        opsRepo.recordCashDrawerMovement("", CashDrawerType.CASH_OUT, 5_000L, "Petty cash").getOrThrow()
        // Other business excluded
        opsRepo.recordCashDrawerMovement("other_biz", CashDrawerType.CASH_IN, 99_999L, "Other shop").getOrThrow()

        val totals = opsRepo.getCashDrawerTotals(biz)
        assertEquals(65_000L, totals.totalCashInCents)
        assertEquals(25_000L, totals.totalCashOutCents)
        assertEquals(40_000L, totals.totalCashInCents - totals.totalCashOutCents)
    }

    @Test
    fun `runDueRecurringExpenses is idempotent and advances nextDueAt`() = runTest {
        val biz = "biz_rec"
        val rec = opsRepo.createRecurringExpense(
            businessId = biz,
            category = "Rent",
            description = "Monthly shop rent",
            amountCents = 150_000L,
            paymentMethod = "BANK",
            frequency = RecurrenceFrequency.MONTHLY
        ).getOrThrow()

        val now = rec.nextDueAt
        val firstRun = opsRepo.runDueRecurringExpenses(nowMs = now)
        assertEquals(1, firstRun)
        assertEquals(1, db.expenseDao().getAll().size)

        // Calling again immediately produces zero duplicates
        val secondRun = opsRepo.runDueRecurringExpenses(nowMs = now)
        assertEquals(0, secondRun)
        assertEquals(1, db.expenseDao().getAll().size)

        // Stored nextDueAt must be pushed forward by 30 days
        val updated = db.operationsDao().getAllRecurringExpenses().single()
        assertTrue(updated.nextDueAt >= now + 30L * 86_400_000L)
        assertEquals(now, updated.lastGeneratedAt)
    }

    @Test
    fun `51-table backup export and restore preserves all Phase 6 operations tables`() = runTest {
        val biz = "biz_bk6"
        val productId = seedProduct("Tea", "SKU-TEA", 20, 4_000L)

        opsRepo.recordAndFinalizeStockCount(
            businessId = biz,
            lines = listOf(StockCountDraftLine(productId, 19_000L)),
            notes = "Count backup test"
        ).getOrThrow()
        opsRepo.recordWriteOff(biz, productId, 1_000L, WriteOffReason.DAMAGED, "Torn box").getOrThrow()
        opsRepo.recordPurchaseReturn(biz, 1L, 1L, productId, 2_000L, 8_000L, "Wrong pack").getOrThrow()
        opsRepo.recordCashDrawerMovement(biz, CashDrawerType.CASH_IN, 25_000L, "Float").getOrThrow()
        opsRepo.createRecurringExpense(biz, "Utilities", "Power", 30_000L, "CASH", RecurrenceFrequency.MONTHLY).getOrThrow()

        val payload = miniShopRepo.exportBackupSnapshot()
        val counts = BackupService.tableCounts(payload)
        assertEquals(51, counts.size)
        assertEquals(1, counts["stock_counts"])
        assertEquals(1, counts["stock_count_items"])
        assertEquals(1, counts["stock_write_offs"])
        assertEquals(1, counts["purchase_returns"])
        assertEquals(1, counts["cash_drawer_movements"])
        assertEquals(1, counts["recurring_expenses"])

        val targetDb = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val targetRepo = MiniShopRepository(targetDb)
        val result = targetRepo.restoreBackupSnapshotTransactional(payload)
        assertTrue(result.verified)
        assertFalse(result.tableMismatches.isNotEmpty())
        assertEquals(1, targetDb.operationsDao().getAllStockCounts().size)
        assertEquals(1, targetDb.operationsDao().getAllStockCountItems().size)
        assertEquals(1, targetDb.operationsDao().getAllWriteOffs().size)
        assertEquals(1, targetDb.operationsDao().getAllPurchaseReturns().size)
        assertEquals(1, targetDb.operationsDao().getAllCashDrawerMovements().size)
        assertEquals(1, targetDb.operationsDao().getAllRecurringExpenses().size)
        targetDb.close()
    }
}
