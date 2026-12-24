package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ModuleOperationsDao {
    // --- Product Batches (FEFO) ---
    @Query("SELECT * FROM product_batches ORDER BY CASE WHEN expiryDateMs IS NULL THEN 1 ELSE 0 END, expiryDateMs ASC, id ASC")
    fun observeBatchesFefo(): Flow<List<ProductBatchEntity>>

    @Query("SELECT * FROM product_batches WHERE productId = :productId AND recallStatus = 'ACTIVE' AND quantityMilli > 0 ORDER BY CASE WHEN expiryDateMs IS NULL THEN 1 ELSE 0 END, expiryDateMs ASC")
    suspend fun getUsableBatchesFefo(productId: Long): List<ProductBatchEntity>

    @Query("SELECT * FROM product_batches WHERE id = :id LIMIT 1")
    suspend fun getBatchById(id: Long): ProductBatchEntity?

    @Query("SELECT * FROM product_batches")
    suspend fun getAllBatches(): List<ProductBatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatch(batch: ProductBatchEntity): Long

    @Query("DELETE FROM product_batches WHERE id = :id")
    suspend fun deleteBatch(id: Long)

    // --- Product Variants ---
    @Query("SELECT * FROM product_variants ORDER BY productNameSnapshot ASC, variantLabel ASC")
    fun observeVariants(): Flow<List<ProductVariantEntity>>

    @Query("SELECT * FROM product_variants")
    suspend fun getAllVariants(): List<ProductVariantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVariant(variant: ProductVariantEntity): Long

    @Query("DELETE FROM product_variants WHERE id = :id")
    suspend fun deleteVariant(id: Long)

    // --- Electronics Serials & Warranties ---
    @Query("SELECT * FROM serial_units ORDER BY createdAt DESC")
    fun observeSerialUnits(): Flow<List<SerialUnitEntity>>

    @Query("SELECT * FROM serial_units")
    suspend fun getAllSerialUnits(): List<SerialUnitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSerialUnit(unit: SerialUnitEntity): Long

    @Query("DELETE FROM serial_units WHERE id = :id")
    suspend fun deleteSerialUnit(id: Long)

    // --- Electronics Repair Orders ---
    @Query("SELECT * FROM repair_orders ORDER BY updatedAt DESC")
    fun observeRepairOrders(): Flow<List<RepairOrderEntity>>

    @Query("SELECT * FROM repair_orders")
    suspend fun getAllRepairOrders(): List<RepairOrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRepairOrder(order: RepairOrderEntity): Long

    @Query("DELETE FROM repair_orders WHERE id = :id")
    suspend fun deleteRepairOrder(id: Long)

    // --- Pharmacy Patients ---
    @Query("SELECT * FROM patient_profiles ORDER BY fullName ASC")
    fun observePatients(): Flow<List<PatientProfileEntity>>

    @Query("SELECT * FROM patient_profiles")
    suspend fun getAllPatients(): List<PatientProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPatient(patient: PatientProfileEntity): Long

    @Query("DELETE FROM patient_profiles WHERE id = :id")
    suspend fun deletePatient(id: Long)

    // --- Pharmacy Prescriptions ---
    @Query("SELECT * FROM prescription_records ORDER BY createdAt DESC")
    fun observePrescriptions(): Flow<List<PrescriptionRecordEntity>>

    @Query("SELECT * FROM prescription_records")
    suspend fun getAllPrescriptions(): List<PrescriptionRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrescription(rx: PrescriptionRecordEntity): Long

    @Update
    suspend fun updatePrescription(rx: PrescriptionRecordEntity)

    // --- Restaurant Tables ---
    @Query("SELECT * FROM restaurant_tables ORDER BY tableNumber ASC")
    fun observeTables(): Flow<List<RestaurantTableEntity>>

    @Query("SELECT * FROM restaurant_tables")
    suspend fun getAllTables(): List<RestaurantTableEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTable(table: RestaurantTableEntity): Long

    @Query("DELETE FROM restaurant_tables WHERE id = :id")
    suspend fun deleteTable(id: Long)

    // --- Kitchen Orders ---
    @Query("SELECT * FROM kitchen_orders ORDER BY createdAt DESC")
    fun observeKitchenOrders(): Flow<List<KitchenOrderEntity>>

    @Query("SELECT * FROM kitchen_orders")
    suspend fun getAllKitchenOrders(): List<KitchenOrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKitchenOrder(order: KitchenOrderEntity): Long

    @Query("UPDATE kitchen_orders SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateKitchenOrderStatus(id: Long, status: String, updatedAt: Long)

    // --- Recipes & Ingredients ---
    @Query("SELECT * FROM recipe_ingredients ORDER BY menuProductNameSnapshot ASC")
    fun observeRecipes(): Flow<List<RecipeIngredientEntity>>

    @Query("SELECT * FROM recipe_ingredients WHERE menuProductId = :menuProductId")
    suspend fun getRecipesForMenuItem(menuProductId: Long): List<RecipeIngredientEntity>

    @Query("SELECT * FROM recipe_ingredients")
    suspend fun getAllRecipes(): List<RecipeIngredientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipe(recipe: RecipeIngredientEntity): Long

    @Query("DELETE FROM recipe_ingredients WHERE id = :id")
    suspend fun deleteRecipe(id: Long)

    // --- Food Waste ---
    @Query("SELECT * FROM food_waste_logs ORDER BY createdAt DESC")
    fun observeFoodWaste(): Flow<List<FoodWasteLogEntity>>

    @Query("SELECT * FROM food_waste_logs")
    suspend fun getAllFoodWaste(): List<FoodWasteLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodWaste(log: FoodWasteLogEntity): Long

    @Query("DELETE FROM food_waste_logs WHERE id = :id")
    suspend fun deleteFoodWaste(id: Long)

    // --- Cashier Shifts ---
    @Query("SELECT * FROM cashier_shifts ORDER BY openedAt DESC")
    fun observeShifts(): Flow<List<CashierShiftEntity>>

    @Query("SELECT * FROM cashier_shifts")
    suspend fun getAllShifts(): List<CashierShiftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShift(shift: CashierShiftEntity): Long

    // --- Promotions ---
    @Query("SELECT * FROM promotion_rules ORDER BY id DESC")
    fun observePromotions(): Flow<List<PromotionRuleEntity>>

    @Query("SELECT * FROM promotion_rules")
    suspend fun getAllPromotions(): List<PromotionRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPromotion(promo: PromotionRuleEntity): Long

    @Query("DELETE FROM promotion_rules WHERE id = :id")
    suspend fun deletePromotion(id: Long)

    // --- Backup Restore Helpers ---
    @Query("DELETE FROM product_batches") suspend fun deleteAllBatches()
    @Query("DELETE FROM product_variants") suspend fun deleteAllVariants()
    @Query("DELETE FROM serial_units") suspend fun deleteAllSerialUnits()
    @Query("DELETE FROM repair_orders") suspend fun deleteAllRepairOrders()
    @Query("DELETE FROM patient_profiles") suspend fun deleteAllPatients()
    @Query("DELETE FROM prescription_records") suspend fun deleteAllPrescriptions()
    @Query("DELETE FROM restaurant_tables") suspend fun deleteAllTables()
    @Query("DELETE FROM kitchen_orders") suspend fun deleteAllKitchenOrders()
    @Query("DELETE FROM recipe_ingredients") suspend fun deleteAllRecipes()
    @Query("DELETE FROM food_waste_logs") suspend fun deleteAllFoodWaste()
    @Query("DELETE FROM cashier_shifts") suspend fun deleteAllShifts()
    @Query("DELETE FROM promotion_rules") suspend fun deleteAllPromotions()
}
