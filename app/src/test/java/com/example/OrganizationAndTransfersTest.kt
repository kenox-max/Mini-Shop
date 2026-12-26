package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BranchEntity
import com.example.data.local.DepartmentEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import com.example.data.local.OrganizationRepository
import com.example.data.local.SaleEntity
import com.example.data.local.TransferDraftLine
import com.example.data.local.TransferStatus
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OrganizationAndTransfersTest {
    private lateinit var context: Context
    private lateinit var db: MiniShopDatabase
    private lateinit var orgRepo: OrganizationRepository
    private lateinit var mainRepo: MiniShopRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        orgRepo = OrganizationRepository(db)
        mainRepo = MiniShopRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `multi business summaries isolate data and avoid double counting across branches and departments`() = runTest {
        val bizA = orgRepo.ensureDefaultBusiness("biz_a", "Shop A", "general", "ETB", "owner1")
        val bizB = orgRepo.createBusiness("Shop B", "pharmacy", "ETB", "owner1").getOrThrow()

        db.accessControlDao().upsertBranch(BranchEntity(branchKey = "bole", name = "Bole"))
        db.accessControlDao().upsertBranch(BranchEntity(branchKey = "piassa", name = "Piassa"))
        db.accessControlDao().upsertDepartment(DepartmentEntity(departmentKey = "beverages", name = "Beverages"))
        db.accessControlDao().upsertDepartment(DepartmentEntity(departmentKey = "bakery", name = "Bakery"))

        // Sales in bizA across branches & departments (including legacy blank businessId)
        db.saleDao().insertSale(
            SaleEntity(receiptNumber = "R1", idempotencyKey = "k1", cashierName = "Ali", subtotalCents = 1000, totalCents = 1000, totalCostCents = 600, paymentMethod = "CASH", paidCents = 1000, branchId = "bole", departmentId = "beverages", businessId = bizA.businessId)
        )
        db.saleDao().insertSale(
            SaleEntity(receiptNumber = "R2", idempotencyKey = "k2", cashierName = "Sara", subtotalCents = 2000, totalCents = 2000, totalCostCents = 1200, paymentMethod = "CASH", paidCents = 2000, branchId = "piassa", departmentId = "bakery", businessId = "")
        )
        // Sale in bizB must NOT appear in bizA
        db.saleDao().insertSale(
            SaleEntity(receiptNumber = "R3", idempotencyKey = "k3", cashierName = "Dawit", subtotalCents = 5000, totalCents = 5000, totalCostCents = 3000, paymentMethod = "CASH", paidCents = 5000, branchId = "bole", departmentId = "beverages", businessId = bizB.businessId)
        )
        db.expenseDao().insert(ExpenseEntity(category = "Rent", description = "Bole Rent", amountCents = 400, branchId = "bole", departmentId = "beverages", businessId = bizA.businessId))
        db.expenseDao().insert(ExpenseEntity(category = "Rent", description = "BizB Rent", amountCents = 900, branchId = "bole", departmentId = "beverages", businessId = bizB.businessId))

        val sumA = orgRepo.computeConsolidatedSummary(bizA.businessId)
        assertEquals(2, sumA.totalSalesCount)
        assertEquals(3000L, sumA.totalRevenueCents)
        assertEquals(400L, sumA.totalExpensesCents)
        assertEquals(2600L, sumA.totalNetCents)
        assertEquals(3000L, sumA.branches.sumOf { it.revenueCents })
        assertEquals(3000L, sumA.departments.sumOf { it.revenueCents })

        val sumB = orgRepo.computeConsolidatedSummary(bizB.businessId)
        assertEquals(1, sumB.totalSalesCount)
        assertEquals(5000L, sumB.totalRevenueCents)
        assertEquals(900L, sumB.totalExpensesCents)
    }

    @Test
    fun `stock transfer workflow supports dispatch partial receive final receive and rejection restore`() = runTest {
        val biz = orgRepo.ensureDefaultBusiness("biz_t", "Transfer Shop", "general", "ETB", "owner1")
        orgRepo.setBranchStock(biz.businessId, "main", 1L, "Rice 5kg", 20_000L).getOrThrow()

        // Same branch must fail validation
        val sameBranch = orgRepo.createTransferDraft(
            biz.businessId, "main", "Main", "main", "Main",
            listOf(TransferDraftLine(1L, "Rice 5kg", 5_000L))
        )
        assertTrue(sameBranch.isFailure)

        // Create and dispatch 10 units
        val tr = orgRepo.createTransferDraft(
            biz.businessId, "main", "Main", "east", "East",
            listOf(TransferDraftLine(1L, "Rice 5kg", 10_000L)),
            notes = "Restock East"
        ).getOrThrow()
        assertEquals(TransferStatus.DRAFT, tr.status)

        val dispatched = orgRepo.dispatchTransfer(tr.id, "OWNER").getOrThrow()
        assertEquals(TransferStatus.DISPATCHED, dispatched.status)
        assertEquals(10_000L, db.organizationDao().getBranchProductStock(biz.businessId, "main", 1L)!!.stockQtyMilli)

        val line = db.organizationDao().getItemsForTransfer(tr.id).single()

        // Partial receive: 4 units
        val partial = orgRepo.receiveTransfer(tr.id, mapOf(line.id to 4_000L), "MANAGER").getOrThrow()
        assertEquals(TransferStatus.PARTIALLY_RECEIVED, partial.status)
        assertEquals(4_000L, db.organizationDao().getBranchProductStock(biz.businessId, "east", 1L)!!.stockQtyMilli)

        // Attempting to over-receive fails
        assertTrue(orgRepo.receiveTransfer(tr.id, mapOf(line.id to 7_000L), "MANAGER").isFailure)

        // Final receive: remaining 6 units
        val complete = orgRepo.receiveTransfer(tr.id, mapOf(line.id to 6_000L), "MANAGER").getOrThrow()
        assertEquals(TransferStatus.RECEIVED, complete.status)
        assertEquals(10_000L, db.organizationDao().getBranchProductStock(biz.businessId, "east", 1L)!!.stockQtyMilli)

        // Rejecting a dispatched transfer returns unreceived stock to source
        val tr2 = orgRepo.createTransferDraft(
            biz.businessId, "main", "Main", "east", "East",
            listOf(TransferDraftLine(1L, "Rice 5kg", 5_000L))
        ).getOrThrow()
        orgRepo.dispatchTransfer(tr2.id, "OWNER").getOrThrow()
        assertEquals(5_000L, db.organizationDao().getBranchProductStock(biz.businessId, "main", 1L)!!.stockQtyMilli)

        val rejected = orgRepo.rejectTransfer(tr2.id, "Damaged box", "MANAGER").getOrThrow()
        assertEquals(TransferStatus.REJECTED, rejected.status)
        assertEquals(10_000L, db.organizationDao().getBranchProductStock(biz.businessId, "main", 1L)!!.stockQtyMilli)

        // Backup & restore roundtrip verifies all 4 organization tables
        val exported = mainRepo.exportBackupSnapshot("Transfer Shop")
        val targetDb = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val report = MiniShopRepository(targetDb).restoreBackupSnapshotTransactional(exported, "OWNER")
            assertTrue("Mismatches: ${report.tableMismatches}", report.verified)
            assertEquals(1, targetDb.organizationDao().getAllBusinesses().size)
            assertEquals(2, targetDb.organizationDao().getAllBranchInventory().size)
            assertEquals(2, targetDb.organizationDao().getAllTransfers().size)
            assertEquals(2, targetDb.organizationDao().getAllTransferItems().size)
        } finally {
            targetDb.close()
        }
    }
}
