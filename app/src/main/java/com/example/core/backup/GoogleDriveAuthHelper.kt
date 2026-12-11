package com.example.core.backup

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome()
    data class NeedsUserConsent(val intentSender: IntentSender) : DriveAuthOutcome()
    data class Error(val message: String) : DriveAuthOutcome()
}

object GoogleDriveAuthHelper {
    const val DRIVE_APPDATA_SCOPE_URI = "https://www.googleapis.com/auth/drive.appdata"

    private val driveScope = Scope(DRIVE_APPDATA_SCOPE_URI)

    suspend fun requestDriveAccessToken(context: Context): DriveAuthOutcome {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(driveScope))
                .build()
            val result = Identity.getAuthorizationClient(context)
                .authorize(request)
                .await()
            if (result.hasResolution()) {
                val intentSender = result.pendingIntent?.intentSender
                if (intentSender != null) {
                    DriveAuthOutcome.NeedsUserConsent(intentSender)
                } else {
                    DriveAuthOutcome.Error("Google Drive permission confirmation is required.")
                }
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    DriveAuthOutcome.Authorized(token)
                } else {
                    DriveAuthOutcome.Error("Google Drive access token was unavailable.")
                }
            }
        } catch (t: Throwable) {
            DriveAuthOutcome.Error(t.localizedMessage ?: "Unable to connect to Google Drive")
        }
    }

    fun extractAccessTokenFromIntent(context: Context, data: Intent?): Result<String> {
        return runCatching {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            require(!token.isNullOrBlank()) { "Google Drive authorization did not return an access token" }
            token
        }
    }
}
