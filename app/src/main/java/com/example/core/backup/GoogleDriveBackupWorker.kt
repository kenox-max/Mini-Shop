package com.example.core.backup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.WorkerParameters
import com.example.core.security.DriveBackupStatusSnapshot
import com.example.core.security.DriveBackupSyncStatus
import com.example.core.security.OwnerSecurityService
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed class DriveSyncExecutionResult {
    data class Uploaded(val fileMeta: DriveBackupFileMeta, val snapshot: DriveBackupStatusSnapshot) : DriveSyncExecutionResult()
    data object SkippedDisabledOrEmpty : DriveSyncExecutionResult()
    data class NeedsPermission(val outcome: DriveAuthOutcome.NeedsUserConsent? = null) : DriveSyncExecutionResult()
    data class RetryableFailure(val reason: String) : DriveSyncExecutionResult()
    data class PermanentFailure(val reason: String) : DriveSyncExecutionResult()
}

object GoogleDriveBackupSyncRunner {
    suspend fun executeUpload(
        context: Context,
        repository: MiniShopRepository,
        securityService: OwnerSecurityService,
        backupService: BackupService,
        driveClient: GoogleDriveBackupClient = GoogleDriveBackupClient(),
        preAuthorizedToken: String? = null,
        tokenProvider: suspend () -> DriveAuthOutcome = { GoogleDriveAuthHelper.requestDriveAccessToken(context) },
        nowProvider: () -> Long = { System.currentTimeMillis() }
    ): DriveSyncExecutionResult {
        val currentStatus = securityService.getDriveBackupStatus()
        if (!currentStatus.enabled) {
            return DriveSyncExecutionResult.SkippedDisabledOrEmpty
        }
        val passphrase = securityService.getDriveBackupPassphrase()
        if (passphrase.isNullOrBlank()) {
            securityService.updateDriveBackupStatus(
                status = DriveBackupSyncStatus.ERROR,
                errorMessage = "Backup password missing"
            )
            return DriveSyncExecutionResult.PermanentFailure("Backup password missing")
        }

        // Guard against overwriting an existing shop backup from an empty fresh-install database.
        if (!repository.hasAnyBusinessData()) {
            return DriveSyncExecutionResult.SkippedDisabledOrEmpty
        }

        securityService.updateDriveBackupStatus(
            status = DriveBackupSyncStatus.BACKING_UP,
            errorMessage = ""
        )

        val accessToken = if (!preAuthorizedToken.isNullOrBlank()) {
            preAuthorizedToken
        } else {
            when (val auth = tokenProvider()) {
                is DriveAuthOutcome.Authorized -> auth.accessToken
                is DriveAuthOutcome.NeedsUserConsent -> {
                    securityService.updateDriveBackupStatus(
                        status = DriveBackupSyncStatus.NEEDS_PERMISSION,
                        errorMessage = "Google Drive permission needed"
                    )
                    return DriveSyncExecutionResult.NeedsPermission(auth)
                }
                is DriveAuthOutcome.Error -> {
                    securityService.updateDriveBackupStatus(
                        status = DriveBackupSyncStatus.OFFLINE_PENDING,
                        errorMessage = auth.message
                    )
                    return DriveSyncExecutionResult.RetryableFailure(auth.message)
                }
            }
        }

        return try {
            val settings = securityService.getShopSettings()
            val payload = repository.exportBackupSnapshot(settings.shopName, settings)
            val recordCount = BackupService.countRecords(payload)
            val encrypted = backupService.encryptBackupCompressed(passphrase, payload)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowProvider()))
            val fileName = "${GoogleDriveBackupClient.AUTO_BACKUP_PREFIX}$stamp${GoogleDriveBackupClient.BACKUP_EXTENSION}"

            val uploaded = driveClient.uploadAutoBackup(
                accessToken = accessToken,
                fileName = fileName,
                encryptedEnvelopeJson = encrypted,
                shopName = settings.shopName,
                recordCount = recordCount
            )
            runCatching { driveClient.pruneOldAutoBackups(accessToken, keepCount = 3) }

            val finishedAt = nowProvider()
            val byteSize = encrypted.toByteArray(Charsets.UTF_8).size.toLong()
            securityService.updateDriveBackupStatus(
                status = DriveBackupSyncStatus.SUCCESS,
                lastBackupMs = finishedAt,
                recordCount = recordCount,
                sizeBytes = if (uploaded.sizeBytes > 0L) uploaded.sizeBytes else byteSize,
                errorMessage = "",
                fileId = uploaded.id
            )
            DriveSyncExecutionResult.Uploaded(uploaded, securityService.getDriveBackupStatus())
        } catch (authEx: DriveAuthException) {
            securityService.updateDriveBackupStatus(
                status = DriveBackupSyncStatus.NEEDS_PERMISSION,
                errorMessage = authEx.message ?: "Google Drive permission needed"
            )
            DriveSyncExecutionResult.NeedsPermission(null)
        } catch (transient: DriveTransientException) {
            securityService.updateDriveBackupStatus(
                status = DriveBackupSyncStatus.OFFLINE_PENDING,
                errorMessage = transient.message ?: "Waiting for internet connection"
            )
            DriveSyncExecutionResult.RetryableFailure(transient.message ?: "Network unavailable")
        } catch (t: Throwable) {
            val msg = t.localizedMessage ?: "Backup upload failed"
            securityService.updateDriveBackupStatus(
                status = DriveBackupSyncStatus.ERROR,
                errorMessage = msg
            )
            DriveSyncExecutionResult.PermanentFailure(msg)
        }
    }
}

class GoogleDriveBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = MiniShopDatabase.getInstance(applicationContext)
        val repository = MiniShopRepository(db)
        val securityService = OwnerSecurityService(applicationContext)
        val backupService = BackupService(applicationContext)

        return when (
            GoogleDriveBackupSyncRunner.executeUpload(
                context = applicationContext,
                repository = repository,
                securityService = securityService,
                backupService = backupService
            )
        ) {
            is DriveSyncExecutionResult.Uploaded,
            DriveSyncExecutionResult.SkippedDisabledOrEmpty -> Result.success()
            is DriveSyncExecutionResult.RetryableFailure -> Result.retry()
            is DriveSyncExecutionResult.NeedsPermission,
            is DriveSyncExecutionResult.PermanentFailure -> Result.failure()
        }
    }
}

object GoogleDriveBackupScheduler {
    const val UNIQUE_DEBOUNCED_WORK = "fenshop_drive_auto_backup_debounced"
    const val UNIQUE_PERIODIC_WORK = "fenshop_drive_auto_backup_daily"

    private val networkConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun scheduleDebouncedBackup(context: Context, immediate: Boolean = false) {
        val builder = OneTimeWorkRequestBuilder<GoogleDriveBackupWorker>()
            .setConstraints(networkConstraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
        if (!immediate) {
            builder.setInitialDelay(15, TimeUnit.SECONDS)
        }
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(
                UNIQUE_DEBOUNCED_WORK,
                ExistingWorkPolicy.REPLACE,
                builder.build()
            )
    }

    fun ensureDailyBackupScheduled(context: Context) {
        val periodic = PeriodicWorkRequestBuilder<GoogleDriveBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(networkConstraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                periodic
            )
    }

    fun cancelAll(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(UNIQUE_DEBOUNCED_WORK)
        wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
    }
}
