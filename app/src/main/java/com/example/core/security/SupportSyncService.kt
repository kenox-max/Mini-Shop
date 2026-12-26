package com.example.core.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.example.data.local.SupportTicketEntity
import kotlinx.serialization.Serializable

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

    // Legacy HTTP /api/v1/support/tickets endpoints removed in Phase 5.
    // Complaints & replies sync securely through Cloud Firestore (`complaints/{ticketId}`).
    suspend fun submitTicketOnline(
        portalUrl: String,
        ticket: SupportTicketEntity,
        ownerName: String,
        phone: String
    ): Result<SupportTicketEntity> =
        Result.failure(UnsupportedOperationException("Use Firestore support submission instead of legacy HTTP portal."))

    suspend fun fetchTicketUpdates(
        portalUrl: String,
        deviceId: String
    ): Result<List<RemoteTicketReply>> = Result.success(emptyList())

    fun buildDiagnosticMessage(
        ticket: SupportTicketEntity,
        settings: ShopSettings,
        productCount: Int,
        salesCount: Int
    ): String {
        return buildString {
            appendLine("=== Fen Shop Support Request ===")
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
