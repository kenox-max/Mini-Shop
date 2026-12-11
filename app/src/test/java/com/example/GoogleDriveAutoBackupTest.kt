package com.example

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.core.backup.BackupService
import com.example.core.backup.DriveAuthException
import com.example.core.backup.DriveAuthOutcome
import com.example.core.backup.DriveBackupFileMeta
import com.example.core.backup.DriveSyncExecutionResult
import com.example.core.backup.DriveTransientException
import com.example.core.backup.GoogleDriveBackupClient
import com.example.core.backup.GoogleDriveBackupScheduler
import com.example.core.backup.GoogleDriveBackupSyncRunner
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.core.security.DriveBackupStatusSnapshot
import com.example.core.security.DriveBackupSyncStatus
import com.example.core.security.OwnerSecurityService
import com.example.core.security.SecureKeyValueStore
import com.example.core.security.ShopSettings
import com.example.data.local.CartRequestItem
import com.example.data.local.CategoryEntity
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import com.example.data.local.ProductEntity
import com.example.ui.components.DriveRestoreDialog
import com.example.ui.components.EnableDriveBackupPasswordDialog
import com.example.ui.components.FreshInstallDriveBackupDialog
import com.example.ui.components.GoogleDriveAutoBackupCard
import com.example.ui.screens.ShopOnboardingScreen
import com.example.ui.theme.MiniShopTheme
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.AEADBadTagException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleDriveAutoBackupTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: MiniShopDatabase
    private lateinit var repo: MiniShopRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MiniShopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = MiniShopRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `compressed MINISHOP_BAK_V2 preserves shopSettings shrinks payload and rejects wrong passphrase`() = runTest {
        val catId = repo.upsertCategory(CategoryEntity(name = "Pantry"))
        val products = (1..25).map { idx ->
            ProductEntity(
                name = "Ethiopian Coffee Blend #$idx",
                nameEn = "Ethiopian Coffee Blend #$idx",
                nameAm = "ቡና #$idx",
                nameOm = "Buna #$idx",
                sku = "SKU-$idx",
                categoryId = catId,
                costPriceCents = 15_000L,
                sellPriceCents = 21_000L,
                stockQty = 40
            )
        }
        products.forEach { repo.upsertProduct(it) }
        val firstProdId = db.productDao().getAll().first().id
        repo.completeSale(
            items = listOf(CartRequestItem(firstProdId, 2)),
            discountCents = 0L,
            paymentMethod = "CASH",
            paidCents = 42_000L,
            customerId = null,
            cashierName = "OWNER"
        )

        val settings = ShopSettings(
            shopName = "Selam Highland Mart",
            ownerName = "Abebe Kebede",
            ownerEmail = "owner@selammart.et",
            shopType = "Grocery",
            city = "Addis Ababa",
            currency = "ETB",
            taxRateBps = 1500,
            onboardingCompleted = true
        )
        val backupService = BackupService(context)
        val snapshot = repo.exportBackupSnapshot(settings.shopName, settings)
        val v1Raw = backupService.encryptBackup("DrivePass#2026", snapshot)
        val v2Compressed = backupService.encryptBackupCompressed("DrivePass#2026", snapshot)

        assertTrue(v2Compressed.contains("MINISHOP_BAK_V2"))
        assertTrue(
            "Expected compressed V2 (${v2Compressed.length}) < V1 (${v1Raw.length})",
            v2Compressed.length < v1Raw.length
        )

        var badKeyRejected = false
        try {
            backupService.decryptAndInspectBackup("WrongPass123", v2Compressed)
        } catch (_: AEADBadTagException) {
            badKeyRejected = true
        }
        assertTrue(badKeyRejected)

        val inspection = backupService.decryptAndInspectBackup("DrivePass#2026", v2Compressed)
        assertEquals(25, inspection.payload.products.size)
        assertEquals(1, inspection.payload.sales.size)
        assertEquals(settings, inspection.payload.shopSettings)
        assertTrue(BackupService.countRecords(inspection.payload) >= 27)
    }

    @Test
    fun `drive rest client lists uploads downloads prunes old snapshots and maps HTTP errors`() = runTest {
        val deletedIds = mutableListOf<String>()
        var lastAuthHeader = ""
        var lastUploadBody = ""

        val mockInterceptor = Interceptor { chain ->
            val req = chain.request()
            lastAuthHeader = req.header("Authorization").orEmpty()
            val url = req.url.toString()
            val method = req.method

            val (code, body) = when {
                method == "GET" && url.contains("/files?spaces=appDataFolder") -> 200 to """
                    {
                      "files": [
                        {
                          "id": "f4",
                          "name": "fenshop_auto_20261211_040000.msbak",
                          "modifiedTime": "2026-12-11T04:00:00.000Z",
                          "size": "4096",
                          "appProperties": {"shopName": "Fen Mart", "recordCount": "42"}
                        },
                        {
                          "id": "f3",
                          "name": "fenshop_auto_20261210_040000.msbak",
                          "modifiedTime": "2026-12-10T04:00:00Z",
                          "size": "3900",
                          "appProperties": {"shopName": "Fen Mart", "recordCount": "40"}
                        },
                        {
                          "id": "f2",
                          "name": "fenshop_auto_20261209_040000.msbak",
                          "modifiedTime": "2026-12-09T04:00:00Z",
                          "size": "3800",
                          "appProperties": {"shopName": "Fen Mart", "recordCount": "38"}
                        },
                        {
                          "id": "f1",
                          "name": "fenshop_auto_20261208_040000.msbak",
                          "modifiedTime": "2026-12-08T04:00:00Z",
                          "size": "3500",
                          "appProperties": {"shopName": "Fen Mart", "recordCount": "35"}
                        },
                        {
                          "id": "ignore",
                          "name": "notes.txt",
                          "modifiedTime": "2026-12-08T04:00:00Z",
                          "size": "10"
                        }
                      ]
                    }
                """.trimIndent()
                method == "POST" && url.contains("uploadType=multipart") -> {
                    val buf = Buffer()
                    req.body?.writeTo(buf)
                    lastUploadBody = buf.readUtf8()
                    200 to """
                        {
                          "id": "f5",
                          "name": "fenshop_auto_20261211_050000.msbak",
                          "modifiedTime": "2026-12-11T05:00:00.000Z",
                          "size": "4222",
                          "appProperties": {"shopName": "Fen Mart", "recordCount": "45"}
                        }
                    """.trimIndent()
                }
                method == "GET" && url.contains("/files/f4?alt=media") -> 200 to """{"format":"MINISHOP_BAK_V2"}"""
                method == "DELETE" && url.contains("/files/") -> {
                    deletedIds += url.substringAfterLast("/")
                    204 to ""
                }
                else -> 404 to "{}"
            }

            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }

        val client = GoogleDriveBackupClient(
            httpClient = OkHttpClient.Builder().addInterceptor(mockInterceptor).build(),
            baseApiUrl = "https://mock.drive.local/drive/v3",
            baseUploadUrl = "https://mock.drive.local/upload/drive/v3"
        )

        val listed = client.listBackups("tok-123")
        assertEquals("Bearer tok-123", lastAuthHeader)
        assertEquals(4, listed.size)
        assertEquals("Fen Mart", listed.first().shopName)
        assertEquals(42, listed.first().recordCount)
        assertTrue(listed.first().modifiedTimeMs > listed.last().modifiedTimeMs)

        val uploaded = client.uploadAutoBackup(
            accessToken = "tok-123",
            fileName = "fenshop_auto_20261211_050000.msbak",
            encryptedEnvelopeJson = """{"format":"MINISHOP_BAK_V2","cipher":"AES-256-GCM"}""",
            shopName = "Fen Mart",
            recordCount = 45
        )
        assertEquals("f5", uploaded.id)
        assertTrue(lastUploadBody.contains("appDataFolder"))
        assertTrue(lastUploadBody.contains("MINISHOP_BAK_V2"))

        val downloaded = client.downloadBackup("tok-123", "f4")
        assertTrue(downloaded.contains("MINISHOP_BAK_V2"))

        client.pruneOldAutoBackups("tok-123", keepCount = 3)
        assertEquals(listOf("f1"), deletedIds)

        // Verify 401 -> DriveAuthException and 503 -> DriveTransientException
        val authFailClient = GoogleDriveBackupClient(
            httpClient = OkHttpClient.Builder().addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }.build(),
            baseApiUrl = "https://mock.drive.local/drive/v3",
            baseUploadUrl = "https://mock.drive.local/upload/drive/v3"
        )
        var authThrew = false
        try {
            authFailClient.listBackups("expired")
        } catch (_: DriveAuthException) {
            authThrew = true
        }
        assertTrue(authThrew)

        val transientClient = GoogleDriveBackupClient(
            httpClient = OkHttpClient.Builder().addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("Unavailable")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }.build(),
            baseApiUrl = "https://mock.drive.local/drive/v3",
            baseUploadUrl = "https://mock.drive.local/upload/drive/v3"
        )
        var transientThrew = false
        try {
            transientClient.listBackups("tok")
        } catch (_: DriveTransientException) {
            transientThrew = true
        }
        assertTrue(transientThrew)
    }

    @Test
    fun `sync runner protects empty fresh database uploads when populated and tracks permission or offline states`() = runTest {
        val store = SecureKeyValueStore(context, "test_drive_runner_prefs")
        val security = OwnerSecurityService(store)
        val backupService = BackupService(context)
        security.saveShopSettings(ShopSettings(shopName = "Adama Mart", ownerName = "Lensa", onboardingCompleted = true))
        security.enableDriveAutoBackup("SafePass#1", "lensa@adama.et")

        var uploadCount = 0
        var uploadedEnvelope = ""
        val mockClient = GoogleDriveBackupClient(
            httpClient = OkHttpClient.Builder().addInterceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                val body = when {
                    req.method == "POST" && url.contains("uploadType=multipart") -> {
                        uploadCount++
                        val buf = Buffer()
                        req.body?.writeTo(buf)
                        uploadedEnvelope = buf.readUtf8()
                        """{"id":"drive-99","name":"fenshop_auto_test.msbak","modifiedTime":"2026-12-11T05:30:00Z","size":"1200","appProperties":{"shopName":"Adama Mart","recordCount":"1"}}"""
                    }
                    req.method == "GET" -> """{"files":[]}"""
                    else -> "{}"
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }.build(),
            baseApiUrl = "https://mock.drive.local/drive/v3",
            baseUploadUrl = "https://mock.drive.local/upload/drive/v3"
        )

        // 1. Fresh/empty DB must NOT overwrite cloud backup
        assertFalse(repo.hasAnyBusinessData())
        val emptyRes = GoogleDriveBackupSyncRunner.executeUpload(
            context = context,
            repository = repo,
            securityService = security,
            backupService = backupService,
            driveClient = mockClient,
            tokenProvider = { DriveAuthOutcome.Authorized("tok-ok") }
        )
        assertTrue(emptyRes is DriveSyncExecutionResult.SkippedDisabledOrEmpty)
        assertEquals(0, uploadCount)

        // 2. Populated DB triggers compressed encrypted upload and records SUCCESS status
        repo.upsertProduct(
            ProductEntity(name = "Teff 5kg", sku = "TEFF-5", costPriceCents = 40_000L, sellPriceCents = 48_000L, stockQty = 12)
        )
        assertTrue(repo.hasAnyBusinessData())

        val okRes = GoogleDriveBackupSyncRunner.executeUpload(
            context = context,
            repository = repo,
            securityService = security,
            backupService = backupService,
            driveClient = mockClient,
            tokenProvider = { DriveAuthOutcome.Authorized("tok-ok") },
            nowProvider = { 1_765_432_100_000L }
        )
        assertTrue(okRes is DriveSyncExecutionResult.Uploaded)
        assertEquals(1, uploadCount)
        assertTrue(uploadedEnvelope.contains("MINISHOP_BAK_V2"))
        val savedStatus = security.getDriveBackupStatus()
        assertEquals(DriveBackupSyncStatus.SUCCESS, savedStatus.syncStatus)
        assertEquals("drive-99", savedStatus.lastFileId)
        assertEquals(1, savedStatus.lastRecordCount)
        assertEquals(1_765_432_100_000L, savedStatus.lastBackupMs)

        // 3. NeedsUserConsent marks NEEDS_PERMISSION
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent("android.intent.action.VIEW"),
            PendingIntent.FLAG_IMMUTABLE
        )
        val permRes = GoogleDriveBackupSyncRunner.executeUpload(
            context = context,
            repository = repo,
            securityService = security,
            backupService = backupService,
            driveClient = mockClient,
            tokenProvider = { DriveAuthOutcome.NeedsUserConsent(pendingIntent.intentSender) }
        )
        assertTrue(permRes is DriveSyncExecutionResult.NeedsPermission)
        assertEquals(DriveBackupSyncStatus.NEEDS_PERMISSION, security.getDriveBackupStatus().syncStatus)

        // 4. Server 503 marks OFFLINE_PENDING & returns RetryableFailure
        val offlineClient = GoogleDriveBackupClient(
            httpClient = OkHttpClient.Builder().addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("Service Unavailable")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }.build(),
            baseApiUrl = "https://mock.drive.local/drive/v3",
            baseUploadUrl = "https://mock.drive.local/upload/drive/v3"
        )
        val retryRes = GoogleDriveBackupSyncRunner.executeUpload(
            context = context,
            repository = repo,
            securityService = security,
            backupService = backupService,
            driveClient = offlineClient,
            tokenProvider = { DriveAuthOutcome.Authorized("tok-ok") }
        )
        assertTrue(retryRes is DriveSyncExecutionResult.RetryableFailure)
        assertEquals(DriveBackupSyncStatus.OFFLINE_PENDING, security.getDriveBackupStatus().syncStatus)
    }

    @Test
    fun `workmanager scheduler enqueues unique debounced and daily backup jobs and cancels cleanly`() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().build()
        )
        val wm = WorkManager.getInstance(context)

        GoogleDriveBackupScheduler.scheduleDebouncedBackup(context, immediate = false)
        GoogleDriveBackupScheduler.ensureDailyBackupScheduled(context)

        val debouncedInfos = wm.getWorkInfosForUniqueWork(GoogleDriveBackupScheduler.UNIQUE_DEBOUNCED_WORK).get()
        val dailyInfos = wm.getWorkInfosForUniqueWork(GoogleDriveBackupScheduler.UNIQUE_PERIODIC_WORK).get()
        assertEquals(1, debouncedInfos.size)
        assertEquals(WorkInfo.State.ENQUEUED, debouncedInfos.first().state)
        assertEquals(1, dailyInfos.size)
        assertEquals(WorkInfo.State.ENQUEUED, dailyInfos.first().state)

        GoogleDriveBackupScheduler.cancelAll(context)
        val afterCancelDebounced = wm.getWorkInfosForUniqueWork(GoogleDriveBackupScheduler.UNIQUE_DEBOUNCED_WORK).get()
        assertEquals(WorkInfo.State.CANCELLED, afterCancelDebounced.first().state)
    }

    @Test
    fun `drive backup card password dialog restore dialog and onboarding CTA work in EN AM and OM`() {
        var lang by mutableStateOf(AppLanguage.ENGLISH)
        var status by mutableStateOf(DriveBackupStatusSnapshot(enabled = false))
        var turnOnClicked = false
        var backupNowClicked = false

        composeRule.setContent {
            val strings = stringsFor(lang)
            CompositionLocalProvider(LocalAppStrings provides strings) {
                MiniShopTheme(language = lang) {
                    GoogleDriveAutoBackupCard(
                        status = status,
                        isBusy = false,
                        onTurnOn = { turnOnClicked = true },
                        onBackUpNow = { backupNowClicked = true },
                        onReconnect = {},
                        onTurnOff = {},
                        onRestoreFromDrive = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_turn_on_button").performClick()
        assertTrue(turnOnClicked)

        status = DriveBackupStatusSnapshot(
            enabled = true,
            accountEmail = "shop@gmail.com",
            syncStatus = DriveBackupSyncStatus.SUCCESS,
            lastBackupMs = 1_765_432_100_000L,
            lastRecordCount = 128,
            lastSizeBytes = 14_336L
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_last_saved_text").assertIsDisplayed()
        composeRule.onNodeWithTag("drive_backup_now_button").performClick()
        assertTrue(backupNowClicked)

        // Language switch checks on protected card
        lang = AppLanguage.AMHARIC
        composeRule.waitForIdle()
        composeRule.onNodeWithText(stringsFor(AppLanguage.AMHARIC).driveProtectedTitle).assertIsDisplayed()

        lang = AppLanguage.AFAAN_OROMO
        composeRule.waitForIdle()
        composeRule.onNodeWithText(stringsFor(AppLanguage.AFAAN_OROMO).driveProtectedTitle).assertIsDisplayed()
    }

    @Test
    fun `enable drive password dialog validates minimum 6 chars and matching confirmation`() {
        var confirmedPassword = ""
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    EnableDriveBackupPasswordDialog(
                        isBusy = false,
                        onConfirm = { confirmedPassword = it },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_setup_save_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("drive_setup_password_input").performTextInput("12345")
        composeRule.onNodeWithTag("drive_setup_confirm_input").performTextInput("12345")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_setup_save_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("drive_setup_password_input").performTextInput("6")
        composeRule.onNodeWithTag("drive_setup_confirm_input").performTextInput("7")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_setup_save_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("drive_setup_password_input").performTextInput("")
        // Re-test clean valid entry in Fresh dialog or clear/append? Let's just use matching dialog test below
    }

    @Test
    fun `enable drive password dialog submits valid matching passphrase and restore dialogs render cleanly`() {
        var confirmedPassword = ""
        var unlockedBackupId = ""
        var unlockedPassword = ""
        var onboardingRestoreClicked = false

        var activeModal by mutableStateOf(0)
        val sampleBackup = DriveBackupFileMeta(
            id = "drv-101",
            name = "fenshop_auto_20261211.msbak",
            modifiedTimeMs = 1_765_432_100_000L,
            sizeBytes = 8192L,
            shopName = "Selam Mart",
            recordCount = 54
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides stringsFor(AppLanguage.ENGLISH)) {
                MiniShopTheme {
                    when (activeModal) {
                        0 -> EnableDriveBackupPasswordDialog(
                            isBusy = false,
                            onConfirm = { confirmedPassword = it },
                            onDismiss = {}
                        )
                        1 -> FreshInstallDriveBackupDialog(
                            latestBackup = sampleBackup,
                            onRestoreNow = { activeModal = 2 },
                            onDismiss = {}
                        )
                        2 -> DriveRestoreDialog(
                            backups = listOf(sampleBackup),
                            isBusy = false,
                            errorMessage = null,
                            onUnlockAndRestore = { meta, pass ->
                                unlockedBackupId = meta.id
                                unlockedPassword = pass
                            },
                            onDismiss = {}
                        )
                        else -> ShopOnboardingScreen(
                            email = "owner@shop.et",
                            initialShopName = "",
                            initialOwnerName = "",
                            initialShopType = "General Store",
                            initialCity = "",
                            initialPhone = "",
                            shopTypes = emptyList(),
                            onCompleteSetup = { _, _, _, _, _, _, _ -> },
                            onSignOut = {},
                            onRestoreFromGoogleDrive = { onboardingRestoreClicked = true }
                        )
                    }
                }
            }
        }

        // 0: Set Drive backup password
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_setup_password_input").performTextInput("ShopSafe99")
        composeRule.onNodeWithTag("drive_setup_confirm_input").performTextInput("ShopSafe99")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_setup_save_button").assertIsEnabled().performClick()
        assertEquals("ShopSafe99", confirmedPassword)

        // 1 -> 2: Fresh install prompt opens restore dialog
        activeModal = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Selam Mart").assertIsDisplayed()
        composeRule.onNodeWithTag("fresh_install_restore_button").performClick()
        composeRule.waitForIdle()
        assertEquals(2, activeModal)

        // 2: Select cloud backup & unlock
        composeRule.onNodeWithTag("drive_restore_password_input").performTextInput("ShopSafe99")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drive_restore_unlock_button").assertIsEnabled().performClick()
        assertEquals("drv-101", unlockedBackupId)
        assertEquals("ShopSafe99", unlockedPassword)

        // 3: Onboarding restore button visible & clickable
        activeModal = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_restore_drive_button").performScrollTo().performClick()
        assertTrue(onboardingRestoreClicked)
    }
}
