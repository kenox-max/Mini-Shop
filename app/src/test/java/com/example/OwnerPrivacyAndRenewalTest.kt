package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.subscription.UserSubscription
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import com.example.data.local.ProductEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerPrivacyAndRenewalTest {

    private lateinit var context: Context
    private lateinit var db: MiniShopDatabase
    private lateinit var repo: MiniShopRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = MiniShopRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `deleteProduct removes item and returns false when already gone`() = runTest {
        val id = repo.upsertProduct(
            ProductEntity(
                name = "Test Soap",
                sku = "SKU-DEL-1",
                costPriceCents = 1_000L,
                sellPriceCents = 1_500L,
                stockQty = 10
            ),
            actorRole = "OWNER"
        )

        assertTrue(repo.deleteProduct(id, actorRole = "OWNER"))
        assertNull(db.productDao().getById(id))
        assertFalse(repo.deleteProduct(id, actorRole = "OWNER"))
        assertEquals(1, db.auditLogDao().getAll().count { it.action == "PRODUCT_DELETED" })
    }

    @Test
    fun `renewal warnings trigger within 7 days for Monthly and 14 days for Yearly`() {
        val now = 1_750_000_000_000L
        val day = 86_400_000L

        val monthlyFar = UserSubscription(userId = "u1", planName = "Monthly", status = "ACTIVE", expiresAtMs = now + 10 * day)
        assertFalse(monthlyFar.isRenewalDueSoon(now))

        val monthlySoon = monthlyFar.copy(expiresAtMs = now + 5 * day)
        assertTrue(monthlySoon.isRenewalDueSoon(now))
        assertFalse(monthlySoon.isExpired(now))
        assertTrue(monthlySoon.renewalAlertMessage(now).contains("5 day"))

        val monthlyExpired = monthlyFar.copy(expiresAtMs = now - day)
        assertTrue(monthlyExpired.isRenewalDueSoon(now))
        assertTrue(monthlyExpired.isExpired(now))
        assertTrue(monthlyExpired.renewalAlertMessage(now).contains("expired", ignoreCase = true))

        val yearlyFar = UserSubscription(userId = "u2", planName = "Yearly", status = "ACTIVE", expiresAtMs = now + 20 * day)
        assertFalse(yearlyFar.isRenewalDueSoon(now))

        val yearlySoon = yearlyFar.copy(expiresAtMs = now + 12 * day)
        assertTrue(yearlySoon.isRenewalDueSoon(now))
        assertEquals(14L, yearlySoon.warningThresholdDays())

        val lifetime = UserSubscription(userId = "u3", planName = "Lifetime", isLifetime = true, status = "ACTIVE", expiresAtMs = null)
        assertFalse(lifetime.isRenewalDueSoon(now))
        assertFalse(lifetime.isExpired(now))
        assertTrue(lifetime.isActiveNow(now))

        val suspended = UserSubscription(
            userId = "u4",
            planName = "Monthly",
            status = "SUSPENDED",
            expiresAtMs = now + 20 * day,
            suspendReason = "Chargeback review"
        )
        assertTrue(suspended.isSuspended())
        assertFalse(suspended.isActiveNow(now))
        assertFalse(suspended.isExpired(now))
        assertFalse(suspended.isRenewalDueSoon(now))
        assertEquals("Chargeback review", suspended.renewalAlertMessage(now))
    }
}
