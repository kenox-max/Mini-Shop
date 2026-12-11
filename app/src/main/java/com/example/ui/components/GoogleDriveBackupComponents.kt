package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.backup.BackupInspection
import com.example.core.backup.DriveBackupFileMeta
import com.example.core.i18n.LocalAppStrings
import com.example.core.security.DriveBackupStatusSnapshot
import com.example.core.security.DriveBackupSyncStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoogleDriveAutoBackupCard(
    status: DriveBackupStatusSnapshot,
    isBusy: Boolean,
    onTurnOn: () -> Unit,
    onBackUpNow: () -> Unit,
    onReconnect: () -> Unit,
    onTurnOff: () -> Unit,
    onRestoreFromDrive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val (badgeText, badgeContainer, badgeContent, iconVector) = when {
        !status.enabled -> Quad(
            strings.driveNotConnectedTitle,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Default.CloudOff
        )
        status.syncStatus == DriveBackupSyncStatus.NEEDS_PERMISSION -> Quad(
            strings.driveNeedsPermissionTitle,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Default.Warning
        )
        isBusy || status.syncStatus == DriveBackupSyncStatus.BACKING_UP -> Quad(
            strings.driveBackingUpLabel,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Default.CloudSync
        )
        else -> Quad(
            strings.driveProtectedTitle,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Default.CloudDone
        )
    }

    Card(
        modifier = modifier.fillMaxWidth().testTag("drive_auto_backup_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = if (status.enabled && status.syncStatus != DriveBackupSyncStatus.NEEDS_PERMISSION) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Column {
                        Text(
                            text = strings.driveBackupTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.driveBackupFreeTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(color = badgeContainer, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeContent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!status.enabled) {
                Text(
                    text = strings.driveBackupBenefitDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onTurnOn,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("drive_turn_on_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(strings.driveTurnOnButton)
                }
                OutlinedButton(
                    onClick = onRestoreFromDrive,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("drive_restore_button")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.driveRestoreFromCloudButton)
                }
            } else {
                if (status.accountEmail.isNotBlank()) {
                    Text(
                        text = status.accountEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (status.lastBackupMs > 0L) {
                    val savedAt = dateFmt.format(Date(status.lastBackupMs))
                    val kb = (status.lastSizeBytes / 1024L).coerceAtLeast(1L)
                    Text(
                        text = "${strings.driveLastSavedPrefix}: $savedAt • ${status.lastRecordCount} ${strings.driveRecordsWord} (${kb} KB)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("drive_last_saved_text")
                    )
                } else if (status.syncStatus == DriveBackupSyncStatus.OFFLINE_PENDING) {
                    Text(
                        text = strings.driveWaitingNetworkLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (status.syncStatus == DriveBackupSyncStatus.OFFLINE_PENDING && status.lastBackupMs > 0L) {
                    Text(
                        text = strings.driveWaitingNetworkLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (status.lastError.isNotBlank() && status.syncStatus == DriveBackupSyncStatus.ERROR) {
                    Text(
                        text = status.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (status.syncStatus == DriveBackupSyncStatus.NEEDS_PERMISSION) {
                    Button(
                        onClick = onReconnect,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("drive_reconnect_button")
                    ) {
                        Text(strings.driveReconnectButton)
                    }
                } else {
                    Button(
                        onClick = onBackUpNow,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("drive_backup_now_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.driveBackingUpLabel)
                        } else {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.driveBackUpNowButton)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRestoreFromDrive,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).testTag("drive_restore_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.driveRestoreFromCloudButton,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onTurnOff,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("drive_turn_off_button")
                    ) {
                        Text(strings.driveTurnOffButton)
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardDriveBackupBanner(
    status: DriveBackupStatusSnapshot,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isPermissionIssue = status.enabled && status.syncStatus == DriveBackupSyncStatus.NEEDS_PERMISSION
    val containerColor = if (isPermissionIssue) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    }
    val contentColor = if (isPermissionIssue) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val accentColor = if (isPermissionIssue) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }

    Card(
        onClick = onActionClick,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.24f)),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = modifier.fillMaxWidth().testTag("dashboard_drive_backup_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPermissionIssue) Icons.Default.Warning else Icons.Default.Shield,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isPermissionIssue) strings.driveNeedsPermissionTitle else strings.driveDashboardProtectTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isPermissionIssue) strings.driveReconnectButton else strings.driveDashboardProtectSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = if (isPermissionIssue) {
                            MaterialTheme.colorScheme.onError
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .testTag("dashboard_drive_backup_cta")
                ) {
                    Icon(
                        imageVector = if (isPermissionIssue) Icons.Default.Warning else Icons.Default.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPermissionIssue) strings.driveReconnectButton else strings.driveTurnOnButton,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun EnableDriveBackupPasswordDialog(
    isBusy: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val tooShort = password.isNotEmpty() && password.length < 6
    val mismatch = confirmPassword.isNotEmpty() && password != confirmPassword
    val canSubmit = password.length >= 6 && password == confirmPassword && !isBusy

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(strings.driveSetPasswordTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.driveSetPasswordHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(strings.backupPassphrase) },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) strings.hidePasswordDesc else strings.showPasswordDesc
                            )
                        }
                    },
                    isError = tooShort,
                    supportingText = if (tooShort) {
                        { Text(strings.drivePasswordMinLengthError) }
                    } else null,
                    modifier = Modifier.fillMaxWidth().testTag("drive_setup_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text(strings.driveConfirmPasswordLabel) },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = mismatch,
                    supportingText = if (mismatch) {
                        { Text(strings.drivePasswordsMismatchError) }
                    } else null,
                    modifier = Modifier.fillMaxWidth().testTag("drive_setup_confirm_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = canSubmit,
                modifier = Modifier.testTag("drive_setup_save_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(strings.driveSaveAndBackUpButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun DriveRestoreDialog(
    backups: List<DriveBackupFileMeta>,
    isBusy: Boolean,
    errorMessage: String?,
    onUnlockAndRestore: (DriveBackupFileMeta, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    var selectedFileId by remember(backups) { mutableStateOf(backups.firstOrNull()?.id.orEmpty()) }
    var passphrase by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val selectedMeta = backups.firstOrNull { it.id == selectedFileId } ?: backups.firstOrNull()

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(strings.driveRestoreFromCloudButton) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isBusy && backups.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(strings.driveCheckingBackupsLabel, style = MaterialTheme.typography.bodyMedium)
                    }
                } else if (backups.isEmpty()) {
                    Text(
                        text = strings.driveNoBackupsFoundLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    backups.take(3).forEach { file ->
                        val dateStr = if (file.modifiedTimeMs > 0L) dateFmt.format(Date(file.modifiedTimeMs)) else file.name
                        val kb = (file.sizeBytes / 1024L).coerceAtLeast(1L)
                        val title = file.shopName.ifBlank { strings.appName }
                        val subtitle = buildString {
                            append(dateStr)
                            if (file.recordCount > 0) {
                                append(" • ${file.recordCount} ${strings.driveRecordsWord}")
                            }
                            append(" • ${kb} KB")
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedFileId = file.id }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedMeta?.id == file.id,
                                onClick = { selectedFileId = file.id }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = strings.driveEnterBackupPasswordHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(strings.backupPassphrase) },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPassword) strings.hidePasswordDesc else strings.showPasswordDesc
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("drive_restore_password_input")
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            if (selectedMeta != null) {
                Button(
                    onClick = { onUnlockAndRestore(selectedMeta, passphrase) },
                    enabled = passphrase.isNotBlank() && !isBusy,
                    modifier = Modifier.testTag("drive_restore_unlock_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(strings.driveUnlockAndRestoreButton)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun FreshInstallDriveBackupDialog(
    latestBackup: DriveBackupFileMeta,
    onRestoreNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val dateStr = if (latestBackup.modifiedTimeMs > 0L) dateFmt.format(Date(latestBackup.modifiedTimeMs)) else latestBackup.name
    val shopLabel = latestBackup.shopName.ifBlank { strings.appName }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Default.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        title = { Text(strings.driveFoundBackupTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.driveFoundBackupSubtitle, style = MaterialTheme.typography.bodyMedium)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = shopLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = buildString {
                                append(dateStr)
                                if (latestBackup.recordCount > 0) {
                                    append(" • ${latestBackup.recordCount} ${strings.driveRecordsWord}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onRestoreNow,
                modifier = Modifier.testTag("fresh_install_restore_button")
            ) {
                Text(strings.driveRestoreFromCloudButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun RestoreConfirmationDialog(
    inspection: BackupInspection,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val strings = LocalAppStrings.current
    var confirmed by remember { mutableStateOf(false) }
    val exportedStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        .format(Date(inspection.payload.exportedAtEpochMs))

    Dialog(onDismissRequest = onCancel) {
        Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(strings.restoreWarningTitle, style = MaterialTheme.typography.titleLarge)
                }
                Text(strings.restoreWarningBody, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${strings.archiveLabel}: ${inspection.payload.shopName} ($exportedStr)\n" +
                        "${strings.productsTitle}: ${inspection.payload.products.size} • " +
                        "${strings.completedSales}: ${inspection.payload.sales.size} • " +
                        "${strings.stockMovements}: ${inspection.payload.stockMovements.size}",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = confirmed,
                        onCheckedChange = { confirmed = it },
                        modifier = Modifier.testTag("confirm_restore_checkbox")
                    )
                    Text(strings.restoreConfirmCheck, style = MaterialTheme.typography.bodyMedium)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onCancel) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirm,
                        enabled = confirmed,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("confirm_restore_button")
                    ) {
                        Text(strings.restoreAction)
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
