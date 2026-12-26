package com.example.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import android.util.Log
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.example.core.firebase.GoogleAuthHelper
import com.example.core.security.LicenseService
import net.i2p.crypto.eddsa.EdDSAEngine
import net.i2p.crypto.eddsa.EdDSAPublicKey
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable
import net.i2p.crypto.eddsa.spec.EdDSAPublicKeySpec
import com.google.firebase.FirebaseApp
import com.google.firebase.appdistribution.AppDistributionRelease
import com.google.firebase.appdistribution.FirebaseAppDistribution
import com.google.firebase.appdistribution.FirebaseAppDistributionException
import com.google.firebase.appdistribution.UpdateProgress
import com.google.firebase.appdistribution.UpdateStatus
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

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
    val releaseNotes: String,
    val downloadUrl: String = "",
    val sha256: String = "",
    val mandatory: Boolean = false,
    val minSupportedVersionCode: Long = 0L,
    val signature: String = "",
    val signatureAlg: String = "",
    val channel: String = "stable",
    val signatureVerified: Boolean = false
) {
    val hasValidDirectPackage: Boolean
        get() = AppUpdatePolicy.isValidDirectUpdate(downloadUrl, sha256)
}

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
    val dismissedVersionCode: Long? = null,
    val minSupportedVersionCode: Long = 0L,
    val isUpdateRequired: Boolean = false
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
    private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")

    // Public Ed25519 release-signing key ONLY (never ship private signing keys in the app).
    // Defaults to LicenseService placeholder until operator rotates in their release key.
    const val DEFAULT_RELEASE_PUBLIC_KEY_B64: String = LicenseService.DEFAULT_EMBEDDED_PUBLIC_KEY_B64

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

    fun isMandatoryUpdateRequired(
        installedVersionCode: Int,
        minSupportedVersionCode: Long,
        releaseMandatory: Boolean = false,
        releaseVersionCode: Long = 0L
    ): Boolean {
        if (minSupportedVersionCode > 0L && installedVersionCode.toLong() < minSupportedVersionCode) {
            return true
        }
        return releaseMandatory && releaseVersionCode > installedVersionCode.toLong()
    }

    fun isValidDirectUpdate(downloadUrl: String, sha256: String): Boolean {
        val cleanUrl = downloadUrl.trim()
        val cleanHash = sha256.trim()
        return cleanUrl.startsWith("https://", ignoreCase = true) && SHA256_REGEX.matches(cleanHash)
    }

    fun canonicalSigningPayload(
        versionCode: Long,
        versionName: String,
        minSupportedVersionCode: Long,
        sha256: String,
        downloadUrl: String
    ): ByteArray {
        val canonical = "$versionCode|${versionName.trim()}|$minSupportedVersionCode|${sha256.trim().lowercase()}|${downloadUrl.trim()}"
        return canonical.toByteArray(Charsets.UTF_8)
    }

    fun isRealPublicKeyConfigured(publicKeyBase64: String): Boolean {
        val clean = publicKeyBase64.trim()
        return clean.isNotEmpty() && clean != LicenseService.DEFAULT_EMBEDDED_PUBLIC_KEY_B64
    }

    fun verifyReleaseSignature(
        versionCode: Long,
        versionName: String,
        minSupportedVersionCode: Long,
        sha256: String,
        downloadUrl: String,
        signatureBase64Url: String,
        publicKeyBase64: String = DEFAULT_RELEASE_PUBLIC_KEY_B64
    ): Boolean {
        val sigText = signatureBase64Url.trim()
        if (sigText.isEmpty()) return false
        val pubKeyBytes = decodeRawEd25519PublicKey(publicKeyBase64) ?: return false
        val sigBytes = runCatching {
            Base64.decode(sigText, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }.getOrNull() ?: return false
        val payload = canonicalSigningPayload(versionCode, versionName, minSupportedVersionCode, sha256, downloadUrl)
        return runCatching {
            val spec = EdDSANamedCurveTable.getByName("Ed25519")
            val pubKey = EdDSAPublicKey(EdDSAPublicKeySpec(pubKeyBytes, spec))
            val engine = EdDSAEngine(MessageDigest.getInstance(spec.hashAlgorithm))
            engine.initVerify(pubKey)
            engine.update(payload)
            engine.verify(sigBytes)
        }.getOrDefault(false)
    }

    private fun decodeRawEd25519PublicKey(b64: String): ByteArray? {
        val decoded = runCatching { Base64.decode(b64.trim(), Base64.DEFAULT) }.getOrNull() ?: return null
        return when {
            decoded.size == 32 -> decoded
            decoded.size == 44 -> decoded.copyOfRange(12, 44)
            else -> null
        }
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
        val release = availableRelease ?: return false
        if (release.mandatory) return true
        return dismissedVersionCode != release.versionCode
    }
}

/**
 * Manages public self-hosted Fen Shop updates (via Firestore app_config/latest_release +
 * verified HTTPS APK download) with automatic fallback to Firebase App Distribution when
 * no direct release package is published yet.
 */
class AppUpdateManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private var releaseListener: ListenerRegistration? = null

    private val cachedMinVersion = prefs.getLong(KEY_MIN_SUPPORTED_VERSION, 0L)
    private val cachedUpdateRequired = AppUpdatePolicy.isMandatoryUpdateRequired(
        installedVersionCode = BuildConfig.VERSION_CODE,
        minSupportedVersionCode = cachedMinVersion
    )

    private val _state = MutableStateFlow(
        AppUpdateUiState(
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            lastCheckedAtMs = prefs.getLong(KEY_LAST_CHECK_MS, 0L),
            isSdkAvailable = GoogleAuthHelper.isFirebaseReady(appContext),
            minSupportedVersionCode = cachedMinVersion,
            isUpdateRequired = cachedUpdateRequired
        )
    )
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

    private fun resolveFirestore(): FirebaseFirestore? {
        if (!GoogleAuthHelper.isFirebaseReady(appContext)) return null
        return runCatching {
            val dbId = appContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
        }.onFailure { err ->
            Log.w(TAG, "Firestore unavailable for public release check", err)
        }.getOrNull()
    }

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

    /**
     * Subscribes to live changes on app_config/latest_release so open apps are notified
     * immediately when a new build is pushed from GitHub Actions—no invites needed.
     */
    fun startObservingReleases() {
        if (releaseListener != null) return
        val db = resolveFirestore() ?: return
        releaseListener = runCatching {
            db.collection("app_config").document("latest_release")
                .addSnapshotListener { snap, error ->
                    if (error != null || snap == null) {
                        if (error != null) Log.w(TAG, "Release listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val release = parseReleaseSnapshot(snap) ?: return@addSnapshotListener
                    if (!release.hasValidDirectPackage) return@addSnapshotListener
                    applyPublicReleaseResult(release, isManual = false)
                }
        }.getOrNull()
    }

    fun stopObservingReleases() {
        releaseListener?.remove()
        releaseListener = null
    }

    private fun applyPublicReleaseResult(release: AvailableAppRelease, isManual: Boolean) {
        val checkedAt = System.currentTimeMillis()
        val sigKeyConfigured = AppUpdatePolicy.isRealPublicKeyConfigured(AppUpdatePolicy.DEFAULT_RELEASE_PUBLIC_KEY_B64)
        val verifiedRelease = if (release.signature.isNotBlank() && sigKeyConfigured) {
            release.copy(
                signatureVerified = AppUpdatePolicy.verifyReleaseSignature(
                    versionCode = release.versionCode,
                    versionName = release.displayVersion,
                    minSupportedVersionCode = release.minSupportedVersionCode,
                    sha256 = release.sha256,
                    downloadUrl = release.downloadUrl,
                    signatureBase64Url = release.signature
                )
            )
        } else {
            release
        }
        val required = AppUpdatePolicy.isMandatoryUpdateRequired(
            installedVersionCode = BuildConfig.VERSION_CODE,
            minSupportedVersionCode = verifiedRelease.minSupportedVersionCode,
            releaseMandatory = verifiedRelease.mandatory,
            releaseVersionCode = verifiedRelease.versionCode
        )
        prefs.edit()
            .putLong(KEY_LAST_CHECK_MS, checkedAt)
            .putLong(KEY_MIN_SUPPORTED_VERSION, verifiedRelease.minSupportedVersionCode)
            .apply()

        if (AppUpdatePolicy.isNewerRelease(BuildConfig.VERSION_CODE, verifiedRelease.versionCode) || required) {
            _state.update {
                if (it.isUpdating) {
                    it.copy(
                        availableRelease = verifiedRelease,
                        lastCheckedAtMs = checkedAt,
                        minSupportedVersionCode = verifiedRelease.minSupportedVersionCode,
                        isUpdateRequired = required
                    )
                } else {
                    it.copy(
                        isSdkAvailable = true,
                        isChecking = false,
                        status = AppUpdateStatus.UPDATE_AVAILABLE,
                        availableRelease = verifiedRelease,
                        progressPercent = null,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        statusMessage = null,
                        lastCheckedAtMs = checkedAt,
                        minSupportedVersionCode = verifiedRelease.minSupportedVersionCode,
                        isUpdateRequired = required
                    )
                }
            }
            AppUpdateNotifier.notifyIfNewer(appContext, verifiedRelease)
        } else {
            _state.update {
                if (it.isUpdating) it else it.copy(
                    isSdkAvailable = true,
                    isChecking = false,
                    status = AppUpdateStatus.UP_TO_DATE,
                    availableRelease = null,
                    progressPercent = null,
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    statusMessage = if (isManual) appContext.getString(R.string.app_update_msg_up_to_date) else null,
                    lastCheckedAtMs = checkedAt,
                    minSupportedVersionCode = verifiedRelease.minSupportedVersionCode,
                    isUpdateRequired = false
                )
            }
        }
    }

    fun checkForUpdates(isManual: Boolean) {
        val current = _state.value
        if (current.isChecking || current.isUpdating) return

        val db = resolveFirestore()
        if (db == null && resolveAppDistribution() == null) {
            _state.update {
                it.copy(
                    isSdkAvailable = false,
                    isChecking = false,
                    status = if (isManual) AppUpdateStatus.FAILED else it.status,
                    statusMessage = if (isManual) appContext.getString(R.string.app_update_msg_unavailable) else it.statusMessage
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

        if (db != null) {
            _state.update {
                it.copy(
                    isChecking = true,
                    isSdkAvailable = true,
                    status = AppUpdateStatus.CHECKING,
                    statusMessage = null
                )
            }
            db.collection("app_config").document("latest_release").get()
                .addOnSuccessListener { snap ->
                    val release = parseReleaseSnapshot(snap)
                    if (release != null && release.hasValidDirectPackage) {
                        applyPublicReleaseResult(release, isManual = isManual)
                    } else {
                        checkAppDistributionFallback(isManual = isManual)
                    }
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "Public release fetch failed; trying fallback", err)
                    checkAppDistributionFallback(isManual = isManual)
                }
        } else {
            checkAppDistributionFallback(isManual = isManual)
        }
    }

    private fun checkAppDistributionFallback(isManual: Boolean) {
        val appDistribution = resolveAppDistribution()
        if (appDistribution == null) {
            _state.update {
                it.copy(
                    isChecking = false,
                    status = if (isManual) AppUpdateStatus.FAILED else it.status,
                    statusMessage = if (isManual) appContext.getString(R.string.app_update_msg_generic_failed) else it.statusMessage
                )
            }
            return
        }
        if (!appDistribution.isTesterSignedIn) {
            if (isManual) {
                signInAndCheck(appDistribution)
            } else {
                _state.update {
                    it.copy(
                        isChecking = false,
                        isSdkAvailable = true,
                        status = if (it.availableRelease == null) AppUpdateStatus.IDLE else it.status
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
                        AppUpdateNotifier.notifyIfNewer(appContext, available)
                    } else {
                        _state.update {
                            it.copy(
                                isChecking = false,
                                status = AppUpdateStatus.UP_TO_DATE,
                                availableRelease = null,
                                progressPercent = null,
                                downloadedBytes = 0L,
                                totalBytes = 0L,
                                statusMessage = if (isManual) appContext.getString(R.string.app_update_msg_up_to_date) else null,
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

        val release = current.availableRelease
        if (release != null && release.hasValidDirectPackage) {
            if (AppUpdatePolicy.isRealPublicKeyConfigured(AppUpdatePolicy.DEFAULT_RELEASE_PUBLIC_KEY_B64) &&
                release.signature.isNotBlank() &&
                !release.signatureVerified
            ) {
                _state.update {
                    it.copy(
                        status = AppUpdateStatus.FAILED,
                        statusMessage = "Update rejected: release metadata signature verification failed."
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !appContext.packageManager.canRequestPackageInstalls()
            ) {
                openUnknownSourcesSettings()
                _state.update {
                    it.copy(
                        status = AppUpdateStatus.UPDATE_AVAILABLE,
                        statusMessage = appContext.getString(R.string.app_update_msg_allow_unknown_apps)
                    )
                }
                return
            }
            downloadAndInstallDirectApk(release)
            return
        }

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

    private fun openUnknownSourcesSettings() {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        }.onFailure { err ->
            Log.w(TAG, "Unable to open unknown app sources settings", err)
        }
    }

    private fun downloadAndInstallDirectApk(release: AvailableAppRelease) {
        _state.update {
            it.copy(
                isUpdating = true,
                status = AppUpdateStatus.DOWNLOADING,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                statusMessage = appContext.getString(R.string.app_update_msg_download_progress, 0)
            )
        }

        scope.launch {
            val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
            val tempFile = File(updatesDir, "fen-shop-update.apk.part")
            val finalFile = File(updatesDir, "fen-shop-update.apk")
            if (tempFile.exists()) tempFile.delete()

            try {
                val request = Request.Builder()
                    .url(release.downloadUrl.trim())
                    .header("User-Agent", "FenShop-Android/${BuildConfig.VERSION_NAME}")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        tempFile.delete()
                        _state.update {
                            it.copy(
                                isUpdating = false,
                                status = AppUpdateStatus.FAILED,
                                progressPercent = null,
                                statusMessage = appContext.getString(R.string.app_update_msg_link_unavailable)
                            )
                        }
                        return@launch
                    }
                    val body = response.body ?: throw IllegalStateException("Empty update response")
                    val total = body.contentLength()
                    val digest = MessageDigest.getInstance("SHA-256")
                    var downloaded = 0L
                    var lastPercent = -1

                    body.byteStream().use { input ->
                        tempFile.outputStream().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                downloaded += read
                                val pct = AppUpdatePolicy.calculateProgressPercent(downloaded, total)
                                if (pct != null && pct != lastPercent) {
                                    lastPercent = pct
                                    _state.update {
                                        it.copy(
                                            isUpdating = true,
                                            status = AppUpdateStatus.DOWNLOADING,
                                            downloadedBytes = downloaded,
                                            totalBytes = total,
                                            progressPercent = pct,
                                            statusMessage = appContext.getString(R.string.app_update_msg_download_progress, pct)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    _state.update {
                        it.copy(
                            progressPercent = 100,
                            statusMessage = appContext.getString(R.string.app_update_msg_verifying)
                        )
                    }

                    val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualSha256.equals(release.sha256.trim(), ignoreCase = true)) {
                        tempFile.delete()
                        Log.e(TAG, "SHA-256 mismatch for update APK")
                        _state.update {
                            it.copy(
                                isUpdating = false,
                                status = AppUpdateStatus.FAILED,
                                progressPercent = null,
                                statusMessage = appContext.getString(R.string.app_update_msg_integrity_failed)
                            )
                        }
                        return@launch
                    }

                    if (finalFile.exists()) finalFile.delete()
                    if (!tempFile.renameTo(finalFile)) {
                        tempFile.copyTo(finalFile, overwrite = true)
                        tempFile.delete()
                    }

                    // Validate package ID and versionCode before launching system installer
                    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        appContext.packageManager.getPackageArchiveInfo(
                            finalFile.absolutePath,
                            PackageManager.PackageInfoFlags.of(0)
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        appContext.packageManager.getPackageArchiveInfo(finalFile.absolutePath, 0)
                    }
                    val archiveVersionCode = if (pkgInfo != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        pkgInfo.longVersionCode
                    } else {
                        @Suppress("DEPRECATION")
                        pkgInfo?.versionCode?.toLong() ?: -1L
                    }
                    if (pkgInfo == null ||
                        pkgInfo.packageName != appContext.packageName ||
                        archiveVersionCode != release.versionCode
                    ) {
                        finalFile.delete()
                        Log.e(TAG, "Update APK metadata mismatch: pkg=${pkgInfo?.packageName}, vc=$archiveVersionCode")
                        _state.update {
                            it.copy(
                                isUpdating = false,
                                status = AppUpdateStatus.FAILED,
                                progressPercent = null,
                                statusMessage = appContext.getString(R.string.app_update_msg_integrity_failed)
                            )
                        }
                        return@launch
                    }

                    val apkUri = FileProvider.getUriForFile(
                        appContext,
                        "${appContext.packageName}.fileprovider",
                        finalFile
                    )
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(apkUri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(installIntent)
                    _state.update {
                        it.copy(
                            isUpdating = false,
                            status = AppUpdateStatus.DOWNLOADED,
                            progressPercent = 100,
                            statusMessage = appContext.getString(R.string.app_update_msg_downloaded)
                        )
                    }
                }
            } catch (e: Exception) {
                tempFile.delete()
                Log.w(TAG, "Direct APK update failed", e)
                _state.update {
                    it.copy(
                        isUpdating = false,
                        status = AppUpdateStatus.FAILED,
                        progressPercent = null,
                        statusMessage = appContext.getString(R.string.app_update_msg_download_failed)
                    )
                }
            }
        }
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
        Log.w(TAG, "App update operation failed (manual=$isManual, auth=$isAuthFlow)", error)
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
        val current = _state.value.availableRelease ?: return
        if (current.mandatory) return
        _state.update { it.copy(dismissedVersionCode = current.versionCode) }
    }

    companion object {
        private const val TAG = "AppUpdateManager"
        private const val PREFS_NAME = "fenshop_app_updates"
        private const val KEY_LAST_CHECK_MS = "last_check_ms"
        private const val KEY_LAST_AUTO_CHECK_MS = "last_auto_check_ms"
        private const val KEY_MIN_SUPPORTED_VERSION = "min_supported_version_code"

        fun parseReleaseSnapshot(snap: DocumentSnapshot?): AvailableAppRelease? {
            if (snap == null || !snap.exists()) return null
            val versionCode = snap.getLong("versionCode") ?: return null
            val versionName = snap.getString("versionName").orEmpty().trim()
            if (versionCode <= 0L || versionName.isBlank()) return null
            return AvailableAppRelease(
                displayVersion = versionName,
                versionCode = versionCode,
                releaseNotes = snap.getString("releaseNotes").orEmpty().trim(),
                downloadUrl = snap.getString("downloadUrl").orEmpty().trim(),
                sha256 = snap.getString("sha256").orEmpty().trim(),
                mandatory = snap.getBoolean("mandatory") ?: false,
                minSupportedVersionCode = snap.getLong("minSupportedVersionCode") ?: 0L,
                signature = snap.getString("signature").orEmpty().trim(),
                signatureAlg = snap.getString("signatureAlg").orEmpty().trim(),
                channel = snap.getString("channel").orEmpty().trim().ifBlank { "stable" }
            )
        }
    }
}
