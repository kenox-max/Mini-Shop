package com.example.core.ai

import kotlinx.serialization.Serializable

enum class AiChatRole(val code: String) {
    USER("USER"),
    ASSISTANT("ASSISTANT");

    companion object {
        fun fromCode(code: String): AiChatRole =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ASSISTANT
    }
}

enum class AiMessageMode(val code: String) {
    GENERAL("GENERAL"),
    BUSINESS("BUSINESS"),
    OFFLINE_BUSINESS("OFFLINE_BUSINESS"),
    PERMISSION_DENIED("PERMISSION_DENIED");

    companion object {
        fun fromCode(code: String): AiMessageMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: GENERAL
    }
}

enum class AiMessageStatus(val code: String) {
    STREAMING("STREAMING"),
    COMPLETED("COMPLETED"),
    ERROR("ERROR");

    companion object {
        fun fromCode(code: String): AiMessageStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: COMPLETED
    }
}

enum class AiTimePeriod {
    TODAY,
    YESTERDAY,
    WEEK,
    MONTH,
    PREVIOUS_MONTH,
    YEAR
}

sealed interface AiQueryIntent {
    data object GeneralConversation : AiQueryIntent

    data class SalesSummary(val period: AiTimePeriod) : AiQueryIntent
    data class TopSellingProducts(val period: AiTimePeriod) : AiQueryIntent
    data class SalesTrend(val period: AiTimePeriod) : AiQueryIntent

    data class ProfitSummary(val period: AiTimePeriod) : AiQueryIntent
    data object ProfitMonthComparison : AiQueryIntent
    data class TopProfitProducts(val period: AiTimePeriod) : AiQueryIntent

    data class ExpensesSummary(val period: AiTimePeriod) : AiQueryIntent
    data class LargestExpenses(val period: AiTimePeriod) : AiQueryIntent

    data object LowStockProducts : AiQueryIntent
    data object InventoryValuation : AiQueryIntent
    data class ProductStockLookup(val productQuery: String) : AiQueryIntent
    data class UnsoldProducts(val days: Int = 30) : AiQueryIntent

    data class ProductPriceInfo(val productQuery: String) : AiQueryIntent
    data class BusinessOverview(val period: AiTimePeriod) : AiQueryIntent
}

@Serializable
data class FactMetric(
    val label: String,
    val value: String,
    val isPositiveHighlight: Boolean = false,
    val isWarningHighlight: Boolean = false
)

@Serializable
data class FactRow(
    val title: String,
    val subtitle: String = "",
    val value: String
)

@Serializable
data class TrendBarPoint(
    val label: String,
    val valueCents: Long,
    val formattedValue: String
)

@Serializable
data class VerifiedBusinessFactPack(
    val title: String,
    val periodLabel: String,
    val currency: String = "ETB",
    val metrics: List<FactMetric> = emptyList(),
    val rows: List<FactRow> = emptyList(),
    val trendPoints: List<TrendBarPoint> = emptyList(),
    val warnings: List<String> = emptyList(),
    val dataNotes: String = "",
    val generatedAtMs: Long = System.currentTimeMillis()
) {
    /**
     * Minimal, structured, PII-free text block sent to Gemini strictly as read-only grounding data.
     */
    fun toGroundingPromptText(): String = buildString {
        appendLine("VERIFIED_BUSINESS_DATA_START (READ-ONLY FACTS; DO NOT INVENT OR RECALCULATE NUMBERS)")
        appendLine("Topic: $title")
        appendLine("Period: $periodLabel")
        appendLine("Currency: $currency")
        if (metrics.isNotEmpty()) {
            appendLine("Metrics:")
            metrics.forEach { appendLine("- ${it.label}: ${it.value}") }
        }
        if (rows.isNotEmpty()) {
            appendLine("Items:")
            rows.forEach { row ->
                val sub = if (row.subtitle.isNotBlank()) " (${row.subtitle})" else ""
                appendLine("- ${row.title}$sub: ${row.value}")
            }
        }
        if (trendPoints.isNotEmpty()) {
            appendLine("Trend:")
            trendPoints.forEach { appendLine("- ${it.label}: ${it.formattedValue}") }
        }
        if (warnings.isNotEmpty()) {
            appendLine("Data Warnings:")
            warnings.forEach { appendLine("- $it") }
        }
        if (dataNotes.isNotBlank()) {
            appendLine("Notes: $dataNotes")
        }
        appendLine("VERIFIED_BUSINESS_DATA_END")
    }
}

data class AiUiMessage(
    val id: Long,
    val conversationId: Long,
    val role: AiChatRole,
    val mode: AiMessageMode,
    val content: String,
    val factPack: VerifiedBusinessFactPack? = null,
    val status: AiMessageStatus = AiMessageStatus.COMPLETED,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class AiConversationSummary(
    val id: Long,
    val title: String,
    val updatedAt: Long,
    val lastLanguageCode: String
)

data class AiSuggestedPrompt(
    val id: String,
    val label: String,
    val promptText: String,
    val isBusinessQuery: Boolean
)
