package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.finance.ContactValidator
import com.example.core.firebase.ContactConfig
import com.example.core.i18n.LocalAppStrings

private data class ContactChannelItem(
    val id: String,
    val label: String,
    val value: String,
    val icon: ImageVector,
    val uriString: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactUsScreen(
    contactConfig: ContactConfig,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val channels = remember(contactConfig, strings) {
        buildList {
            if (contactConfig.officialEmail.isNotBlank()) {
                add(
                    ContactChannelItem(
                        id = "email",
                        label = strings.officialEmailLabel,
                        value = contactConfig.officialEmail,
                        icon = Icons.Default.Email,
                        uriString = "mailto:${contactConfig.officialEmail.trim()}"
                    )
                )
            }
            if (contactConfig.supportPhone.isNotBlank()) {
                add(
                    ContactChannelItem(
                        id = "phone",
                        label = strings.supportPhoneLabel,
                        value = contactConfig.supportPhone,
                        icon = Icons.Default.Phone,
                        uriString = "tel:${contactConfig.supportPhone.trim()}"
                    )
                )
            }
            if (contactConfig.websiteUrl.isNotBlank()) {
                add(
                    ContactChannelItem(
                        id = "website",
                        label = strings.officialWebsiteLabel,
                        value = contactConfig.websiteUrl,
                        icon = Icons.Default.Language,
                        uriString = ContactValidator.normalizeUrl(contactConfig.websiteUrl)
                    )
                )
            }
            if (contactConfig.telegramUrl.isNotBlank()) {
                add(
                    ContactChannelItem(
                        id = "telegram",
                        label = "Telegram",
                        value = contactConfig.telegramUrl,
                        icon = Icons.AutoMirrored.Filled.Send,
                        uriString = ContactValidator.normalizeUrl(contactConfig.telegramUrl)
                    )
                )
            }
            if (contactConfig.facebookUrl.isNotBlank()) {
                add(
                    ContactChannelItem(
                        id = "facebook",
                        label = "Facebook",
                        value = contactConfig.facebookUrl,
                        icon = Icons.Default.Public,
                        uriString = ContactValidator.normalizeUrl(contactConfig.facebookUrl)
                    )
                )
            }
            if (contactConfig.tiktokUrl.isNotBlank()) {
                add(
                    ContactChannelItem(
                        id = "tiktok",
                        label = "TikTok",
                        value = contactConfig.tiktokUrl,
                        icon = Icons.Default.MusicNote,
                        uriString = ContactValidator.normalizeUrl(contactConfig.tiktokUrl)
                    )
                )
            }
            if (contactConfig.xUrl.isNotBlank()) {
                add(
                    ContactChannelItem(
                        id = "x",
                        label = "X (Twitter)",
                        value = contactConfig.xUrl,
                        icon = Icons.Default.AlternateEmail,
                        uriString = ContactValidator.normalizeUrl(contactConfig.xUrl)
                    )
                )
            }
            if (contactConfig.instagramUrl.isNotBlank()) {
                add(
                    ContactChannelItem(
                        id = "instagram",
                        label = "Instagram",
                        value = contactConfig.instagramUrl,
                        icon = Icons.Default.CameraAlt,
                        uriString = ContactValidator.normalizeUrl(contactConfig.instagramUrl)
                    )
                )
            }
            if (contactConfig.youtubeUrl.isNotBlank()) {
                add(
                    ContactChannelItem(
                        id = "youtube",
                        label = "YouTube",
                        value = contactConfig.youtubeUrl,
                        icon = Icons.Default.PlayCircle,
                        uriString = ContactValidator.normalizeUrl(contactConfig.youtubeUrl)
                    )
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.contactUsTitle) },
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
                .testTag("contact_us_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = strings.contactUsSubtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (channels.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = strings.noContactLinksMessage,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                items(channels, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { launchContactUri(context, item.uriString, strings.noAppForLinkMsg) }
                            .testTag("contact_channel_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(item.icon, contentDescription = item.label, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = item.value,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "${strings.openPrefix} ${item.label}",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Legal & Policies",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            launchContactUri(
                                context,
                                "https://kenox-max.github.io/Mini-Shop/privacy.html",
                                strings.noAppForLinkMsg
                            )
                        }
                        .testTag("contact_legal_privacy")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PrivacyTip, contentDescription = "Privacy Policy", tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Privacy Policy", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "How your shop data is stored and protected",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open Privacy Policy",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            launchContactUri(
                                context,
                                "https://kenox-max.github.io/Mini-Shop/terms.html",
                                strings.noAppForLinkMsg
                            )
                        }
                        .testTag("contact_legal_terms")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Description, contentDescription = "Terms of Service", tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Terms of Service", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Usage rules, subscriptions, and responsibilities",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open Terms of Service",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

private fun launchContactUri(context: Context, uriString: String, noAppMsg: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, noAppMsg, Toast.LENGTH_SHORT).show()
    }
}
