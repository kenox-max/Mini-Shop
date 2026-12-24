package com.example.core.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.core.firebase.GoogleAuthHelper
import com.google.firebase.appdistribution.AppDistributionRelease
import com.google.firebase.appdistribution.FirebaseAppDistribution
import com.google.firebase.appdistribution.FirebaseAppDistributionException
import com.google.firebase.appdistribution.UpdateProgress
import com.google.firebase.appdistribution.UpdateStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppUpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    SIGN_IN_REQUIRED,
    DOWNLOADING,
    DOWNLOADED,
    REDIRECTED_TO_PLAY,
    CANCELED,
    OFFLINE,
    FAILED
}

data class AvailableAppRelease(
    val displayVersion: String,
    val versionCode: Long,
    val releaseNotes: String
)

data class AppUpdateUiState(
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val status: AppUpdateStatus = AppUpdateStatus.IDLE,
    val availableRelease: AvailableAppRelease? = null,
    val progressPercent: Int? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val statusMessage: String? = null,
    val lastCheckedAtMs: Long = 0L,
    val isChecking: Boolean = false,
    val isUpdating: Boolean = false,
    val isSdkAvailable: Boolean = true,
    val dismissedVersionCode: Long? = null
) {
    val shouldShowDashboardBanner: Boolean
        get() = AppUpdatePolicy.shouldShowBanner(
            status = status,
            availableRelease = availableRelease,
            dismissedVersionCode = dismissedVersionCode
        )
}

object AppUpdatePolicy {
    const val AUTO_CHECK_INTERVAL_MS: Long = 6L * 60L * 60L * 1000L

    fun shouldRunAutoCheck(
        lastCheckMs: Long,
        nowMs: Long,
        minIntervalMs: Long = AUTO_CHECK_INTERVAL_MS
    ): Boolean {
        if (lastCheckMs <= 0L) return true
        if (nowMs < lastCheckMs) return true
        return (nowMs - lastCheckMs) >= minIntervalMs
    }

    fun isNewerRelease(installedVersionCode: Int, candidateVersionCode: Long): Boolean {
        return candidateVersionCode > installedVersionCode.toLong()
    }

    fun calculateProgressPercent(downloadedBytes: Long, totalBytes: Long): Int? {
        if (totalBytes <= 0L || downloadedBytes < 0L) return null
        return ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
    }

    fun shouldShowBanner(
        status: AppUpdateStatus,
        availableRelease: AvailableAppRelease?,
        dismissedVersionCode: Long?
    ): Boolean {
        if (status == AppUpdateStatus.DOWNLOADING) return true
        if (status != AppUpdateStatus.UPDATE_AVAILABLE) return false
        val versionCode = availableRelease?.versionCode ?: return false
        return dismissedVersionCode != versionCode
    }
}

class AppUpdateManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        AppUpdateUiState(
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            lastCheckedAtMs = prefs.getLong(KEY_LAST_CHECK_MS, 0L),
            isSdkAvailable = resolveAppDistribution() != null
        )
    )
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

    private fun resolveAppDistribution(): FirebaseAppDistribution? {
        if (!GoogleAuthHelper.isFirebaseReady(appContext)) return null
        return runCatching { FirebaseAppDistribution.getInstance() }
            .onFailure { err ->
                Log.w(TAG, "Firebase App Distribution SDK unavailable", err)
            }
            .getOrNull()
    }

    private fun isOnline(): Boolean {
        val cm = runCatching {
            appContext.getSystemService(ConnectivityManager::class.java)
        }.getOrNull() ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun checkForUpdates(isManual: Boolean) {
        val current = _state.value
        if (current.isChecking || current.isUpdating) return

        val appDistribution = resolveAppDistribution()
        if (appDistribution == null) {
            _state.update {
                it.copy(
                    isSdkAvailable = false,
                    isChecking = false,
                    status = if (isManual) AppUpdateStatus.FAILED else it.status,
                    statusMessage = if (isManual) {
                        appContext.getString(R.string.app_update_msg_unavailable)
                    } else {
                        it.statusMessage
                    }
                )
            }
            return
        }

        val nowMs = System.currentTimeMillis()
        if (!isManual) {
            val lastAutoMs = prefs.getLong(KEY_LAST_AUTO_CHECK_MS, 0L)
            if (!AppUpdatePolicy.shouldRunAutoCheck(lastAutoMs, nowMs)) {
                return
            }
        }

        if (!isOnline()) {
            if (isManual) {
                _state.update {
                    it.copy(
                        isChecking = false,
                        status = AppUpdateStatus.OFFLINE,
                        statusMessage = appContext.getString(R.string.app_update_msg_offline)
                    )
                }
            }
            return
        }

        if (!isManual) {
            prefs.edit().putLong(KEY_LAST_AUTO_CHECK_MS, nowMs).apply()
        }

        if (!appDistribution.isTesterSignedIn) {
            if (isManual) {
                signInAndCheck(appDistribution)
            } else {
                _state.update {
                    it.copy(
                        isSdkAvailable = true,
                        status = if (it.availableRelease == null) {
                            AppUpdateStatus.SIGN_IN_REQUIRED
                        } else {
                            it.status
                        },
                        statusMessage = if (it.availableRelease == null) {
                            appContext.getString(R.string.app_update_msg_sign_in_prompt)
                        } else {
                            it.statusMessage
                        }
                    )
                }
            }
            return
        }

        fetchNewRelease(appDistribution, isManual)
    }

    private fun signInAndCheck(appDistribution: FirebaseAppDistribution) {
        _state.update {
            it.copy(
                isChecking = true,
                status = AppUpdateStatus.CHECKING,
                statusMessage = null
            )
        }
        runCatching {
            appDistribution.signInTester()
                .addOnSuccessListener {
                    fetchNewRelease(appDistribution, isManual = true)
                }
                .addOnFailureListener { error ->
                    handleFailure(error, isManual = true, isAuthFlow = true)
                }
        }.onFailure { error ->
            handleFailure(error, isManual = true, isAuthFlow = true)
        }
    }

    private fun fetchNewRelease(appDistribution: FirebaseAppDistribution, isManual: Boolean) {
        _state.update {
            it.copy(
                isChecking = true,
                isSdkAvailable = true,
                status = AppUpdateStatus.CHECKING,
                statusMessage = null
            )
        }
        runCatching {
            appDistribution.checkForNewRelease()
                .addOnSuccessListener { release: AppDistributionRelease? ->
                    val checkedAt = System.currentTimeMillis()
                    prefs.edit().putLong(KEY_LAST_CHECK_MS, checkedAt).apply()
                    if (release != null && AppUpdatePolicy.isNewerRelease(BuildConfig.VERSION_CODE, release.versionCode)) {
                        val available = AvailableAppRelease(
                            displayVersion = release.displayVersion,
                            versionCode = release.versionCode,
                            releaseNotes = release.releaseNotes.orEmpty().trim()
                        )
                        _state.update {
                            it.copy(
                                isChecking = false,
                                status = AppUpdateStatus.UPDATE_AVAILABLE,
                                availableRelease = available,
                                progressPercent = null,
                                downloadedBytes = 0L,
                                totalBytes = 0L,
                                statusMessage = null,
                                lastCheckedAtMs = checkedAt
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                isChecking = false,
                                status = AppUpdateStatus.UP_TO_DATE,
                                availableRelease = null,
                                progressPercent = null,
                                downloadedBytes = 0L,
                                totalBytes = 0L,
                                statusMessage = if (isManual) {
                                    appContext.getString(R.string.app_update_msg_up_to_date)
                                } else {
                                    null
                                },
                                lastCheckedAtMs = checkedAt
                            )
                        }
                    }
                }
                .addOnFailureListener { error ->
                    handleFailure(error, isManual = isManual, isAuthFlow = false)
                }
        }.onFailure { error ->
            handleFailure(error, isManual = isManual, isAuthFlow = false)
        }
    }

    fun startUpdate() {
        val current = _state.value
        if (current.isUpdating || current.isChecking) return

        val appDistribution = resolveAppDistribution()
        if (appDistribution == null) {
            _state.update {
                it.copy(
                    isSdkAvailable = false,
                    status = AppUpdateStatus.FAILED,
                    statusMessage = appContext.getString(R.string.app_update_msg_unavailable)
                )
            }
            return
        }

        if (!isOnline()) {
            _state.update {
                it.copy(
                    status = AppUpdateStatus.OFFLINE,
                    statusMessage = appContext.getString(R.string.app_update_msg_offline)
                )
            }
            return
        }

        _state.update {
            it.copy(
                isUpdating = true,
                status = AppUpdateStatus.DOWNLOADING,
                progressPercent = 0,
                statusMessage = null
            )
        }

        val useCachedUpdate = current.availableRelease != null && appDistribution.isTesterSignedIn
        launchUpdateTask(appDistribution, useCachedUpdate, allowFallback = useCachedUpdate)
    }

    private fun launchUpdateTask(
        appDistribution: FirebaseAppDistribution,
        useCachedUpdate: Boolean,
        allowFallback: Boolean
    ) {
        runCatching {
            val task = if (useCachedUpdate) {
                appDistribution.updateApp()
            } else {
                appDistribution.updateIfNewReleaseAvailable()
            }
            task
                .addOnProgressListener { progress ->
                    handleUpdateProgress(progress)
                }
                .addOnSuccessListener {
                    _state.update { prev ->
                        val nextStatus = when (prev.status) {
                            AppUpdateStatus.DOWNLOADED,
                            AppUpdateStatus.REDIRECTED_TO_PLAY,
                            AppUpdateStatus.CANCELED -> prev.status
                            else -> if (prev.availableRelease != null) {
                                AppUpdateStatus.DOWNLOADED
                            } else {
                                AppUpdateStatus.UP_TO_DATE
                            }
                        }
                        prev.copy(
                            isUpdating = false,
                            status = nextStatus
                        )
                    }
                }
                .addOnFailureListener { error ->
                    if (allowFallback &&
                        error is FirebaseAppDistributionException &&
                        error.errorCode == FirebaseAppDistributionException.Status.UPDATE_NOT_AVAILABLE
                    ) {
                        launchUpdateTask(appDistribution, useCachedUpdate = false, allowFallback = false)
                    } else {
                        handleFailure(error, isManual = true, isAuthFlow = false)
                    }
                }
        }.onFailure { error ->
            handleFailure(error, isManual = true, isAuthFlow = false)
        }
    }

    private fun handleUpdateProgress(progress: UpdateProgress) {
        val downloaded = progress.apkBytesDownloaded
        val total = progress.apkFileTotalBytes
        val percent = AppUpdatePolicy.calculateProgressPercent(downloaded, total)

        when (progress.updateStatus) {
            UpdateStatus.PENDING,
            UpdateStatus.DOWNLOADING -> {
                _state.update {
                    it.copy(
                        isUpdating = true,
                        status = AppUpdateStatus.DOWNLOADING,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        progressPercent = percent,
                        statusMessage = percent?.let { pct ->
                            appContext.getString(R.string.app_update_msg_download_progress, pct)
                        }
                    )
                }
            }
            UpdateStatus.DOWNLOADED -> {
                _state.update {
                    it.copy(
                        isUpdating = false,
                        status = AppUpdateStatus.DOWNLOADED,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        progressPercent = 100,
                        statusMessage = appContext.getString(R.string.app_update_msg_downloaded)
                    )
                }
            }
            UpdateStatus.REDIRECTED_TO_PLAY -> {
                _state.update {
                    it.copy(
                        isUpdating = false,
                        status = AppUpdateStatus.REDIRECTED_TO_PLAY,
                        statusMessage = appContext.getString(R.string.app_update_msg_redirected)
                    )
                }
            }
            UpdateStatus.INSTALL_CANCELED,
            UpdateStatus.UPDATE_CANCELED -> {
                _state.update {
                    it.copy(
                        isUpdating = false,
                        status = AppUpdateStatus.CANCELED,
                        progressPercent = null,
                        statusMessage = appContext.getString(R.string.app_update_msg_canceled)
                    )
                }
            }
            UpdateStatus.INSTALL_FAILED -> {
                _state.update {
                    it.copy(
                        isUpdating = false,
                        status = AppUpdateStatus.FAILED,
                        progressPercent = null,
                        statusMessage = appContext.getString(R.string.app_update_msg_install_failed)
                    )
                }
            }
            UpdateStatus.DOWNLOAD_FAILED -> {
                _state.update {
                    it.copy(
                        isUpdating = false,
                        status = AppUpdateStatus.FAILED,
                        progressPercent = null,
                        statusMessage = appContext.getString(R.string.app_update_msg_download_failed)
                    )
                }
            }
            UpdateStatus.NEW_RELEASE_NOT_AVAILABLE -> {
                _state.update {
                    it.copy(
                        isUpdating = false,
                        status = AppUpdateStatus.UP_TO_DATE,
                        availableRelease = null,
                        progressPercent = null,
                        statusMessage = appContext.getString(R.string.app_update_msg_up_to_date)
                    )
                }
            }
            UpdateStatus.NEW_RELEASE_CHECK_FAILED -> {
                _state.update {
                    it.copy(
                        isUpdating = false,
                        status = AppUpdateStatus.FAILED,
                        progressPercent = null,
                        statusMessage = appContext.getString(R.string.app_update_msg_generic_failed)
                    )
                }
            }
        }
    }

    private fun handleFailure(error: Throwable, isManual: Boolean, isAuthFlow: Boolean) {
        Log.w(TAG, "App Distribution update operation failed (manual=$isManual, auth=$isAuthFlow)", error)
        if (!isManual && error !is FirebaseAppDistributionException) {
            _state.update { it.copy(isChecking = false, isUpdating = false) }
            return
        }

        val (status, message) = if (error is FirebaseAppDistributionException) {
            when (error.errorCode) {
                FirebaseAppDistributionException.Status.NETWORK_FAILURE -> {
                    AppUpdateStatus.OFFLINE to appContext.getString(R.string.app_update_msg_offline)
                }
                FirebaseAppDistributionException.Status.AUTHENTICATION_CANCELED -> {
                    AppUpdateStatus.CANCELED to appContext.getString(R.string.app_update_msg_auth_canceled)
                }
                FirebaseAppDistributionException.Status.AUTHENTICATION_FAILURE -> {
                    AppUpdateStatus.SIGN_IN_REQUIRED to appContext.getString(R.string.app_update_msg_sign_in_prompt)
                }
                FirebaseAppDistributionException.Status.DOWNLOAD_FAILURE -> {
                    AppUpdateStatus.FAILED to appContext.getString(R.string.app_update_msg_download_failed)
                }
                FirebaseAppDistributionException.Status.INSTALLATION_CANCELED -> {
                    AppUpdateStatus.CANCELED to appContext.getString(R.string.app_update_msg_canceled)
                }
                FirebaseAppDistributionException.Status.INSTALLATION_FAILURE -> {
                    AppUpdateStatus.FAILED to appContext.getString(R.string.app_update_msg_install_failed)
                }
                FirebaseAppDistributionException.Status.UPDATE_NOT_AVAILABLE -> {
                    AppUpdateStatus.UP_TO_DATE to appContext.getString(R.string.app_update_msg_up_to_date)
                }
                else -> {
                    AppUpdateStatus.FAILED to appContext.getString(R.string.app_update_msg_generic_failed)
                }
            }
        } else {
            AppUpdateStatus.FAILED to appContext.getString(R.string.app_update_msg_generic_failed)
        }

        _state.update { prev ->
            if (!isManual) {
                prev.copy(isChecking = false, isUpdating = false)
            } else {
                prev.copy(
                    isChecking = false,
                    isUpdating = false,
                    status = status,
                    progressPercent = null,
                    statusMessage = message
                )
            }
        }
    }

    fun dismissBanner() {
        val currentVersion = _state.value.availableRelease?.versionCode ?: return
        _state.update { it.copy(dismissedVersionCode = currentVersion) }
    }

    companion object {
        private const val TAG = "AppUpdateManager"
        private const val PREFS_NAME = "fenshop_app_updates"
        private const val KEY_LAST_CHECK_MS = "last_check_ms"
        private const val KEY_LAST_AUTO_CHECK_MS = "last_auto_check_ms"
    }
}
