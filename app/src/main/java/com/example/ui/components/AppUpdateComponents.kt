package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.update.AppUpdateStatus
import com.example.core.update.AppUpdateUiState
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardAppUpdateBanner(
    state: AppUpdateUiState,
    onUpdateNowClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val release = state.availableRelease
    val versionLine = if (release != null) {
        stringResource(
            R.string.app_update_version_format,
            release.displayVersion,
            release.versionCode
        )
    } else {
        stringResource(R.string.app_update_status_available)
    }
    val accentColor = MaterialTheme.colorScheme.primary
    val containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.68f)
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_app_update_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.16f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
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
                        text = if (state.availableRelease?.mandatory == true) {
                            stringResource(R.string.app_update_banner_mandatory_title)
                        } else {
                            stringResource(R.string.app_update_banner_title)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.status == AppUpdateStatus.DOWNLOADING && state.progressPercent != null) {
                            stringResource(R.string.app_update_msg_download_progress, state.progressPercent)
                        } else {
                            versionLine
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = contentColor.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.status != AppUpdateStatus.DOWNLOADING && state.availableRelease?.mandatory != true) {
                    IconButton(
                        onClick = onDismissClick,
                        modifier = Modifier.testTag("dashboard_update_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.app_update_dismiss_desc),
                            tint = contentColor.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (state.status == AppUpdateStatus.DOWNLOADING) {
                val progress = state.progressPercent
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp)
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onUpdateNowClick,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_update_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.app_update_banner_cta),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppUpdatesSettingsCard(
    state: AppUpdateUiState,
    onCheckForUpdates: () -> Unit,
    onUpdateNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val statusLabel = when (state.status) {
        AppUpdateStatus.IDLE -> stringResource(R.string.app_update_status_idle)
        AppUpdateStatus.CHECKING -> stringResource(R.string.app_update_checking)
        AppUpdateStatus.UP_TO_DATE -> stringResource(R.string.app_update_status_up_to_date)
        AppUpdateStatus.UPDATE_AVAILABLE -> stringResource(R.string.app_update_status_available)
        AppUpdateStatus.SIGN_IN_REQUIRED -> stringResource(R.string.app_update_status_sign_in_required)
        AppUpdateStatus.DOWNLOADING -> stringResource(R.string.app_update_status_downloading)
        AppUpdateStatus.DOWNLOADED -> stringResource(R.string.app_update_status_downloaded)
        AppUpdateStatus.REDIRECTED_TO_PLAY -> stringResource(R.string.app_update_msg_redirected)
        AppUpdateStatus.CANCELED -> stringResource(R.string.app_update_status_canceled)
        AppUpdateStatus.OFFLINE -> stringResource(R.string.app_update_status_offline)
        AppUpdateStatus.FAILED -> stringResource(R.string.app_update_status_failed)
    }

    val (badgeContainer, badgeContent, headerIcon) = when (state.status) {
        AppUpdateStatus.UP_TO_DATE -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Default.CheckCircle
        )
        AppUpdateStatus.UPDATE_AVAILABLE,
        AppUpdateStatus.DOWNLOADING,
        AppUpdateStatus.DOWNLOADED -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Default.SystemUpdate
        )
        AppUpdateStatus.OFFLINE -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Default.CloudOff
        )
        AppUpdateStatus.FAILED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Default.ErrorOutline
        )
        else -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Default.SystemUpdate
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_app_updates_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.app_update_settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(color = badgeContainer, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeContent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.app_update_current_version_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        R.string.app_update_version_format,
                        state.currentVersionName,
                        state.currentVersionCode
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("settings_installed_version_text")
                )
            }

            state.availableRelease?.let { release ->
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.app_update_latest_version_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.app_update_version_format,
                            release.displayVersion,
                            release.versionCode
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("settings_latest_version_text")
                    )
                }
                if (release.releaseNotes.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_update_release_notes_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (state.status == AppUpdateStatus.DOWNLOADING) {
                val progress = state.progressPercent
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = stringResource(R.string.app_update_msg_download_progress, progress),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            val detailMessage = state.statusMessage ?: when (state.status) {
                AppUpdateStatus.UP_TO_DATE -> stringResource(R.string.app_update_msg_up_to_date)
                AppUpdateStatus.OFFLINE -> stringResource(R.string.app_update_msg_offline)
                AppUpdateStatus.SIGN_IN_REQUIRED -> stringResource(R.string.app_update_msg_sign_in_prompt)
                AppUpdateStatus.DOWNLOADED -> stringResource(R.string.app_update_msg_downloaded)
                AppUpdateStatus.REDIRECTED_TO_PLAY -> stringResource(R.string.app_update_msg_redirected)
                AppUpdateStatus.CANCELED -> stringResource(R.string.app_update_msg_canceled)
                else -> null
            }
            if (!detailMessage.isNullOrBlank()) {
                Text(
                    text = detailMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.status == AppUpdateStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("settings_update_status_message")
                )
            }

            if (state.lastCheckedAtMs > 0L) {
                Text(
                    text = stringResource(
                        R.string.app_update_last_checked_format,
                        dateFormat.format(Date(state.lastCheckedAtMs))
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.availableRelease != null && state.status != AppUpdateStatus.UP_TO_DATE) {
                Button(
                    onClick = onUpdateNow,
                    enabled = !state.isChecking && !state.isUpdating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_update_now_button")
                ) {
                    if (state.isUpdating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.app_update_status_downloading))
                    } else {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.app_update_banner_cta))
                    }
                }
            }

            OutlinedButton(
                onClick = onCheckForUpdates,
                enabled = !state.isChecking && !state.isUpdating && state.isSdkAvailable,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_check_updates_button")
            ) {
                if (state.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.app_update_checking))
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (state.status == AppUpdateStatus.SIGN_IN_REQUIRED) {
                            stringResource(R.string.app_update_sign_in_cta)
                        } else {
                            stringResource(R.string.app_update_check_button)
                        }
                    )
                }
            }

            Text(
                text = stringResource(R.string.app_update_install_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
