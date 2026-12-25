package com.example.core.security

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

object AppCheckDiagnostics {
    @Volatile
    var lastStatus: String = "not_run"
        internal set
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
            Log.i("FenShopAppCheck", "init status=${AppCheckDiagnostics.lastStatus} buildType=debug pkg=${context.packageName}")
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    AppCheckDiagnostics.lastStatus = "recaptcha_ok"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    Log.i("FenShopAppCheck", "init status=recaptcha_ok buildType=release pkg=${context.packageName} keyLen=${siteKey.length}")
                } else {
                    AppCheckDiagnostics.lastStatus = "blank_key"
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                    Log.e("FenShopAppCheck", "init status=blank_key buildType=release pkg=${context.packageName}")
                }
            } else {
                AppCheckDiagnostics.lastStatus = "missing_key"
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
                Log.e("FenShopAppCheck", "init status=missing_key buildType=release pkg=${context.packageName}")
            }
        }
    } catch (e: Exception) {
        AppCheckDiagnostics.lastStatus = "init_err:${e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        Log.e("FenShopAppCheck", "init exception class=${e.javaClass.name} message=${e.message}", e)
    }
}
