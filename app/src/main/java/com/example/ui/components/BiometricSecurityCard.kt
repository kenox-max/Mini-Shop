package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.security.BiometricAuthStrength
import com.example.core.security.BiometricAutoLockTimeout
import com.example.core.security.BiometricAvailability
import com.example.core.security.BiometricSecurityUiState
import com.example.core.security.BiometricStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BiometricSecurityCard(
    state: BiometricSecurityUiState,
    language: AppLanguage,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleRequireOnReopen: (Boolean) -> Unit,
    onSelectAutoLockTimeout: (BiometricAutoLockTimeout) -> Unit,
    onToggleRequireSensitiveOps: (Boolean) -> Unit,
    onToggleAllowWeakFallback: (Boolean) -> Unit,
    onOpenDeviceSettings: () -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false
) {
    val s = BiometricStrings.get(language)
    val avail = state.availability
    val cfg = state.config
    val canEnable = when (avail) {
        BiometricAvailability.READY_STRONG -> true
        BiometricAvailability.READY_WEAK_ONLY -> cfg.allowWeakFallback || cfg.enabled
        else -> false
    }

    val statusText = when {
        cfg.enabled && cfg.strength == BiometricAuthStrength.STRONG -> s.statusActiveStrong
        cfg.enabled && cfg.strength == BiometricAuthStrength.WEAK_FALLBACK -> s.statusActiveWeak
        avail == BiometricAvailability.READY_STRONG -> s.statusReadyStrong
        avail == BiometricAvailability.READY_WEAK_ONLY -> s.statusReadyWeakOnly
        avail == BiometricAvailability.NONE_ENROLLED -> s.statusNoneEnrolled
        avail == BiometricAvailability.HARDWARE_UNAVAILABLE -> s.statusUnavailable
        avail == BiometricAvailability.SECURITY_UPDATE_REQUIRED -> s.statusSecurityUpdate
        else -> s.statusUnsupported
    }

    val statusContainerColor = when {
        cfg.enabled && cfg.strength == BiometricAuthStrength.STRONG -> MaterialTheme.colorScheme.primaryContainer
        cfg.enabled -> MaterialTheme.colorScheme.secondaryContainer
        avail == BiometricAvailability.NONE_ENROLLED ||
            avail == BiometricAvailability.SECURITY_UPDATE_REQUIRED -> MaterialTheme.colorScheme.tertiaryContainer
        avail.isReady -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val statusContentColor = when {
        cfg.enabled && cfg.strength == BiometricAuthStrength.STRONG -> MaterialTheme.colorScheme.onPrimaryContainer
        cfg.enabled -> MaterialTheme.colorScheme.onSecondaryContainer
        avail == BiometricAvailability.NONE_ENROLLED ||
            avail == BiometricAvailability.SECURITY_UPDATE_REQUIRED -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val contentBlock: @Composable () -> Unit = {
        Column(
            modifier = if (embedded) Modifier.fillMaxWidth() else Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = s.sectionTitle,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.sectionTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = s.sectionSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.accountEmail.isNotBlank()) {
                Text(
                    text = state.accountEmail,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            Surface(
                color = statusContainerColor,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (cfg.enabled) Icons.Default.VerifiedUser else Icons.Default.Info,
                        contentDescription = null,
                        tint = statusContentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusContentColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            state.keyInvalidatedNotice?.let { notice ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (avail == BiometricAvailability.NONE_ENROLLED) {
                OutlinedButton(
                    onClick = onOpenDeviceSettings,
                    modifier = Modifier.testTag("biometric_open_device_settings")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.openDeviceSettings)
                }
            }

            if (avail == BiometricAvailability.READY_WEAK_ONLY) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(
                            value = cfg.allowWeakFallback,
                            role = Role.Switch,
                            onValueChange = onToggleAllowWeakFallback
                        )
                        .testTag("biometric_weak_fallback_switch"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(s.allowWeakFallbackLabel, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = s.allowWeakFallbackHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = cfg.allowWeakFallback,
                        onCheckedChange = null
                    )
                }
            }

            HorizontalDivider()

            val enableSwitchInteractive = (canEnable || cfg.enabled) && state.accountUid.isNotBlank()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = cfg.enabled,
                        enabled = enableSwitchInteractive,
                        role = Role.Switch,
                        onValueChange = onToggleEnabled
                    )
                    .testTag("biometric_enable_switch"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(s.enableToggleLabel, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = s.enableToggleSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = cfg.enabled,
                    onCheckedChange = null,
                    enabled = enableSwitchInteractive
                )
            }

            if (!cfg.enabled && enableSwitchInteractive) {
                Button(
                    onClick = { onToggleEnabled(true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("biometric_activate_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(s.enrollDialogEnable)
                }
            }

            if (cfg.enabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(
                            value = cfg.requireOnReopen,
                            role = Role.Switch,
                            onValueChange = onToggleRequireOnReopen
                        )
                        .testTag("biometric_reopen_switch"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(s.requireOnReopenLabel, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = s.requireOnReopenSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = cfg.requireOnReopen,
                        onCheckedChange = null
                    )
                }

                if (cfg.requireOnReopen) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = s.autoLockLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BiometricAutoLockTimeout.entries.forEach { timeout ->
                                FilterChip(
                                    selected = cfg.autoLockTimeout == timeout,
                                    onClick = { onSelectAutoLockTimeout(timeout) },
                                    label = { Text(BiometricStrings.timeoutLabel(timeout, language)) },
                                    modifier = Modifier.testTag("biometric_timeout_${timeout.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                if (!state.isEmployee) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = cfg.requireForSensitiveOps,
                                role = Role.Switch,
                                onValueChange = onToggleRequireSensitiveOps
                            )
                            .testTag("biometric_sensitive_ops_switch"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(s.requireSensitiveOpsLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = s.requireSensitiveOpsSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = cfg.requireForSensitiveOps,
                            onCheckedChange = null
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                text = s.accountBoundNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (embedded) {
        Column(modifier = modifier.fillMaxWidth().testTag("biometric_security_card")) {
            contentBlock()
        }
    } else {
        Card(modifier = modifier.fillMaxWidth().testTag("biometric_security_card")) {
            contentBlock()
        }
    }
}

@Composable
fun BiometricEnrollmentDialog(
    language: AppLanguage,
    accountEmail: String,
    isWeakOnly: Boolean,
    onEnable: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = BiometricStrings.get(language)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Fingerprint,
                contentDescription = s.enrollDialogTitle,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = { Text(s.enrollDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.enrollDialogBody, style = MaterialTheme.typography.bodyMedium)
                if (accountEmail.isNotBlank()) {
                    Text(
                        text = accountEmail,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (isWeakOnly) {
                    Text(
                        text = s.allowWeakFallbackHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onEnable,
                modifier = Modifier.testTag("biometric_enroll_dialog_confirm")
            ) {
                Text(s.enrollDialogEnable)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("biometric_enroll_dialog_dismiss")
            ) {
                Text(s.enrollDialogLater)
            }
        }
    )
}
