package com.example

import com.example.core.ai.AiAssistantStrings
import com.example.core.ai.AiIntentRouter
import com.example.core.ai.AiQueryIntent
import com.example.core.ai.AiTimePeriod
import com.example.core.ai.BusinessIntelligenceGateway
import com.example.core.ai.FactMetric
import com.example.core.ai.VerifiedBusinessFactPack
import com.example.core.i18n.AppLanguage
import com.example.ui.ReportCalendarMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiAssistantTest {

    @Test
    fun classifiesEnglishBusinessAndGeneralQueries() {
        assertEquals(AiQueryIntent.SalesSummary(AiTimePeriod.TODAY), AiIntentRouter.classify("How much did I sell today?"))
        assertEquals(AiQueryIntent.SalesSummary(AiTimePeriod.WEEK), AiIntentRouter.classify("How much did I sell this week?"))
        assertEquals(AiQueryIntent.SalesSummary(AiTimePeriod.PREVIOUS_MONTH), AiIntentRouter.classify("What were my sales last month?"))
        assertEquals(AiQueryIntent.TopSellingProducts(AiTimePeriod.MONTH), AiIntentRouter.classify("Which products sold the most?"))
        assertEquals(AiQueryIntent.SalesTrend(AiTimePeriod.WEEK), AiIntentRouter.classify("Show me my sales trends"))
        assertEquals(AiQueryIntent.ProfitSummary(AiTimePeriod.TODAY), AiIntentRouter.classify("How much profit did I make today?"))
        assertEquals(AiQueryIntent.ProfitSummary(AiTimePeriod.MONTH), AiIntentRouter.classify("What was my profit this month?"))
        assertEquals(AiQueryIntent.ProfitMonthComparison, AiIntentRouter.classify("Compare this month's profit with last month"))
        assertEquals(AiQueryIntent.TopProfitProducts(AiTimePeriod.MONTH), AiIntentRouter.classify("Which products generate the most profit?"))
        assertEquals(AiQueryIntent.ExpensesSummary(AiTimePeriod.TODAY), AiIntentRouter.classify("How much did I spend today?"))
        assertEquals(AiQueryIntent.LargestExpenses(AiTimePeriod.MONTH), AiIntentRouter.classify("What are my largest expenses?"))
        assertEquals(AiQueryIntent.ExpensesSummary(AiTimePeriod.MONTH), AiIntentRouter.classify("Show my monthly expenses"))
        assertEquals(AiQueryIntent.LowStockProducts, AiIntentRouter.classify("Which products are running low?"))
        assertEquals(AiQueryIntent.InventoryValuation, AiIntentRouter.classify("What is my current inventory value?"))
        assertEquals(AiQueryIntent.UnsoldProducts(30), AiIntentRouter.classify("Which products have not sold recently?"))
        assertEquals(AiQueryIntent.GeneralConversation, AiIntentRouter.classify("Give me 3 marketing ideas to boost sales"))
        assertEquals(AiQueryIntent.GeneralConversation, AiIntentRouter.classify("Help me write a business plan"))
    }

    @Test
    fun classifiesAmharicAndAfaanOromoQueries() {
        assertEquals(AiQueryIntent.SalesSummary(AiTimePeriod.TODAY), AiIntentRouter.classify("ዛሬ ስንት ሸጥኩ?"))
        assertEquals(AiQueryIntent.ProfitSummary(AiTimePeriod.MONTH), AiIntentRouter.classify("የዚህ ወር ትርፌ ስንት ነው?"))
        assertEquals(AiQueryIntent.LowStockProducts, AiIntentRouter.classify("የትኞቹ እቃዎች እያለቁ ነው?"))
        assertEquals(AiQueryIntent.GeneralConversation, AiIntentRouter.classify("ሽያጭ ለመጨመር 3 የማስተዋወቂያ ሃሳቦች ስጠኝ"))

        assertEquals(AiQueryIntent.SalesSummary(AiTimePeriod.TODAY), AiIntentRouter.classify("Har'a meeqan gurgure?"))
        assertEquals(AiQueryIntent.ProfitSummary(AiTimePeriod.MONTH), AiIntentRouter.classify("Bu'aan koo ji'a kanaa meeqa ture?"))
        assertEquals(AiQueryIntent.LowStockProducts, AiIntentRouter.classify("Meeshaaleen kamfaatu dhumaa jira?"))
        assertEquals(AiQueryIntent.GeneralConversation, AiIntentRouter.classify("Gurgurtaa guddisuuf yaada beeksisaa 3 naaf kenni"))
    }

    @Test
    fun extractsProductQueriesCleanly() {
        val priceIntent = AiIntentRouter.classify("What is the purchase price of Sugar?")
        assertTrue(priceIntent is AiQueryIntent.ProductPriceInfo)
        assertEquals("Sugar", (priceIntent as AiQueryIntent.ProductPriceInfo).productQuery)

        val stockIntent = AiIntentRouter.classify("How many units of Milk remain?")
        assertTrue(stockIntent is AiQueryIntent.ProductStockLookup)
        assertEquals("Milk", (stockIntent as AiQueryIntent.ProductStockLookup).productQuery)
    }

    @Test
    fun factPackGroundingTextContainsGuardMarkersAndNoPii() {
        val pack = VerifiedBusinessFactPack(
            title = "Net Profit",
            periodLabel = "Today",
            currency = "ETB",
            metrics = listOf(FactMetric("Net Sales", "1,250.00 ETB", isPositiveHighlight = true)),
            warnings = listOf("Unresolved flexible sales excluded")
        )
        val promptBlock = pack.toGroundingPromptText()
        assertTrue(promptBlock.contains("VERIFIED_BUSINESS_DATA_START"))
        assertTrue(promptBlock.contains("DO NOT INVENT OR RECALCULATE NUMBERS"))
        assertTrue(promptBlock.contains("1,250.00 ETB"))
        assertTrue(promptBlock.contains("Unresolved flexible sales excluded"))
        assertFalse(promptBlock.contains("phone"))
    }

    @Test
    fun previousMonthBoundsAreValidForBothCalendars() {
        val now = 1_766_660_000_000L
        val (gStart, gEnd) = BusinessIntelligenceGateway.previousMonthBounds(ReportCalendarMode.GREGORIAN, now)
        assertTrue(gStart < gEnd)
        assertTrue(gEnd < now)

        val (eStart, eEnd) = BusinessIntelligenceGateway.previousMonthBounds(ReportCalendarMode.ETHIOPIAN, now)
        assertTrue(eStart < eEnd)
        assertTrue(eEnd < now)
    }

    @Test
    fun allThreeLanguagesProvideNonEmptyAssistantStrings() {
        AppLanguage.entries.forEach { lang ->
            val t = AiAssistantStrings.get(lang)
            assertTrue(t.screenTitle.isNotBlank())
            assertTrue(t.offlineBanner.isNotBlank())
            assertTrue(t.permissionDeniedTitle.isNotBlank())
            assertTrue(t.suggestedSalesToday.isNotBlank())
        }
    }
}
