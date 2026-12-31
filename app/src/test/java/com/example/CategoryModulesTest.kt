package com.example

import com.example.core.category.BusinessModuleId
import com.example.core.category.BusinessModuleRegistry
import com.example.core.category.CategoryProfileRegistry
import com.example.core.category.ModuleStrings
import com.example.core.i18n.AppLanguage
import com.example.data.local.ModuleBusinessRules
import com.example.data.local.ProductBatchEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryModulesTest {

    @Test
    fun resolvesAllUniversalCategories() {
        val expectedIds = listOf(
            "grocery" to "Grocery",
            "supermarket" to "Supermarket",
            "pharmacy" to "Pharmacy",
            "electronics" to "Electronics",
            "clothing" to "Clothing",
            "restaurant" to "Restaurant",
            "cosmetics" to "Cosmetics",
            "hardware" to "Hardware",
            "bookshop" to "Bookshop / Stationery",
            "general_store" to "General Store",
            "other" to "Other"
        )
        expectedIds.forEach { (expectedId, shopType) ->
            val profile = CategoryProfileRegistry.resolve(shopType)
            assertEquals("Expected profileId $expectedId for $shopType", expectedId, profile.profileId)
        }
    }

    @Test
    fun isolatesIndustryModulesPerCategory() {
        val grocery = BusinessModuleRegistry.resolveEnabledModules(CategoryProfileRegistry.resolve("Grocery"))
        assertFalse(BusinessModuleId.PHARMACY_RX in grocery)
        assertFalse(BusinessModuleId.RESTAURANT_TABLES_ORDERS in grocery)
        assertTrue(BusinessModuleId.POS in grocery)
        assertTrue(BusinessModuleId.INVENTORY in grocery)

        val pharmacy = BusinessModuleRegistry.resolveEnabledModules(CategoryProfileRegistry.resolve("Pharmacy"))
        assertFalse(BusinessModuleId.PHARMACY_RX in pharmacy)
        assertFalse(BusinessModuleId.BATCH_FEFO in pharmacy)
        assertFalse(BusinessModuleId.RESTAURANT_TABLES_ORDERS in pharmacy)

        val electronics = BusinessModuleRegistry.resolveEnabledModules(CategoryProfileRegistry.resolve("Electronics"))
        assertTrue(BusinessModuleId.SERIAL_WARRANTY in electronics)
        assertTrue(BusinessModuleId.REPAIR_SERVICE in electronics)
        assertFalse(BusinessModuleId.PHARMACY_RX in electronics)

        val restaurant = BusinessModuleRegistry.resolveEnabledModules(CategoryProfileRegistry.resolve("Restaurant"))
        assertTrue(BusinessModuleId.RESTAURANT_TABLES_ORDERS in restaurant)
        assertTrue(BusinessModuleId.RECIPES_WASTE in restaurant)
        assertFalse(BusinessModuleId.PHARMACY_RX in restaurant)

        val supermarket = BusinessModuleRegistry.resolveEnabledModules(CategoryProfileRegistry.resolve("Supermarket"))
        assertFalse(BusinessModuleId.CASHIER_SHIFTS in supermarket)
        assertFalse(BusinessModuleId.PROMOTIONS in supermarket)
    }

    @Test
    fun coreModulesCannotBeDisabledByOverride() {
        val profile = CategoryProfileRegistry.resolve("Other")
        val resolved = BusinessModuleRegistry.resolveEnabledModules(
            profile = profile,
            enabledOverrides = listOf("promotions"),
            disabledOverrides = listOf("pos", "inventory", "promotions")
        )
        assertTrue(BusinessModuleId.POS in resolved)
        assertTrue(BusinessModuleId.INVENTORY in resolved)
        assertFalse(BusinessModuleId.PROMOTIONS in resolved)
    }

    @Test
    fun fefoSortAndDispenseSafetyBlock() {
        val now = 1_700_000_000_000L
        val day = 86_400_000L
        val expired = ProductBatchEntity(id = 1, productId = 10, productNameSnapshot = "Med", batchNumber = "B-EXP", expiryDateMs = now - day, quantityMilli = 5000L, recallStatus = "ACTIVE")
        val soon = ProductBatchEntity(id = 2, productId = 10, productNameSnapshot = "Med", batchNumber = "B-SOON", expiryDateMs = now + 5 * day, quantityMilli = 5000L, recallStatus = "ACTIVE")
        val later = ProductBatchEntity(id = 3, productId = 10, productNameSnapshot = "Med", batchNumber = "B-LATER", expiryDateMs = now + 30 * day, quantityMilli = 5000L, recallStatus = "ACTIVE")
        val recalled = ProductBatchEntity(id = 4, productId = 10, productNameSnapshot = "Med", batchNumber = "B-REC", expiryDateMs = now + 10 * day, quantityMilli = 5000L, recallStatus = "RECALLED")
        val noExpiry = ProductBatchEntity(id = 5, productId = 10, productNameSnapshot = "Med", batchNumber = "B-NONE", expiryDateMs = null, quantityMilli = 5000L, recallStatus = "ACTIVE")

        val sorted = ModuleBusinessRules.sortBatchesFefo(listOf(noExpiry, later, expired, soon))
        assertEquals(listOf("B-EXP", "B-SOON", "B-LATER", "B-NONE"), sorted.map { it.batchNumber })

        assertFalse(ModuleBusinessRules.canDispenseBatch(expired, now))
        assertFalse(ModuleBusinessRules.canDispenseBatch(recalled, now))
        assertTrue(ModuleBusinessRules.canDispenseBatch(soon, now))
    }

    @Test
    fun financialAndOperationalCalculations() {
        assertEquals(-500L, ModuleBusinessRules.computeShiftVariance(10_000L, 9_500L))
        assertEquals(1_000L, ModuleBusinessRules.computeServiceChargeCents(10_000L, 1_000))
        assertEquals(500L, ModuleBusinessRules.computePromoDiscountCents(10_000L, 500))
        assertEquals(500L, ModuleBusinessRules.calculateRecipeDeductionMilli(250L, 2_000L))
        assertNull(ModuleBusinessRules.computeWarrantyEndMs(1_000L, 0))
        assertNotNull(ModuleBusinessRules.computeWarrantyEndMs(1_000L, 12))
    }

    @Test
    fun patientPrivacyMaskAndLocalizationWork() {
        val masked = ModuleBusinessRules.maskPatientName("Abebe Bikila", true)
        assertFalse(masked.contains("Abebe"))
        assertEquals("Abebe Bikila", ModuleBusinessRules.maskPatientName("Abebe Bikila", false))

        assertTrue(ModuleStrings.pharmacyTitle(AppLanguage.ENGLISH).isNotBlank())
        assertTrue(ModuleStrings.pharmacyTitle(AppLanguage.AMHARIC).isNotBlank())
        assertTrue(ModuleStrings.pharmacyTitle(AppLanguage.AFAAN_OROMO).isNotBlank())
    }
}
