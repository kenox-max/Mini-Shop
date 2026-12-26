package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class CashDrawerTotalsRow(
    val totalCashInCents: Long,
    val totalCashOutCents: Long
)

@Dao
interface OperationsDao {
    // Stock Counts
    @Query("SELECT * FROM stock_counts ORDER BY createdAt DESC LIMIT 100")
    fun observeStockCounts(): Flow<List<StockCountEntity>>

    @Query("SELECT * FROM stock_counts ORDER BY id ASC")
    suspend fun getAllStockCounts(): List<StockCountEntity>

    @Query("SELECT * FROM stock_counts WHERE id = :id LIMIT 1")
    suspend fun getStockCountById(id: Long): StockCountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStockCount(count: StockCountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllStockCounts(items: List<StockCountEntity>)

    @Query("UPDATE stock_counts SET status = :status, finalizedAt = :finalizedAt WHERE id = :countId")
    suspend fun updateStockCountStatus(countId: Long, status: String, finalizedAt: Long?)

    @Query("DELETE FROM stock_counts")
    suspend fun deleteAllStockCounts()

    // Stock Count Items
    @Query("SELECT * FROM stock_count_items WHERE countId = :countId ORDER BY id ASC")
    suspend fun getItemsForCount(countId: Long): List<StockCountItemEntity>

    @Query("SELECT * FROM stock_count_items ORDER BY id ASC")
    suspend fun getAllStockCountItems(): List<StockCountItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockCountItems(items: List<StockCountItemEntity>)

    @Query("DELETE FROM stock_count_items")
    suspend fun deleteAllStockCountItems()

    // Write-Offs
    @Query("SELECT * FROM stock_write_offs ORDER BY createdAt DESC LIMIT 100")
    fun observeWriteOffs(): Flow<List<StockWriteOffEntity>>

    @Query("SELECT * FROM stock_write_offs ORDER BY id ASC")
    suspend fun getAllWriteOffs(): List<StockWriteOffEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWriteOff(item: StockWriteOffEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllWriteOffs(items: List<StockWriteOffEntity>)

    @Query("DELETE FROM stock_write_offs")
    suspend fun deleteAllWriteOffs()

    // Purchase Returns
    @Query("SELECT * FROM purchase_returns ORDER BY createdAt DESC LIMIT 100")
    fun observePurchaseReturns(): Flow<List<PurchaseReturnEntity>>

    @Query("SELECT * FROM purchase_returns ORDER BY id ASC")
    suspend fun getAllPurchaseReturns(): List<PurchaseReturnEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseReturn(item: PurchaseReturnEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPurchaseReturns(items: List<PurchaseReturnEntity>)

    @Query("DELETE FROM purchase_returns")
    suspend fun deleteAllPurchaseReturns()

    // Cash Drawer Movements
    @Query("SELECT * FROM cash_drawer_movements ORDER BY createdAt DESC LIMIT 100")
    fun observeCashDrawerMovements(): Flow<List<CashDrawerMovementEntity>>

    @Query("SELECT * FROM cash_drawer_movements ORDER BY id ASC")
    suspend fun getAllCashDrawerMovements(): List<CashDrawerMovementEntity>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN movementType = 'CASH_IN' THEN amountCents ELSE 0 END), 0) AS totalCashInCents,
               COALESCE(SUM(CASE WHEN movementType = 'CASH_OUT' THEN amountCents ELSE 0 END), 0) AS totalCashOutCents
        FROM cash_drawer_movements
        WHERE businessId = :businessId OR (:includeBlank AND businessId = '')
        """
    )
    suspend fun getCashDrawerTotals(businessId: String, includeBlank: Boolean = true): CashDrawerTotalsRow

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashDrawerMovement(item: CashDrawerMovementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCashDrawerMovements(items: List<CashDrawerMovementEntity>)

    @Query("DELETE FROM cash_drawer_movements")
    suspend fun deleteAllCashDrawerMovements()

    // Recurring Expenses
    @Query("SELECT * FROM recurring_expenses ORDER BY nextDueAt ASC")
    fun observeRecurringExpenses(): Flow<List<RecurringExpenseEntity>>

    @Query("SELECT * FROM recurring_expenses ORDER BY id ASC")
    suspend fun getAllRecurringExpenses(): List<RecurringExpenseEntity>

    @Query("SELECT * FROM recurring_expenses WHERE isActive = 1 AND nextDueAt <= :nowMs ORDER BY nextDueAt ASC")
    suspend fun getDueRecurringExpenses(nowMs: Long): List<RecurringExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringExpense(item: RecurringExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllRecurringExpenses(items: List<RecurringExpenseEntity>)

    @Query("UPDATE recurring_expenses SET lastGeneratedAt = :lastGen, nextDueAt = :nextDue WHERE id = :id")
    suspend fun advanceRecurringExpense(id: Long, lastGen: Long, nextDue: Long)

    @Query("UPDATE recurring_expenses SET isActive = :active WHERE id = :id")
    suspend fun setRecurringExpenseActive(id: Long, active: Boolean)

    @Query("DELETE FROM recurring_expenses")
    suspend fun deleteAllRecurringExpenses()
}
