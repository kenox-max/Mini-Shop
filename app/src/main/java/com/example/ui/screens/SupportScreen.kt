package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.data.local.ComplaintMessageEntity
import com.example.data.local.SupportTicketEntity
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SupportScreen(
    deviceId: String,
    initialPortalUrl: String,
    tickets: List<SupportTicketEntity>,
    onCopyDeviceId: () -> Unit,
    onSubmitTicket: (portalUrl: String, category: String, subject: String, message: String) -> Unit,
    onSyncReplies: (portalUrl: String) -> Unit,
    onShareTicket: (SupportTicketEntity) -> Unit,
    onSaveManualSolution: (ticketCode: String, solutionText: String) -> Unit,
    onDeleteTicket: (Long) -> Unit,
    onBack: () -> Unit,
    complaintMessages: List<ComplaintMessageEntity> = emptyList(),
    isCloudSignedIn: Boolean = false,
    onProcessScreenshotUri: (suspend (Uri) -> Pair<String, String>?)? = null,
    onSubmitComplaint: ((portalUrl: String, category: String, priority: String, subject: String, message: String, attachmentBase64: String, attachmentName: String) -> Unit)? = null,
    onObserveMessages: (SupportTicketEntity) -> Unit = {},
    onSendReply: (SupportTicketEntity, String) -> Unit = { _, _ -> },
    onMarkTicketRead: (SupportTicketEntity) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    val categories = remember {
        listOf("COMPLAINT", "BUG", "CALCULATION_ERROR", "ASSISTANCE", "FEATURE_REQUEST", "LICENSE", "BACKUP", "OTHER")
    }
    val priorities = remember { listOf("LOW", "MEDIUM", "HIGH", "URGENT") }

    var portalUrl by remember(initialPortalUrl) { mutableStateOf(initialPortalUrl) }
    var showLegacyPortal by remember(isCloudSignedIn) { mutableStateOf(!isCloudSignedIn) }
    var selectedCategory by remember { mutableStateOf("BUG") }
    var selectedPriority by remember { mutableStateOf("MEDIUM") }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var attachmentBase64 by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }
    var expandedSolutionFor by remember { mutableStateOf<String?>(null) }
    var expandedThreadFor by remember { mutableStateOf<String?>(null) }
    var manualSolutionInput by remember { mutableStateOf("") }
    var replyDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && onProcessScreenshotUri != null) {
            scope.launch {
                val processed = onProcessScreenshotUri(uri)
                if (processed != null) {
                    attachmentBase64 = processed.first
                    attachmentName = processed.second
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.developerSupportTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("support_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.SupportAgent,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(strings.deviceIdLabel, style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        text = deviceId,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onCopyDeviceId,
                                modifier = Modifier.testTag("copy_device_id_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.copyDeviceId)
                            }
                        }

                        if (isCloudSignedIn) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${strings.statusPrefix}: ${strings.statusActiveLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(onClick = { showLegacyPortal = !showLegacyPortal }) {
                                    Text(if (showLegacyPortal) strings.hidePortalUrlLabel else strings.portalUrlLabel)
                                }
                            }
                        }

                        if (showLegacyPortal) {
                            OutlinedTextField(
                                value = portalUrl,
                                onValueChange = { portalUrl = it },
                                label = { Text(strings.supportPortalUrlLabel) },
                                placeholder = { Text("https://your-developer-portal.example") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("support_portal_url_input")
                            )

                            OutlinedButton(
                                onClick = { onSyncReplies(portalUrl) },
                                enabled = portalUrl.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().testTag("sync_support_button")
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.syncSupportReplies)
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(strings.submitSupportRequest, style = MaterialTheme.typography.titleMedium)

                        val categoryLabel: (String) -> String = { code ->
                            when (code.uppercase()) {
                                "COMPLAINT" -> strings.catComplaint
                                "BUG" -> strings.catBug
                                "CALCULATION_ERROR" -> strings.catCalcError
                                "ASSISTANCE" -> strings.catAssistance
                                "FEATURE_REQUEST" -> strings.catFeatureRequest
                                "LICENSE" -> strings.catLicense
                                "BACKUP" -> strings.catBackup
                                else -> strings.catOther
                            }
                        }
                        val priorityLabel: (String) -> String = { code ->
                            when (code.uppercase()) {
                                "LOW" -> strings.priorityLow
                                "HIGH" -> strings.priorityHigh
                                "URGENT" -> strings.priorityUrgent
                                else -> strings.priorityMedium
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(categoryLabel(cat)) },
                                    modifier = Modifier.testTag("support_cat_$cat")
                                )
                            }
                        }

                        Text(strings.priorityLabel, style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            priorities.forEach { prio ->
                                FilterChip(
                                    selected = selectedPriority == prio,
                                    onClick = { selectedPriority = prio },
                                    label = { Text(priorityLabel(prio)) },
                                    modifier = Modifier.testTag("support_prio_$prio")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = { Text(strings.supportSubjectLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("support_subject_input")
                        )

                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it },
                            label = { Text(strings.supportMessageLabel) },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth().testTag("support_message_input")
                        )

                        if (onProcessScreenshotUri != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("attach_screenshot_button")
                                ) {
                                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.attachScreenshotLabel)
                                }
                                if (attachmentName.isNotBlank()) {
                                    AssistChip(
                                        onClick = {
                                            attachmentBase64 = ""
                                            attachmentName = ""
                                        },
                                        label = { Text(attachmentName.take(20)) },
                                        trailingIcon = {
                                            Icon(Icons.Default.Close, contentDescription = strings.removeLabel, modifier = Modifier.size(14.dp))
                                        }
                                    )
                                }
                            }
                            if (attachmentBase64.isNotBlank()) {
                                Base64ImagePreview(
                                    base64 = attachmentBase64,
                                    contentDescription = attachmentName
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (onSubmitComplaint != null) {
                                    onSubmitComplaint(
                                        portalUrl,
                                        selectedCategory,
                                        selectedPriority,
                                        subject,
                                        message,
                                        attachmentBase64,
                                        attachmentName
                                    )
                                } else {
                                    onSubmitTicket(portalUrl, selectedCategory, subject, message)
                                }
                                subject = ""
                                message = ""
                                attachmentBase64 = ""
                                attachmentName = ""
                            },
                            enabled = subject.isNotBlank() && message.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().testTag("submit_support_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.submitSupportRequest)
                        }
                    }
                }
            }

            items(tickets, key = { it.id }) { ticket ->
                val isSolved = ticket.status == "SOLVED" || ticket.status == "RESOLVED" || ticket.developerSolution.isNotBlank()
                val docKey = ticket.remoteDocId.ifBlank { ticket.ticketCode }
                val ticketThread = remember(complaintMessages, ticket.ticketCode, docKey) {
                    complaintMessages.filter { it.ticketCode == ticket.ticketCode || it.ticketCode == docKey }
                }

                Card(
                    modifier = Modifier.fillMaxWidth().testTag("support_ticket_card_${ticket.ticketCode}"),
                    colors = if (isSolved) {
                        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    } else {
                        CardDefaults.cardColors()
                    }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val localizedStatus = when (ticket.status.uppercase()) {
                            "SUBMITTED" -> strings.ticketStatusSubmitted
                            "UNDER_REVIEW" -> strings.ticketStatusUnderReview
                            "AWAITING_USER_RESPONSE" -> strings.ticketStatusAwaitingReply
                            "SOLVED", "RESOLVED" -> strings.ticketStatusResolved
                            "CLOSED" -> strings.ticketStatusClosed
                            else -> ticket.status.replace("_", " ")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(ticket.subject, style = MaterialTheme.typography.titleMedium)
                                    if (ticket.hasUnreadAdminReply) {
                                        Badge { Text(strings.newAdminReplyBadge) }
                                    }
                                }
                                val localizedCat = when (ticket.category.uppercase()) {
                                    "COMPLAINT" -> strings.catComplaint
                                    "BUG" -> strings.catBug
                                    "CALCULATION_ERROR" -> strings.catCalcError
                                    "ASSISTANCE" -> strings.catAssistance
                                    "FEATURE_REQUEST" -> strings.catFeatureRequest
                                    "LICENSE" -> strings.catLicense
                                    "BACKUP" -> strings.catBackup
                                    "OTHER" -> strings.catOther
                                    else -> ticket.category.replace("_", " ")
                                }
                                val localizedPrio = when (ticket.priority.uppercase()) {
                                    "LOW" -> strings.priorityLow
                                    "MEDIUM" -> strings.priorityMedium
                                    "HIGH" -> strings.priorityHigh
                                    "URGENT" -> strings.priorityUrgent
                                    else -> ticket.priority
                                }
                                Text(
                                    text = "${ticket.ticketCode} • $localizedCat • $localizedPrio • ${dateFormat.format(Date(ticket.updatedAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AssistChip(
                                onClick = {},
                                label = { Text(localizedStatus) }
                            )
                        }

                        Text(ticket.message, style = MaterialTheme.typography.bodyMedium)

                        if (ticket.attachmentBase64.isNotBlank()) {
                            Base64ImagePreview(
                                base64 = ticket.attachmentBase64,
                                contentDescription = ticket.attachmentName.ifBlank { "Ticket screenshot" }
                            )
                        }

                        if (ticket.developerSolution.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = strings.developerSolutionLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = ticket.developerSolution,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val opening = expandedThreadFor != ticket.ticketCode
                                    expandedThreadFor = if (opening) ticket.ticketCode else null
                                    if (opening) {
                                        onObserveMessages(ticket)
                                        if (ticket.hasUnreadAdminReply) onMarkTicketRead(ticket)
                                    }
                                },
                                modifier = Modifier.testTag("thread_support_${ticket.ticketCode}")
                            ) {
                                Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("${strings.threadLabel} (${ticketThread.size})")
                            }
                            OutlinedButton(
                                onClick = { onShareTicket(ticket) },
                                modifier = Modifier.testTag("share_support_${ticket.ticketCode}")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.shareDiagnostics)
                            }
                            OutlinedButton(
                                onClick = {
                                    expandedSolutionFor = if (expandedSolutionFor == ticket.ticketCode) null else ticket.ticketCode
                                    manualSolutionInput = ticket.developerSolution
                                }
                            ) {
                                Text(strings.developerSolutionLabel)
                            }
                            IconButton(onClick = { onDeleteTicket(ticket.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.delete)
                            }
                        }

                        if (expandedThreadFor == ticket.ticketCode) {
                            HorizontalDivider()
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (ticketThread.isEmpty()) {
                                    Text(
                                        strings.noRepliesYet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    ticketThread.forEach { msg ->
                                        val isAdminMsg = msg.senderRole == "ADMIN"
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = if (isAdminMsg) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                val roleLabel = if (isAdminMsg) strings.adminRoleLabel else strings.userRoleLabel
                                                Text(
                                                    text = "${msg.senderName.ifBlank { roleLabel }} ($roleLabel) • ${dateFormat.format(Date(msg.createdAt))}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }
                                }
                                if (ticket.status != "CLOSED") {
                                    val draft = replyDrafts[ticket.ticketCode].orEmpty()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = draft,
                                            onValueChange = { next -> replyDrafts = replyDrafts + (ticket.ticketCode to next) },
                                            label = { Text(strings.replyHint) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("reply_input_${ticket.ticketCode}")
                                        )
                                        Button(
                                            onClick = {
                                                onSendReply(ticket, draft)
                                                replyDrafts = replyDrafts - ticket.ticketCode
                                            },
                                            enabled = draft.isNotBlank(),
                                            modifier = Modifier.testTag("send_reply_${ticket.ticketCode}")
                                        ) {
                                            Text(strings.sendReplyLabel)
                                        }
                                    }
                                }
                            }
                        }

                        if (expandedSolutionFor == ticket.ticketCode) {
                            OutlinedTextField(
                                value = manualSolutionInput,
                                onValueChange = { manualSolutionInput = it },
                                label = { Text(strings.developerSolutionLabel) },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onSaveManualSolution(ticket.ticketCode, manualSolutionInput)
                                    expandedSolutionFor = null
                                },
                                enabled = manualSolutionInput.isNotBlank()
                            ) {
                                Text(strings.save)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Base64ImagePreview(
    base64: String,
    contentDescription: String
) {
    val imageBitmap = remember(base64) {
        runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp)
                .clip(MaterialTheme.shapes.small)
        )
    }
}
