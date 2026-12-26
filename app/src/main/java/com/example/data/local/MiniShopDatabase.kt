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
        ComplaintMessageEntity::class,
        ProductBatchEntity::class,
        ProductVariantEntity::class,
        SerialUnitEntity::class,
        RepairOrderEntity::class,
        PatientProfileEntity::class,
        PrescriptionRecordEntity::class,
        RestaurantTableEntity::class,
        KitchenOrderEntity::class,
        RecipeIngredientEntity::class,
        FoodWasteLogEntity::class,
        CashierShiftEntity::class,
        PromotionRuleEntity::class,
        CustomRoleEntity::class,
        BranchEntity::class,
        DepartmentEntity::class,
        AiConversationEntity::class,
        AiMessageEntity::class,
        SyncOperationEntity::class,
        SyncCheckpointEntity::class,
        BusinessEntity::class,
        BranchInventoryEntity::class,
        StockTransferEntity::class,
        StockTransferItemEntity::class,
        AccountEntity::class,
        JournalEntryEntity::class,
        JournalLineEntity::class,
        AccountingPeriodEntity::class,
        StockCountEntity::class,
        StockCountItemEntity::class,
        StockWriteOffEntity::class,
        PurchaseReturnEntity::class,
        CashDrawerMovementEntity::class,
        RecurringExpenseEntity::class
    ],
    version = MiniShopDatabase.CURRENT_SCHEMA_VERSION,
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
    abstract fun moduleOperationsDao(): ModuleOperationsDao
    abstract fun accessControlDao(): AccessControlDao
    abstract fun aiConversationDao(): AiConversationDao
    abstract fun syncDao(): SyncDao
    abstract fun organizationDao(): OrganizationDao
    abstract fun accountingDao(): AccountingDao
    abstract fun operationsDao(): OperationsDao

    companion object {
        const val DB_NAME = "mini_shop.db"
        const val CURRENT_SCHEMA_VERSION = 16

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

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `product_batches` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, `productNameSnapshot` TEXT NOT NULL, `batchNumber` TEXT NOT NULL, `mfgDateMs` INTEGER, `expiryDateMs` INTEGER, `supplierId` INTEGER, `supplierNameSnapshot` TEXT NOT NULL, `quantityMilli` INTEGER NOT NULL, `unitCostCents` INTEGER NOT NULL, `recallStatus` TEXT NOT NULL, `recallNotes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_batches_productId` ON `product_batches` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_batches_expiryDateMs` ON `product_batches` (`expiryDateMs`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `product_variants` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, `productNameSnapshot` TEXT NOT NULL, `variantLabel` TEXT NOT NULL, `sku` TEXT NOT NULL, `barcode` TEXT NOT NULL, `size` TEXT NOT NULL, `colorOrShade` TEXT NOT NULL, `styleOrModel` TEXT NOT NULL, `seasonOrLine` TEXT NOT NULL, `stockQtyMilli` INTEGER NOT NULL, `sellPriceCents` INTEGER NOT NULL, `costPriceCents` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_productId` ON `product_variants` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_barcode` ON `product_variants` (`barcode`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `serial_units` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, `productNameSnapshot` TEXT NOT NULL, `serialNumber` TEXT NOT NULL, `imei` TEXT NOT NULL, `warrantyMonths` INTEGER NOT NULL, `purchaseDateMs` INTEGER NOT NULL, `warrantyEndMs` INTEGER, `status` TEXT NOT NULL, `customerId` INTEGER, `customerNameSnapshot` TEXT NOT NULL, `saleId` INTEGER, `specsNote` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_serial_units_productId` ON `serial_units` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_serial_units_serialNumber` ON `serial_units` (`serialNumber`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `repair_orders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ticketCode` TEXT NOT NULL, `customerId` INTEGER, `customerName` TEXT NOT NULL, `customerPhone` TEXT NOT NULL, `deviceName` TEXT NOT NULL, `serialNumber` TEXT NOT NULL, `issueDescription` TEXT NOT NULL, `status` TEXT NOT NULL, `isWarrantyClaim` INTEGER NOT NULL, `estimatedCostCents` INTEGER NOT NULL, `finalCostCents` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_orders_status` ON `repair_orders` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_orders_createdAt` ON `repair_orders` (`createdAt`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `patient_profiles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `patientCode` TEXT NOT NULL, `fullName` TEXT NOT NULL, `phone` TEXT NOT NULL, `dateOfBirthNote` TEXT NOT NULL, `allergiesNote` TEXT NOT NULL, `isPrivacyMasked` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `prescription_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `rxNumber` TEXT NOT NULL, `patientId` INTEGER, `patientNameSnapshot` TEXT NOT NULL, `prescriberName` TEXT NOT NULL, `productId` INTEGER, `medicineNameSnapshot` TEXT NOT NULL, `dosageInstructions` TEXT NOT NULL, `qtyMilli` INTEGER NOT NULL, `batchId` INTEGER, `batchNumberSnapshot` TEXT NOT NULL, `status` TEXT NOT NULL, `reviewedBy` TEXT NOT NULL, `reviewNotes` TEXT NOT NULL, `isControlled` INTEGER NOT NULL, `dispensedAt` INTEGER, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_prescription_records_status` ON `prescription_records` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_prescription_records_createdAt` ON `prescription_records` (`createdAt`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `restaurant_tables` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tableNumber` TEXT NOT NULL, `label` TEXT NOT NULL, `capacity` INTEGER NOT NULL, `status` TEXT NOT NULL, `activeOrderCode` TEXT NOT NULL)"
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `kitchen_orders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `orderNumber` TEXT NOT NULL, `orderType` TEXT NOT NULL, `tableId` INTEGER, `tableLabel` TEXT NOT NULL, `itemsSummary` TEXT NOT NULL, `itemsJson` TEXT NOT NULL, `subtotalCents` INTEGER NOT NULL, `serviceChargeCents` INTEGER NOT NULL, `taxCents` INTEGER NOT NULL, `totalCents` INTEGER NOT NULL, `status` TEXT NOT NULL, `cashierName` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_kitchen_orders_status` ON `kitchen_orders` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_kitchen_orders_createdAt` ON `kitchen_orders` (`createdAt`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recipe_ingredients` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `menuProductId` INTEGER NOT NULL, `menuProductNameSnapshot` TEXT NOT NULL, `ingredientProductId` INTEGER NOT NULL, `ingredientNameSnapshot` TEXT NOT NULL, `quantityMilli` INTEGER NOT NULL, `unitId` TEXT NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipe_ingredients_menuProductId` ON `recipe_ingredients` (`menuProductId`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `food_waste_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER, `itemNameSnapshot` TEXT NOT NULL, `quantityMilli` INTEGER NOT NULL, `unitId` TEXT NOT NULL, `estimatedCostCents` INTEGER NOT NULL, `reason` TEXT NOT NULL, `recordedBy` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_waste_logs_createdAt` ON `food_waste_logs` (`createdAt`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cashier_shifts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `terminalLabel` TEXT NOT NULL, `cashierName` TEXT NOT NULL, `openedAt` INTEGER NOT NULL, `closedAt` INTEGER, `openingCashCents` INTEGER NOT NULL, `expectedCashCents` INTEGER NOT NULL, `countedCashCents` INTEGER NOT NULL, `varianceCents` INTEGER NOT NULL, `status` TEXT NOT NULL, `notes` TEXT NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cashier_shifts_status` ON `cashier_shifts` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cashier_shifts_openedAt` ON `cashier_shifts` (`openedAt`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `promotion_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `productId` INTEGER, `targetLabel` TEXT NOT NULL, `discountPercentBps` INTEGER NOT NULL, `minQtyMilli` INTEGER NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER, `isActive` INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `actorUid` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `branchId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `departmentId` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `audit_logs` ADD COLUMN `actorUid` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `audit_logs` ADD COLUMN `branchId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `audit_logs` ADD COLUMN `departmentId` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `shop_users` ADD COLUMN `email` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `shop_users` ADD COLUMN `firebaseUid` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `shop_users` ADD COLUMN `roleId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `shop_users` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'ACTIVE'")
                db.execSQL("ALTER TABLE `shop_users` ADD COLUMN `branchId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `shop_users` ADD COLUMN `departmentId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `shop_users` ADD COLUMN `businessId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `shop_users` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `custom_roles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `roleKey` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `permissionsCsv` TEXT NOT NULL, `isTemplate` INTEGER NOT NULL, `businessId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_roles_roleKey` ON `custom_roles` (`roleKey`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `branches` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `branchKey` TEXT NOT NULL, `name` TEXT NOT NULL, `city` TEXT NOT NULL, `phone` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_branches_branchKey` ON `branches` (`branchKey`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `departments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `departmentKey` TEXT NOT NULL, `name` TEXT NOT NULL, `branchKey` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_departments_departmentKey` ON `departments` (`departmentKey`)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ai_conversations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `businessId` TEXT NOT NULL, `actorUid` TEXT NOT NULL, `title` TEXT NOT NULL, `lastLanguageCode` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_conversations_businessId_actorUid_updatedAt` ON `ai_conversations` (`businessId`, `actorUid`, `updatedAt`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ai_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `conversationId` INTEGER NOT NULL, `role` TEXT NOT NULL, `mode` TEXT NOT NULL, `content` TEXT NOT NULL, `factPackJson` TEXT NOT NULL DEFAULT '', `status` TEXT NOT NULL, `errorMessage` TEXT NOT NULL DEFAULT '', `createdAt` INTEGER NOT NULL, FOREIGN KEY(`conversationId`) REFERENCES `ai_conversations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_messages_conversationId_createdAt` ON `ai_messages` (`conversationId`, `createdAt`)"
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_operations` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `operationId` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `operationType` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `entityVersion` INTEGER NOT NULL DEFAULT 1,
                        `baseUpdatedAtMs` INTEGER NOT NULL DEFAULT 0,
                        `status` TEXT NOT NULL DEFAULT 'PENDING',
                        `retryCount` INTEGER NOT NULL DEFAULT 0,
                        `maxRetries` INTEGER NOT NULL DEFAULT 5,
                        `nextRetryAtMs` INTEGER NOT NULL DEFAULT 0,
                        `lastError` TEXT NOT NULL DEFAULT '',
                        `errorCategory` TEXT NOT NULL DEFAULT 'NONE',
                        `conflictServerJson` TEXT NOT NULL DEFAULT '',
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_operations_operationId` ON `sync_operations` (`operationId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_operations_status_nextRetryAtMs` ON `sync_operations` (`status`, `nextRetryAtMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_operations_businessId_entityType_entityId` ON `sync_operations` (`businessId`, `entityType`, `entityId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_checkpoints` (
                        `checkpointKey` TEXT NOT NULL PRIMARY KEY,
                        `businessId` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `lastPulledAtMs` INTEGER NOT NULL,
                        `lastSuccessfulSyncAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_checkpoints_businessId_entityType` ON `sync_checkpoints` (`businessId`, `entityType`)")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructive businessId / branchId / departmentId columns preserving all existing rows
                db.execSQL("ALTER TABLE `products` ADD COLUMN `businessId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `businessId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `suppliers` ADD COLUMN `businessId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `businessId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `branchId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `purchase_orders` ADD COLUMN `departmentId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `customers` ADD COLUMN `businessId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `businessId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `branchId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `departmentId` TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `businesses` (
                        `businessId` TEXT NOT NULL PRIMARY KEY,
                        `name` TEXT NOT NULL,
                        `shopType` TEXT NOT NULL,
                        `currency` TEXT NOT NULL,
                        `ownerUid` TEXT NOT NULL DEFAULT '',
                        `isActive` INTEGER NOT NULL DEFAULT 1,
                        `isDefault` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_businesses_ownerUid` ON `businesses` (`ownerUid`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_businesses_isActive` ON `businesses` (`isActive`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `branch_inventory` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `branchKey` TEXT NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productNameSnapshot` TEXT NOT NULL,
                        `stockQtyMilli` INTEGER NOT NULL,
                        `lowStockThresholdMilli` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_branch_inventory_businessId_branchKey_productId` ON `branch_inventory` (`businessId`, `branchKey`, `productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_branch_inventory_businessId_branchKey` ON `branch_inventory` (`businessId`, `branchKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_branch_inventory_productId` ON `branch_inventory` (`productId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_transfers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `transferCode` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `fromBranchKey` TEXT NOT NULL,
                        `fromBranchName` TEXT NOT NULL,
                        `toBranchKey` TEXT NOT NULL,
                        `toBranchName` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL DEFAULT '',
                        `rejectionReason` TEXT NOT NULL DEFAULT '',
                        `createdBy` TEXT NOT NULL,
                        `dispatchedBy` TEXT NOT NULL DEFAULT '',
                        `receivedBy` TEXT NOT NULL DEFAULT '',
                        `createdAt` INTEGER NOT NULL,
                        `dispatchedAt` INTEGER,
                        `receivedAt` INTEGER,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_transfers_transferCode` ON `stock_transfers` (`transferCode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transfers_businessId_status` ON `stock_transfers` (`businessId`, `status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transfers_createdAt` ON `stock_transfers` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_transfer_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `transferId` INTEGER NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productNameSnapshot` TEXT NOT NULL,
                        `requestedQtyMilli` INTEGER NOT NULL,
                        `dispatchedQtyMilli` INTEGER NOT NULL,
                        `receivedQtyMilli` INTEGER NOT NULL,
                        `unitId` TEXT NOT NULL,
                        `unitCostCents` INTEGER NOT NULL,
                        FOREIGN KEY(`transferId`) REFERENCES `stock_transfers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transfer_items_transferId` ON `stock_transfer_items` (`transferId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transfer_items_productId` ON `stock_transfer_items` (`productId`)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `accounts` (
                        `accountCode` TEXT NOT NULL PRIMARY KEY,
                        `name` TEXT NOT NULL,
                        `accountType` TEXT NOT NULL,
                        `normalBalance` TEXT NOT NULL,
                        `isSystemAccount` INTEGER NOT NULL DEFAULT 0,
                        `isActive` INTEGER NOT NULL DEFAULT 1,
                        `description` TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_accountType_isActive` ON `accounts` (`accountType`, `isActive`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `journal_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entryNumber` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL,
                        `branchId` TEXT NOT NULL DEFAULT '',
                        `departmentId` TEXT NOT NULL DEFAULT '',
                        `entryDateMs` INTEGER NOT NULL,
                        `periodKey` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `reversalOfEntryId` INTEGER,
                        `createdBy` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_journal_entries_entryNumber` ON `journal_entries` (`entryNumber`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_entries_businessId_entryDateMs` ON `journal_entries` (`businessId`, `entryDateMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_entries_businessId_periodKey` ON `journal_entries` (`businessId`, `periodKey`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_journal_entries_businessId_sourceType_sourceId` ON `journal_entries` (`businessId`, `sourceType`, `sourceId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `journal_lines` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entryId` INTEGER NOT NULL,
                        `accountCode` TEXT NOT NULL,
                        `debitCents` INTEGER NOT NULL,
                        `creditCents` INTEGER NOT NULL,
                        `memo` TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(`entryId`) REFERENCES `journal_entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_lines_entryId` ON `journal_lines` (`entryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_lines_accountCode_entryId` ON `journal_lines` (`accountCode`, `entryId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `accounting_periods` (
                        `periodKey` TEXT NOT NULL PRIMARY KEY,
                        `businessId` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `closedAt` INTEGER,
                        `closedBy` TEXT NOT NULL DEFAULT '',
                        `notes` TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounting_periods_businessId_status` ON `accounting_periods` (`businessId`, `status`)")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_counts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `countCode` TEXT NOT NULL,
                        `businessId` TEXT NOT NULL DEFAULT '',
                        `branchId` TEXT NOT NULL DEFAULT '',
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL DEFAULT '',
                        `createdBy` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `finalizedAt` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_counts_countCode` ON `stock_counts` (`countCode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_counts_businessId_status` ON `stock_counts` (`businessId`, `status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_counts_createdAt` ON `stock_counts` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_count_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `countId` INTEGER NOT NULL,
                        `productId` INTEGER NOT NULL,
                        `productNameSnapshot` TEXT NOT NULL,
                        `systemQtyMilli` INTEGER NOT NULL,
                        `countedQtyMilli` INTEGER NOT NULL,
                        `varianceQtyMilli` INTEGER NOT NULL,
                        `unitCostCents` INTEGER NOT NULL,
                        FOREIGN KEY(`countId`) REFERENCES `stock_counts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_count_items_countId` ON `stock_count_items` (`countId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_count_items_productId` ON `stock_count_items` (`productId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_write_offs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `businessId` TEXT NOT NULL DEFAULT '',
                        `productId` INTEGER NOT NULL,
                        `productNameSnapshot` TEXT NOT NULL,
                        `qtyMilli` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `costLossCents` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL DEFAULT '',
                        `createdBy` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_write_offs_businessId_createdAt` ON `stock_write_offs` (`businessId`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_write_offs_productId` ON `stock_write_offs` (`productId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_returns` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `businessId` TEXT NOT NULL DEFAULT '',
                        `purchaseOrderId` INTEGER,
                        `supplierId` INTEGER,
                        `productId` INTEGER NOT NULL,
                        `productNameSnapshot` TEXT NOT NULL,
                        `returnedQtyMilli` INTEGER NOT NULL,
                        `creditAmountCents` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL DEFAULT '',
                        `createdBy` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_returns_businessId_createdAt` ON `purchase_returns` (`businessId`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_returns_purchaseOrderId` ON `purchase_returns` (`purchaseOrderId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_returns_productId` ON `purchase_returns` (`productId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cash_drawer_movements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `businessId` TEXT NOT NULL DEFAULT '',
                        `shiftId` INTEGER,
                        `movementType` TEXT NOT NULL,
                        `amountCents` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL DEFAULT '',
                        `createdBy` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_drawer_movements_businessId_createdAt` ON `cash_drawer_movements` (`businessId`, `createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_drawer_movements_shiftId` ON `cash_drawer_movements` (`shiftId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recurring_expenses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `businessId` TEXT NOT NULL DEFAULT '',
                        `category` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `amountCents` INTEGER NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `frequency` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `lastGeneratedAt` INTEGER,
                        `nextDueAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_expenses_businessId_isActive` ON `recurring_expenses` (`businessId`, `isActive`)")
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
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16
                    )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
