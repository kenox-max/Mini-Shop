package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.sync.SyncStatusSummary
import com.example.data.local.SyncOperationEntity
import com.example.data.local.SyncStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SyncFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    FAILED("Failed"),
    CONFLICTS("Conflicts"),
    SYNCED("Synced")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncStatusScreen(
    summary: SyncStatusSummary,
    operations: List<SyncOperationEntity>,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onRetryAllFailed: () -> Unit,
    onRetryOperation: (Long) -> Unit,
    onKeepLocalConflict: (Long) -> Unit,
    onAcceptServerConflict: (Long) -> Unit,
    onClearSynced: () -> Unit,
    onBack: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(SyncFilter.ALL) }
    val filtered = remember(operations, selectedFilter) {
        when (selectedFilter) {
            SyncFilter.ALL -> operations
            SyncFilter.PENDING -> operations.filter { it.status == SyncStatus.PENDING || it.status == SyncStatus.IN_PROGRESS }
            SyncFilter.FAILED -> operations.filter { it.status == SyncStatus.FAILED || it.status == SyncStatus.NEEDS_AUTH }
            SyncFilter.CONFLICTS -> operations.filter { it.status == SyncStatus.CONFLICT }
            SyncFilter.SYNCED -> operations.filter { it.status == SyncStatus.SYNCED }
        }
    }
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cloud Sync Status") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("sync_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        modifier = Modifier.testTag("sync_now_topbar_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = "Sync now")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        summary.conflictCount > 0 || summary.failedCount > 0 -> Icons.Default.Warning
                                        summary.pendingCount > 0 -> Icons.Default.CloudOff
                                        else -> Icons.Default.CloudDone
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        summary.conflictCount > 0 || summary.failedCount > 0 -> MaterialTheme.colorScheme.error
                                        summary.pendingCount > 0 -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                                Column {
                                    Text(
                                        text = when {
                                            isSyncing -> "Syncing records..."
                                            summary.conflictCount > 0 -> "${summary.conflictCount} conflict(s) need review"
                                            summary.failedCount > 0 -> "${summary.failedCount} item(s) failed"
                                            summary.pendingCount > 0 -> "${summary.pendingCount} item(s) waiting to sync"
                                            else -> "All queued records synced"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (summary.lastSyncedAtMs > 0L) {
                                            "Last synced: ${fmt.format(Date(summary.lastSyncedAtMs))}"
                                        } else {
                                            "No completed cloud record sync yet"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SyncCountTile("Pending", summary.pendingCount, Modifier.weight(1f))
                            SyncCountTile("Synced", summary.syncedCount, Modifier.weight(1f))
                            SyncCountTile("Failed", summary.failedCount + summary.needsAuthCount, Modifier.weight(1f))
                            SyncCountTile("Conflicts", summary.conflictCount, Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSyncNow,
                                enabled = !isSyncing,
                                modifier = Modifier.weight(1f).testTag("sync_now_button")
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Now")
                            }
                            if (summary.failedCount + summary.needsAuthCount > 0) {
                                OutlinedButton(
                                    onClick = onRetryAllFailed,
                                    enabled = !isSyncing,
                                    modifier = Modifier.weight(1f).testTag("sync_retry_all_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry Failed")
                                }
                            }
                        }
                        if (summary.syncedCount > 0) {
                            OutlinedButton(
                                onClick = onClearSynced,
                                modifier = Modifier.fillMaxWidth().testTag("sync_clear_synced_button")
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clear Synced History (${summary.syncedCount})")
                            }
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SyncFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("sync_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No sync records in this view",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { op ->
                    SyncOperationRowCard(
                        op = op,
                        formatter = fmt,
                        onRetry = { onRetryOperation(op.id) },
                        onKeepLocal = { onKeepLocalConflict(op.id) },
                        onAcceptServer = { onAcceptServerConflict(op.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncCountTile(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.small
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SyncOperationRowCard(
    op: SyncOperationEntity,
    formatter: SimpleDateFormat,
    onRetry: () -> Unit,
    onKeepLocal: () -> Unit,
    onAcceptServer: () -> Unit
) {
    val containerColor = when (op.status) {
        SyncStatus.FAILED, SyncStatus.NEEDS_AUTH -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        SyncStatus.CONFLICT -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("sync_op_card_${op.id}"),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when (op.status) {
                            SyncStatus.SYNCED -> Icons.Default.CheckCircle
                            SyncStatus.FAILED, SyncStatus.NEEDS_AUTH -> Icons.Default.ErrorOutline
                            SyncStatus.CONFLICT -> Icons.Default.Warning
                            else -> Icons.Default.Sync
                        },
                        contentDescription = null,
                        tint = when (op.status) {
                            SyncStatus.SYNCED -> MaterialTheme.colorScheme.primary
                            SyncStatus.FAILED, SyncStatus.NEEDS_AUTH -> MaterialTheme.colorScheme.error
                            SyncStatus.CONFLICT -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.secondary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${op.entityType} • ${op.operationType}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = op.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "ID: ${op.entityId} • Retries: ${op.retryCount}/${op.maxRetries} • ${formatter.format(Date(op.updatedAt))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (op.lastError.isNotBlank()) {
                Text(
                    text = op.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (op.status == SyncStatus.FAILED || op.status == SyncStatus.NEEDS_AUTH) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("sync_retry_op_${op.id}")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry")
                }
            }
            if (op.status == SyncStatus.CONFLICT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onKeepLocal,
                        modifier = Modifier.weight(1f).testTag("sync_keep_local_${op.id}")
                    ) {
                        Text("Keep Local")
                    }
                    OutlinedButton(
                        onClick = onAcceptServer,
                        modifier = Modifier.weight(1f).testTag("sync_accept_server_${op.id}")
                    ) {
                        Text("Accept Server")
                    }
                }
            }
        }
    }
}
