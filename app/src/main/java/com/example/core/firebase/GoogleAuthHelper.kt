package com.example.core.firebase

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed class GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome()
    data object Cancelled : GoogleSignInOutcome()
    data class Error(val message: String) : GoogleSignInOutcome()
}

object GoogleAuthHelper {
    private const val TAG = "GoogleAuthHelper"
    const val BOOTSTRAP_ADMIN_EMAIL = "lako65582@gmail.com"

    fun isFirebaseReady(context: Context): Boolean = try {
        FirebaseApp.getApps(context).isNotEmpty()
    } catch (_: Throwable) {
        false
    }

    fun currentUserOrNull(context: Context): FirebaseUser? {
        if (!isFirebaseReady(context)) return null
        return runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    }

    private fun resolveWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) return null
        return context.getString(resId).takeIf { it.isNotBlank() }
    }

    suspend fun attemptAutoSignIn(context: Context): GoogleSignInOutcome {
        if (!isFirebaseReady(context)) {
            return GoogleSignInOutcome.Cancelled
        }
        val existing = currentUserOrNull(context)
        if (existing != null) {
            return GoogleSignInOutcome.Success(existing)
        }
        val webClientId = resolveWebClientId(context) ?: return GoogleSignInOutcome.Cancelled
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId)
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val credentialManager = CredentialManager.create(context)
            val result = credentialManager.getCredential(context, request)
            exchangeGoogleCredential(result.credential)
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (e: GetCredentialException) {
            Log.d(TAG, "Silent Google auto sign-in not available: ${e.message}")
            GoogleSignInOutcome.Cancelled
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in error", e)
            GoogleSignInOutcome.Cancelled
        }
    }

    suspend fun signInInteractive(activityContext: Context): GoogleSignInOutcome {
        if (!isFirebaseReady(activityContext)) {
            return GoogleSignInOutcome.Error("Firebase configuration is unavailable on this device.")
        }
        val webClientId = resolveWebClientId(activityContext)
            ?: return GoogleSignInOutcome.Error("Google Sign-In client ID is missing from configuration.")
        return try {
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()
            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(activityContext, request)
            exchangeGoogleCredential(result.credential)
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google CredentialManager sign-in failed", e)
            GoogleSignInOutcome.Error(e.errorMessage?.toString() ?: e.message ?: "Google Sign-In failed")
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in exception", e)
            GoogleSignInOutcome.Error(e.localizedMessage ?: "Unable to complete Google Sign-In")
        }
    }

    private suspend fun exchangeGoogleCredential(credential: androidx.credentials.Credential): GoogleSignInOutcome {
        return try {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCredential).await()
            val user = authResult.user
                ?: return GoogleSignInOutcome.Error("Sign-in succeeded without an active Firebase user.")
            GoogleSignInOutcome.Success(user)
        } catch (e: Exception) {
            Log.e(TAG, "Firebase credential exchange failed", e)
            GoogleSignInOutcome.Error(e.localizedMessage ?: "Authentication exchange failed")
        }
    }

    suspend fun signOut(context: Context, onTeardownListeners: suspend () -> Unit = {}) {
        withContext(NonCancellable) {
            runCatching { onTeardownListeners() }
            if (isFirebaseReady(context)) {
                runCatching { FirebaseAuth.getInstance().signOut() }
            }
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }
}
