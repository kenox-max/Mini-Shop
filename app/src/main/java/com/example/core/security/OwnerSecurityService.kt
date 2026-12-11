package com.example.core.security

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

enum class UserRole {
    OWNER,
    CASHIER
}

enum class OwnerCredentialType {
    PASSWORD,
    PIN
}

@Serializable
data class ShopSettings(
    val shopName: String = "Fen Shop",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val shopType: String = "General Store",
    val city: String = "",
    val phone: String = "",
    val address: String = "",
    val currency: String = "ETB",
    val taxRateBps: Int = 0, // e.g., 1500 = 15.00%
    val taxInclusive: Boolean = false,
    val receiptHeader: String = "",
    val receiptFooter: String = "Thank you for shopping with us!",
    val allowNegativeStock: Boolean = false,
    val allowCashierFlexibleSelling: Boolean = false,
    val costingMethod: String = "FIFO", // FIFO or WEIGHTED_AVG
    val onboardingCompleted: Boolean = false,
    val referredByAgentId: String = "",
    val referredByAgentCode: String = "",
    val referredByAgentName: String = ""
)

data class PasswordStrengthResult(
    val isValid: Boolean,
    val hasMinLength: Boolean,
    val hasUpper: Boolean,
    val hasLower: Boolean,
    val hasDigit: Boolean
) {
    val score: Int
        get() = listOf(hasMinLength, hasUpper, hasLower, hasDigit).count { it }
}

sealed class VerifyPasswordResult {
    data object Success : VerifyPasswordResult()
    data class WrongPassword(val attemptsRemaining: Int) : VerifyPasswordResult()
    data class LockedOut(val remainingSeconds: Long) : VerifyPasswordResult()
    data object NotConfigured : VerifyPasswordResult()
}

enum class DriveBackupSyncStatus {
    DISABLED,
    IDLE,
    BACKING_UP,
    SUCCESS,
    OFFLINE_PENDING,
    NEEDS_PERMISSION,
    ERROR
}

data class DriveBackupStatusSnapshot(
    val enabled: Boolean = false,
    val accountEmail: String = "",
    val syncStatus: DriveBackupSyncStatus = DriveBackupSyncStatus.DISABLED,
    val lastBackupMs: Long = 0L,
    val lastRecordCount: Int = 0,
    val lastSizeBytes: Long = 0L,
    val lastError: String = "",
    val lastFileId: String = ""
)

class SecureKeyValueStore(context: Context, prefsName: String = "minishop_secure_prefs") {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    companion object {
        private const val KEY_ALIAS = "MiniShopMasterAesKey"

        @Volatile
        private var cachedKey: SecretKey? = null
    }

    private fun getOrCreateKey(): SecretKey? {
        cachedKey?.let { return it }
        return synchronized(SecureKeyValueStore::class.java) {
            cachedKey?.let { return@synchronized it }
            try {
                val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
                if (existing != null) {
                    cachedKey = existing
                    return@synchronized existing
                }
                val keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    "AndroidKeyStore"
                )
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGenerator.init(spec)
                keyGenerator.generateKey().also { cachedKey = it }
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun putString(key: String, value: String) {
        val secretKey = getOrCreateKey()
        val stored = if (secretKey != null) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val enc = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            "ENC1:${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(enc, Base64.NO_WRAP)}"
        } else {
            "PLAIN:$value"
        }
        prefs.edit().putString(key, stored).apply()
    }

    fun getString(key: String): String? {
        val raw = prefs.getString(key, null) ?: return null
        if (raw.startsWith("PLAIN:")) return raw.removePrefix("PLAIN:")
        if (raw.startsWith("ENC1:")) {
            return try {
                val parts = raw.split(":", limit = 3)
                if (parts.size != 3) return null
                val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                val enc = Base64.decode(parts[2], Base64.NO_WRAP)
                val secretKey = getOrCreateKey() ?: return null
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
                String(cipher.doFinal(enc), Charsets.UTF_8)
            } catch (_: Throwable) {
                null
            }
        }
        return raw
    }

    fun putInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
    fun getInt(key: String, default: Int = 0): Int = prefs.getInt(key, default)
    fun putLong(key: String, value: Long) = prefs.edit().putLong(key, value).apply()
    fun getLong(key: String, default: Long = 0L): Long = prefs.getLong(key, default)
    fun putBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    fun getBoolean(key: String, default: Boolean = false): Boolean = prefs.getBoolean(key, default)
    fun remove(key: String) = prefs.edit().remove(key).apply()
}

class OwnerSecurityService(
    private val store: SecureKeyValueStore,
    private val deviceIdProvider: () -> String = { "default-device" },
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    constructor(context: Context) : this(
        store = SecureKeyValueStore(context),
        deviceIdProvider = { resolveHardwareDeviceId(context) }
    )

    companion object {
        private const val KEY_HASH = "owner_pwd_hash"
        private const val KEY_SALT = "owner_pwd_salt"
        private const val KEY_CRED_TYPE = "owner_cred_type"
        private const val KEY_FAIL_COUNT = "owner_pwd_fail_count"
        private const val KEY_LOCKOUT_UNTIL = "owner_pwd_lockout_until"
        private const val KEY_ROLE = "current_user_role"
        private const val KEY_ACTIVE_CASHIER_NAME = "active_cashier_name"
        private const val KEY_SHOP_SETTINGS = "shop_settings_json"
        private const val KEY_PENDING_PROFILE_CLOUD_SYNC = "pending_profile_cloud_sync"
        private const val KEY_APP_LAUNCH_LOCK = "owner_app_launch_lock"

        // Google Drive auto-backup keys
        private const val KEY_DRIVE_AUTO_ENABLED = "drive_auto_backup_enabled"
        private const val KEY_DRIVE_PASSPHRASE = "drive_auto_backup_passphrase"
        private const val KEY_DRIVE_ACCOUNT_EMAIL = "drive_auto_backup_email"
        private const val KEY_DRIVE_SYNC_STATUS = "drive_auto_backup_status"
        private const val KEY_DRIVE_LAST_MS = "drive_auto_backup_last_ms"
        private const val KEY_DRIVE_LAST_RECORDS = "drive_auto_backup_last_records"
        private const val KEY_DRIVE_LAST_BYTES = "drive_auto_backup_last_bytes"
        private const val KEY_DRIVE_LAST_ERROR = "drive_auto_backup_last_error"
        private const val KEY_DRIVE_LAST_FILE_ID = "drive_auto_backup_last_file_id"

        // Developer first-time device activation keys (never exported in backups)
        private const val KEY_DEV_ACTIVATION_PROOF = "dev_activation_device_proof"
        private const val KEY_DEV_FAIL_COUNT = "dev_gate_fail_count"
        private const val KEY_DEV_LOCKOUT_UNTIL = "dev_gate_lockout_until"
        private const val DEV_GATE_SALT = "minishop-dev-v1:"
        // SHA-256 of "minishop-dev-v1:MMHkng@123"
        private const val DEV_GATE_DIGEST_HEX =
            "f91a2d616779c90cf3d214566968e0b00658e52b7821ed0cb8df23f7e5b6bd33"

        private const val ITERATIONS = 120_000
        private const val KEY_BITS = 256
        const val MAX_FAILURES = 5
        const val LOCKOUT_DURATION_MS = 5 * 60 * 1000L
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        @SuppressLint("HardwareIds")
        fun resolveHardwareDeviceId(context: Context): String {
            val androidId = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            }.getOrNull().orEmpty()
            val hw = "${Build.BRAND}:${Build.MODEL}:${Build.DEVICE}"
            return if (androidId.isNotBlank()) "$androidId|$hw" else "${context.packageName}|$hw"
        }
    }

    // --- Developer First-Time Device Gate (Bound to Current Device Hardware ID) ---

    fun getDeviceActivationId(): String = deviceIdProvider()

    fun isDeviceActivatedByDeveloper(): Boolean {
        val storedProof = store.getString(KEY_DEV_ACTIVATION_PROOF) ?: return false
        val expectedProof = computeDeviceBindingProof(deviceIdProvider())
        return MessageDigest.isEqual(
            storedProof.toByteArray(Charsets.UTF_8),
            expectedProof.toByteArray(Charsets.UTF_8)
        )
    }

    fun getRemainingDevLockoutSeconds(): Long {
        val until = store.getLong(KEY_DEV_LOCKOUT_UNTIL, 0L)
        val now = nowProvider()
        return if (until > now) ((until - now) + 999L) / 1000L else 0L
    }

    fun verifyAndActivateDevice(developerPassword: String): VerifyPasswordResult {
        val lockoutSecs = getRemainingDevLockoutSeconds()
        if (lockoutSecs > 0L) {
            return VerifyPasswordResult.LockedOut(lockoutSecs)
        }
        val candidateHash = sha256Hex("$DEV_GATE_SALT$developerPassword")
        val matches = MessageDigest.isEqual(
            candidateHash.toByteArray(Charsets.UTF_8),
            DEV_GATE_DIGEST_HEX.toByteArray(Charsets.UTF_8)
        )
        return if (matches) {
            store.putString(KEY_DEV_ACTIVATION_PROOF, computeDeviceBindingProof(deviceIdProvider()))
            store.putInt(KEY_DEV_FAIL_COUNT, 0)
            store.putLong(KEY_DEV_LOCKOUT_UNTIL, 0L)
            VerifyPasswordResult.Success
        } else {
            val nextFails = store.getInt(KEY_DEV_FAIL_COUNT, 0) + 1
            if (nextFails >= MAX_FAILURES) {
                store.putInt(KEY_DEV_FAIL_COUNT, 0)
                store.putLong(KEY_DEV_LOCKOUT_UNTIL, nowProvider() + LOCKOUT_DURATION_MS)
                VerifyPasswordResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
            } else {
                store.putInt(KEY_DEV_FAIL_COUNT, nextFails)
                VerifyPasswordResult.WrongPassword(MAX_FAILURES - nextFails)
            }
        }
    }

    private fun computeDeviceBindingProof(deviceId: String): String =
        sha256Hex("dev-bind:$DEV_GATE_DIGEST_HEX:$deviceId")

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    // --- Owner Password / PIN Security ---

    fun isOwnerPasswordSet(): Boolean =
        !store.getString(KEY_HASH).isNullOrBlank() && !store.getString(KEY_SALT).isNullOrBlank()

    fun getOwnerCredentialType(): OwnerCredentialType {
        val raw = store.getString(KEY_CRED_TYPE) ?: OwnerCredentialType.PASSWORD.name
        return runCatching { OwnerCredentialType.valueOf(raw) }.getOrDefault(OwnerCredentialType.PASSWORD)
    }

    fun isAppLaunchLockEnabled(): Boolean =
        isOwnerPasswordSet() && store.getBoolean(KEY_APP_LAUNCH_LOCK, true)

    fun setAppLaunchLockEnabled(enabled: Boolean) {
        store.putBoolean(KEY_APP_LAUNCH_LOCK, enabled)
    }

    fun getCurrentRole(): UserRole {
        if (!isOwnerPasswordSet()) return UserRole.OWNER
        val raw = store.getString(KEY_ROLE) ?: UserRole.CASHIER.name
        return runCatching { UserRole.valueOf(raw) }.getOrDefault(UserRole.CASHIER)
    }

    fun setCurrentRole(role: UserRole) {
        store.putString(KEY_ROLE, role.name)
    }

    fun getActiveCashierName(): String =
        store.getString(KEY_ACTIVE_CASHIER_NAME)?.takeIf { it.isNotBlank() } ?: "Owner"

    fun setActiveCashierName(name: String) {
        if (name.isNotBlank()) store.putString(KEY_ACTIVE_CASHIER_NAME, name.trim())
    }

    fun getShopSettings(): ShopSettings {
        val raw = store.getString(KEY_SHOP_SETTINGS) ?: return ShopSettings()
        return runCatching { json.decodeFromString<ShopSettings>(raw) }.getOrDefault(ShopSettings())
    }

    fun saveShopSettings(settings: ShopSettings) {
        val cleaned = settings.copy(
            shopName = settings.shopName.trim().ifBlank { "Fen Shop" },
            currency = settings.currency.trim().ifBlank { "ETB" },
            taxRateBps = settings.taxRateBps.coerceIn(0, 5000)
        )
        store.putString(KEY_SHOP_SETTINGS, json.encodeToString(cleaned))
    }

    fun isPendingProfileCloudSync(): Boolean =
        store.getBoolean(KEY_PENDING_PROFILE_CLOUD_SYNC, false)

    fun setPendingProfileCloudSync(pending: Boolean) {
        store.putBoolean(KEY_PENDING_PROFILE_CLOUD_SYNC, pending)
    }

    fun getShopName(): String = getShopSettings().shopName

    fun setShopName(name: String) {
        if (name.isNotBlank()) {
            saveShopSettings(getShopSettings().copy(shopName = name.trim()))
        }
    }

    fun validatePinFormat(pin: String): Boolean =
        pin.length in 4..8 && pin.all { it.isDigit() }

    fun validatePasswordStrength(password: String): PasswordStrengthResult {
        val hasMinLength = password.length >= 8
        val hasUpper = password.any { it.isUpperCase() }
        val hasLower = password.any { it.isLowerCase() }
        val hasDigit = password.any { it.isDigit() }
        return PasswordStrengthResult(
            isValid = hasMinLength && hasUpper && hasLower && hasDigit,
            hasMinLength = hasMinLength,
            hasUpper = hasUpper,
            hasLower = hasLower,
            hasDigit = hasDigit
        )
    }

    // Uses salted PBKDF2-HMAC-SHA-256 (120,000 iterations) because Android's built-in JCA
    // SecretKeyFactory natively supports PBKDF2WithHmacSHA256 without native Argon2id JNI binaries.
    fun setOwnerPassword(newPassword: String) {
        val strength = validatePasswordStrength(newPassword)
        require(strength.isValid) {
            "Password must be at least 8 characters with uppercase, lowercase, and a digit"
        }
        storeCredential(newPassword, OwnerCredentialType.PASSWORD)
    }

    fun setOwnerPin(newPin: String) {
        require(validatePinFormat(newPin)) {
            "PIN must be 4 to 8 numeric digits"
        }
        storeCredential(newPin, OwnerCredentialType.PIN)
    }

    private fun storeCredential(secret: String, type: OwnerCredentialType) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val derived = derivePbkdf2(secret, salt)
        store.putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
        store.putString(KEY_HASH, Base64.encodeToString(derived, Base64.NO_WRAP))
        store.putString(KEY_CRED_TYPE, type.name)
        store.putInt(KEY_FAIL_COUNT, 0)
        store.putLong(KEY_LOCKOUT_UNTIL, 0L)
        store.putString(KEY_ROLE, UserRole.OWNER.name)
    }

    fun getRemainingLockoutSeconds(): Long {
        val until = store.getLong(KEY_LOCKOUT_UNTIL, 0L)
        val now = nowProvider()
        return if (until > now) ((until - now) + 999L) / 1000L else 0L
    }

    fun getFailedAttempts(): Int = store.getInt(KEY_FAIL_COUNT, 0)

    fun verifyOwnerPassword(candidate: String): VerifyPasswordResult {
        if (!isOwnerPasswordSet()) return VerifyPasswordResult.NotConfigured
        val lockoutSecs = getRemainingLockoutSeconds()
        if (lockoutSecs > 0L) {
            return VerifyPasswordResult.LockedOut(lockoutSecs)
        }

        val saltB64 = store.getString(KEY_SALT) ?: return VerifyPasswordResult.NotConfigured
        val hashB64 = store.getString(KEY_HASH) ?: return VerifyPasswordResult.NotConfigured
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expected = Base64.decode(hashB64, Base64.NO_WRAP)
        val actual = derivePbkdf2(candidate, salt)

        return if (MessageDigest.isEqual(expected, actual)) {
            store.putInt(KEY_FAIL_COUNT, 0)
            store.putLong(KEY_LOCKOUT_UNTIL, 0L)
            VerifyPasswordResult.Success
        } else {
            val nextFails = store.getInt(KEY_FAIL_COUNT, 0) + 1
            if (nextFails >= MAX_FAILURES) {
                store.putInt(KEY_FAIL_COUNT, 0)
                store.putLong(KEY_LOCKOUT_UNTIL, nowProvider() + LOCKOUT_DURATION_MS)
                VerifyPasswordResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
            } else {
                store.putInt(KEY_FAIL_COUNT, nextFails)
                VerifyPasswordResult.WrongPassword(MAX_FAILURES - nextFails)
            }
        }
    }

    private fun derivePbkdf2(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    // --- Google Drive Auto-Backup Settings & Status ---

    fun getDriveBackupStatus(): DriveBackupStatusSnapshot {
        val enabled = store.getBoolean(KEY_DRIVE_AUTO_ENABLED, false)
        val rawStatus = store.getString(KEY_DRIVE_SYNC_STATUS)
        val status = runCatching {
            if (rawStatus.isNullOrBlank()) null else DriveBackupSyncStatus.valueOf(rawStatus)
        }.getOrNull() ?: if (enabled) DriveBackupSyncStatus.IDLE else DriveBackupSyncStatus.DISABLED

        return DriveBackupStatusSnapshot(
            enabled = enabled,
            accountEmail = store.getString(KEY_DRIVE_ACCOUNT_EMAIL).orEmpty(),
            syncStatus = if (!enabled) DriveBackupSyncStatus.DISABLED else status,
            lastBackupMs = store.getLong(KEY_DRIVE_LAST_MS, 0L),
            lastRecordCount = store.getInt(KEY_DRIVE_LAST_RECORDS, 0),
            lastSizeBytes = store.getLong(KEY_DRIVE_LAST_BYTES, 0L),
            lastError = store.getString(KEY_DRIVE_LAST_ERROR).orEmpty(),
            lastFileId = store.getString(KEY_DRIVE_LAST_FILE_ID).orEmpty()
        )
    }

    fun enableDriveAutoBackup(passphrase: String, accountEmail: String) {
        require(passphrase.length >= 6) { "Backup password must be at least 6 characters" }
        store.putBoolean(KEY_DRIVE_AUTO_ENABLED, true)
        store.putString(KEY_DRIVE_PASSPHRASE, passphrase)
        if (accountEmail.isNotBlank()) {
            store.putString(KEY_DRIVE_ACCOUNT_EMAIL, accountEmail.trim())
        }
        store.putString(KEY_DRIVE_SYNC_STATUS, DriveBackupSyncStatus.IDLE.name)
        store.putString(KEY_DRIVE_LAST_ERROR, "")
    }

    fun disableDriveAutoBackup() {
        store.putBoolean(KEY_DRIVE_AUTO_ENABLED, false)
        store.remove(KEY_DRIVE_PASSPHRASE)
        store.putString(KEY_DRIVE_SYNC_STATUS, DriveBackupSyncStatus.DISABLED.name)
        store.putString(KEY_DRIVE_LAST_ERROR, "")
    }

    fun getDriveBackupPassphrase(): String? = store.getString(KEY_DRIVE_PASSPHRASE)?.takeIf { it.length >= 6 }

    fun updateDriveBackupStatus(
        status: DriveBackupSyncStatus,
        lastBackupMs: Long? = null,
        recordCount: Int? = null,
        sizeBytes: Long? = null,
        errorMessage: String? = null,
        fileId: String? = null,
        accountEmail: String? = null
    ) {
        store.putString(KEY_DRIVE_SYNC_STATUS, status.name)
        if (lastBackupMs != null) store.putLong(KEY_DRIVE_LAST_MS, lastBackupMs)
        if (recordCount != null) store.putInt(KEY_DRIVE_LAST_RECORDS, recordCount)
        if (sizeBytes != null) store.putLong(KEY_DRIVE_LAST_BYTES, sizeBytes)
        if (errorMessage != null) store.putString(KEY_DRIVE_LAST_ERROR, errorMessage)
        if (fileId != null) store.putString(KEY_DRIVE_LAST_FILE_ID, fileId)
        if (!accountEmail.isNullOrBlank()) store.putString(KEY_DRIVE_ACCOUNT_EMAIL, accountEmail.trim())
    }
}
