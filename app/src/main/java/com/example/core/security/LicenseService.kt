package com.example.core.security

import android.content.Context
import android.provider.Settings
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import net.i2p.crypto.eddsa.EdDSAEngine
import net.i2p.crypto.eddsa.EdDSAPublicKey
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable
import net.i2p.crypto.eddsa.spec.EdDSAPublicKeySpec
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

@Serializable
data class LicensePayload(
    val licenseId: String,
    val shopName: String,
    val deviceId: String,
    val maxDevices: Int = 1,
    val plan: String = "STANDARD",
    val issuedAtEpochMs: Long,
    val expiresAtEpochMs: Long,
    val graceDays: Int = 7
)

enum class LicenseStatus {
    UNLICENSED,
    ACTIVE,
    GRACE_PERIOD,
    EXPIRED,
    INVALID_SIGNATURE,
    DEVICE_MISMATCH
}

data class LicenseVerificationState(
    val status: LicenseStatus,
    val payload: LicensePayload? = null,
    val serverUrl: String = "",
    val deviceId: String = "",
    val daysRemaining: Long = 0L,
    val message: String = ""
)

class LicenseService(
    private val store: SecureKeyValueStore,
    private val deviceIdProvider: () -> String,
    private val embeddedPublicKeyBase64: String = DEFAULT_EMBEDDED_PUBLIC_KEY_B64,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    constructor(context: Context) : this(
        store = SecureKeyValueStore(context, "minishop_license_prefs"),
        deviceIdProvider = { resolveOrCreateDeviceId(context) }
    )

    companion object {
        private const val KEY_TOKEN = "signed_license_token"
        private const val KEY_SERVER_URL = "license_server_url"
        private const val KEY_DEVICE_ID = "local_device_id"

        // Embedded Ed25519 public verification key ONLY (no private signing key is ever shipped in the app).
        // Operators running a licensing server replace this public key with their server's Ed25519 verifying key.
        const val DEFAULT_EMBEDDED_PUBLIC_KEY_B64 =
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="

        private val json = Json { ignoreUnknownKeys = true }

        private fun resolveOrCreateDeviceId(context: Context): String {
            val prefs = context.applicationContext.getSharedPreferences("minishop_device", Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_DEVICE_ID, null)
            if (!existing.isNullOrBlank()) return existing
            val androidId = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            }.getOrNull()
            val id = if (!androidId.isNullOrBlank()) {
                "AND-${androidId.take(12).uppercase()}"
            } else {
                "DEV-${UUID.randomUUID().toString().take(12).uppercase()}"
            }
            prefs.edit().putString(KEY_DEVICE_ID, id).apply()
            return id
        }
    }

    fun getDeviceId(): String = deviceIdProvider()
    fun getServerUrl(): String = store.getString(KEY_SERVER_URL).orEmpty()

    fun setServerUrl(url: String) {
        store.putString(KEY_SERVER_URL, url.trim())
    }

    fun clearLicense() {
        store.remove(KEY_TOKEN)
    }

    fun getCurrentState(): LicenseVerificationState {
        val token = store.getString(KEY_TOKEN)
        val devId = getDeviceId()
        val server = getServerUrl()
        if (token.isNullOrBlank()) {
            return LicenseVerificationState(
                status = LicenseStatus.UNLICENSED,
                serverUrl = server,
                deviceId = devId,
                message = "No activation token stored"
            )
        }
        return verifySignedToken(token).copy(serverUrl = server, deviceId = devId)
    }

    fun importAndVerifyToken(
        token: String,
        overridePublicKeyBase64: String? = null
    ): LicenseVerificationState {
        val result = verifySignedToken(token.trim(), overridePublicKeyBase64 ?: embeddedPublicKeyBase64)
        if (result.status == LicenseStatus.ACTIVE || result.status == LicenseStatus.GRACE_PERIOD) {
            store.putString(KEY_TOKEN, token.trim())
        }
        return result.copy(serverUrl = getServerUrl(), deviceId = getDeviceId())
    }

    fun verifySignedToken(
        token: String,
        publicKeyBase64: String = embeddedPublicKeyBase64
    ): LicenseVerificationState {
        val parts = token.trim().split(".")
        if (parts.size != 2) {
            return LicenseVerificationState(
                status = LicenseStatus.INVALID_SIGNATURE,
                deviceId = getDeviceId(),
                message = "Malformed token format (expected payload.signature)"
            )
        }

        val payloadBytes = runCatching {
            Base64.decode(parts[0], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }.getOrNull() ?: return LicenseVerificationState(
            status = LicenseStatus.INVALID_SIGNATURE,
            deviceId = getDeviceId(),
            message = "Invalid Base64URL payload"
        )

        val signatureBytes = runCatching {
            Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }.getOrNull() ?: return LicenseVerificationState(
            status = LicenseStatus.INVALID_SIGNATURE,
            deviceId = getDeviceId(),
            message = "Invalid Base64URL signature"
        )

        val pubKeyBytes = decodeRawEd25519PublicKey(publicKeyBase64)
            ?: return LicenseVerificationState(
                status = LicenseStatus.INVALID_SIGNATURE,
                deviceId = getDeviceId(),
                message = "Invalid embedded Ed25519 public key"
            )

        val signatureValid = runCatching {
            val spec = EdDSANamedCurveTable.getByName("Ed25519")
            val pubKey = EdDSAPublicKey(EdDSAPublicKeySpec(pubKeyBytes, spec))
            val engine = EdDSAEngine(MessageDigest.getInstance(spec.hashAlgorithm))
            engine.initVerify(pubKey)
            engine.update(payloadBytes)
            engine.verify(signatureBytes)
        }.getOrDefault(false)

        if (!signatureValid) {
            return LicenseVerificationState(
                status = LicenseStatus.INVALID_SIGNATURE,
                deviceId = getDeviceId(),
                message = "Ed25519 cryptographic signature check failed"
            )
        }

        val payload = runCatching {
            json.decodeFromString<LicensePayload>(String(payloadBytes, Charsets.UTF_8))
        }.getOrNull() ?: return LicenseVerificationState(
            status = LicenseStatus.INVALID_SIGNATURE,
            deviceId = getDeviceId(),
            message = "Invalid signed license JSON payload"
        )

        val localDeviceId = getDeviceId()
        if (payload.deviceId != "*" && payload.deviceId != localDeviceId) {
            return LicenseVerificationState(
                status = LicenseStatus.DEVICE_MISMATCH,
                payload = payload,
                deviceId = localDeviceId,
                message = "Token bound to ${payload.deviceId}, current device is $localDeviceId"
            )
        }

        val now = nowProvider()
        val graceMs = payload.graceDays.coerceAtLeast(0) * 86_400_000L
        return when {
            now <= payload.expiresAtEpochMs -> {
                val days = ((payload.expiresAtEpochMs - now) / 86_400_000L).coerceAtLeast(0L)
                LicenseVerificationState(
                    status = LicenseStatus.ACTIVE,
                    payload = payload,
                    deviceId = localDeviceId,
                    daysRemaining = days,
                    message = "Verified offline via Ed25519"
                )
            }
            now <= payload.expiresAtEpochMs + graceMs -> {
                val days = ((payload.expiresAtEpochMs + graceMs - now) / 86_400_000L).coerceAtLeast(0L)
                LicenseVerificationState(
                    status = LicenseStatus.GRACE_PERIOD,
                    payload = payload,
                    deviceId = localDeviceId,
                    daysRemaining = days,
                    message = "Expired — in offline grace period ($days days left)"
                )
            }
            else -> {
                LicenseVerificationState(
                    status = LicenseStatus.EXPIRED,
                    payload = payload,
                    deviceId = localDeviceId,
                    daysRemaining = 0L,
                    message = "License and grace period expired"
                )
            }
        }
    }

    suspend fun activateWithServer(serverUrl: String, activationKey: String): Result<LicenseVerificationState> =
        callLicenseEndpoint(serverUrl, "/api/v1/licenses/activate", activationKey)

    suspend fun renewWithServer(serverUrl: String, activationKey: String): Result<LicenseVerificationState> =
        callLicenseEndpoint(serverUrl, "/api/v1/licenses/renew", activationKey)

    private suspend fun callLicenseEndpoint(
        serverUrl: String,
        path: String,
        activationKey: String
    ): Result<LicenseVerificationState> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = serverUrl.trim().trimEnd('/')
            require(cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) {
                "Server URL must start with https:// or http://"
            }
            setServerUrl(cleanUrl)
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
            val bodyJson = """{"activationKey":"${activationKey.trim()}","deviceId":"${getDeviceId()}"}"""
            val req = Request.Builder()
                .url("$cleanUrl$path")
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .build()
            val resp = client.newCall(req).execute()
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Server returned HTTP ${resp.code}: $respBody")
            }
            @Serializable
            data class ActivateResponse(val token: String)
            val parsed = json.decodeFromString<ActivateResponse>(respBody)
            importAndVerifyToken(parsed.token)
        }
    }

    private fun decodeRawEd25519PublicKey(b64: String): ByteArray? {
        val decoded = runCatching { Base64.decode(b64.trim(), Base64.DEFAULT) }.getOrNull() ?: return null
        return when {
            decoded.size == 32 -> decoded
            decoded.size == 44 -> decoded.copyOfRange(12, 44) // X.509 SPKI Ed25519 header is 12 bytes
            else -> null
        }
    }
}
