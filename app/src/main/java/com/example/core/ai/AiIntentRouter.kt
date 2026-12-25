package com.example.core.ai

/**
 * Lightweight, deterministic EN/AM/OM intent classifier.
 * Runs locally (<1ms) and works 100% offline.
 * Clearly separates General AI conversations from verified Business Intelligence queries.
 */
object AiIntentRouter {

    private val GENERAL_ADVISORY_HINTS = listOf(
        "marketing idea", "ideas to boost", "business plan", "write a ", "draft ",
        "translate ", "explain ", "how do i start", "slogan", "promotion message",
        "advertis", "social media", "caption", "template", "poem", "story", "email to",
        "የማስተዋወቂያ ሃሳብ", "ሃሳቦች ስጠኝ", "አስረዳኝ", "ተርጉም", "የንግድ እቅድ", "መልዕክት ጻፍ",
        "yaada beeksisaa", "karoora daldalaa", "hiiki", "naaf ibsi", "barreessi"
    )

    private val SALES_HINTS = listOf(
        "sell", "sold", "sales", "revenue", "turnover", "income",
        "ሽያጭ", "ሸጥኩ", "ሸጠ", "ገቢ",
        "gurgurtaa", "gurgure", "galii"
    )

    private val PROFIT_HINTS = listOf(
        "profit", "margin", "earn", "earned", "net income", "gross profit", "net profit",
        "ትርፍ", "ትርፌ", "አተረፍኩ",
        "bu'aa", "bu'aan"
    )

    private val EXPENSE_HINTS = listOf(
        "expense", "expenses", "spend", "spent", "spending", "costly", "rent", "bill", "outflow",
        "ወጪ", "ወጪዎች", "ወጪዎቼ", "አወጣሁ",
        "baasii", "baasiin", "baase"
    )

    private val LOW_STOCK_HINTS = listOf(
        "running low", "low stock", "out of stock", "restock", "reorder", "empty stock", "finishing",
        "ያነሰ", "እያለቁ", "አለቀ", "ክምችት አነሰ",
        "dhumaa jira", "kuusaa xiqqaa", "dhumuuf"
    )

    private val INVENTORY_VALUE_HINTS = listOf(
        "inventory value", "stock value", "worth of stock", "value of my inventory", "stock valuation",
        "የክምችት ዋጋ", "የንብረት ዋጋ", "የእቃ ዋጋ",
        "gatii kuusaa", "gatii qabeenya"
    )

    private val UNSOLD_HINTS = listOf(
        "not sold", "haven't sold", "havent sold", "unsold", "slow moving", "slow-moving", "dead stock", "no sales recently",
        "ያልተሸጡ", "አልተሸጠም", "በቅርቡ ያልተሸጡ",
        "hin gurguramne", "suuta gurguramu"
    )

    private val TOP_HINTS = listOf(
        "most", "top", "best selling", "best-selling", "highest", "largest", "biggest", "most profitable",
        "በብዛት", "ትልቁ", "ከፍተኛ", "በጣም",
        "baay'ee", "guddaa", "olaanaa"
    )

    private val TREND_HINTS = listOf(
        "trend", "trends", "over time", "daily sales", "chart", "graph", "pattern",
        "አዝማሚያ", "ዕለታዊ ሽያጭ",
        "haala gurgurtaa", "chaartii", "guyyaa guyyaan"
    )

    private val COMPARE_HINTS = listOf(
        "compare", "vs", "versus", "difference between", "compared to",
        "አወዳድር", "ልዩነት", "ጋር ሲነጻጸር",
        "walbira qabi", "garaagarummaa"
    )

    private val PURCHASE_PRICE_HINTS = listOf(
        "purchase price", "buying price", "cost price", "buy price", "how much did i buy", "unit cost",
        "የግዥ ዋጋ", "የመግዣ ዋጋ", "ስንት ገዛሁ",
        "gatii bittaa", "meeqaan bite"
    )

    private val SELLING_PRICE_HINTS = listOf(
        "selling price", "sale price", "price of", "how much is", "retail price",
        "የመሸጫ ዋጋ", "ዋጋው ስንት", "ዋጋ ስንት",
        "gatii gurgurtaa", "gatiin isaa"
    )

    private val UNIT_PROFIT_HINTS = listOf(
        "profit per unit", "profit does each", "each unit generate", "profit on ", "margin on ",
        "በአንድ እቃ ትርፍ", "የአንድ እቃ ትርፍ",
        "bu'aa tokko irraa", "bu'aan tokkoon"
    )

    private val STOCK_REMAIN_HINTS = listOf(
        "how many", "units remain", "in stock", "left in stock", "remaining", "stock of", "available",
        "ስንት ቀረ", "የቀረ", "ስንት አለ",
        "meeqa hafe", "kuusaa hafe", "hangam jira"
    )

    private val OVERVIEW_HINTS = listOf(
        "summary", "overview", "how is my business", "how is my shop", "business report", "shop performance",
        "ማጠቃለያ", "አጠቃላይ ሪፖርት", "ንግዴ እንዴት ነው",
        "gabaasa waliigalaa", "daldalli koo akkam"
    )

    private val STOP_WORDS = setOf(
        "what", "is", "are", "the", "of", "for", "a", "an", "my", "our", "in", "on", "to", "me",
        "show", "tell", "give", "much", "many", "units", "unit", "remain", "remaining", "left",
        "stock", "available", "price", "selling", "purchase", "buying", "cost", "profit", "does",
        "each", "generate", "per", "item", "product", "how", "did", "i", "buy", "sell", "this",
        "that", "about", "please", "find", "check", "currently",
        "ስንት", "ነው", "ቀረ", "የቀረ", "የግዥ", "የመሸጫ", "ዋጋ", "ትርፍ", "እቃ", "ክምችት",
        "meeqa", "hafe", "gatii", "bittaa", "gurgurtaa", "bu'aa", "kuusaa", "meeshaa", "maal", "jira"
    )

    fun classify(rawInput: String): AiQueryIntent {
        val text = rawInput.trim().lowercase()
        if (text.isBlank()) return AiQueryIntent.GeneralConversation

        // General advisory prompts (e.g., "Give me 3 marketing ideas to boost sales") must stay General AI
        if (GENERAL_ADVISORY_HINTS.any { text.contains(it) }) {
            return AiQueryIntent.GeneralConversation
        }

        val hasSales = SALES_HINTS.any { text.contains(it) }
        val hasProfit = PROFIT_HINTS.any { text.contains(it) }
        val hasExpense = EXPENSE_HINTS.any { text.contains(it) }
        val hasTop = TOP_HINTS.any { text.contains(it) }
        val hasTrend = TREND_HINTS.any { text.contains(it) }
        val hasCompare = COMPARE_HINTS.any { text.contains(it) }
        val hasPurchasePrice = PURCHASE_PRICE_HINTS.any { text.contains(it) }
        val hasSellingPrice = SELLING_PRICE_HINTS.any { text.contains(it) }
        val hasUnitProfit = UNIT_PROFIT_HINTS.any { text.contains(it) }
        val hasStockRemain = STOCK_REMAIN_HINTS.any { text.contains(it) }
        val hasLowStock = LOW_STOCK_HINTS.any { text.contains(it) }
        val hasInvValue = INVENTORY_VALUE_HINTS.any { text.contains(it) }
        val hasUnsold = UNSOLD_HINTS.any { text.contains(it) }
        val hasOverview = OVERVIEW_HINTS.any { text.contains(it) }

        val period = detectPeriod(text)

        // 1. Inventory & stock queries
        if (hasLowStock) return AiQueryIntent.LowStockProducts
        if (hasInvValue) return AiQueryIntent.InventoryValuation
        if (hasUnsold) return AiQueryIntent.UnsoldProducts(30)

        // 2. Product-specific price/cost/unit profit queries
        if (hasPurchasePrice || hasSellingPrice || hasUnitProfit) {
            val productHint = extractProductQuery(rawInput)
            if (productHint.isNotBlank()) return AiQueryIntent.ProductPriceInfo(productHint)
        }

        // 3. Specific product stock remaining lookup
        if (hasStockRemain && !hasSales && !hasProfit && !hasExpense) {
            val productHint = extractProductQuery(rawInput)
            if (productHint.isNotBlank()) return AiQueryIntent.ProductStockLookup(productHint)
        }

        // 4. Profit comparison & profit queries
        if (hasProfit && hasCompare && (text.contains("month") || text.contains("ወር") || text.contains("ji'a"))) {
            return AiQueryIntent.ProfitMonthComparison
        }
        if (hasProfit && hasTop) {
            return AiQueryIntent.TopProfitProducts(period ?: AiTimePeriod.MONTH)
        }
        if (hasProfit) {
            return AiQueryIntent.ProfitSummary(period ?: AiTimePeriod.TODAY)
        }

        // 5. Expenses queries
        if (hasExpense && hasTop) {
            return AiQueryIntent.LargestExpenses(period ?: AiTimePeriod.MONTH)
        }
        if (hasExpense) {
            return AiQueryIntent.ExpensesSummary(period ?: AiTimePeriod.TODAY)
        }

        // 6. Sales trend / top selling / summary
        if (hasSales && hasTrend) {
            return AiQueryIntent.SalesTrend(period ?: AiTimePeriod.WEEK)
        }
        if (hasSales && hasTop) {
            return AiQueryIntent.TopSellingProducts(period ?: AiTimePeriod.MONTH)
        }
        if (hasSales) {
            return AiQueryIntent.SalesSummary(period ?: AiTimePeriod.TODAY)
        }

        // 7. General business overview
        if (hasOverview) {
            return AiQueryIntent.BusinessOverview(period ?: AiTimePeriod.TODAY)
        }

        return AiQueryIntent.GeneralConversation
    }

    fun detectPeriod(text: String): AiTimePeriod? = when {
        text.contains("last month") || text.contains("previous month") || text.contains("ያለፈው ወር") || text.contains("ji'a darbe") ->
            AiTimePeriod.PREVIOUS_MONTH
        text.contains("this month") || text.contains("monthly") || text.contains("month") || text.contains("ይህ ወር") || text.contains("ወር") || text.contains("ji'a") ->
            AiTimePeriod.MONTH
        text.contains("yesterday") || text.contains("ትናንት") || text.contains("kaleessa") ->
            AiTimePeriod.YESTERDAY
        text.contains("this week") || text.contains("last 7 days") || text.contains("week") || text.contains("ሳምንት") || text.contains("torban") ->
            AiTimePeriod.WEEK
        text.contains("this year") || text.contains("year") || text.contains("ዓመት") || text.contains("waggaa") ->
            AiTimePeriod.YEAR
        text.contains("today") || text.contains("ዛሬ") || text.contains("har'a") ->
            AiTimePeriod.TODAY
        else -> null
    }

    fun extractProductQuery(rawInput: String): String {
        val cleaned = rawInput
            .replace(Regex("[?!.,:;\"'()]"), " ")
            .trim()
        val tokens = cleaned
            .split(Regex("\\s+"))
            .filter { token ->
                val lower = token.lowercase()
                lower.length >= 2 && lower !in STOP_WORDS
            }
        return tokens.joinToString(" ").trim()
    }
}
