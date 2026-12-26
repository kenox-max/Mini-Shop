package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.BackupMigrator
import com.example.core.backup.BackupService
import com.example.core.backup.UnsupportedBackupVersionException
import com.example.core.security.ShopSettings
import com.example.data.local.AiConversationEntity
import com.example.data.local.AiMessageEntity
import com.example.data.local.BranchEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ComplaintMessageEntity
import com.example.data.local.CustomRoleEntity
import com.example.data.local.DepartmentEntity
import com.example.data.local.InventoryLotEntity
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.MiniShopBackupPayload
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import com.example.data.local.ProductEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.ShopTypeEntity
import com.example.data.local.ShopUserEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.SupportTicketEntity
import com.example.data.local.SyncCheckpointEntity
import com.example.data.local.SyncOperationEntity
import com.example.data.local.SyncOperationType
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
class BackupMigrationAndCoverageTest {
    private lateinit var context: Context
    private lateinit var db: MiniShopDatabase
    private lateinit var repo: MiniShopRepository
    private lateinit var backupService: BackupService

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = MiniShopRepository(db)
        backupService = BackupService(context)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `migrator upgrades v1 legacy payload to v4 and normalizes milli quantities`() {
        val v1 = MiniShopBackupPayload(
            formatVersion = 1,
            schemaVersion = 6,
            shopName = "Legacy Shop",
            products = listOf(
                ProductEntity(
                    id = 1L,
                    name = "Sugar",
                    sku = "SUG-1",
                    barcode = "111",
                    categoryId = 1L,
                    costPriceCents = 1000L,
                    sellPriceCents = 1200L,
                    stockQty = 7,
                    stockQtyMilli = 0L
                )
            ),
            inventoryLots = listOf(
                InventoryLotEntity(
                    id = 1L,
                    productId = 1L,
                    unitCostCents = 1000L,
                    totalCostCents = 10_000L,
                    originalQtyUnits = 10,
                    remainingQtyUnits = 7,
                    originalQtyMilli = 0L,
                    remainingQtyMilli = 0L
                )
            ),
            saleItems = listOf(
                SaleItemEntity(
                    id = 1L,
                    saleId = 1L,
                    productId = 1L,
                    productNameSnapshot = "Sugar",
                    unitPriceCentsSnapshot = 1200L,
                    unitCostCentsSnapshot = 1000L,
                    quantity = 3,
                    quantityMilli = 0L,
                    lineTotalCents = 3600L,
                    standardUnitPriceCentsSnapshot = 0L,
                    lineCostCents = 0L,
                    costCalculable = true,
                    isQuantityKnown = true
                )
            ),
            stockMovements = listOf(
                StockMovementEntity(
                    id = 1L,
                    productId = 1L,
                    productNameSnapshot = "Sugar",
                    reason = "SALE",
                    deltaQty = -3,
                    balanceAfter = 7,
                    deltaQtyMilli = 0L,
                    balanceAfterMilli = 0L
                )
            ),
            shopUsers = listOf(ShopUserEntity(id = 1L, name = "Abebe", isActive = true, status = ""))
        )

        val result = BackupMigrator.migrate(v1)
        assertEquals(1, result.sourceFormatVersion)
        assertEquals(6, result.sourceSchemaVersion)
        assertEquals(BackupMigrator.CURRENT_FORMAT_VERSION, result.payload.formatVersion)
        assertEquals(MiniShopDatabase.CURRENT_SCHEMA_VERSION, result.payload.schemaVersion)
        assertEquals(3, result.appliedSteps.size)
        assertEquals(7_000L, result.payload.products.first().stockQtyMilli)
        assertEquals(10_000L, result.payload.inventoryLots.first().originalQtyMilli)
        assertEquals(7_000L, result.payload.inventoryLots.first().remainingQtyMilli)
        assertEquals(3_000L, result.payload.saleItems.first().quantityMilli)
        assertEquals(1200L, result.payload.saleItems.first().standardUnitPriceCentsSnapshot)
        assertEquals(3000L, result.payload.saleItems.first().lineCostCents)
        assertEquals(-3_000L, result.payload.stockMovements.first().deltaQtyMilli)
        assertEquals(7_000L, result.payload.stockMovements.first().balanceAfterMilli)
        assertEquals("ACTIVE", result.payload.shopUsers.first().status)
    }

    @Test(expected = UnsupportedBackupVersionException::class)
    fun `migrator rejects unsupported future backup format version`() {
        val future = MiniShopBackupPayload(formatVersion = BackupMigrator.CURRENT_FORMAT_VERSION + 1)
        BackupMigrator.migrate(future)
    }

    @Test
    fun `migrator removes orphan ai messages during v3 to v4 upgrade`() {
        val v3 = MiniShopBackupPayload(
            formatVersion = 3,
            schemaVersion = 12,
            aiConversations = listOf(AiConversationEntity(id = 10L, title = "Sales Chat")),
            aiMessages = listOf(
                AiMessageEntity(id = 1L, conversationId = 10L, role = "USER", mode = "BUSINESS", content = "Hi"),
                AiMessageEntity(id = 2L, conversationId = 999L, role = "USER", mode = "BUSINESS", content = "Orphan")
            )
        )
        val result = BackupMigrator.migrate(v3)
        assertEquals(1, result.payload.aiMessages.size)
        assertEquals(10L, result.payload.aiMessages.first().conversationId)
    }

    @Test
    fun `export and restore roundtrip preserves all extended tables and verifies every count`() = runTest {
        db.categoryDao().upsert(CategoryEntity(id = 1L, name = "Beverages"))
        db.measurementUnitDao().upsert(MeasurementUnitEntity(unitId = "liter", nameEn = "Liter", nameAm = "ሊትር", nameOm = "Liitira"))
        db.shopTypeDao().upsertAll(listOf(ShopTypeEntity(typeId = "pharmacy", name = "Pharmacy")))
        db.productDao().upsert(
            ProductEntity(
                id = 1L,
                name = "Water",
                sku = "W-1",
                barcode = "999",
                categoryId = 1L,
                costPriceCents = 1000L,
                sellPriceCents = 1500L,
                stockQty = 5,
                stockQtyMilli = 5000L
            )
        )
        db.supportTicketDao().upsert(
            SupportTicketEntity(
                id = 1L,
                ticketCode = "TK-001",
                deviceId = "DEV-1",
                shopName = "Fen Shop",
                subject = "Help",
                message = "Testing ticket backup"
            )
        )
        db.supportTicketDao().insertMessage(
            ComplaintMessageEntity(id = 1L, ticketCode = "TK-001", senderRole = "USER", body = "Follow up")
        )
        db.accessControlDao().upsertBranch(BranchEntity(id = 1L, branchKey = "main", name = "Main Branch"))
        db.accessControlDao().upsertDepartment(DepartmentEntity(id = 1L, departmentKey = "sales", name = "Sales"))
        db.accessControlDao().upsertRole(CustomRoleEntity(id = 1L, roleKey = "mgr", name = "Manager", permissionsCsv = "sales.create"))
        db.aiConversationDao().insertConversation(AiConversationEntity(id = 1L, businessId = "b1", actorUid = "u1", title = "Audit Chat"))
        db.aiConversationDao().insertMessage(AiMessageEntity(id = 1L, conversationId = 1L, role = "USER", mode = "GENERAL", content = "Hello"))
        db.syncDao().insertOperationIgnore(
            SyncOperationEntity(
                operationId = "op-1",
                businessId = "b1",
                entityType = "PRODUCT",
                entityId = "1",
                operationType = SyncOperationType.UPDATE,
                payloadJson = "{}"
            )
        )
        db.syncDao().upsertCheckpoint(
            SyncCheckpointEntity(
                checkpointKey = "b1:PRODUCT",
                businessId = "b1",
                entityType = "PRODUCT",
                lastPulledAtMs = 100L,
                lastSuccessfulSyncAtMs = 200L
            )
        )

        val settings = ShopSettings(shopName = "Fen Test Shop", currency = "ETB")
        val exported = repo.exportBackupSnapshot("Fen Test Shop", settings)
        assertEquals(BackupMigrator.CURRENT_FORMAT_VERSION, exported.formatVersion)
        assertEquals(MiniShopDatabase.CURRENT_SCHEMA_VERSION, exported.schemaVersion)
        assertEquals(1, exported.measurementUnits.size)
        assertEquals(1, exported.shopTypes.size)
        assertEquals(1, exported.supportTickets.size)
        assertEquals(1, exported.complaintMessages.size)
        assertEquals(1, exported.aiConversations.size)
        assertEquals(1, exported.aiMessages.size)
        assertEquals(1, exported.syncOperations.size)
        assertEquals(1, exported.syncCheckpoints.size)
        assertEquals(1, exported.branches.size)
        assertEquals(1, exported.departments.size)
        assertEquals(1, exported.customRoles.size)

        // Encrypt & decrypt roundtrip via BackupService
        val encrypted = backupService.encryptBackupCompressed("SecretPass123", exported)
        val inspection = backupService.decryptAndInspectBackup("SecretPass123", encrypted)
        assertEquals(BackupService.countRecords(exported), inspection.totalRecords)
        assertEquals(4, inspection.sourceFormatVersion)

        // Restore into a fresh DB and confirm every single table matches
        val targetDb = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val targetRepo = MiniShopRepository(targetDb)
            val report = targetRepo.restoreBackupSnapshotTransactional(inspection.payload, "OWNER")
            assertTrue("Expected verified restore, mismatches=${report.tableMismatches}", report.verified)
            assertTrue(report.tableMismatches.isEmpty())
            assertEquals(1, targetDb.measurementUnitDao().getAll().size)
            assertEquals(1, targetDb.shopTypeDao().getAll().size)
            assertEquals(1, targetDb.supportTicketDao().getAll().size)
            assertEquals(1, targetDb.supportTicketDao().getAllMessages().size)
            assertEquals(1, targetDb.aiConversationDao().getAllConversations().size)
            assertEquals(1, targetDb.aiConversationDao().getAllMessages().size)
            assertEquals(1, targetDb.syncDao().getAllOperations().size)
            assertEquals(1, targetDb.syncDao().getAllCheckpoints().size)
            assertEquals(1, targetDb.accessControlDao().getAllBranches().size)
            assertEquals(1, targetDb.accessControlDao().getAllDepartments().size)
            assertEquals(1, targetDb.accessControlDao().getAllRoles().size)
            assertFalse(targetDb.auditLogDao().getAll().isEmpty())
        } finally {
            targetDb.close()
        }
    }
}
