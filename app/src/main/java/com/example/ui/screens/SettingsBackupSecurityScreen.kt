package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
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
import java.io.File
import kotlinx.coroutines.launch

private enum class SettingsSection(val title: String) {
    HOME(""),
    ACCOUNT("Account"),
    PROFILE("Profile"),
    SECURITY_PRIVACY("Security & Privacy"),
    BACKUP_SYNC("Backup & Sync")
}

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
    onOpenSyncStatus: () -> Unit = {},
    isCloudEmployee: Boolean = false,
    employeeName: String = "",
    employeeRoleName: String = "",
    isEmployeeOnWork: Boolean = false,
    employeeWorkStartedAtMs: Long = 0L,
    onToggleEmployeeWorkStatus: (Boolean) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var activeSection by remember { mutableStateOf(SettingsSection.HOME) }
    var credentialMode by remember(ownerCredentialType) { mutableStateOf(ownerCredentialType) }
    var newPassword by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var pwdFeedback by remember { mutableStateOf<String?>(null) }
    var isSavingCred by remember { mutableStateOf(false) }

    val strength = remember(newPassword) { securityService.validatePasswordStrength(newPassword) }
    val pinValid = remember(newPin) { securityService.validatePinFormat(newPin) }

    BackHandler(enabled = activeSection != SettingsSection.HOME) {
        activeSection = SettingsSection.HOME
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (activeSection == SettingsSection.HOME) {
                            if (isCloudEmployee) "Settings & Security" else strings.backupAndSecurity
                        } else activeSection.title
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (activeSection != SettingsSection.HOME) activeSection = SettingsSection.HOME
                            else onBack()
                        },
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                    }
                }
            )
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = activeSection,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            transitionSpec = {
                val forward = targetState != SettingsSection.HOME
                (fadeIn(tween(200)) +
                    slideInHorizontally(tween(220)) { full -> if (forward) full / 4 else -full / 4 }) togetherWith
                    (fadeOut(tween(150)) +
                        slideOutHorizontally(tween(180)) { full -> if (forward) -full / 5 else full / 5 })
            },
            label = "settings_section_transition"
        ) { section ->
            when (section) {
                SettingsSection.HOME -> {
                    val accountSubtitle = when {
                        isCloudEmployee -> buildString {
                            if (employeeRoleName.isNotBlank()) append(employeeRoleName)
                            if (userEmail.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(userEmail)
                            }
                            if (isEmpty()) append("Employee account & work status")
                        }
                        !cloudSyncError.isNullOrBlank() -> "Sync needs attention • Tap to retry"
                        pendingProfileCloudSync -> "Profile sync pending • App updates"
                        userEmail.isNotBlank() -> userEmail
                        else -> "Google sign-in & app updates"
                    }
                    val profileSubtitle = buildString {
                        append(settings.shopName.ifBlank { "Shop setup" })
                        append(" • ")
                        append(settings.currency.ifBlank { "ETB" })
                        if (shopUsers.isNotEmpty()) {
                            append(" • ${shopUsers.size} staff")
                        }
                    }
                    val securitySubtitle = buildString {
                        if (isCloudEmployee) {
                            append("My lock")
                            append(" • ")
                            append(if (isOwnerPasswordSet) "PIN/Password active" else "Set my PIN or password")
                            if (biometricState.config.enabled) append(" • Fingerprint on")
                        } else {
                            append(if (currentRole == UserRole.OWNER) "Owner mode" else "Cashier mode")
                            append(" • ")
                            append(if (isOwnerPasswordSet) "Lock active" else "Set PIN or password")
                            if (biometricState.config.enabled) append(" • Biometric on")
                        }
                    }
                    val syncSubtitle = buildString {
                        append(if (driveBackupStatus.enabled) "Drive backup on" else "Drive backup off")
                        val attention = syncStatusSummary.failedCount + syncStatusSummary.needsAuthCount + syncStatusSummary.conflictCount
                        if (attention > 0) append(" • $attention sync alert(s)")
                        else if (syncStatusSummary.pendingCount > 0) append(" • ${syncStatusSummary.pendingCount} pending")
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                text = "Choose a section to manage",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        item {
                            SettingsSectionTile(
                                icon = Icons.Default.ManageAccounts,
                                title = "Account",
                                subtitle = accountSubtitle,
                                hasAlert = !isCloudEmployee && (!cloudSyncError.isNullOrBlank() || pendingProfileCloudSync),
                                testTag = "settings_section_account",
                                onClick = { activeSection = SettingsSection.ACCOUNT }
                            )
                        }
                        if (!isCloudEmployee) {
                            item {
                                SettingsSectionTile(
                                    icon = Icons.Default.Storefront,
                                    title = "Profile",
                                    subtitle = profileSubtitle,
                                    testTag = "settings_section_profile",
                                    onClick = { activeSection = SettingsSection.PROFILE }
                                )
                            }
                        }
                        item {
                            SettingsSectionTile(
                                icon = Icons.Default.Security,
                                title = "Security & Privacy",
                                subtitle = securitySubtitle,
                                testTag = "settings_section_security",
                                onClick = { activeSection = SettingsSection.SECURITY_PRIVACY }
                            )
                        }
                        if (!isCloudEmployee) {
                            item {
                                SettingsSectionTile(
                                    icon = Icons.Default.CloudSync,
                                    title = "Backup & Sync",
                                    subtitle = syncSubtitle,
                                    hasAlert = (syncStatusSummary.failedCount + syncStatusSummary.needsAuthCount + syncStatusSummary.conflictCount) > 0,
                                    testTag = "settings_section_backup",
                                    onClick = { activeSection = SettingsSection.BACKUP_SYNC }
                                )
                            }
                        }
                    }
                }

                SettingsSection.ACCOUNT -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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
                                                Text(
                                                    if (isCloudEmployee) employeeName.ifBlank { "Employee Account" } else strings.googleAccountLabel,
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                if (isCloudEmployee && employeeRoleName.isNotBlank()) {
                                                    Text(
                                                        buildString {
                                                            append(employeeRoleName)
                                                            if (settings.shopName.isNotBlank()) append(" • ${settings.shopName}")
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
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
                                    if (!isCloudEmployee && (pendingProfileCloudSync || !cloudSyncError.isNullOrBlank())) {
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

                    if (isCloudEmployee) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth().testTag("employee_work_status_card")) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (isEmployeeOnWork) "On Work" else "Off Work",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isEmployeeOnWork) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Text(
                                            text = if (isEmployeeOnWork && employeeWorkStartedAtMs > 0L) {
                                                val t = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
                                                    .format(java.util.Date(employeeWorkStartedAtMs))
                                                "Shift started at $t — visible to owner"
                                            } else if (isEmployeeOnWork) {
                                                "Active on shift — visible to owner"
                                            } else {
                                                "Toggle on when you start your shift"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = isEmployeeOnWork,
                                        onCheckedChange = onToggleEmployeeWorkStatus,
                                        modifier = Modifier.testTag("employee_on_work_switch")
                                    )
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
                }

                SettingsSection.PROFILE -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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
                }

                SettingsSection.SECURITY_PRIVACY -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth().testTag("owner_and_privacy_card")) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        if (isCloudEmployee) "My Security & Privacy" else "Owner & Privacy",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (!isCloudEmployee) {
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
                                } else {
                                    Text(
                                        text = "Set your own PIN, password, or fingerprint to lock this app on your device. This only protects your employee login and does not affect the owner account.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                                    Text(if (isCloudEmployee) "Set Your PIN" else strings.setOwnerPin, style = MaterialTheme.typography.labelLarge)
                                    OutlinedTextField(
                                        value = newPin,
                                        onValueChange = { next ->
                                            newPin = next.filter { it.isDigit() }.take(8)
                                            pwdFeedback = null
                                        },
                                        label = { Text(if (isCloudEmployee) "Enter your PIN" else strings.enterOwnerPin) },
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
                                                    if (isCloudEmployee) "Your PIN has been saved." else strings.ownerPinSavedMsg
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
                                    Text(if (isCloudEmployee) "Set Your Password" else strings.setOwnerPassword, style = MaterialTheme.typography.labelLarge)
                                    OutlinedTextField(
                                        value = newPassword,
                                        onValueChange = {
                                            newPassword = it
                                            pwdFeedback = null
                                        },
                                        label = { Text(if (isCloudEmployee) "Enter your password" else strings.enterOwnerPassword) },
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
                                                    if (isCloudEmployee) "Your password has been saved." else strings.ownerPasswordSavedMsg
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

                                HorizontalDivider()

                                BiometricSecurityCard(
                                    state = biometricState,
                                    language = currentLanguage,
                                    onToggleEnabled = onToggleBiometricEnabled,
                                    onToggleRequireOnReopen = onToggleBiometricRequireReopen,
                                    onSelectAutoLockTimeout = onSelectBiometricTimeout,
                                    onToggleRequireSensitiveOps = onToggleBiometricSensitiveOps,
                                    onToggleAllowWeakFallback = onToggleBiometricWeakFallback,
                                    onOpenDeviceSettings = onOpenDeviceBiometricSettings,
                                    embedded = true
                                )
                            }
                        }
                    }
                }

                SettingsSection.BACKUP_SYNC -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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
                    // Manual .msbak file backup UI, Security Audit Log UI, and License/Ed25519 UI
                    // are intentionally hidden from Settings to keep the interface clean.
                    // Automated Google Drive backups and Ed25519 release verification remain active internally.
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

@Composable
private fun SettingsSectionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    hasAlert: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = if (hasAlert) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (hasAlert) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasAlert) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
