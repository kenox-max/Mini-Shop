package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.backup.BackupInspection
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.security.BiometricAutoLockTimeout
import com.example.core.security.BiometricSecurityUiState
import com.example.core.security.DriveBackupStatusSnapshot
import com.example.core.security.LicenseVerificationState
import com.example.core.security.OwnerCredentialType
import com.example.core.security.OwnerSecurityService
import com.example.core.security.ShopSettings
import com.example.core.security.UserRole
import com.example.core.update.AppUpdateUiState
import com.example.data.local.AuditLogEntity
import com.example.data.local.ShopTypeEntity
import com.example.data.local.ShopUserEntity
import com.example.ui.components.AppUpdatesSettingsCard
import com.example.ui.components.BiometricSecurityCard
import com.example.ui.components.GoogleDriveAutoBackupCard
import com.example.ui.components.RestoreConfirmationDialog
import com.example.ui.theme.JetBrainsMono
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBackupSecurityScreen(
    settings: ShopSettings,
    currentLanguage: AppLanguage,
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    currentRole: UserRole,
    activeCashierName: String,
    isOwnerPasswordSet: Boolean,
    ownerCredentialType: OwnerCredentialType = OwnerCredentialType.PASSWORD,
    isAppLaunchLockEnabled: Boolean = false,
    securityService: OwnerSecurityService,
    shopUsers: List<ShopUserEntity>,
    shopTypes: List<ShopTypeEntity> = emptyList(),
    userEmail: String = "",
    pendingProfileCloudSync: Boolean = false,
    cloudSyncError: String? = null,
    onRetryCloudSync: () -> Unit = {},
    auditLogs: List<AuditLogEntity>,
    localBackups: List<File>,
    pendingRestore: BackupInspection?,
    licenseState: LicenseVerificationState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onSaveShopSettings: (ShopSettings) -> Unit,
    onSaveShopUser: (ShopUserEntity) -> Unit,
    onSelectActiveCashier: (String) -> Unit,
    onSignOut: () -> Unit = {},
    onSetOwnerPassword: suspend (String) -> Result<Unit>,
    onSetOwnerPin: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onToggleAppLaunchLock: (Boolean) -> Unit = {},
    onSwitchToCashier: () -> Unit,
    onRequestOwnerUnlock: () -> Unit,
    onCreateBackup: (String) -> Unit,
    onExportBackupUri: (String, android.net.Uri) -> Unit,
    onShareBackupFile: (File) -> Unit,
    onInspectBackupFile: (String, File) -> Unit,
    onInspectBackupUri: (String, android.net.Uri) -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onVerifyOfflineToken: (String) -> Unit,
    onActivateOnline: (String, String) -> Unit,
    onRenewOnline: (String, String) -> Unit,
    onClearLicense: () -> Unit,
    onBack: () -> Unit,
    driveBackupStatus: DriveBackupStatusSnapshot = DriveBackupStatusSnapshot(),
    isDriveBusy: Boolean = false,
    onRequestEnableDriveAutoBackup: () -> Unit = {},
    onBackUpToDriveNow: () -> Unit = {},
    onDisableDriveAutoBackup: () -> Unit = {},
    onOpenDriveRestore: () -> Unit = {},
    renderRestoreDialog: Boolean = true,
    appUpdateState: AppUpdateUiState = AppUpdateUiState(),
    onCheckForUpdates: () -> Unit = {},
    onStartAppUpdate: () -> Unit = {},
    biometricState: BiometricSecurityUiState = BiometricSecurityUiState(),
    onToggleBiometricEnabled: (Boolean) -> Unit = {},
    onToggleBiometricRequireReopen: (Boolean) -> Unit = {},
    onSelectBiometricTimeout: (BiometricAutoLockTimeout) -> Unit = {},
    onToggleBiometricSensitiveOps: (Boolean) -> Unit = {},
    onToggleBiometricWeakFallback: (Boolean) -> Unit = {},
    onOpenDeviceBiometricSettings: () -> Unit = {},
    syncStatusSummary: com.example.core.sync.SyncStatusSummary = com.example.core.sync.SyncStatusSummary(),
    onOpenSyncStatus: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var credentialMode by remember(ownerCredentialType) { mutableStateOf(ownerCredentialType) }
    var newPassword by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var pwdFeedback by remember { mutableStateOf<String?>(null) }
    var isSavingCred by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf("") }
    var restorePassphrase by remember { mutableStateOf("") }
    var serverUrlInput by remember(licenseState.serverUrl) { mutableStateOf(licenseState.serverUrl) }
    var activationKeyInput by remember { mutableStateOf("") }
    var offlineTokenInput by remember { mutableStateOf("") }

    val strength = remember(newPassword) { securityService.validatePasswordStrength(newPassword) }
    val pinValid = remember(newPin) { securityService.validatePinFormat(newPin) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && backupPassphrase.length >= 6) {
            onExportBackupUri(backupPassphrase, uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && restorePassphrase.isNotBlank()) {
            onInspectBackupUri(restorePassphrase, uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.backupAndSecurity) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.themeTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = themeMode == AppThemeMode.LIGHT,
                                onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
                                label = { Text(strings.themeLight) },
                                modifier = Modifier.testTag("theme_light_chip")
                            )
                            FilterChip(
                                selected = themeMode == AppThemeMode.DARK,
                                onClick = { onSelectThemeMode(AppThemeMode.DARK) },
                                label = { Text(strings.themeDark) },
                                modifier = Modifier.testTag("theme_dark_chip")
                            )
                            FilterChip(
                                selected = themeMode == AppThemeMode.SYSTEM,
                                onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) },
                                label = { Text(strings.themeSystem) },
                                modifier = Modifier.testTag("theme_system_chip")
                            )
                        }
                    }
                }
            }

            if (userEmail.isNotBlank()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(strings.googleAccountLabel, style = MaterialTheme.typography.titleSmall)
                                        Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.testTag("settings_sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.signOutLabel)
                                }
                            }
                            if (pendingProfileCloudSync || !cloudSyncError.isNullOrBlank()) {
                                Surface(
                                    color = if (!cloudSyncError.isNullOrBlank()) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = if (!cloudSyncError.isNullOrBlank()) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = cloudSyncError ?: strings.cloudSyncPendingLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (!cloudSyncError.isNullOrBlank()) {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                }
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = onRetryCloudSync,
                                            modifier = Modifier.testTag("retry_cloud_sync_button")
                                        ) {
                                            Text(strings.cloudSyncRetryButton)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                AppUpdatesSettingsCard(
                    state = appUpdateState,
                    onCheckForUpdates = onCheckForUpdates,
                    onUpdateNow = onStartAppUpdate
                )
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Cloud Sync Queue",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Pending: ${syncStatusSummary.pendingCount} • Synced: ${syncStatusSummary.syncedCount} • Failed: ${syncStatusSummary.failedCount + syncStatusSummary.needsAuthCount} • Conflicts: ${syncStatusSummary.conflictCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onOpenSyncStatus,
                            modifier = Modifier.fillMaxWidth().testTag("open_sync_status_button")
                        ) {
                            Text("View Sync Status & Retry Failed")
                        }
                    }
                }
            }

            item {
                ShopProfileSettingsCard(
                    settings = settings,
                    currentLanguage = currentLanguage,
                    shopTypes = shopTypes,
                    onSelectLanguage = onSelectLanguage,
                    onSaveShopSettings = onSaveShopSettings
                )
            }

            item {
                StaffAndCashiersCard(
                    shopUsers = shopUsers,
                    activeCashierName = activeCashierName,
                    onSaveShopUser = onSaveShopUser,
                    onSelectActiveCashier = onSelectActiveCashier
                )
            }

            item {
                BiometricSecurityCard(
                    state = biometricState,
                    language = currentLanguage,
                    onToggleEnabled = onToggleBiometricEnabled,
                    onToggleRequireOnReopen = onToggleBiometricRequireReopen,
                    onSelectAutoLockTimeout = onSelectBiometricTimeout,
                    onToggleRequireSensitiveOps = onToggleBiometricSensitiveOps,
                    onToggleAllowWeakFallback = onToggleBiometricWeakFallback,
                    onOpenDeviceSettings = onOpenDeviceBiometricSettings
                )
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.securityTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${strings.switchRole}: ${if (currentRole == UserRole.OWNER) strings.roleOwner else strings.roleCashier}")
                            if (isOwnerPasswordSet) {
                                if (currentRole == UserRole.OWNER) {
                                    OutlinedButton(
                                        onClick = onSwitchToCashier,
                                        modifier = Modifier.testTag("switch_to_cashier_button")
                                    ) {
                                        Text(strings.roleCashier)
                                    }
                                } else {
                                    Button(onClick = onRequestOwnerUnlock) {
                                        Text(strings.unlock)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.appLaunchLockLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = isAppLaunchLockEnabled,
                                onCheckedChange = onToggleAppLaunchLock,
                                enabled = isOwnerPasswordSet,
                                modifier = Modifier.testTag("app_launch_lock_switch")
                            )
                        }

                        HorizontalDivider()

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = credentialMode == OwnerCredentialType.PIN,
                                onClick = {
                                    credentialMode = OwnerCredentialType.PIN
                                    pwdFeedback = null
                                },
                                label = { Text(strings.pinModeLabel) },
                                modifier = Modifier.testTag("cred_mode_pin")
                            )
                            FilterChip(
                                selected = credentialMode == OwnerCredentialType.PASSWORD,
                                onClick = {
                                    credentialMode = OwnerCredentialType.PASSWORD
                                    pwdFeedback = null
                                },
                                label = { Text(strings.passwordModeLabel) },
                                modifier = Modifier.testTag("cred_mode_password")
                            )
                        }

                        if (credentialMode == OwnerCredentialType.PIN) {
                            Text(strings.setOwnerPin, style = MaterialTheme.typography.labelLarge)
                            OutlinedTextField(
                                value = newPin,
                                onValueChange = { next ->
                                    newPin = next.filter { it.isDigit() }.take(8)
                                    pwdFeedback = null
                                },
                                label = { Text(strings.enterOwnerPin) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("new_owner_pin_input")
                            )
                            Text(
                                text = strings.pinStrengthHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            pwdFeedback?.let {
                                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        isSavingCred = true
                                        val res = onSetOwnerPin(newPin)
                                        isSavingCred = false
                                        pwdFeedback = if (res.isSuccess) {
                                            newPin = ""
                                            strings.ownerPinSavedMsg
                                        } else {
                                            res.exceptionOrNull()?.message
                                        }
                                    }
                                },
                                enabled = pinValid && !isSavingCred,
                                modifier = Modifier.testTag("save_owner_pin_button")
                            ) {
                                if (isSavingCred) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text(strings.save)
                                }
                            }
                        } else {
                            Text(strings.setOwnerPassword, style = MaterialTheme.typography.labelLarge)
                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = {
                                    newPassword = it
                                    pwdFeedback = null
                                },
                                label = { Text(strings.enterOwnerPassword) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("new_owner_password_input")
                            )
                            LinearProgressIndicator(
                                progress = { strength.score / 4f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = strings.passwordStrengthHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            pwdFeedback?.let {
                                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        isSavingCred = true
                                        val res = onSetOwnerPassword(newPassword)
                                        isSavingCred = false
                                        pwdFeedback = if (res.isSuccess) {
                                            newPassword = ""
                                            strings.ownerPasswordSavedMsg
                                        } else {
                                            res.exceptionOrNull()?.message
                                        }
                                    }
                                },
                                enabled = strength.isValid && !isSavingCred,
                                modifier = Modifier.testTag("save_owner_password_button")
                            ) {
                                if (isSavingCred) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text(strings.save)
                                }
                            }
                        }
                    }
                }
            }

            item {
                GoogleDriveAutoBackupCard(
                    status = driveBackupStatus,
                    isBusy = isDriveBusy,
                    onTurnOn = onRequestEnableDriveAutoBackup,
                    onBackUpNow = onBackUpToDriveNow,
                    onReconnect = onBackUpToDriveNow,
                    onTurnOff = onDisableDriveAutoBackup,
                    onRestoreFromDrive = onOpenDriveRestore
                )
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.manualBackupSectionTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = backupPassphrase,
                            onValueChange = { backupPassphrase = it },
                            label = { Text(strings.backupPassphrase) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("backup_passphrase_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onCreateBackup(backupPassphrase) },
                                enabled = backupPassphrase.length >= 6,
                                modifier = Modifier.weight(1f).testTag("create_backup_button")
                            ) {
                                Text(strings.createBackup)
                            }
                            OutlinedButton(
                                onClick = {
                                    exportLauncher.launch("minishop_${System.currentTimeMillis()}.msbak")
                                },
                                enabled = backupPassphrase.length >= 6,
                                modifier = Modifier.weight(1f).testTag("export_backup_saf_button")
                            ) {
                                Text(strings.exportBackupFile)
                            }
                        }

                        HorizontalDivider()

                        Text(strings.restoreBackup, style = MaterialTheme.typography.labelLarge)
                        OutlinedTextField(
                            value = restorePassphrase,
                            onValueChange = { restorePassphrase = it },
                            label = { Text(strings.backupPassphrase) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("restore_passphrase_input")
                        )
                        OutlinedButton(
                            onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                            enabled = restorePassphrase.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().testTag("pick_backup_saf_button")
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.pickBackupFile)
                        }

                        localBackups.forEach { file ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name, style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        "${file.length()} bytes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(onClick = { onShareBackupFile(file) }) {
                                        Icon(Icons.Default.Share, contentDescription = strings.shareBackup)
                                    }
                                    OutlinedButton(
                                        onClick = { onInspectBackupFile(restorePassphrase, file) },
                                        enabled = restorePassphrase.isNotBlank()
                                    ) {
                                        Text(strings.restoreBackup)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                AuditLogsCard(auditLogs = auditLogs)
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.licenseTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "${strings.deviceIdLabel}: ${licenseState.deviceId}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono)
                        )
                        Text(
                            text = "${strings.statusPrefix}: ${licenseState.status.name} — ${licenseState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        licenseState.payload?.let { p ->
                            val expStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(p.expiresAtEpochMs))
                            Text(
                                "${strings.planLabel}: ${p.plan} • ${strings.expiresLabel}: $expStr (${licenseState.daysRemaining}${strings.daysShort})",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        OutlinedTextField(
                            value = offlineTokenInput,
                            onValueChange = { offlineTokenInput = it },
                            label = { Text(strings.signedTokenLabel) },
                            modifier = Modifier.fillMaxWidth().testTag("license_token_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onVerifyOfflineToken(offlineTokenInput) },
                                enabled = offlineTokenInput.isNotBlank(),
                                modifier = Modifier.weight(1f).testTag("verify_offline_token_button")
                            ) {
                                Text(strings.verifyOfflineToken)
                            }
                            if (licenseState.payload != null) {
                                OutlinedButton(onClick = onClearLicense) {
                                    Text(strings.delete)
                                }
                            }
                        }

                        HorizontalDivider()

                        OutlinedTextField(
                            value = serverUrlInput,
                            onValueChange = { serverUrlInput = it },
                            label = { Text(strings.serverUrlLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = activationKeyInput,
                            onValueChange = { activationKeyInput = it },
                            label = { Text(strings.activationKeyLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onActivateOnline(serverUrlInput, activationKeyInput) },
                                enabled = serverUrlInput.isNotBlank() && activationKeyInput.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.activateOnline)
                            }
                            OutlinedButton(
                                onClick = { onRenewOnline(serverUrlInput, activationKeyInput) },
                                enabled = serverUrlInput.isNotBlank() && activationKeyInput.isNotBlank(),
                                modifier = Modifier.weight(1f).testTag("renew_license_button")
                            ) {
                                Text(strings.renewLicense)
                            }
                        }
                    }
                }
            }
        }
    }

    if (renderRestoreDialog) {
        pendingRestore?.let { inspection ->
            RestoreConfirmationDialog(
                inspection = inspection,
                onConfirm = onConfirmRestore,
                onCancel = onCancelRestore
            )
        }
    }
}
