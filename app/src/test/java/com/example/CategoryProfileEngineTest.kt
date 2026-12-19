package com.example

import com.example.core.category.CategoryFieldInputType
import com.example.core.category.CategoryProfileRegistry
import com.example.core.category.ExpiryStatus
import com.example.core.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryProfileEngineTest {

    @Test
    fun resolvesPharmacyProfileAndRules() {
        val profile = CategoryProfileRegistry.resolve("Pharmacy")
        assertEquals("pharmacy", profile.profileId)
        assertEquals("Medicines", profile.terms.itemsPlural.resolve(AppLanguage.ENGLISH))
        assertEquals("Medicines Sold Today", profile.terms.soldToday.resolve(AppLanguage.ENGLISH))
        assertEquals("Batch Number", profile.terms.batchLabel.resolve(AppLanguage.ENGLISH))
        assertEquals("Expiry Date", profile.terms.expiryLabel.resolve(AppLanguage.ENGLISH))
        assertTrue(profile.rules.tracksExpiry)
        assertTrue(profile.rules.tracksBatchNumber)
        assertTrue(profile.rules.blockExpiredSale)

        val fieldKeys = profile.fields.map { it.key }
        assertTrue(fieldKeys.contains("dosage"))
        assertTrue(fieldKeys.contains("strength"))
        assertTrue(fieldKeys.contains("prescriptionRequired"))
        assertEquals(
            CategoryFieldInputType.BOOLEAN,
            profile.fields.first { it.key == "prescriptionRequired" }.inputType
        )
    }

    @Test
    fun resolvesGroceryProfileAndPreferredUnits() {
        val profile = CategoryProfileRegistry.resolve("Grocery")
        assertEquals("grocery", profile.profileId)
        assertEquals("Grocery Items", profile.terms.itemsPlural.resolve(AppLanguage.ENGLISH))
        assertEquals("kilogram", profile.defaultSellingUnitId)
        assertTrue(profile.preferredUnitIds.containsAll(listOf("kilogram", "gram", "liter", "piece")))
        assertTrue(profile.rules.tracksExpiry)
        assertFalse(profile.rules.blockExpiredSale)

        val sorted = CategoryProfileRegistry.sortUnitIdsForProfile(
            listOf("pair", "roll", "piece", "liter", "gram", "kilogram"),
            profile
        )
        assertEquals(listOf("kilogram", "gram", "liter", "piece"), sorted.take(4))
    }

    @Test
    fun resolvesAliasesAndUnknownFallback() {
        assertEquals("pharmacy", CategoryProfileRegistry.resolve("City Drugstore").profileId)
        assertEquals("grocery", CategoryProfileRegistry.resolve("Mini Market").profileId)
        assertEquals("restaurant", CategoryProfileRegistry.resolve("Coffee & Bakery").profileId)
        assertEquals("electronics", CategoryProfileRegistry.resolve("Mobile Tech").profileId)
        assertEquals("clothing", CategoryProfileRegistry.resolve("Boutique").profileId)
        assertEquals("general_store", CategoryProfileRegistry.resolve("Unknown Biz XYZ").profileId)
        assertEquals("general_store", CategoryProfileRegistry.resolve("").profileId)
    }

    @Test
    fun encodesAndParsesCustomAttributesSafely() {
        val input = mapOf("dosage" to "Tablet", "strength" to "500mg", "empty" to "   ")
        val encoded = CategoryProfileRegistry.encodeAttributes(input)
        assertTrue(encoded.isNotBlank())

        val decoded = CategoryProfileRegistry.parseAttributes(encoded)
        assertEquals("Tablet", decoded["dosage"])
        assertEquals("500mg", decoded["strength"])
        assertFalse(decoded.containsKey("empty"))

        // Malformed JSON should return empty map without crashing
        assertTrue(CategoryProfileRegistry.parseAttributes("{broken json").isEmpty())
        assertTrue(CategoryProfileRegistry.parseAttributes("").isEmpty())
    }

    @Test
    fun classifiesExpiryStatusesCorrectly() {
        val now = 1_700_000_000_000L
        val day = 86_400_000L

        assertEquals(ExpiryStatus.NONE, CategoryProfileRegistry.expiryStatus(null, now, 30))
        assertEquals(ExpiryStatus.EXPIRED, CategoryProfileRegistry.expiryStatus(now - day, now, 30))
        assertEquals(ExpiryStatus.EXPIRING_SOON, CategoryProfileRegistry.expiryStatus(now + 10 * day, now, 30))
        assertEquals(ExpiryStatus.OK, CategoryProfileRegistry.expiryStatus(now + 90 * day, now, 30))
    }

    @Test
    fun roundTripsProfileThroughJson() {
        val original = CategoryProfileRegistry.pharmacyProfile
        val json = CategoryProfileRegistry.toJson(original)
        val restored = CategoryProfileRegistry.fromJson(json)
        assertNotNull(restored)
        assertEquals(original.profileId, restored?.profileId)
        assertEquals(original.terms.itemsPlural.en, restored?.terms?.itemsPlural?.en)
        assertEquals(original.fields.size, restored?.fields?.size)
    }
}
