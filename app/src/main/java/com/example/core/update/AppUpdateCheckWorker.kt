package com.example.core.update

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.core.firebase.GoogleAuthHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Periodically checks public Firestore release metadata (app_config/latest_release)
 * so every user with Fen Shop installed gets notified when a new build is pushed,
 * without requiring manual email invitations or keeping the app open.
 */
class AppUpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!GoogleAuthHelper.isFirebaseReady(applicationContext)) return Result.success()
        return runCatching {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
            val snap = db.collection("app_config").document("latest_release").get().await()
            val release = AppUpdateManager.parseReleaseSnapshot(snap)
            if (release != null && release.hasValidDirectPackage) {
                AppUpdateNotifier.notifyIfNewer(applicationContext, release)
            }
            Result.success()
        }.getOrElse { err ->
            Log.w(TAG, "Background update check failed: ${err.message}")
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "AppUpdateCheckWorker"
        private const val WORK_NAME = "fenshop_periodic_update_check"

        fun schedule(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = PeriodicWorkRequestBuilder<AppUpdateCheckWorker>(12, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }.onFailure { err ->
                Log.w(TAG, "Unable to schedule periodic update check: ${err.message}")
            }
        }
    }
}
