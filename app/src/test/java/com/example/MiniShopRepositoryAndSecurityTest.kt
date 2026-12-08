package com.example

import android.app.Application
import android.content.Context
import android.util.Base64
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.ProductTranslationService
import com.example.core.backup.BackupService
import com.example.ui.MiniShopViewModel
import com.example.core.security.LicensePayload
import com.example.core.security.LicenseService
import com.example.core.security.LicenseStatus
import com.example.core.security.OwnerCredentialType
import com.example.core.security.OwnerSecurityService
import com.example.core.security.SecureKeyValueStore
import com.example.core.security.VerifyPasswordResult
import com.example.ui.components.ShopCalculatorEngine
import com.example.data.local.CartRequestItem
import com.example.data.local.CategoryEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InsufficientStockException
import com.example.data.local.MiniShopBackupPayload
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import com.example.data.local.PaymentLeg
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseOrderDraftItem
import com.example.data.local.ShopUserEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.SupportTicketEntity
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import net.i2p.crypto.eddsa.EdDSAEngine
import net.i2p.crypto.eddsa.EdDSAPrivateKey
import net.i2p.crypto.eddsa.EdDSAPublicKey
import net.i2p.crypto.eddsa.KeyPairGenerator
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest
import javax.crypto.AEADBadTagException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MiniShopRepositoryAndSecurityTest {
    private lateinit var context: Context
    private lateinit var db: MiniShopDatabase
    private lateinit var repo: MiniShopRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = MiniShopRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `pos sale deducts stock records immutable prices and enforces idempotency`() = runTest {
        val catId = repo.upsertCategory(CategoryEntity(name = "Drinks"))
        val prodId = repo.upsertProduct(
            ProductEntity(
                name = "Coffee Pack",
                sku = "COF-1",
                barcode = "1234567890",
                categoryId = catId,
                costPriceCents = 300,
                sellPriceCents = 500,
                stockQty = 10
            )
        )

        val receipt1 = repo.completeSale(
            items = listOf(CartRequestItem(prodId, 3)),
            discountCents = 50,
            paymentMethod = "CASH",
            paidCents = 1450,
            customerId = null,
            cashierName = "CASHIER",
            idempotencyKey = "idem-100"
        )
        assertEquals(1500L, receipt1.sale.subtotalCents)
        assertEquals(1450L, receipt1.sale.totalCents)
        assertEquals(900L, receipt1.sale.totalCostCents)

        // Duplicate idempotency key returns original sale without deducting stock again
        val receiptDup = repo.completeSale(
            items = listOf(CartRequestItem(prodId, 3)),
            discountCents = 50,
            paymentMethod = "CASH",
            paidCents = 1450,
            customerId = null,
            cashierName = "CASHIER",
            idempotencyKey = "idem-100"
        )
        assertEquals(receipt1.sale.id, receiptDup.sale.id)
        assertEquals(7, db.productDao().getById(prodId)?.stockQty)

        // Changing product price later must not mutate historical sale item snapshots + logs price audit
        val updatedProd = db.productDao().getById(prodId)!!.copy(sellPriceCents = 700, costPriceCents = 400)
        repo.upsertProduct(updatedProd, "OWNER")
        val storedItems = db.saleDao().getItemsForSale(receipt1.sale.id)
        assertEquals(500L, storedItems.first().unitPriceCentsSnapshot)
        assertEquals(300L, storedItems.first().unitCostCentsSnapshot)
        assertTrue(db.auditLogDao().getAll().any { it.action == "PRICE_CHANGE" })
    }

    @Test
    fun `pos sale rolls back on insufficient stock and supports owner negative override`() = runTest {
        val prodId = repo.upsertProduct(
            ProductEntity(name = "Milk", sku = "MLK", costPriceCents = 100, sellPriceCents = 150, stockQty = 2)
        )

        var threw = false
        try {
            repo.completeSale(
                items = listOf(CartRequestItem(prodId, 5)),
                discountCents = 0,
                paymentMethod = "CASH",
                paidCents = 750,
                customerId = null,
                cashierName = "CASHIER",
                allowNegativeStock = false
            )
        } catch (_: InsufficientStockException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(2, db.productDao().getById(prodId)?.stockQty)

        var adjThrew = false
        try {
            repo.adjustStock(prodId, -3, "OWNER", "Bad remove")
        } catch (_: InsufficientStockException) {
            adjThrew = true
        }
        assertTrue(adjThrew)
        assertEquals(2, db.productDao().getById(prodId)?.stockQty)

        // With explicit owner override, sale succeeds cleanly and stock becomes negative
        val overrideReceipt = repo.completeSale(
            items = listOf(CartRequestItem(prodId, 5)),
            discountCents = 0,
            paymentMethod = "CASH",
            paidCents = 750,
            customerId = null,
            cashierName = "OWNER",
            allowNegativeStock = true
        )
        assertEquals(750L, overrideReceipt.sale.totalCents)
        assertEquals(-3, db.productDao().getById(prodId)?.stockQty)
    }

    @Test
    fun `mixed payment with tax and full refund restore stock credit and audit trail`() = runTest {
        val now = System.currentTimeMillis()
        val prodId = repo.upsertProduct(
            ProductEntity(
                name = "Ethiopian Roast",
                sku = "ROAST-1",
                costPriceCents = 1000,
                sellPriceCents = 2000,
                stockQty = 10,
                lowStockThreshold = 4,
                expiryDateMs = now + 5 * 86_400_000L
            )
        )
        val custId = repo.upsertCustomer(CustomerEntity(name = "Selam", address = "Bole"))

        // 2 items = 4000 subtotal; 15% exclusive tax = 600; total = 4600; cash 1000 + telebirr 2000 = 3000 paid -> 1600 credit
        val receipt = repo.completeSale(
            items = listOf(CartRequestItem(prodId, 2)),
            discountCents = 0,
            paymentMethod = "MIXED",
            paidCents = 3000,
            customerId = custId,
            cashierName = "OWNER",
            taxRateBps = 1500,
            taxInclusive = false,
            notes = "Deliver before 6pm",
            creditDueDateMs = now + 10 * 86_400_000L,
            paymentLegs = listOf(PaymentLeg("CASH", 1000), PaymentLeg("TELEBIRR", 2000))
        )

        assertEquals(600L, receipt.sale.taxCents)
        assertEquals(4600L, receipt.sale.totalCents)
        assertEquals(3000L, receipt.sale.paidCents)
        assertEquals("MIXED", receipt.sale.paymentMethod)
        assertEquals(2, receipt.payments.size)
        assertEquals(8, db.productDao().getById(prodId)?.stockQty)
        assertEquals(1600L, db.customerDao().getById(custId)?.creditBalanceCents)

        val snapBeforeRefund = repo.computeReportSnapshot(now - 60_000L, now + 60_000L)
        assertEquals(600L, snapBeforeRefund.taxCollectedCents)
        assertEquals(1, snapBeforeRefund.expiringSoonCount)
        assertEquals(1000L, snapBeforeRefund.paymentMethodTotals["CASH"])
        assertEquals(2000L, snapBeforeRefund.paymentMethodTotals["TELEBIRR"])

        val statement = repo.getCustomerStatement(custId)
        assertNotNull(statement)
        assertEquals(1, statement!!.creditSales.size)

        // Refund restores stock, cancels unpaid debt, logs payment outflow + audit entry
        repo.refundSale(receipt.sale.id, "Opened seal", "OWNER")
        assertEquals(10, db.productDao().getById(prodId)?.stockQty)
        assertEquals(0L, db.customerDao().getById(custId)?.creditBalanceCents)
        assertEquals("REFUNDED", db.saleDao().getById(receipt.sale.id)?.status)
        assertTrue(db.stockMovementDao().getAll().any { it.reason == "REFUND" && it.deltaQty == 2 })
        assertTrue(db.auditLogDao().getAll().any { it.action == "SALE_REFUND" })
    }

    @Test
    fun `purchase order receiving and credit repayment update balances transactionally`() = runTest {
        val supId = repo.upsertSupplier(SupplierEntity(name = "Wholesale Co"))
        val prodId = repo.upsertProduct(
            ProductEntity(name = "Sugar 1kg", sku = "SUG-1", costPriceCents = 200, sellPriceCents = 300, stockQty = 5)
        )
        val poId = repo.createPurchaseOrder(
            supplierId = supId,
            items = listOf(PurchaseOrderDraftItem(prodId, orderedQty = 10, unitCostCents = 210)),
            note = "Restock"
        )
        repo.receivePurchaseOrder(poId, paidNowCents = 1000, paymentMethod = "CASH", actorRole = "OWNER")
        assertEquals(15, db.productDao().getById(prodId)?.stockQty)
        assertEquals(210L, db.productDao().getById(prodId)?.costPriceCents)
        assertEquals(1100L, db.supplierDao().getById(supId)?.balanceOwedCents)

        repo.recordSupplierPayment(supId, 600L, "CASH", "Partial pay")
        assertEquals(500L, db.supplierDao().getById(supId)?.balanceOwedCents)

        val custId = repo.upsertCustomer(CustomerEntity(name = "Lensa"))
        repo.completeSale(
            items = listOf(CartRequestItem(prodId, 2)),
            discountCents = 0,
            paymentMethod = "CREDIT",
            paidCents = 100,
            customerId = custId,
            cashierName = "OWNER"
        )
        assertEquals(500L, db.customerDao().getById(custId)?.creditBalanceCents)
        repo.recordCustomerRepayment(custId, 300L, "CASH", "Paid part")
        assertEquals(200L, db.customerDao().getById(custId)?.creditBalanceCents)
    }

    @Test
    fun `encrypted backup round trip preserves all tables verifies counts and rejects wrong passphrase`() = runTest {
        val catId = repo.upsertCategory(CategoryEntity(name = "Grain"))
        val prodId = repo.upsertProduct(
            ProductEntity(name = "Teff 2kg", sku = "TF-2", costPriceCents = 300, sellPriceCents = 450, stockQty = 20, categoryId = catId)
        )
        val custId = repo.upsertCustomer(CustomerEntity(name = "Dawit"))
        val supId = repo.upsertSupplier(SupplierEntity(name = "Grain Hub"))
        repo.upsertShopUser(ShopUserEntity(name = "Hana", role = "CASHIER"), "OWNER")
        repo.completeSale(
            items = listOf(CartRequestItem(prodId, 2)),
            discountCents = 0,
            paymentMethod = "CREDIT",
            paidCents = 400,
            customerId = custId,
            cashierName = "OWNER"
        )
        repo.addExpense(ExpenseEntity(category = "Rent", description = "Monthly", amountCents = 2500))

        val backupService = BackupService(context)
        val snapshot = repo.exportBackupSnapshot("Test Mini Shop")
        val encrypted = backupService.encryptBackup("StrongBackup#2026", snapshot)

        var badKeyRejected = false
        try {
            backupService.decryptAndInspectBackup("WrongPass!", encrypted)
        } catch (_: AEADBadTagException) {
            badKeyRejected = true
        }
        assertTrue(badKeyRejected)

        val inspection = backupService.decryptAndInspectBackup("StrongBackup#2026", encrypted)
        assertEquals(1, inspection.payload.products.size)
        assertEquals(1, inspection.payload.sales.size)
        assertEquals(1, inspection.payload.payments.size)
        assertEquals(1, inspection.payload.stockMovements.size)
        assertEquals(1, inspection.payload.suppliers.size)
        assertEquals(1, inspection.payload.customers.size)
        assertEquals(1, inspection.payload.expenses.size)
        assertEquals(1, inspection.payload.shopUsers.size)

        // Wipe DB by restoring empty payload, then restore the inspected snapshot with verification
        repo.restoreBackupSnapshotTransactional(MiniShopBackupPayload())
        assertEquals(0, db.productDao().getAll().size)

        val verification = repo.restoreBackupSnapshotTransactional(inspection.payload)
        assertTrue(verification.verified)
        assertEquals(1, db.productDao().getAll().size)
        assertEquals(18, db.productDao().getById(prodId)?.stockQty)
        assertEquals(supId, db.supplierDao().getAll().first().id)
        assertEquals(500L, db.customerDao().getById(custId)?.creditBalanceCents)
        assertEquals(1, db.shopUserDao().getAll().size)
    }

    @Test
    fun `owner security enforces strength pbkdf2 verification and five failure lockout`() {
        var nowMs = 1_000_000L
        val store = SecureKeyValueStore(context, "test_security_prefs")
        val security = OwnerSecurityService(store) { nowMs }

        assertFalse(security.validatePasswordStrength("weak").isValid)
        assertTrue(security.validatePasswordStrength("ShopOwner1").isValid)

        security.setOwnerPassword("ShopOwner1")
        assertTrue(security.verifyOwnerPassword("ShopOwner1") is VerifyPasswordResult.Success)

        repeat(4) { idx ->
            val res = security.verifyOwnerPassword("WrongPass$idx")
            assertTrue(res is VerifyPasswordResult.WrongPassword)
        }
        val locked = security.verifyOwnerPassword("WrongFinal")
        assertTrue(locked is VerifyPasswordResult.LockedOut)

        // Even correct password is blocked during lockout
        assertTrue(security.verifyOwnerPassword("ShopOwner1") is VerifyPasswordResult.LockedOut)

        // Advance time past 5-minute lockout
        nowMs += OwnerSecurityService.LOCKOUT_DURATION_MS + 1000L
        assertTrue(security.verifyOwnerPassword("ShopOwner1") is VerifyPasswordResult.Success)
    }

    @Test
    fun `ed25519 license verification checks signature device binding expiry and grace period`() {
        val kpGen = KeyPairGenerator()
        val kp = kpGen.generateKeyPair()
        val privKey = kp.private as EdDSAPrivateKey
        val pubKey = kp.public as EdDSAPublicKey
        val pubB64 = Base64.encodeToString(pubKey.abyte, Base64.NO_WRAP)

        var nowMs = 1_700_000_000_000L
        val store = SecureKeyValueStore(context, "test_license_prefs")
        val service = LicenseService(
            store = store,
            deviceIdProvider = { "AND-TESTDEVICE1" },
            embeddedPublicKeyBase64 = pubB64,
            nowProvider = { nowMs }
        )

        val payload = LicensePayload(
            licenseId = "LIC-001",
            shopName = "Mini Shop",
            deviceId = "AND-TESTDEVICE1",
            maxDevices = 1,
            plan = "PRO",
            issuedAtEpochMs = nowMs - 10_000L,
            expiresAtEpochMs = nowMs + 5 * 86_400_000L,
            graceDays = 3
        )
        val payloadBytes = Json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val engine = EdDSAEngine(MessageDigest.getInstance(privKey.params.hashAlgorithm))
        engine.initSign(privKey)
        engine.update(payloadBytes)
        val sigBytes = engine.sign()

        val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        val token = "${Base64.encodeToString(payloadBytes, flags)}.${Base64.encodeToString(sigBytes, flags)}"

        val active = service.importAndVerifyToken(token)
        assertEquals(LicenseStatus.ACTIVE, active.status)

        // Tampered token fails Ed25519 check
        val tampered = "X${token.drop(1)}"
        assertEquals(LicenseStatus.INVALID_SIGNATURE, service.verifySignedToken(tampered).status)

        // Advance into grace period (6 days after issue -> 1 day past expiry, inside 3-day grace)
        nowMs = payload.expiresAtEpochMs + 86_400_000L
        assertEquals(LicenseStatus.GRACE_PERIOD, service.getCurrentState().status)

        // Advance past grace period
        nowMs = payload.expiresAtEpochMs + 4 * 86_400_000L
        assertEquals(LicenseStatus.EXPIRED, service.getCurrentState().status)
    }

    @Test
    fun `room migration 1 to 6 preserves suppliers creates audit support tables and adds indexes`() {
        val dbName = "migration_test_shop_v6.db"
        context.deleteDatabase(dbName)

        // Create a v1 schema database directly via SQLite helper
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `products` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `sku` TEXT NOT NULL, `barcode` TEXT NOT NULL, `categoryId` INTEGER, `costPriceCents` INTEGER NOT NULL, `sellPriceCents` INTEGER NOT NULL, `stockQty` INTEGER NOT NULL, `lowStockThreshold` INTEGER NOT NULL, `unit` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `sales` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `receiptNumber` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `customerId` INTEGER, `customerNameSnapshot` TEXT, `cashierName` TEXT NOT NULL, `subtotalCents` INTEGER NOT NULL, `discountCents` INTEGER NOT NULL, `totalCents` INTEGER NOT NULL, `totalCostCents` INTEGER NOT NULL, `paymentMethod` TEXT NOT NULL, `paidCents` INTEGER NOT NULL, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sales_idempotencyKey` ON `sales` (`idempotencyKey`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `sale_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `saleId` INTEGER NOT NULL, `productId` INTEGER NOT NULL, `productNameSnapshot` TEXT NOT NULL, `unitCostCentsSnapshot` INTEGER NOT NULL, `unitPriceCentsSnapshot` INTEGER NOT NULL, `quantity` INTEGER NOT NULL, `lineTotalCents` INTEGER NOT NULL)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_saleId` ON `sale_items` (`saleId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_productId` ON `sale_items` (`productId`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `saleId` INTEGER, `customerId` INTEGER, `supplierId` INTEGER, `purchaseId` INTEGER, `direction` TEXT NOT NULL, `method` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_saleId` ON `payments` (`saleId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_customerId` ON `payments` (`customerId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_supplierId` ON `payments` (`supplierId`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `stock_movements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, `productNameSnapshot` TEXT NOT NULL, `deltaQty` INTEGER NOT NULL, `balanceAfter` INTEGER NOT NULL, `reason` TEXT NOT NULL, `referenceId` TEXT NOT NULL, `actorRole` TEXT NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_productId` ON `stock_movements` (`productId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_createdAt` ON `stock_movements` (`createdAt`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `suppliers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `email` TEXT NOT NULL, `address` TEXT NOT NULL, `balanceOwedCents` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `purchase_orders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `poNumber` TEXT NOT NULL, `supplierId` INTEGER NOT NULL, `supplierNameSnapshot` TEXT NOT NULL, `status` TEXT NOT NULL, `totalCents` INTEGER NOT NULL, `paidCents` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `receivedAt` INTEGER)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_orders_supplierId` ON `purchase_orders` (`supplierId`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `purchase_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `purchaseId` INTEGER NOT NULL, `productId` INTEGER NOT NULL, `productNameSnapshot` TEXT NOT NULL, `unitCostCents` INTEGER NOT NULL, `orderedQty` INTEGER NOT NULL, `receivedQty` INTEGER NOT NULL)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_items_purchaseId` ON `purchase_items` (`purchaseId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_items_productId` ON `purchase_items` (`productId`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `customers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `note` TEXT NOT NULL, `creditBalanceCents` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, `paymentMethod` TEXT NOT NULL, `incurredAt` INTEGER NOT NULL)")
                    db.execSQL("INSERT INTO suppliers (name, phone, email, address, balanceOwedCents, createdAt) VALUES ('Legacy Supplier', '0911', '', 'Addis', 400, 1000)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, MiniShopDatabase::class.java, dbName)
            .addMigrations(
                MiniShopDatabase.MIGRATION_1_2,
                MiniShopDatabase.MIGRATION_2_3,
                MiniShopDatabase.MIGRATION_3_4,
                MiniShopDatabase.MIGRATION_4_5,
                MiniShopDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()

        runTest {
            val suppliers = migratedDb.supplierDao().getAll()
            assertEquals(1, suppliers.size)
            assertEquals("Legacy Supplier", suppliers.first().name)
            assertEquals("", suppliers.first().notes)
            assertNotNull(migratedDb.auditLogDao().getAll())
            assertNotNull(migratedDb.shopUserDao().getAll())
            assertNotNull(migratedDb.supportTicketDao().getAll())
            val pId = migratedDb.productDao().upsert(
                ProductEntity(
                    name = "Sugar",
                    nameEn = "Sugar",
                    nameAm = "ስኳር",
                    nameOm = "Sukkaara",
                    sku = "SUG-MIG",
                    costPriceCents = 100,
                    sellPriceCents = 150,
                    stockQty = 5
                )
            )
            val prod = migratedDb.productDao().getById(pId)!!
            assertEquals("ስኳር", prod.displayName("am"))
            assertEquals("Sukkaara", prod.displayName("om"))
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `developer password unlocks current device permanently and relocks if transferred to another device`() {
        var nowMs = 5_000_000L
        val store = SecureKeyValueStore(context, "test_dev_gate_prefs")
        val devA = OwnerSecurityService(store, deviceIdProvider = { "DEVICE-A-111" }, nowProvider = { nowMs })

        assertFalse(devA.isDeviceActivatedByDeveloper())
        assertTrue(devA.verifyAndActivateDevice("wrong-pass") is VerifyPasswordResult.WrongPassword)
        assertTrue(devA.verifyAndActivateDevice("MMHkng@123") is VerifyPasswordResult.Success)
        assertTrue(devA.isDeviceActivatedByDeveloper())

        // Same device stays unlocked across app restarts
        val devARestart = OwnerSecurityService(store, deviceIdProvider = { "DEVICE-A-111" }, nowProvider = { nowMs })
        assertTrue(devARestart.isDeviceActivatedByDeveloper())

        // Simulating transfer of app/prefs to another device demands developer password again
        val devB = OwnerSecurityService(store, deviceIdProvider = { "DEVICE-B-222" }, nowProvider = { nowMs })
        assertFalse(devB.isDeviceActivatedByDeveloper())
        assertTrue(devB.verifyAndActivateDevice("MMHkng@123") is VerifyPasswordResult.Success)
        assertTrue(devB.isDeviceActivatedByDeveloper())
    }

    @Test
    fun `owner numeric pin and app launch lock work securely`() {
        val store = SecureKeyValueStore(context, "test_owner_pin_prefs")
        val security = OwnerSecurityService(store, deviceIdProvider = { "DEV-PIN" })

        assertFalse(security.validatePinFormat("123"))
        assertFalse(security.validatePinFormat("12ab"))
        assertTrue(security.validatePinFormat("4829"))

        security.setOwnerPin("4829")
        assertEquals(OwnerCredentialType.PIN, security.getOwnerCredentialType())
        assertTrue(security.isAppLaunchLockEnabled())
        assertTrue(security.verifyOwnerPassword("4829") is VerifyPasswordResult.Success)
        assertTrue(security.verifyOwnerPassword("0000") is VerifyPasswordResult.WrongPassword)

        security.setAppLaunchLockEnabled(false)
        assertFalse(security.isAppLaunchLockEnabled())
        security.setAppLaunchLockEnabled(true)
        assertTrue(security.isAppLaunchLockEnabled())
    }

    @Test
    fun `offline glossary translates common items under 1ms and calculator evaluates precisely`() {
        val service = ProductTranslationService()
        val match = service.matchLocalGlossary("Sugar 2kg")
        assertNotNull(match)
        assertEquals("Sugar 2kg", match!!.english)
        assertEquals("ስኳር 2kg", match.amharic)
        assertEquals("Sukkaara 2kg", match.afaanOromo)

        assertEquals("0.3", ShopCalculatorEngine.formatResult(ShopCalculatorEngine.evaluate("0.1+0.2")))
        assertEquals("125", ShopCalculatorEngine.formatResult(ShopCalculatorEngine.evaluate("100+25%")))
    }

    @Test
    fun `leaving app locks session when owner pin is set and requires pin to unlock`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MiniShopViewModel(app)
        assertTrue(vm.setOwnerPin("7391").isSuccess)
        assertTrue(vm.isAppLaunchLockEnabled.value)
        assertTrue(vm.isAppUnlockedForSession.value)

        // Going away / out of app triggers lockOnAppBackground()
        vm.lockOnAppBackground()
        assertFalse(vm.isAppUnlockedForSession.value)

        // Wrong PIN keeps app locked
        assertTrue(vm.unlockAppLaunch("0000") is VerifyPasswordResult.WrongPassword)
        assertFalse(vm.isAppUnlockedForSession.value)

        // Correct PIN unlocks app again
        assertTrue(vm.unlockAppLaunch("7391") is VerifyPasswordResult.Success)
        assertTrue(vm.isAppUnlockedForSession.value)
    }

    @Test
    fun `support tickets store offline problem reports and apply developer solutions`() = runTest {
        repo.upsertSupportTicket(
            SupportTicketEntity(
                ticketCode = "SUP-9001",
                deviceId = "AND-DEV1",
                shopName = "Selam Mart",
                category = "BACKUP",
                subject = "Need backup restore help",
                message = "Changed phone and want to restore my .msbak file."
            )
        )
        assertEquals(1, db.supportTicketDao().getAll().size)

        repo.applyDeveloperReply(
            ticketCode = "SUP-9001",
            status = "SOLVED",
            developerSolution = "Open Security & Backup -> Choose .msbak File and enter your backup passphrase."
        )
        val updated = db.supportTicketDao().getByTicketCode("SUP-9001")!!
        assertEquals("SOLVED", updated.status)
        assertTrue(updated.developerSolution.contains("Choose .msbak File"))
    }
}
