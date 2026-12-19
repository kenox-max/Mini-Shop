package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CategoryEntity::class,
        MeasurementUnitEntity::class,
        ShopTypeEntity::class,
        ProductEntity::class,
        InventoryLotEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        PaymentEntity::class,
        StockMovementEntity::class,
        SupplierEntity::class,
        PurchaseOrderEntity::class,
        PurchaseItemEntity::class,
        CustomerEntity::class,
        ExpenseEntity::class,
        AuditLogEntity::class,
        ShopUserEntity::class,
        SupportTicketEntity::class,
        ComplaintMessageEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class MiniShopDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun measurementUnitDao(): MeasurementUnitDao
    abstract fun shopTypeDao(): ShopTypeDao
    abstract fun productDao(): ProductDao
    abstract fun inventoryLotDao(): InventoryLotDao
    abstract fun saleDao(): SaleDao
    abstract fun paymentDao(): PaymentDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun supplierDao(): SupplierDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun customerDao(): CustomerDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun shopUserDao(): ShopUserDao
    abstract fun supportTicketDao(): SupportTicketDao

    companion object {
        const val DB_NAME = "mini_shop.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE suppliers ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_products_barcode ON products(barcode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_products_sku ON products(sku)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN expiryDateMs INTEGER")
                db.execSQL("ALTER TABLE sales ADD COLUMN taxCents INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sales ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sales ADD COLUMN creditDueDateMs INTEGER")
                db.execSQL("ALTER TABLE sales ADD COLUMN refundedAt INTEGER")
                db.execSQL("ALTER TABLE sales ADD COLUMN refundReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE customers ADD COLUMN address TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `audit_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `action` TEXT NOT NULL, `entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, `summary` TEXT NOT NULL, `actorRole` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_createdAt` ON `audit_logs` (`createdAt`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `shop_users` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN nameEn TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE products ADD COLUMN nameAm TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE products ADD COLUMN nameOm TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_createdAt` ON `sales` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_direction_createdAt` ON `payments` (`direction`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_orders_createdAt` ON `purchase_orders` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_incurredAt` ON `expenses` (`incurredAt`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `support_tickets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ticketCode` TEXT NOT NULL, `deviceId` TEXT NOT NULL, `shopName` TEXT NOT NULL, `category` TEXT NOT NULL, `subject` TEXT NOT NULL, `message` TEXT NOT NULL, `status` TEXT NOT NULL, `developerSolution` TEXT NOT NULL, `portalUrl` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_support_tickets_ticketCode` ON `support_tickets` (`ticketCode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_support_tickets_updatedAt` ON `support_tickets` (`updatedAt`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN purchaseUnitId TEXT NOT NULL DEFAULT 'package'")
                db.execSQL("ALTER TABLE products ADD COLUMN piecesPerPackageScaled INTEGER NOT NULL DEFAULT 1000")

                db.execSQL("ALTER TABLE purchase_items ADD COLUMN purchaseUnitId TEXT NOT NULL DEFAULT 'piece'")
                db.execSQL("ALTER TABLE purchase_items ADD COLUMN piecesPerPackageScaled INTEGER NOT NULL DEFAULT 1000")
                db.execSQL("ALTER TABLE purchase_items ADD COLUMN totalBaseUnits INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE purchase_items ADD COLUMN costPerSellingUnitCents INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE purchase_items ADD COLUMN expectedProfitCents INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE sale_items ADD COLUMN sellingUnitId TEXT NOT NULL DEFAULT 'piece'")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN costingMethod TEXT NOT NULL DEFAULT 'FIFO'")

                db.execSQL("ALTER TABLE support_tickets ADD COLUMN priority TEXT NOT NULL DEFAULT 'MEDIUM'")
                db.execSQL("ALTER TABLE support_tickets ADD COLUMN attachmentBase64 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE support_tickets ADD COLUMN attachmentName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE support_tickets ADD COLUMN remoteDocId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE support_tickets ADD COLUMN userId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE support_tickets ADD COLUMN hasUnreadAdminReply INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE support_tickets ADD COLUMN resolvedAt INTEGER")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `measurement_units` (`unitId` TEXT NOT NULL, `nameEn` TEXT NOT NULL, `nameAm` TEXT NOT NULL, `nameOm` TEXT NOT NULL, `symbol` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`unitId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `shop_types` (`typeId` TEXT NOT NULL, `name` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`typeId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `inventory_lots` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, `purchaseId` INTEGER, `purchaseUnitId` TEXT NOT NULL, `conversionFactorScaled` INTEGER NOT NULL, `originalQtyUnits` INTEGER NOT NULL, `remainingQtyUnits` INTEGER NOT NULL, `unitCostCents` INTEGER NOT NULL, `totalCostCents` INTEGER NOT NULL, `sellingPriceAtPurchaseCents` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_lots_productId` ON `inventory_lots` (`productId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `complaint_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ticketCode` TEXT NOT NULL, `remoteMessageId` TEXT NOT NULL, `senderRole` TEXT NOT NULL, `senderName` TEXT NOT NULL, `body` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_complaint_messages_ticketCode` ON `complaint_messages` (`ticketCode`)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN stockQtyMilli INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE products SET stockQtyMilli = stockQty * 1000")
                db.execSQL("ALTER TABLE products ADD COLUMN defaultPortionLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE products ADD COLUMN defaultPortionQtyMilli INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE inventory_lots ADD COLUMN originalQtyMilli INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE inventory_lots ADD COLUMN remainingQtyMilli INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE inventory_lots SET originalQtyMilli = originalQtyUnits * 1000, remainingQtyMilli = remainingQtyUnits * 1000")

                db.execSQL("ALTER TABLE stock_movements ADD COLUMN deltaQtyMilli INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN balanceAfterMilli INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE stock_movements SET deltaQtyMilli = deltaQty * 1000, balanceAfterMilli = balanceAfter * 1000")

                db.execSQL("ALTER TABLE sales ADD COLUMN hasFlexibleItems INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sales ADD COLUMN hasManualPriceOverride INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sales ADD COLUMN hasUnresolvedItems INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sales ADD COLUMN profitCalculable INTEGER NOT NULL DEFAULT 1")

                db.execSQL("ALTER TABLE sale_items ADD COLUMN quantityMilli INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN standardUnitPriceCentsSnapshot INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN lineCostCents INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN isFlexibleSale INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN isManualPriceOverride INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN isQuantityKnown INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN portionLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN costCalculable INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN profitCalculable INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN reconciliationStatus TEXT NOT NULL DEFAULT 'RESOLVED'")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN reconciledAt INTEGER")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN reconciledBy TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    UPDATE sale_items
                    SET quantityMilli = quantity * 1000,
                        standardUnitPriceCentsSnapshot = unitPriceCentsSnapshot,
                        lineCostCents = unitCostCentsSnapshot * quantity
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN batchNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE products ADD COLUMN customAttributesJson TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: MiniShopDatabase? = null

        fun getInstance(context: Context): MiniShopDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MiniShopDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9
                    )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
