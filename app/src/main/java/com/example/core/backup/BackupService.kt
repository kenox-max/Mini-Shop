package com.example.core.backup

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.data.local.MiniShopBackupPayload
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    val totalRecords: Int
)

class BackupService(private val context: Context) {
    companion object {
        private const val FORMAT_MAGIC = "MINISHOP_BAK_V1"
        private const val ITERATIONS = 120_000
        private const val KEY_BITS = 256
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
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

    fun encryptBackup(passphrase: String, payload: MiniShopBackupPayload): String {
        require(passphrase.length >= 6) { "Backup passphrase must be at least 6 characters" }
        val plainBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val aesKey = deriveAesKey(passphrase, salt, ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plainBytes)

        val envelope = EncryptedBackupEnvelope(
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
        require(envelope.format == FORMAT_MAGIC) { "Unsupported backup file format" }

        val salt = Base64.decode(envelope.saltB64, Base64.NO_WRAP)
        val iv = Base64.decode(envelope.ivB64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(envelope.ciphertextB64, Base64.NO_WRAP)
        val aesKey = deriveAesKey(passphrase, salt, envelope.iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(ciphertext)
        val payload = json.decodeFromString<MiniShopBackupPayload>(String(plainBytes, Charsets.UTF_8))

        val totalRecords = payload.categories.size +
            payload.products.size +
            payload.sales.size +
            payload.saleItems.size +
            payload.payments.size +
            payload.stockMovements.size +
            payload.suppliers.size +
            payload.purchaseOrders.size +
            payload.purchaseItems.size +
            payload.customers.size +
            payload.expenses.size

        return BackupInspection(payload = payload, totalRecords = totalRecords)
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
