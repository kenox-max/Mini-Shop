package com.example.core.security

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"
internal const val APP_CHECK_LOG_TAG = "FenShopAppCheck"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

object AppCheckDiagnostics {
    @Volatile
    var lastStatus: String = "not_run"
        internal set

    internal val releaseProviderInstalled = AtomicBoolean(false)

    suspend fun probeTokenStatus(timeoutMs: Long = 5_000L): String {
        val initStatus = lastStatus
        val tokenStatus = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<String> { cont ->
                try {
                    FirebaseAppCheck.getInstance()
                        .getAppCheckToken(false)
                        .addOnSuccessListener { result ->
                            val hasToken = result.token.isNotBlank()
                            Log.i(
                                APP_CHECK_LOG_TAG,
                                "getAppCheckToken(false) succeeded (nonEmpty=$hasToken, expireTimeMs=${result.expireTimeMillis})"
                            )
                            if (cont.isActive) {
                                cont.resume(if (hasToken) "tok=ok" else "tok=empty")
                            }
                        }
                        .addOnFailureListener { e ->
                            Log.e(
                                APP_CHECK_LOG_TAG,
                                "getAppCheckToken(false) failed class=${e.javaClass.name} message=${sanitizeForLog(e.message.orEmpty())} causes=${sanitizeForLog(collectCauseMessages(e))}",
                                e
                            )
                            val detail = sanitizeSnippet("${e.javaClass.simpleName}: ${e.message.orEmpty()}")
                            if (cont.isActive) {
                                cont.resume("tok_err=${safeDiagnosticTag(e)} [$detail]")
                            }
                        }
                } catch (e: Exception) {
                    Log.e(
                        APP_CHECK_LOG_TAG,
                        "getAppCheckToken(false) threw class=${e.javaClass.name} message=${sanitizeForLog(e.message.orEmpty())}",
                        e
                    )
                    if (cont.isActive) {
                        cont.resume("tok_exc=${safeDiagnosticTag(e)}")
                    }
                }
            }
        } ?: "tok=timeout"
        return "$initStatus; $tokenStatus"
    }

    fun collectCauseMessages(t: Throwable): String =
        generateSequence(t) { it.cause }
            .take(5)
            .mapNotNull { cur ->
                val text = cur.message?.trim().orEmpty()
                if (text.isNotEmpty()) "${cur.javaClass.simpleName}: $text" else cur.javaClass.simpleName
            }
            .joinToString(" <- ")

    fun sanitizeForLog(raw: String): String =
        raw
            .replace(Regex("AIza[0-9A-Za-z_-]{10,}"), "<key>")
            .replace(Regex("6L[0-9A-Za-z_-]{15,}"), "<sitekey>")
            .replace(Regex("eyJ[0-9A-Za-z_.-]{10,}"), "<jwt>")
            .replace(Regex("Bearer\\s+\\S+", RegexOption.IGNORE_CASE), "Bearer <token>")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun sanitizeSnippet(raw: String): String =
        sanitizeForLog(raw)
            .replace(Regex("https?://\\S+"), "<url>")
            .replace(Regex("[0-9A-Za-z_-]{28,}"), "<id>")
            .take(120)

    fun safeDiagnosticTag(t: Throwable): String {
        val full = collectCauseMessages(t)
        val msg = full.lowercase()
        val className = t.javaClass.simpleName
        return when {
            (msg.contains("firebaseappcheck") || msg.contains("app check api")) &&
                (msg.contains("not been used") || msg.contains("disabled")) ->
                "App Check API disabled"
            msg.contains("recaptchaenterprise") &&
                (msg.contains("not been used") || msg.contains("disabled")) ->
                "reCAPTCHA Enterprise API disabled"
            (msg.contains("firebasevertexai") || msg.contains("ai logic") || msg.contains("generativelanguage")) &&
                (msg.contains("not been used") || msg.contains("disabled")) ->
                "AI Logic API disabled"
            msg.contains("api has not been used") || msg.contains("service_disabled") ->
                "Cloud API disabled (403)"
            msg.contains("too many attempts") || msg.contains("throttl") ->
                "App Check throttled"
            msg.contains("invalid site key") || msg.contains("site key") ->
                "Invalid reCAPTCHA site key"
            msg.contains("package") && msg.contains("recaptcha") ->
                "reCAPTCHA package mismatch"
            msg.contains("app attestation failed") ->
                "App attestation failed (403)"
            msg.contains("app check token is invalid") || msg.contains("token is invalid") ->
                "App Check token invalid (403)"
            msg.contains("placeholder") ->
                "App Check placeholder token"
            msg.contains("debug") && (msg.contains("token") || msg.contains("invalid")) ->
                "Debug token rejected"
            msg.contains("recaptcha") ->
                "reCAPTCHA: ${sanitizeSnippet(t.message.orEmpty().ifBlank { className })}"
            msg.contains("app check") || msg.contains("appcheck") || msg.contains("attestation") ->
                "AppCheck: ${sanitizeSnippet(t.message.orEmpty().ifBlank { className })}"
            msg.contains("403") -> "HTTP 403"
            msg.contains("401") -> "HTTP 401"
            msg.contains("404") -> "Model/endpoint not found (404)"
            msg.contains("400") -> "Invalid request (400)"
            msg.contains("permission_denied") -> "PERMISSION_DENIED"
            msg.contains("unauthenticated") -> "UNAUTHENTICATED"
            msg.contains("unknownhost") || msg.contains("unable to resolve host") -> "DNS/host error"
            msg.contains("ssl") || msg.contains("cert") -> "TLS error"
            else -> sanitizeSnippet(className.ifBlank { "Error" })
        }
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val firebaseApp = FirebaseApp.getApps(context).firstOrNull()
            ?: FirebaseApp.initializeApp(context)
        if (firebaseApp == null) {
            AppCheckDiagnostics.lastStatus = "missing_app"
            Log.w(TAG, "Default FirebaseApp is not configured (missing google-services.json); skipping App Check setup.")
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            AppCheckDiagnostics.lastStatus = if (!debugToken.isNullOrEmpty()) "debug_with_token" else "debug_no_token"
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            Log.i(APP_CHECK_LOG_TAG, "init status=${AppCheckDiagnostics.lastStatus} buildType=debug pkg=${context.packageName}")
        } else {
            if (AppCheckDiagnostics.releaseProviderInstalled.get()) {
                Log.d(TAG, "RecaptchaAppCheckProviderFactory already installed for this process.")
                return
            }
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    AppCheckDiagnostics.releaseProviderInstalled.set(true)
                    AppCheckDiagnostics.lastStatus = "recaptcha_ok"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    Log.i(APP_CHECK_LOG_TAG, "init status=recaptcha_ok buildType=release pkg=${context.packageName} keyLen=${siteKey.length} useLimitedUse=false")
                } else {
                    AppCheckDiagnostics.lastStatus = "blank_key"
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                    Log.e(APP_CHECK_LOG_TAG, "init status=blank_key buildType=release pkg=${context.packageName}")
                }
            } else {
                AppCheckDiagnostics.lastStatus = "missing_key"
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
                Log.e(APP_CHECK_LOG_TAG, "init status=missing_key buildType=release pkg=${context.packageName}")
            }
        }
    } catch (e: Exception) {
        AppCheckDiagnostics.lastStatus = "init_err:${e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        Log.e(APP_CHECK_LOG_TAG, "init exception class=${e.javaClass.name} message=${AppCheckDiagnostics.sanitizeForLog(e.message.orEmpty())}", e)
    }
}
