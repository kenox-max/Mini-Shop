package com.example

import com.example.core.update.AppUpdatePolicy
import com.example.core.update.AppUpdateStatus
import com.example.core.update.AvailableAppRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatePolicyTest {

    @Test
    fun shouldRunAutoCheck_respectsCooldownAndFirstRun() {
        val interval = AppUpdatePolicy.AUTO_CHECK_INTERVAL_MS
        assertTrue(AppUpdatePolicy.shouldRunAutoCheck(lastCheckMs = 0L, nowMs = 10_000L))
        assertFalse(AppUpdatePolicy.shouldRunAutoCheck(lastCheckMs = 10_000L, nowMs = 10_000L + interval - 1L))
        assertTrue(AppUpdatePolicy.shouldRunAutoCheck(lastCheckMs = 10_000L, nowMs = 10_000L + interval))
        assertTrue(AppUpdatePolicy.shouldRunAutoCheck(lastCheckMs = 50_000L, nowMs = 40_000L))
    }

    @Test
    fun isNewerRelease_comparesVersionCodesStrictly() {
        assertFalse(AppUpdatePolicy.isNewerRelease(installedVersionCode = 1, candidateVersionCode = 1L))
        assertFalse(AppUpdatePolicy.isNewerRelease(installedVersionCode = 5, candidateVersionCode = 4L))
        assertTrue(AppUpdatePolicy.isNewerRelease(installedVersionCode = 1, candidateVersionCode = 2L))
    }

    @Test
    fun calculateProgressPercent_clampsAndHandlesUnknownTotal() {
        assertNull(AppUpdatePolicy.calculateProgressPercent(downloadedBytes = 100L, totalBytes = 0L))
        assertNull(AppUpdatePolicy.calculateProgressPercent(downloadedBytes = -1L, totalBytes = 100L))
        assertEquals(0, AppUpdatePolicy.calculateProgressPercent(downloadedBytes = 0L, totalBytes = 1000L))
        assertEquals(50, AppUpdatePolicy.calculateProgressPercent(downloadedBytes = 500L, totalBytes = 1000L))
        assertEquals(100, AppUpdatePolicy.calculateProgressPercent(downloadedBytes = 1200L, totalBytes = 1000L))
    }

    @Test
    fun shouldShowBanner_honorsStatusAndDismissedVersion() {
        val release = AvailableAppRelease(displayVersion = "1.0.2", versionCode = 2L, releaseNotes = "Fixes")
        assertTrue(
            AppUpdatePolicy.shouldShowBanner(
                status = AppUpdateStatus.UPDATE_AVAILABLE,
                availableRelease = release,
                dismissedVersionCode = null
            )
        )
        assertFalse(
            AppUpdatePolicy.shouldShowBanner(
                status = AppUpdateStatus.UPDATE_AVAILABLE,
                availableRelease = release,
                dismissedVersionCode = 2L
            )
        )
        assertTrue(
            AppUpdatePolicy.shouldShowBanner(
                status = AppUpdateStatus.UPDATE_AVAILABLE,
                availableRelease = release.copy(versionCode = 3L),
                dismissedVersionCode = 2L
            )
        )
        assertTrue(
            AppUpdatePolicy.shouldShowBanner(
                status = AppUpdateStatus.DOWNLOADING,
                availableRelease = release,
                dismissedVersionCode = 2L
            )
        )
        assertFalse(
            AppUpdatePolicy.shouldShowBanner(
                status = AppUpdateStatus.UP_TO_DATE,
                availableRelease = null,
                dismissedVersionCode = null
            )
        )
    }

    @Test
    fun isValidDirectUpdate_requiresHttpsAndSha256() {
        val validHash = "a".repeat(64)
        assertTrue(AppUpdatePolicy.isValidDirectUpdate("https://github.com/org/repo/releases/download/v1/app.apk", validHash))
        assertFalse(AppUpdatePolicy.isValidDirectUpdate("http://github.com/org/repo/releases/download/v1/app.apk", validHash))
        assertFalse(AppUpdatePolicy.isValidDirectUpdate("https://github.com/org/repo/releases/download/v1/app.apk", "short"))
        assertFalse(AppUpdatePolicy.isValidDirectUpdate("", validHash))
    }

    @Test
    fun shouldShowBanner_keepsMandatoryUpdatesVisible() {
        val mandatory = AvailableAppRelease(
            displayVersion = "1.0.5",
            versionCode = 5L,
            releaseNotes = "Security fix",
            mandatory = true
        )
        assertTrue(
            AppUpdatePolicy.shouldShowBanner(
                status = AppUpdateStatus.UPDATE_AVAILABLE,
                availableRelease = mandatory,
                dismissedVersionCode = 5L
            )
        )
    }
}
