package com.example.core.backup

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.data.local.MiniShopBackupPayload
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class EncryptedBackupEnvelope(
    val format: String = "MINISHOP_BAK_V1",
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = 120_000,
    val cipher: String = "AES-256-GCM",
    val saltB64: String,
    val ivB64: String,
    val ciphertextB64: String,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class BackupInspection(
    val payload: MiniShopBackupPayload,
    val totalRecords: Int,
    val sourceFormatVersion: Int = payload.formatVersion,
    val sourceSchemaVersion: Int = payload.schemaVersion,
    val migrationSteps: List<String> = emptyList()
)

class BackupService(private val context: Context) {
    companion object {
        private const val FORMAT_MAGIC_V1 = "MINISHOP_BAK_V1"
        private const val FORMAT_MAGIC_V2_GZIP = "MINISHOP_BAK_V2"
        private const val MAX_DECOMPRESSED_BYTES = 25 * 1024 * 1024
        private const val ITERATIONS = 120_000
        private const val KEY_BITS = 256
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun tableCounts(payload: MiniShopBackupPayload): Map<String, Int> = linkedMapOf(
            "categories" to payload.categories.size,
            "measurement_units" to payload.measurementUnits.size,
            "shop_types" to payload.shopTypes.size,
            "products" to payload.products.size,
            "inventory_lots" to payload.inventoryLots.size,
            "sales" to payload.sales.size,
            "sale_items" to payload.saleItems.size,
            "payments" to payload.payments.size,
            "stock_movements" to payload.stockMovements.size,
            "suppliers" to payload.suppliers.size,
            "purchase_orders" to payload.purchaseOrders.size,
            "purchase_items" to payload.purchaseItems.size,
            "customers" to payload.customers.size,
            "expenses" to payload.expenses.size,
            "audit_logs" to payload.auditLogs.size,
            "shop_users" to payload.shopUsers.size,
            "support_tickets" to payload.supportTickets.size,
            "complaint_messages" to payload.complaintMessages.size,
            "product_batches" to payload.productBatches.size,
            "product_variants" to payload.productVariants.size,
            "serial_units" to payload.serialUnits.size,
            "repair_orders" to payload.repairOrders.size,
            "patient_profiles" to payload.patientProfiles.size,
            "prescription_records" to payload.prescriptionRecords.size,
            "restaurant_tables" to payload.restaurantTables.size,
            "kitchen_orders" to payload.kitchenOrders.size,
            "recipe_ingredients" to payload.recipeIngredients.size,
            "food_waste_logs" to payload.foodWasteLogs.size,
            "cashier_shifts" to payload.cashierShifts.size,
            "promotion_rules" to payload.promotionRules.size,
            "custom_roles" to payload.customRoles.size,
            "branches" to payload.branches.size,
            "departments" to payload.departments.size,
            "ai_conversations" to payload.aiConversations.size,
            "ai_messages" to payload.aiMessages.size,
            "sync_operations" to payload.syncOperations.size,
            "sync_checkpoints" to payload.syncCheckpoints.size,
            "businesses" to payload.businesses.size,
            "branch_inventory" to payload.branchInventory.size,
            "stock_transfers" to payload.stockTransfers.size,
            "stock_transfer_items" to payload.stockTransferItems.size,
            "accounts" to payload.accounts.size,
            "journal_entries" to payload.journalEntries.size,
            "journal_lines" to payload.journalLines.size,
            "accounting_periods" to payload.accountingPeriods.size,
            "stock_counts" to payload.stockCounts.size,
            "stock_count_items" to payload.stockCountItems.size,
            "stock_write_offs" to payload.stockWriteOffs.size,
            "purchase_returns" to payload.purchaseReturns.size,
            "cash_drawer_movements" to payload.cashDrawerMovements.size,
            "recurring_expenses" to payload.recurringExpenses.size
        )

        fun countRecords(payload: MiniShopBackupPayload): Int =
            tableCounts(payload).values.sum()
    }

    fun getLocalBackupDir(): File {
        return File(context.filesDir, "backups").apply { mkdirs() }
    }

    fun listLocalBackups(): List<File> {
        return getLocalBackupDir()
            .listFiles { f -> f.isFile && f.name.endsWith(".msbak") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun encryptBackup(passphrase: String, payload: MiniShopBackupPayload): String =
        encryptBackupInternal(passphrase, payload, compress = false)

    fun encryptBackupCompressed(passphrase: String, payload: MiniShopBackupPayload): String =
        encryptBackupInternal(passphrase, payload, compress = true)

    private fun encryptBackupInternal(
        passphrase: String,
        payload: MiniShopBackupPayload,
        compress: Boolean
    ): String {
        require(passphrase.length >= 6) { "Backup passphrase must be at least 6 characters" }
        val rawJsonBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val plainBytes = if (compress) gzipBytes(rawJsonBytes) else rawJsonBytes
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val aesKey = deriveAesKey(passphrase, salt, ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plainBytes)

        val envelope = EncryptedBackupEnvelope(
            format = if (compress) FORMAT_MAGIC_V2_GZIP else FORMAT_MAGIC_V1,
            saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            ciphertextB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            createdAtEpochMs = System.currentTimeMillis()
        )
        return json.encodeToString(envelope)
    }

    fun saveEncryptedBackupToAppStorage(passphrase: String, payload: MiniShopBackupPayload): File {
        val encrypted = encryptBackup(passphrase, payload)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(getLocalBackupDir(), "minishop_$stamp.msbak")
        outFile.writeText(encrypted, Charsets.UTF_8)
        return outFile
    }

    fun decryptAndInspectBackup(passphrase: String, rawEnvelopeJson: String): BackupInspection {
        require(passphrase.isNotEmpty()) { "Passphrase is required" }
        val envelope = json.decodeFromString<EncryptedBackupEnvelope>(rawEnvelopeJson)
        require(envelope.format == FORMAT_MAGIC_V1 || envelope.format == FORMAT_MAGIC_V2_GZIP) {
            "Unsupported backup file format"
        }

        val salt = Base64.decode(envelope.saltB64, Base64.NO_WRAP)
        val iv = Base64.decode(envelope.ivB64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(envelope.ciphertextB64, Base64.NO_WRAP)
        val aesKey = deriveAesKey(passphrase, salt, envelope.iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val decryptedBytes = cipher.doFinal(ciphertext)
        val jsonBytes = if (envelope.format == FORMAT_MAGIC_V2_GZIP) {
            gunzipBytesBounded(decryptedBytes)
        } else {
            decryptedBytes
        }
        val rawPayload = json.decodeFromString<MiniShopBackupPayload>(String(jsonBytes, Charsets.UTF_8))
        val migrated = BackupMigrator.migrate(rawPayload)

        return BackupInspection(
            payload = migrated.payload,
            totalRecords = countRecords(migrated.payload),
            sourceFormatVersion = migrated.sourceFormatVersion,
            sourceSchemaVersion = migrated.sourceSchemaVersion,
            migrationSteps = migrated.appliedSteps
        )
    }

    private fun gzipBytes(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(input) }
        return out.toByteArray()
    }

    private fun gunzipBytesBounded(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(input)).use { gis ->
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = gis.read(buf)
                if (read <= 0) break
                total += read
                require(total <= MAX_DECOMPRESSED_BYTES) { "Backup archive exceeds maximum safe size" }
                out.write(buf, 0, read)
            }
        }
        return out.toByteArray()
    }

    fun writeTextToUri(uri: Uri, content: String) {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Unable to open destination URI for writing")
    }

    fun readTextFromUri(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        } ?: throw IllegalStateException("Unable to open selected backup file")
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val keyBytes = factory.generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
