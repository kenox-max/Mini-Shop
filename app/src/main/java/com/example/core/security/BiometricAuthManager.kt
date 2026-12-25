package com.example.core.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class BiometricAutoLockTimeout(val minutes: Int, val durationMs: Long) {
    IMMEDIATE(0, 0L),
    ONE_MINUTE(1, 60_000L),
    FIVE_MINUTES(5, 300_000L),
    FIFTEEN_MINUTES(15, 900_000L);

    companion object {
        fun fromName(raw: String?): BiometricAutoLockTimeout =
            entries.firstOrNull { it.name == raw } ?: IMMEDIATE
    }
}

enum class BiometricAvailability {
    READY_STRONG,
    READY_WEAK_ONLY,
    NONE_ENROLLED,
    HARDWARE_UNAVAILABLE,
    UNSUPPORTED,
    SECURITY_UPDATE_REQUIRED;

    val isReady: Boolean
        get() = this == READY_STRONG || this == READY_WEAK_ONLY
}

enum class BiometricAuthStrength {
    STRONG,
    WEAK_FALLBACK,
    NONE;

    companion object {
        fun fromName(raw: String?): BiometricAuthStrength =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

data class BiometricUserConfig(
    val enabled: Boolean = false,
    val requireOnReopen: Boolean = true,
    val autoLockTimeout: BiometricAutoLockTimeout = BiometricAutoLockTimeout.IMMEDIATE,
    val requireForSensitiveOps: Boolean = false,
    val enrolledAtMs: Long = 0L,
    val allowWeakFallback: Boolean = false,
    val strength: BiometricAuthStrength = BiometricAuthStrength.NONE
)

data class BiometricSecurityUiState(
    val accountUid: String = "",
    val accountEmail: String = "",
    val isEmployee: Boolean = false,
    val availability: BiometricAvailability = BiometricAvailability.UNSUPPORTED,
    val config: BiometricUserConfig = BiometricUserConfig(),
    val enrollmentPromptDismissed: Boolean = false,
    val keyInvalidatedNotice: String? = null
) {
    val isActiveForUnlock: Boolean
        get() = BiometricPolicy.canUnlockWithBiometric(
            accountUid = accountUid,
            config = config,
            availability = availability,
            isSessionAuthenticated = accountUid.isNotBlank(),
            isAccountRestricted = false
        )
}

sealed class BiometricPromptOutcome {
    data object Success : BiometricPromptOutcome()
    data object Cancelled : BiometricPromptOutcome()
    data object FallbackRequested : BiometricPromptOutcome()
    data object KeyInvalidated : BiometricPromptOutcome()
    data object NoBoundAccount : BiometricPromptOutcome()
    data class Error(
        val errorCode: Int,
        val message: String,
        val isLockout: Boolean = false
    ) : BiometricPromptOutcome()
}

/**
 * Pure, testable security rules for account-bound biometric unlocking.
 */
object BiometricPolicy {
    const val LOCAL_OWNER_UID = "local_owner"
    private const val ALIAS_PREFIX = "fenshop_bio_"

    fun accountScopeHash(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(uid.trim().toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    fun keystoreAlias(uid: String): String = "$ALIAS_PREFIX${accountScopeHash(uid)}"

    fun resolveActiveAccountUid(firebaseUid: String?, firebaseReady: Boolean): String {
        val clean = firebaseUid?.trim().orEmpty()
        if (clean.isNotBlank()) return clean
        return if (!firebaseReady) LOCAL_OWNER_UID else ""
    }

    fun shouldLockAfterBackground(
        lastBackgroundedAtMs: Long,
        nowMs: Long,
        timeout: BiometricAutoLockTimeout,
        isBiometricReopenLockActive: Boolean,
        isOwnerPinLaunchLockActive: Boolean
    ): Boolean {
        if (!isBiometricReopenLockActive && !isOwnerPinLaunchLockActive) return false
        if (lastBackgroundedAtMs <= 0L) return false
        if (isOwnerPinLaunchLockActive && !isBiometricReopenLockActive) return true
        if (timeout == BiometricAutoLockTimeout.IMMEDIATE) return true
        val elapsedMs = (nowMs - lastBackgroundedAtMs).coerceAtLeast(0L)
        return elapsedMs >= timeout.durationMs
    }

    fun canOfferEnrollment(
        availability: BiometricAvailability,
        alreadyEnabled: Boolean,
        dismissedForAccount: Boolean,
        isAccountAuthenticated: Boolean,
        isAccountRestricted: Boolean
    ): Boolean {
        if (!isAccountAuthenticated || isAccountRestricted) return false
        if (alreadyEnabled || dismissedForAccount) return false
        return availability.isReady
    }

    fun canUnlockWithBiometric(
        accountUid: String,
        config: BiometricUserConfig,
        availability: BiometricAvailability,
        isSessionAuthenticated: Boolean,
        isAccountRestricted: Boolean
    ): Boolean {
        if (accountUid.isBlank() || !isSessionAuthenticated || isAccountRestricted) return false
        if (!config.enabled) return false
        return when (config.strength) {
            BiometricAuthStrength.STRONG -> availability == BiometricAvailability.READY_STRONG
            BiometricAuthStrength.WEAK_FALLBACK -> config.allowWeakFallback && availability.isReady
            BiometricAuthStrength.NONE -> false
        }
    }

    fun shouldRequireBiometricForSensitiveOp(
        accountUid: String,
        config: BiometricUserConfig,
        availability: BiometricAvailability,
        isAccountRestricted: Boolean
    ): Boolean {
        if (!config.requireForSensitiveOps) return false
        return canUnlockWithBiometric(
            accountUid = accountUid,
            config = config,
            availability = availability,
            isSessionAuthenticated = accountUid.isNotBlank(),
            isAccountRestricted = isAccountRestricted
        )
    }
}

/**
 * Per-account biometric configuration stored inside Android Keystore-backed [SecureKeyValueStore].
 * Never stores passwords, tokens, PINs, or biometric data — only preferences and an encrypted
 * 32-byte random local unlock nonce used to verify Keystore cryptographic binding.
 */
class BiometricConfigStore(private val store: SecureKeyValueStore) {
    constructor(context: Context) : this(SecureKeyValueStore(context))

    private fun keyPrefix(uid: String) = "bio_${BiometricPolicy.accountScopeHash(uid)}_"

    fun getConfig(uid: String): BiometricUserConfig {
        if (uid.isBlank()) return BiometricUserConfig()
        val p = keyPrefix(uid)
        val enabled = store.getBoolean("${p}enabled", false)
        return BiometricUserConfig(
            enabled = enabled,
            requireOnReopen = store.getBoolean("${p}require_reopen", true),
            autoLockTimeout = BiometricAutoLockTimeout.fromName(store.getString("${p}timeout")),
            requireForSensitiveOps = store.getBoolean("${p}sensitive_ops", false),
            enrolledAtMs = store.getLong("${p}enrolled_at", 0L),
            allowWeakFallback = store.getBoolean("${p}allow_weak", false),
            strength = BiometricAuthStrength.fromName(store.getString("${p}strength"))
        )
    }

    fun saveConfig(uid: String, config: BiometricUserConfig) {
        if (uid.isBlank()) return
        val p = keyPrefix(uid)
        store.putBoolean("${p}enabled", config.enabled)
        store.putBoolean("${p}require_reopen", config.requireOnReopen)
        store.putString("${p}timeout", config.autoLockTimeout.name)
        store.putBoolean("${p}sensitive_ops", config.requireForSensitiveOps)
        store.putLong("${p}enrolled_at", config.enrolledAtMs)
        store.putBoolean("${p}allow_weak", config.allowWeakFallback)
        store.putString("${p}strength", config.strength.name)
    }

    fun isPromptDismissed(uid: String): Boolean {
        if (uid.isBlank()) return false
        return store.getBoolean("${keyPrefix(uid)}prompt_dismissed", false)
    }

    fun setPromptDismissed(uid: String, dismissed: Boolean) {
        if (uid.isBlank()) return
        store.putBoolean("${keyPrefix(uid)}prompt_dismissed", dismissed)
    }

    fun saveEncryptedNonce(uid: String, iv: ByteArray, ciphertext: ByteArray) {
        if (uid.isBlank()) return
        val p = keyPrefix(uid)
        val encoded = "${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ciphertext, Base64.NO_WRAP)}"
        store.putString("${p}nonce_blob", encoded)
    }

    fun getEncryptedNonce(uid: String): Pair<ByteArray, ByteArray>? {
        if (uid.isBlank()) return null
        val raw = store.getString("${keyPrefix(uid)}nonce_blob") ?: return null
        val parts = raw.split(":", limit = 2)
        if (parts.size != 2) return null
        return runCatching {
            Base64.decode(parts[0], Base64.NO_WRAP) to Base64.decode(parts[1], Base64.NO_WRAP)
        }.getOrNull()
    }

    fun clearNonce(uid: String) {
        if (uid.isBlank()) return
        store.remove("${keyPrefix(uid)}nonce_blob")
    }

    fun clearEnrollment(uid: String) {
        if (uid.isBlank()) return
        val existing = getConfig(uid)
        saveConfig(
            uid,
            existing.copy(
                enabled = false,
                enrolledAtMs = 0L,
                strength = BiometricAuthStrength.NONE
            )
        )
        clearNonce(uid)
    }

    fun setLastBoundUid(uid: String?) {
        if (uid.isNullOrBlank()) {
            store.remove(KEY_LAST_BOUND_UID)
        } else {
            store.putString(KEY_LAST_BOUND_UID, uid)
        }
    }

    fun getLastBoundUid(): String? = store.getString(KEY_LAST_BOUND_UID)?.takeIf { it.isNotBlank() }

    companion object {
        private const val KEY_LAST_BOUND_UID = "bio_last_bound_uid"
    }
}

/**
 * Manages hardware-backed Android Keystore keys bound to Class 3 biometric verification.
 */
object BiometricCryptoProvider {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val NONCE_BYTES = 32

    private fun loadKeyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    fun deleteKey(uid: String) {
        if (uid.isBlank()) return
        runCatching {
            val ks = loadKeyStore()
            val alias = BiometricPolicy.keystoreAlias(uid)
            if (ks.containsAlias(alias)) {
                ks.deleteEntry(alias)
            }
        }
    }

    private fun generateKey(uid: String): SecretKey {
        deleteKey(uid)
        val alias = BiometricPolicy.keystoreAlias(uid)
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUnlockedDeviceRequired(true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }

        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }

    private fun getExistingKey(uid: String): SecretKey? = runCatching {
        val ks = loadKeyStore()
        ks.getKey(BiometricPolicy.keystoreAlias(uid), null) as? SecretKey
    }.getOrNull()

    fun createEnrollmentCipher(uid: String): Cipher? = runCatching {
        val key = generateKey(uid)
        Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key)
        }
    }.getOrNull()

    /**
     * Returns null if key is missing/invalidated; throws [KeyPermanentlyInvalidatedException] when
     * biometrics were changed on the device after enrollment.
     */
    fun createUnlockCipher(uid: String, iv: ByteArray): Cipher? {
        val key = getExistingKey(uid) ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher
    }

    fun generateRandomNonce(): ByteArray = ByteArray(NONCE_BYTES).also { SecureRandom().nextBytes(it) }

    fun verifyDecryptedNonce(plaintext: ByteArray): Boolean = plaintext.size == NONCE_BYTES
}

/**
 * Facade over AndroidX [BiometricManager] and [BiometricPrompt].
 * Does not implement any custom scanner or store biometric templates.
 */
class BiometricAuthManager(
    context: Context,
    val configStore: BiometricConfigStore = BiometricConfigStore(context)
) {
    private val appContext = context.applicationContext

    fun checkAvailability(): BiometricAvailability {
        val bm = BiometricManager.from(appContext)
        return when (bm.canAuthenticate(BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.READY_STRONG
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                if (bm.canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS) {
                    BiometricAvailability.READY_WEAK_ONLY
                } else {
                    BiometricAvailability.NONE_ENROLLED
                }
            }
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
                BiometricAvailability.SECURITY_UPDATE_REQUIRED
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                BiometricAvailability.HARDWARE_UNAVAILABLE
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> {
                when (bm.canAuthenticate(BIOMETRIC_WEAK)) {
                    BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.READY_WEAK_ONLY
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
                    else -> BiometricAvailability.UNSUPPORTED
                }
            }
            else -> when (bm.canAuthenticate(BIOMETRIC_WEAK)) {
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.READY_WEAK_ONLY
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
                else -> BiometricAvailability.UNSUPPORTED
            }
        }
    }

    fun disableForAccount(uid: String) {
        if (uid.isBlank()) return
        BiometricCryptoProvider.deleteKey(uid)
        configStore.clearEnrollment(uid)
        if (configStore.getLastBoundUid() == uid) {
            configStore.setLastBoundUid(null)
        }
    }

    fun authenticateForEnrollment(
        activity: FragmentActivity,
        uid: String,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        allowWeakFallback: Boolean,
        onResult: (BiometricPromptOutcome, BiometricAuthStrength) -> Unit
    ) {
        if (uid.isBlank()) {
            onResult(BiometricPromptOutcome.NoBoundAccount, BiometricAuthStrength.NONE)
            return
        }
        val availability = checkAvailability()
        when (availability) {
            BiometricAvailability.READY_STRONG -> {
                val cipher = BiometricCryptoProvider.createEnrollmentCipher(uid)
                if (cipher != null) {
                    val cryptoObject = BiometricPrompt.CryptoObject(cipher)
                    val prompt = buildPrompt(activity) { outcome, resultCrypto ->
                        when (outcome) {
                            BiometricPromptOutcome.Success -> {
                                val authCipher = resultCrypto?.cipher
                                val saved = runCatching {
                                    requireNotNull(authCipher)
                                    val nonce = BiometricCryptoProvider.generateRandomNonce()
                                    val encrypted = authCipher.doFinal(nonce)
                                    configStore.saveEncryptedNonce(uid, authCipher.iv, encrypted)
                                }.isSuccess
                                if (saved) {
                                    onResult(BiometricPromptOutcome.Success, BiometricAuthStrength.STRONG)
                                } else {
                                    BiometricCryptoProvider.deleteKey(uid)
                                    onResult(
                                        BiometricPromptOutcome.Error(-1, "Could not secure biometric key."),
                                        BiometricAuthStrength.NONE
                                    )
                                }
                            }
                            else -> {
                                BiometricCryptoProvider.deleteKey(uid)
                                onResult(outcome, BiometricAuthStrength.NONE)
                            }
                        }
                    }
                    val info = BiometricPrompt.PromptInfo.Builder()
                        .setTitle(title)
                        .setSubtitle(subtitle)
                        .setNegativeButtonText(negativeButtonText)
                        .setAllowedAuthenticators(BIOMETRIC_STRONG)
                        .setConfirmationRequired(true)
                        .build()
                    prompt.authenticate(info, cryptoObject)
                } else {
                    onResult(
                        BiometricPromptOutcome.Error(-1, "Device keystore could not initialize biometric protection."),
                        BiometricAuthStrength.NONE
                    )
                }
            }
            BiometricAvailability.READY_WEAK_ONLY -> {
                if (!allowWeakFallback) {
                    onResult(
                        BiometricPromptOutcome.Error(-2, "Enable Class 2 face/biometric option first."),
                        BiometricAuthStrength.NONE
                    )
                    return
                }
                launchWeakPrompt(activity, title, subtitle, negativeButtonText) { outcome ->
                    if (outcome is BiometricPromptOutcome.Success) {
                        onResult(outcome, BiometricAuthStrength.WEAK_FALLBACK)
                    } else {
                        onResult(outcome, BiometricAuthStrength.NONE)
                    }
                }
            }
            else -> onResult(
                BiometricPromptOutcome.Error(-3, "Biometric authentication is not available on this device."),
                BiometricAuthStrength.NONE
            )
        }
    }

    fun authenticateForUnlock(
        activity: FragmentActivity,
        uid: String,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onResult: (BiometricPromptOutcome) -> Unit
    ) {
        if (uid.isBlank()) {
            onResult(BiometricPromptOutcome.NoBoundAccount)
            return
        }
        val config = configStore.getConfig(uid)
        val availability = checkAvailability()
        if (!config.enabled) {
            onResult(BiometricPromptOutcome.NoBoundAccount)
            return
        }

        if (config.strength == BiometricAuthStrength.STRONG && availability == BiometricAvailability.READY_STRONG) {
            val nonceBlob = configStore.getEncryptedNonce(uid)
            if (nonceBlob == null) {
                disableForAccount(uid)
                onResult(BiometricPromptOutcome.KeyInvalidated)
                return
            }
            val (iv, ciphertext) = nonceBlob
            val cipher = try {
                BiometricCryptoProvider.createUnlockCipher(uid, iv)
            } catch (_: KeyPermanentlyInvalidatedException) {
                disableForAccount(uid)
                onResult(BiometricPromptOutcome.KeyInvalidated)
                return
            } catch (_: Throwable) {
                disableForAccount(uid)
                onResult(BiometricPromptOutcome.KeyInvalidated)
                return
            }
            if (cipher == null) {
                disableForAccount(uid)
                onResult(BiometricPromptOutcome.KeyInvalidated)
                return
            }

            val prompt = buildPrompt(activity) { outcome, resultCrypto ->
                when (outcome) {
                    BiometricPromptOutcome.Success -> {
                        val verified = runCatching {
                            val authCipher = requireNotNull(resultCrypto?.cipher)
                            val plaintext = authCipher.doFinal(ciphertext)
                            BiometricCryptoProvider.verifyDecryptedNonce(plaintext)
                        }
                        when {
                            verified.exceptionOrNull() is KeyPermanentlyInvalidatedException -> {
                                disableForAccount(uid)
                                onResult(BiometricPromptOutcome.KeyInvalidated)
                            }
                            verified.getOrDefault(false) -> onResult(BiometricPromptOutcome.Success)
                            else -> {
                                disableForAccount(uid)
                                onResult(BiometricPromptOutcome.KeyInvalidated)
                            }
                        }
                    }
                    else -> onResult(outcome)
                }
            }
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negativeButtonText)
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .setConfirmationRequired(false)
                .build()
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
            return
        }

        if (config.strength == BiometricAuthStrength.WEAK_FALLBACK &&
            config.allowWeakFallback &&
            availability.isReady
        ) {
            launchWeakPrompt(activity, title, subtitle, negativeButtonText, onResult)
            return
        }

        onResult(BiometricPromptOutcome.KeyInvalidated)
    }

    private fun launchWeakPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onResult: (BiometricPromptOutcome) -> Unit
    ) {
        val prompt = buildPrompt(activity) { outcome, _ -> onResult(outcome) }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(BIOMETRIC_WEAK)
            .setConfirmationRequired(false)
            .build()
        prompt.authenticate(info)
    }

    private fun buildPrompt(
        activity: FragmentActivity,
        onOutcome: (BiometricPromptOutcome, BiometricPrompt.CryptoObject?) -> Unit
    ): BiometricPrompt {
        val executor = ContextCompat.getMainExecutor(activity)
        return BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onOutcome(BiometricPromptOutcome.Success, result.cryptoObject)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val outcome = when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> BiometricPromptOutcome.FallbackRequested
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED -> BiometricPromptOutcome.Cancelled
                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricPromptOutcome.Error(
                            errorCode = errorCode,
                            message = errString.toString(),
                            isLockout = true
                        )
                        else -> BiometricPromptOutcome.Error(
                            errorCode = errorCode,
                            message = errString.toString(),
                            isLockout = false
                        )
                    }
                    onOutcome(outcome, null)
                }

                override fun onAuthenticationFailed() {
                    // System dialog remains open and notifies user to retry.
                }
            }
        )
    }
}
