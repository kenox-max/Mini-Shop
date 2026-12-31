package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OrganizationDao {
    // Businesses
    @Query("SELECT * FROM businesses WHERE isActive = 1 ORDER BY isDefault DESC, name ASC")
    fun observeActiveBusinesses(): Flow<List<BusinessEntity>>

    @Query("SELECT * FROM businesses ORDER BY isDefault DESC, name ASC")
    suspend fun getAllBusinesses(): List<BusinessEntity>

    @Query("SELECT * FROM businesses WHERE businessId = :businessId LIMIT 1")
    suspend fun getBusinessById(businessId: String): BusinessEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBusiness(business: BusinessEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBusinesses(items: List<BusinessEntity>)

    @Query("DELETE FROM businesses")
    suspend fun deleteAllBusinesses()

    // Branch Inventory
    @Query("SELECT * FROM branch_inventory WHERE businessId = :businessId ORDER BY branchKey ASC, productNameSnapshot ASC")
    fun observeBranchInventory(businessId: String): Flow<List<BranchInventoryEntity>>

    @Query("SELECT * FROM branch_inventory WHERE businessId = :businessId AND branchKey = :branchKey ORDER BY productNameSnapshot ASC")
    suspend fun getInventoryForBranch(businessId: String, branchKey: String): List<BranchInventoryEntity>

    @Query("SELECT * FROM branch_inventory WHERE businessId = :businessId AND branchKey = :branchKey AND productId = :productId LIMIT 1")
    suspend fun getBranchProductStock(businessId: String, branchKey: String, productId: Long): BranchInventoryEntity?

    @Query("SELECT * FROM branch_inventory ORDER BY id ASC")
    fun observeAllBranchInventory(): Flow<List<BranchInventoryEntity>>

    @Query("SELECT * FROM branch_inventory ORDER BY id ASC")
    suspend fun getAllBranchInventory(): List<BranchInventoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBranchInventory(item: BranchInventoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBranchInventory(items: List<BranchInventoryEntity>)

    @Query("DELETE FROM branch_inventory")
    suspend fun deleteAllBranchInventory()

    // Stock Transfers
    @Query("SELECT * FROM stock_transfers WHERE businessId = :businessId ORDER BY updatedAt DESC, id DESC")
    fun observeTransfers(businessId: String): Flow<List<StockTransferEntity>>

    @Query("SELECT * FROM stock_transfers ORDER BY id ASC")
    suspend fun getAllTransfers(): List<StockTransferEntity>

    @Query("SELECT * FROM stock_transfers WHERE id = :id LIMIT 1")
    suspend fun getTransferById(id: Long): StockTransferEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransfer(transfer: StockTransferEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTransfers(items: List<StockTransferEntity>)

    @Update
    suspend fun updateTransfer(transfer: StockTransferEntity)

    @Query("DELETE FROM stock_transfers")
    suspend fun deleteAllTransfers()

    // Transfer Items
    @Query("SELECT * FROM stock_transfer_items ORDER BY id ASC")
    fun observeAllTransferItems(): Flow<List<StockTransferItemEntity>>

    @Query("SELECT * FROM stock_transfer_items ORDER BY id ASC")
    suspend fun getAllTransferItems(): List<StockTransferItemEntity>

    @Query("SELECT * FROM stock_transfer_items WHERE transferId = :transferId ORDER BY id ASC")
    suspend fun getItemsForTransfer(transferId: Long): List<StockTransferItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransferItems(items: List<StockTransferItemEntity>)

    @Update
    suspend fun updateTransferItem(item: StockTransferItemEntity)

    @Query("DELETE FROM stock_transfer_items")
    suspend fun deleteAllTransferItems()
}
