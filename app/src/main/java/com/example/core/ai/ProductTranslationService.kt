package com.example.core.ai

import android.util.Log
import com.example.core.security.APP_CHECK_LOG_TAG
import com.example.core.security.AppCheckDiagnostics
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class TranslatedProductNames(
    val english: String,
    val amharic: String,
    val afaanOromo: String,
    val fromOfflineGlossary: Boolean = false
)

class ProductTranslationService {
    companion object {
        private const val TAG = "ProductTranslation"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )

        // Instant <1ms Ethiopian retail glossary for offline-first product entry
        private val localGlossary = listOf(
            Triple("coffee", "ቡና", "Buna"),
            Triple("milk", "ወተት", "Aannan"),
            Triple("sugar", "ስኳር", "Sukkaara"),
            Triple("teff", "ጤፍ", "Xaafii"),
            Triple("flour", "ዱቄት", "Daakuu"),
            Triple("oil", "ዘይት", "Zayitii"),
            Triple("cooking oil", "የምግብ ዘይት", "Zayitii nyaataa"),
            Triple("water", "ውሃ", "Bishaan"),
            Triple("bread", "ዳቦ", "Daabboo"),
            Triple("soap", "ሳሙና", "Saamunaa"),
            Triple("dish soap", "የእቃ ሳሙና", "Saamunaa mi'aa"),
            Triple("rice", "ሩዝ", "Ruuzii"),
            Triple("pasta", "ፓስታ", "Paastaa"),
            Triple("tea", "ሻይ", "Shaayii"),
            Triple("salt", "ጨው", "Ashaboo"),
            Triple("egg", "እንቁላል", "Hanqaaquu"),
            Triple("butter", "ቅቤ", "Dhadhaa"),
            Triple("honey", "ማር", "Damma"),
            Triple("onion", "ሽንኩርት", "Shunkurtii"),
            Triple("tomato", "ቲማቲም", "Timaatima"),
            Triple("potato", "ድንች", "Dinnicha"),
            Triple("banana", "ሙዝ", "Muuzii"),
            Triple("juice", "ጭማቂ", "Cuunfaa"),
            Triple("biscuit", "ብስኩት", "Biskuutii"),
            Triple("candle", "ሻማ", "Shaamaa"),
            Triple("battery", "ባትሪ", "Baatirii"),
            Triple("notebook", "ደብተር", "Dabtara"),
            Triple("pen", "እስክሪብቶ", "Qalama")
        )
    }

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "english" to Schema.string(description = "Clean product name in English, keeping sizes/units like 1kg or 500ml"),
            "amharic" to Schema.string(description = "Natural Ethiopian retail product name in Amharic (Ge'ez script)"),
            "afaanOromo" to Schema.string(description = "Natural product name in Afaan Oromo")
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = translationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    fun matchLocalGlossary(inputName: String): TranslatedProductNames? {
        val clean = inputName.trim()
        if (clean.isBlank()) return null
        val lower = clean.lowercase()
        val match = localGlossary.firstOrNull { (en, am, om) ->
            lower == en || clean == am || lower == om.lowercase()
        }
        if (match != null) {
            return TranslatedProductNames(
                english = match.first.replaceFirstChar { it.uppercase() },
                amharic = match.second,
                afaanOromo = match.third,
                fromOfflineGlossary = true
            )
        }
        // Check keyword match preserving unit suffix (e.g. "Sugar 2kg" -> "ስኳር 2kg")
        val partial = localGlossary.firstOrNull { (en, _, _) -> lower.startsWith("$en ") }
        if (partial != null) {
            val suffix = clean.substring(partial.first.length).trim()
            return TranslatedProductNames(
                english = "${partial.first.replaceFirstChar { it.uppercase() }} $suffix",
                amharic = "${partial.second} $suffix",
                afaanOromo = "${partial.third} $suffix",
                fromOfflineGlossary = true
            )
        }
        return null
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary translation timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary translation hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun translateProductName(inputName: String): Result<TranslatedProductNames> {
        val clean = inputName.trim()
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Product name is empty"))
        return try {
            val prompt = """
                Translate the retail shop item name below accurately into all three languages:
                1. English
                2. Amharic (using Ethiopic script)
                3. Afaan Oromo (using Qubee Latin script)
                Keep quantities, weights, volumes, or brand codes intact (e.g., 1kg, 500ml, 250g).
                Item name: "$clean"
            """.trimIndent()

            val jsonText = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty translation response."))
            }

            val obj = JSONObject(jsonText)
            val en = obj.optString("english").trim().ifBlank { clean }
            val am = obj.optString("amharic").trim().ifBlank { clean }
            val om = obj.optString("afaanOromo").trim().ifBlank { clean }
            Result.success(TranslatedProductNames(english = en, amharic = am, afaanOromo = om))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out", e)
            Result.failure(Exception("Translation timed out. Check connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI translation failed", e)
            val causeChain = AppCheckDiagnostics.sanitizeForLog(
                AppCheckDiagnostics.collectCauseMessages(e)
            )
            Log.e(
                APP_CHECK_LOG_TAG,
                "AI failure source=ProductTranslation useLimitedUse=false class=${e.javaClass.name} message=${AppCheckDiagnostics.sanitizeForLog(e.message.orEmpty())} causes=$causeChain",
                e
            )
            val probe = AppCheckDiagnostics.probeTokenStatus()
            Log.e(APP_CHECK_LOG_TAG, "AppCheck probe (ProductTranslation): $probe")
            val tag = AppCheckDiagnostics.safeDiagnosticTag(e)
            Result.failure(Exception("$probe | $tag"))
        }
    }
}
