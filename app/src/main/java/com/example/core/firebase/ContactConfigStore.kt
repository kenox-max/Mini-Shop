package com.example.core.firebase

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ContactConfig(
    val officialEmail: String = "",
    val supportPhone: String = "",
    val websiteUrl: String = "",
    val telegramUrl: String = "",
    val facebookUrl: String = "",
    val tiktokUrl: String = "",
    val xUrl: String = "",
    val instagramUrl: String = "",
    val youtubeUrl: String = ""
)

class ContactConfigStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "minishop_contact_cache",
        Context.MODE_PRIVATE
    )
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun getCached(): ContactConfig {
        val raw = prefs.getString("contact_json", null) ?: return ContactConfig()
        return runCatching { json.decodeFromString<ContactConfig>(raw) }.getOrDefault(ContactConfig())
    }

    fun saveCached(config: ContactConfig) {
        prefs.edit().putString("contact_json", json.encodeToString(config)).apply()
    }
}
