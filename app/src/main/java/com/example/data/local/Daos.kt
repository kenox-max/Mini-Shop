package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface MeasurementUnitDao {
    @Query("SELECT * FROM measurement_units WHERE isActive = 1 ORDER BY sortOrder ASC, nameEn ASC")
    fun observeActive(): Flow<List<MeasurementUnitEntity>>

    @Query("SELECT * FROM measurement_units ORDER BY sortOrder ASC, nameEn ASC")
    suspend fun getAll(): List<MeasurementUnitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MeasurementUnitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MeasurementUnitEntity)

    @Query("DELETE FROM measurement_units")
    suspend fun deleteAll()
}

@Dao
interface ShopTypeDao {
    @Query("SELECT * FROM shop_types WHERE isActive = 1 ORDER BY sortOrder ASC, name ASC")
    fun observeActive(): Flow<List<ShopTypeEntity>>

    @Query("SELECT * FROM shop_types ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<ShopTypeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ShopTypeEntity>)

    @Query("DELETE FROM shop_types")
    suspend fun deleteAll()
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY name ASC")
    fun observeActive(): Flow<List<ProductEntity>>

    @Query("SELECT COUNT(*) FROM products WHERE isActive = 1")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM products")
    suspend fun getTotalCount(): Int

    @Query("SELECT * FROM products ORDER BY name ASC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY id ASC")
    suspend fun getAll(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProductEntity?

    @Query("SELECT * FROM products WHERE isActive = 1 AND (barcode = :code OR sku = :code) LIMIT 1")
    suspend fun findByBarcodeOrSku(code: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ProductEntity>)

    @Update
    suspend fun update(product: ProductEntity)

    @Query("UPDATE products SET stockQty = :newQty, stockQtyMilli = :newQtyMilli, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun updateStock(productId: Long, newQty: Int, newQtyMilli: Long, updatedAt: Long)

    @Query("UPDATE products SET stockQty = :newQty, stockQtyMilli = :newQtyMilli, costPriceCents = :newCostCents, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun updateStockAndCost(productId: Long, newQty: Int, newQtyMilli: Long, newCostCents: Long, updatedAt: Long)

    @Query("UPDATE products SET isActive = :isActive, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun setActive(productId: Long, isActive: Boolean, updatedAt: Long)

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteById(productId: Long)

    @Query("DELETE FROM products")
    suspend fun deleteAll()
}

@Dao
interface InventoryLotDao {
    @Query("SELECT * FROM inventory_lots WHERE productId = :productId AND remainingQtyMilli > 0 ORDER BY createdAt ASC, id ASC")
    suspend fun getAvailableLotsForProduct(productId: Long): List<InventoryLotEntity>

    @Query("SELECT * FROM inventory_lots WHERE remainingQtyMilli > 0 ORDER BY createdAt ASC")
    suspend fun getAllOpenLots(): List<InventoryLotEntity>

    @Query("SELECT * FROM inventory_lots ORDER BY createdAt DESC")
    suspend fun getAll(): List<InventoryLotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(lot: InventoryLotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<InventoryLotEntity>)

    @Query("UPDATE inventory_lots SET remainingQtyUnits = :remaining, remainingQtyMilli = :remainingMilli WHERE id = :lotId")
    suspend fun updateRemaining(lotId: Long, remaining: Int, remainingMilli: Long)

    @Query("DELETE FROM inventory_lots")
    suspend fun deleteAll()
}

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales ORDER BY createdAt DESC")
    fun observeAllSales(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecentSales(limit: Int = 20): Flow<List<SaleEntity>>

    @Query("SELECT COUNT(*) FROM sales")
    suspend fun getTotalCount(): Int

    @Query("SELECT * FROM sales ORDER BY createdAt DESC")
    suspend fun getAllSales(): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE id = :saleId LIMIT 1")
    suspend fun getById(saleId: Long): SaleEntity?

    @Query("SELECT * FROM sales WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getByIdempotencyKey(key: String): SaleEntity?

    @Query("SELECT * FROM sales WHERE createdAt BETWEEN :startMs AND :endMs ORDER BY createdAt DESC")
    suspend fun getSalesBetween(startMs: Long, endMs: Long): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE customerId = :customerId ORDER BY createdAt DESC")
    suspend fun getSalesForCustomer(customerId: Long): List<SaleEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSale(sale: SaleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSales(sales: List<SaleEntity>)

    @Update
    suspend fun updateSale(sale: SaleEntity)

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getItemsForSale(saleId: Long): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items WHERE id = :itemId LIMIT 1")
    suspend fun getSaleItemById(itemId: Long): SaleItemEntity?

    @Query("SELECT * FROM sale_items")
    suspend fun getAllSaleItems(): List<SaleItemEntity>

    @Query("SELECT si.* FROM sale_items si INNER JOIN sales s ON si.saleId = s.id WHERE s.status = 'COMPLETED' AND s.createdAt BETWEEN :startMs AND :endMs")
    suspend fun getCompletedSaleItemsBetween(startMs: Long, endMs: Long): List<SaleItemEntity>

    @Query(
        """
        SELECT si.id AS saleItemId, si.saleId AS saleId, s.receiptNumber AS receiptNumber, s.createdAt AS saleCreatedAt,
               s.cashierName AS cashierName, si.productId AS productId, si.productNameSnapshot AS productName,
               si.sellingUnitId AS sellingUnitId, si.lineTotalCents AS lineTotalCents,
               si.portionLabel AS portionLabel, si.reconciliationStatus AS reconciliationStatus
        FROM sale_items si
        INNER JOIN sales s ON si.saleId = s.id
        WHERE s.status = 'COMPLETED' AND si.reconciliationStatus = 'NEEDS_RECONCILIATION'
        ORDER BY s.createdAt DESC, si.id DESC
        """
    )
    fun observePendingReconciliationItems(): Flow<List<PendingReconciliationItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Update
    suspend fun updateSaleItem(item: SaleItemEntity)

    @Query("DELETE FROM sale_items")
    suspend fun deleteAllSaleItems()

    @Query("DELETE FROM sales")
    suspend fun deleteAllSales()
}

data class PendingReconciliationItem(
    val saleItemId: Long,
    val saleId: Long,
    val receiptNumber: String,
    val saleCreatedAt: Long,
    val cashierName: String,
    val productId: Long,
    val productName: String,
    val sellingUnitId: String,
    val lineTotalCents: Long,
    val portionLabel: String,
    val reconciliationStatus: String
)

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY createdAt DESC")
    suspend fun getAll(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE saleId = :saleId")
    suspend fun getForSale(saleId: Long): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE customerId = :customerId ORDER BY createdAt DESC")
    suspend fun getForCustomer(customerId: Long): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE direction = 'INFLOW' AND createdAt BETWEEN :startMs AND :endMs")
    suspend fun getInflowsBetween(startMs: Long, endMs: Long): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PaymentEntity>)

    @Query("DELETE FROM payments")
    suspend fun deleteAll()
}

@Dao
interface StockMovementDao {
    @Query("SELECT * FROM stock_movements ORDER BY createdAt DESC LIMIT 200")
    fun observeRecent(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements ORDER BY createdAt DESC")
    suspend fun getAll(): List<StockMovementEntity>

    @Query("SELECT * FROM stock_movements WHERE createdAt BETWEEN :startMs AND :endMs ORDER BY createdAt DESC")
    suspend fun getBetween(startMs: Long, endMs: Long): List<StockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(movement: StockMovementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<StockMovementEntity>)

    @Query("DELETE FROM stock_movements")
    suspend fun deleteAll()
}

@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    fun observeAll(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    suspend fun getAll(): List<SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SupplierEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(supplier: SupplierEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SupplierEntity>)

    @Query("UPDATE suppliers SET balanceOwedCents = balanceOwedCents + :deltaCents WHERE id = :supplierId")
    suspend fun adjustBalanceOwed(supplierId: Long, deltaCents: Long)

    @Query("DELETE FROM suppliers")
    suspend fun deleteAll()
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchase_orders ORDER BY createdAt DESC")
    fun observeAllOrders(): Flow<List<PurchaseOrderEntity>>

    @Query("SELECT * FROM purchase_orders ORDER BY createdAt DESC")
    suspend fun getAllOrders(): List<PurchaseOrderEntity>

    @Query("SELECT * FROM purchase_orders WHERE createdAt BETWEEN :startMs AND :endMs ORDER BY createdAt DESC")
    suspend fun getOrdersBetween(startMs: Long, endMs: Long): List<PurchaseOrderEntity>

    @Query("SELECT * FROM purchase_orders WHERE id = :id LIMIT 1")
    suspend fun getOrderById(id: Long): PurchaseOrderEntity?

    @Query("SELECT * FROM purchase_items")
    fun observeAllItems(): Flow<List<PurchaseItemEntity>>

    @Query("SELECT * FROM purchase_items")
    suspend fun getAllItems(): List<PurchaseItemEntity>

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun getItemsForOrder(purchaseId: Long): List<PurchaseItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: PurchaseOrderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllOrders(orders: List<PurchaseOrderEntity>)

    @Update
    suspend fun updateOrder(order: PurchaseOrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<PurchaseItemEntity>)

    @Query("UPDATE purchase_items SET receivedQty = :receivedQty WHERE id = :itemId")
    suspend fun updateItemReceivedQty(itemId: Long, receivedQty: Int)

    @Query("DELETE FROM purchase_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM purchase_orders")
    suspend fun deleteAllOrders()
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun observeAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY name ASC")
    suspend fun getAll(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(customer: CustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CustomerEntity>)

    @Query("UPDATE customers SET creditBalanceCents = creditBalanceCents + :deltaCents WHERE id = :customerId")
    suspend fun adjustCreditBalance(customerId: Long, deltaCents: Long)

    @Query("DELETE FROM customers")
    suspend fun deleteAll()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY incurredAt DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY incurredAt DESC")
    suspend fun getAll(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE incurredAt BETWEEN :startMs AND :endMs ORDER BY incurredAt DESC")
    suspend fun getBetween(startMs: Long, endMs: Long): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 300")
    fun observeRecent(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC")
    suspend fun getAll(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: AuditLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun deleteAll()
}

@Dao
interface ShopUserDao {
    @Query("SELECT * FROM shop_users ORDER BY name ASC")
    fun observeAll(): Flow<List<ShopUserEntity>>

    @Query("SELECT * FROM shop_users ORDER BY name ASC")
    suspend fun getAll(): List<ShopUserEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(user: ShopUserEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ShopUserEntity>)

    @Query("DELETE FROM shop_users WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM shop_users")
    suspend fun deleteAll()
}

@Dao
interface SupportTicketDao {
    @Query("SELECT * FROM support_tickets ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SupportTicketEntity>>

    @Query("SELECT * FROM support_tickets ORDER BY updatedAt DESC")
    suspend fun getAll(): List<SupportTicketEntity>

    @Query("SELECT COUNT(*) FROM support_tickets WHERE hasUnreadAdminReply = 1")
    fun observeUnreadReplyCount(): Flow<Int>

    @Query("SELECT * FROM support_tickets WHERE ticketCode = :ticketCode LIMIT 1")
    suspend fun getByTicketCode(ticketCode: String): SupportTicketEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(ticket: SupportTicketEntity): Long

    @Query("DELETE FROM support_tickets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM complaint_messages ORDER BY createdAt ASC")
    fun observeAllMessages(): Flow<List<ComplaintMessageEntity>>

    @Query("SELECT * FROM complaint_messages WHERE ticketCode = :ticketCode ORDER BY createdAt ASC")
    suspend fun getMessagesForTicket(ticketCode: String): List<ComplaintMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: ComplaintMessageEntity): Long

    @Query("DELETE FROM complaint_messages WHERE ticketCode = :ticketCode")
    suspend fun deleteMessagesForTicket(ticketCode: String)

    @Query("SELECT * FROM complaint_messages ORDER BY id ASC")
    suspend fun getAllMessages(): List<ComplaintMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTickets(items: List<SupportTicketEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMessages(items: List<ComplaintMessageEntity>)

    @Query("DELETE FROM complaint_messages")
    suspend fun deleteAllMessages()

    @Query("DELETE FROM support_tickets")
    suspend fun deleteAllTickets()
}
