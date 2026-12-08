package com.example.core.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.example.data.local.SupportTicketEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@Serializable
data class SupportSubmitPayload(
    val ticketCode: String,
    val deviceId: String,
    val shopName: String,
    val ownerName: String,
    val phone: String,
    val category: String,
    val subject: String,
    val message: String,
    val createdAt: Long
)

@Serializable
data class RemoteTicketReply(
    val ticketCode: String,
    val status: String = "SUBMITTED",
    val developerSolution: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

class SupportSyncService(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun submitTicketOnline(
        portalUrl: String,
        ticket: SupportTicketEntity,
        ownerName: String,
        phone: String
    ): Result<SupportTicketEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = validatePortalUrl(portalUrl)
            val bodyJson = json.encodeToString(
                SupportSubmitPayload(
                    ticketCode = ticket.ticketCode,
                    deviceId = ticket.deviceId,
                    shopName = ticket.shopName,
                    ownerName = ownerName,
                    phone = phone,
                    category = ticket.category,
                    subject = ticket.subject,
                    message = ticket.message,
                    createdAt = ticket.createdAt
                )
            )
            val req = Request.Builder()
                .url("$cleanUrl/api/v1/support/tickets")
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Portal returned HTTP ${resp.code}: $respBody")
                }
                val reply = runCatching { json.decodeFromString<RemoteTicketReply>(respBody) }
                    .getOrNull()
                ticket.copy(
                    status = reply?.status?.ifBlank { "SUBMITTED" } ?: "SUBMITTED",
                    developerSolution = reply?.developerSolution ?: ticket.developerSolution,
                    portalUrl = cleanUrl,
                    updatedAt = reply?.updatedAt ?: System.currentTimeMillis()
                )
            }
        }
    }

    suspend fun fetchTicketUpdates(
        portalUrl: String,
        deviceId: String
    ): Result<List<RemoteTicketReply>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = validatePortalUrl(portalUrl)
            val encoded = URLEncoder.encode(deviceId, Charsets.UTF_8.name())
            val req = Request.Builder()
                .url("$cleanUrl/api/v1/support/tickets?deviceId=$encoded")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Portal returned HTTP ${resp.code}: $respBody")
                }
                if (respBody.isBlank()) emptyList()
                else json.decodeFromString<List<RemoteTicketReply>>(respBody)
            }
        }
    }

    fun buildDiagnosticMessage(
        ticket: SupportTicketEntity,
        settings: ShopSettings,
        productCount: Int,
        salesCount: Int
    ): String {
        return buildString {
            appendLine("=== Mini Shop Support Request ===")
            appendLine("Ticket: ${ticket.ticketCode}")
            appendLine("Shop: ${settings.shopName}")
            if (settings.ownerName.isNotBlank()) appendLine("Owner: ${settings.ownerName}")
            if (settings.phone.isNotBlank()) appendLine("Phone: ${settings.phone}")
            appendLine("Device ID: ${ticket.deviceId}")
            appendLine("Category: ${ticket.category}")
            appendLine("Subject: ${ticket.subject}")
            appendLine("Catalog/Sales: $productCount items, $salesCount sales")
            appendLine("--- Problem Description ---")
            appendLine(ticket.message)
        }.trim()
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun shareSupportPacket(title: String, messageBody: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, messageBody)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun validatePortalUrl(portalUrl: String): String {
        val clean = portalUrl.trim().trimEnd('/')
        require(clean.startsWith("https://") || clean.startsWith("http://")) {
            "Developer portal URL must start with https:// or http://"
        }
        return clean
    }
}
