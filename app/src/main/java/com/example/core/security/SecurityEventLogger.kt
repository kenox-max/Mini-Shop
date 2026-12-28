package com.example.core.security

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Lightweight, non-blocking append-only security event logger backed by Firestore `security_events`.
 * Never blocks POS or UI flows and never throws on offline failure.
 */
object SecurityEventLogger {
    private const val TAG = "SecurityEventLogger"

    suspend fun log(
        context: Context,
        eventType: String,
        severity: String = "WARN",
        businessId: String = "",
        summary: String
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val auth = FirebaseAuth.getInstance()
            val user = auth.currentUser ?: return@runCatching
            val dbId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
            val id = "sec_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val payload = hashMapOf<String, Any>(
                "actorUid" to user.uid,
                "actorEmail" to (user.email ?: "").take(200),
                "eventType" to eventType,
                "severity" to severity,
                "businessId" to businessId.take(128),
                "summary" to summary.trim().take(400),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("security_events").document(id).set(payload)
        }.onFailure {
            Log.d(TAG, "Skipped remote security event: ${it.message}")
        }
    }
}
