package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.subscription.BillingScope
import com.example.core.subscription.UserSubscription
import com.example.data.local.BusinessEntity
import kotlin.math.abs

data class BusinessSwitchNotice(
    val businessId: String,
    val name: String,
    val shopType: String,
    val timestampMs: Long = System.currentTimeMillis()
)

private val AccountPalette = listOf(
    Color(0xFF1E88E5), // Telegram-like vibrant blue
    Color(0xFF00897B), // Teal
    Color(0xFF8E24AA), // Deep purple
    Color(0xFFE65100), // Warm amber-orange
    Color(0xFF3949AB), // Indigo
    Color(0xFF2E7D32), // Emerald green
    Color(0xFFD81B60), // Berry pink
    Color(0xFF00ACC1)  // Cyan
)

fun businessAccentColor(businessId: String, fallback: Color = AccountPalette.first()): Color {
    if (businessId.isBlank()) return fallback
    val idx = abs(businessId.hashCode()) % AccountPalette.size
    return AccountPalette[idx]
}

fun businessInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "B"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts[0].first()}${parts[1].first()}".uppercase()
    }
}

@Composable
fun BusinessAvatar(
    businessId: String,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    isActive: Boolean = false,
    showActiveBadge: Boolean = false
) {
    val accent = businessAccentColor(businessId, MaterialTheme.colorScheme.primary)
    val ringColor = MaterialTheme.colorScheme.surface
    Box(modifier = modifier.size(size + if (showActiveBadge) 4.dp else 0.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(accent)
                .then(
                    if (isActive) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    } else {
                        Modifier
                    }
                )
        ) {
            Text(
                text = businessInitials(name),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp,
                maxLines = 1
            )
        }
        if (showActiveBadge && isActive) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size((size.value * 0.42f).coerceAtLeast(16f).dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(ringColor)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2E7D32))
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Active account",
                    tint = Color.White,
                    modifier = Modifier.size((size.value * 0.25f).coerceAtLeast(10f).dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelegramAccountSwitcherSheet(
    businesses: List<BusinessEntity>,
    activeBusinessId: String,
    scopedSubscriptions: Map<String, UserSubscription>,
    availablePaidSlotsCount: Int,
    onSwitchBusiness: (String) -> Unit,
    onAddBusiness: () -> Unit,
    onManageBusinesses: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("telegram_account_switcher_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Your Businesses",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Each account keeps completely separate data",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Default.Business,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(6.dp))
            businesses.forEachIndexed { idx, biz ->
                val isSelected = biz.businessId == activeBusinessId ||
                    (activeBusinessId.isBlank() && idx == 0)
                val isPrimary = idx == 0 || biz.isDefault
                val scopeKey = BillingScope.makeKey(biz.businessId, "", isPrimary)
                val sub = scopedSubscriptions[scopeKey]
                val isPaid = isPrimary || sub?.isActiveNow() == true
                val accent = businessAccentColor(biz.businessId, MaterialTheme.colorScheme.primary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            if (!isSelected) {
                                onSwitchBusiness(biz.businessId)
                            }
                        }
                        .background(
                            if (isSelected) accent.copy(alpha = 0.08f) else Color.Transparent
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("switcher_biz_${biz.businessId}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BusinessAvatar(
                        businessId = biz.businessId,
                        name = biz.name,
                        size = 44.dp,
                        isActive = isSelected,
                        showActiveBadge = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = biz.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${biz.shopType} • ${biz.currency}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isPaid) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "Unpaid",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Active",
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 20.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onAddBusiness()
                    }
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("switcher_add_business_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = if (availablePaidSlotsCount > 0) Icons.Default.Add else Icons.Default.Lock,
                        contentDescription = "Add business account",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add Business Account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (availablePaidSlotsCount > 0) {
                            "$availablePaidSlotsCount paid slot ready — tap to create"
                        } else {
                            "Requires subscription & admin approval"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (onManageBusinesses != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onManageBusinesses()
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("switcher_manage_businesses_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Manage businesses",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Manage Businesses & Branches",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun BusinessSwitchBanner(
    notice: BusinessSwitchNotice?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = notice != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        notice?.let { n ->
            val accent = businessAccentColor(n.businessId, MaterialTheme.colorScheme.primary)
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .testTag("business_switch_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BusinessAvatar(
                        businessId = n.businessId,
                        name = n.name,
                        size = 34.dp,
                        isActive = false,
                        showActiveBadge = false
                    )
                    Column {
                        Text(
                            text = "Switched to ${n.name}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${n.shopType} • Separate workspace",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
