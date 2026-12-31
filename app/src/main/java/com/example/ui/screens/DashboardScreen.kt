package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.category.BusinessModuleId
import com.example.core.category.LocalCategoryProfile
import com.example.core.category.LocalEnabledModules
import com.example.core.export.formatMoney
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizePaymentMethod
import com.example.core.security.AccountType
import com.example.core.security.AppPermission
import com.example.core.security.DriveBackupStatusSnapshot
import com.example.core.security.DriveBackupSyncStatus
import com.example.core.security.LocalPermissionSession
import com.example.core.security.ShopSettings
import com.example.core.security.UserRole
import com.example.core.subscription.UserSubscription
import com.example.core.update.AppUpdateUiState
import com.example.data.local.BranchEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.ModuleDashboardCounters
import com.example.data.local.ReportSnapshot
import com.example.data.local.SaleEntity
import com.example.ui.components.BusinessAvatar
import com.example.ui.components.DashboardAppUpdateBanner
import com.example.ui.components.DashboardDriveBackupBanner
import com.example.ui.components.DashboardModuleWidgetsSection
import com.example.ui.components.KpiCard
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.RoleStatusChip
import com.example.ui.components.TelegramAccountSwitcherSheet
import com.example.ui.components.ThemeToggleButton
import com.example.ui.components.businessAccentColor
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    settings: ShopSettings,
    activeProductCount: Int,
    todaySnapshot: ReportSnapshot?,
    recentSales: List<SaleEntity>,
    currentRole: UserRole,
    currentLanguage: AppLanguage,
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onRoleChipClick: () -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onLoadSampleData: () -> Unit,
    onOpenReceipt: (Long) -> Unit,
    driveBackupStatus: DriveBackupStatusSnapshot = DriveBackupStatusSnapshot(),
    canManageDriveBackup: Boolean = true,
    onDriveBackupBannerClick: () -> Unit = {},
    appUpdateState: AppUpdateUiState = AppUpdateUiState(),
    onUpdateNowClick: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    moduleCounters: ModuleDashboardCounters = ModuleDashboardCounters(),
    enabledModules: Set<BusinessModuleId> = LocalEnabledModules.current,
    subscription: UserSubscription? = null,
    unreadSubNotifications: Int = 0,
    businesses: List<BusinessEntity> = emptyList(),
    branches: List<BranchEntity> = emptyList(),
    activeBusinessId: String = "",
    activeBranchKey: String = "",
    pendingBorrowCount: Int = 0,
    unpaidScopeLabel: String? = null,
    scopedSubscriptions: Map<String, UserSubscription> = emptyMap(),
    availablePaidSlotsCount: Int = 0,
    onAddBusinessRequest: () -> Unit = {},
    onSwitchBusiness: (String) -> Unit = {},
    onSwitchBranch: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val profile = LocalCategoryProfile.current
    val permissionSession = LocalPermissionSession.current
    val cur = settings.currency
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    val heroGradient = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xD9071A40),
                Color(0x990B2A63),
                Color(0x1A0B2A63)
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            val isMultiBizHeader = businesses.size > 1 && (settings.hasMultipleBusinesses || businesses.size > 1)
            val activeBiz = businesses.firstOrNull { it.businessId == activeBusinessId } ?: businesses.firstOrNull()
            val headerTitle = if (isMultiBizHeader && activeBiz != null) activeBiz.name else settings.shopName
            val headerSubtitle = if (isMultiBizHeader && activeBiz != null) {
                listOf(activeBiz.shopType, activeBiz.currency).joinToString(" • ")
            } else {
                listOf(profile.displayName.resolve(currentLanguage), settings.currency).joinToString(" • ")
            }
            var showTelegramSwitcher by remember { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isMultiBizHeader && activeBiz != null) {
                        BusinessAvatar(
                            businessId = activeBiz.businessId,
                            name = activeBiz.name,
                            size = 44.dp,
                            isActive = true,
                            showActiveBadge = true,
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { showTelegramSwitcher = true }
                                .testTag("dashboard_business_avatar")
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.fen_shop_icon_1796753084439),
                            contentDescription = strings.appName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (isMultiBizHeader) {
                                    Modifier.clickable { showTelegramSwitcher = true }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isMultiBizHeader) {
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Switch business",
                                    tint = businessAccentColor(activeBiz?.businessId.orEmpty(), MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (permissionSession.accountType == AccountType.EMPLOYEE && permissionSession.roleId != "local_cashier") {
                            val scopeParts = listOf(
                                permissionSession.roleName,
                                permissionSession.branchName
                            ).filter { it.isNotBlank() }
                            Text(
                                text = scopeParts.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("dashboard_employee_scope")
                            )
                        }
                    }
                    FilledTonalIconButton(
                        onClick = onOpenCalculator,
                        modifier = Modifier.testTag("dashboard_calculator_button")
                    ) {
                        Icon(Icons.Default.Calculate, contentDescription = strings.calculatorTitle)
                    }
                }
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .widthIn(min = maxWidth),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LanguageSelectorPill(
                                currentLanguage = currentLanguage,
                                onSelectLanguage = onSelectLanguage
                            )
                            ThemeToggleButton(
                                themeMode = themeMode,
                                onToggle = onToggleTheme
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        RoleStatusChip(role = currentRole, onClick = onRoleChipClick)
                    }
                }
                val showBizSwitcher = (settings.hasMultipleBusinesses || businesses.size > 1) && businesses.size > 1
                val showBranchSwitcher = (settings.hasMultipleBranches || branches.size > 1) && branches.size > 1
                if (showBizSwitcher || showBranchSwitcher || pendingBorrowCount > 0) {
                    var branchMenuOpen by remember { mutableStateOf(false) }
                    val activeBizName = activeBiz?.name ?: settings.shopName
                    val activeBizColor = businessAccentColor(activeBiz?.businessId.orEmpty(), MaterialTheme.colorScheme.primary)
                    val activeBranchName = branches.firstOrNull { it.branchKey == activeBranchKey }?.name
                        ?: branches.firstOrNull()?.name ?: "Main Branch"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showBizSwitcher) {
                            Surface(
                                onClick = { showTelegramSwitcher = true },
                                shape = RoundedCornerShape(18.dp),
                                color = activeBizColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, activeBizColor.copy(alpha = 0.4f)),
                                modifier = Modifier.testTag("dashboard_switch_business_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BusinessAvatar(
                                        businessId = activeBiz?.businessId.orEmpty(),
                                        name = activeBizName,
                                        size = 24.dp,
                                        isActive = false,
                                        showActiveBadge = false
                                    )
                                    Text(
                                        text = activeBizName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        Icons.Default.SwapHoriz,
                                        contentDescription = "Switch business account",
                                        tint = activeBizColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        if (showBranchSwitcher) {
                            Box {
                                AssistChip(
                                    onClick = { branchMenuOpen = true },
                                    leadingIcon = { Icon(Icons.Default.Store, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(activeBranchName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("dashboard_switch_branch_chip")
                                )
                                DropdownMenu(expanded = branchMenuOpen, onDismissRequest = { branchMenuOpen = false }) {
                                    branches.forEach { br ->
                                        DropdownMenuItem(
                                            text = { Text(br.name) },
                                            onClick = {
                                                branchMenuOpen = false
                                                onSwitchBranch(br.branchKey)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        if (pendingBorrowCount > 0 && currentRole == UserRole.OWNER) {
                            AssistChip(
                                onClick = { onNavigate(AppRoute.OrganizationHub) },
                                leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("$pendingBorrowCount Borrow Req") },
                                modifier = Modifier.testTag("dashboard_pending_borrow_chip")
                            )
                        }
                    }
                }
                if (showTelegramSwitcher) {
                    TelegramAccountSwitcherSheet(
                        businesses = businesses,
                        activeBusinessId = activeBusinessId,
                        scopedSubscriptions = scopedSubscriptions,
                        availablePaidSlotsCount = availablePaidSlotsCount,
                        onSwitchBusiness = onSwitchBusiness,
                        onAddBusiness = {
                            if (availablePaidSlotsCount > 0) {
                                onNavigate(AppRoute.OrganizationHub)
                            } else {
                                onAddBusinessRequest()
                            }
                        },
                        onManageBusinesses = { onNavigate(AppRoute.OrganizationHub) },
                        onDismiss = { showTelegramSwitcher = false }
                    )
                }
            }
        }

        item {
            val salesText = formatMoney(todaySnapshot?.netSalesCents ?: 0L, cur)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 152.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.fen_shop_hero_1796753068048),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(heroGradient)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 152.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.todaySales,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFFFD199),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val baseStyle = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMono
                            )
                            val fittedSize = when {
                                salesText.length > 18 || maxWidth < 250.dp -> 22.sp
                                salesText.length > 14 -> 26.sp
                                else -> baseStyle.fontSize
                            }
                            Text(
                                text = salesText,
                                style = baseStyle.copy(
                                    fontSize = fittedSize,
                                    lineHeight = fittedSize * 1.15f
                                ),
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("hero_today_sales_amount")
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = { onNavigate(AppRoute.Pos) },
                            modifier = Modifier.testTag("hero_new_sale_button")
                        ) {
                            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.newSale, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        if (appUpdateState.shouldShowDashboardBanner) {
            item {
                DashboardAppUpdateBanner(
                    state = appUpdateState,
                    onUpdateNowClick = onUpdateNowClick,
                    onDismissClick = onDismissUpdateBanner
                )
            }
        }

        if (unreadSubNotifications > 0 && currentRole == UserRole.OWNER) {
            item {
                Card(
                    onClick = { onNavigate(AppRoute.Subscription) },
                    modifier = Modifier.fillMaxWidth().testTag("subscription_notification_banner"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "$unreadSubNotifications new subscription update(s)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Tap to view payment verification results and messages.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        TextButton(onClick = { onNavigate(AppRoute.Subscription) }) {
                            Text("View")
                        }
                    }
                }
            }
        }

        if (subscription != null && (subscription.isRenewalDueSoon() || subscription.isSuspended()) && currentRole == UserRole.OWNER) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("subscription_renewal_warning_banner"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (subscription.isExpired() || subscription.isSuspended())
                            MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (subscription.isExpired()) "Subscription Expired" else "Renewal Due Soon",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (subscription.isExpired())
                                    MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = subscription.renewalAlertMessage(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (subscription.isExpired())
                                    MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Button(
                            onClick = { onNavigate(AppRoute.Subscription) },
                            modifier = Modifier.testTag("subscription_renewal_cta_button")
                        ) {
                            Text("Renew")
                        }
                    }
                }
            }
        }

        if (!unpaidScopeLabel.isNullOrBlank() && permissionSession.isOwner) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("unpaid_scope_billing_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Subscription needed",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Plan needed for $unpaidScopeLabel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Each business and branch requires its own subscription. Employee accounts stay free.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Button(
                            onClick = { onNavigate(AppRoute.Subscription) },
                            modifier = Modifier.testTag("activate_scope_plan_button")
                        ) {
                            Text("Activate")
                        }
                    }
                }
            }
        }

        if (currentRole == UserRole.CASHIER) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.ownerRestrictedNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if ((todaySnapshot?.unresolvedItemsCount ?: 0) > 0) {
            item {
                Card(
                    onClick = { onNavigate(AppRoute.Reports) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_reconciliation_alert")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.pendingReconciliationTitle} (${todaySnapshot?.unresolvedItemsCount})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = strings.unresolvedProfitWarning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        val expiringSoon = todaySnapshot?.expiringSoonCount ?: 0
        val expiredCount = todaySnapshot?.expiredCount ?: 0
        if (profile.rules.tracksExpiry && (expiringSoon > 0 || expiredCount > 0)) {
            item {
                Card(
                    onClick = { onNavigate(AppRoute.Inventory) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (expiredCount > 0) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_expiry_alert")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = profile.terms.expiringAlert.resolve(currentLanguage),
                            tint = if (expiredCount > 0) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val titleText = buildString {
                                append(profile.terms.expiringAlert.resolve(currentLanguage))
                                append(": ")
                                append(expiringSoon)
                                if (expiredCount > 0) {
                                    append(" • ")
                                    append(profile.terms.expiredLabel.resolve(currentLanguage))
                                    append(": ")
                                    append(expiredCount)
                                }
                            }
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (expiredCount > 0) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            val subtitleText = if (expiredCount > 0 && profile.rules.blockExpiredSale) {
                                "${profile.terms.expiredLabel.resolve(currentLanguage)} ${profile.terms.itemsPlural.resolve(currentLanguage).lowercase()} are blocked from sale."
                            } else {
                                "Review ${profile.terms.itemsPlural.resolve(currentLanguage).lowercase()} nearing ${profile.terms.expiryLabel.resolve(currentLanguage).lowercase()}."
                            }
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (expiredCount > 0) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        val showDriveBanner = canManageDriveBackup && (
            (driveBackupStatus.enabled && driveBackupStatus.syncStatus == DriveBackupSyncStatus.NEEDS_PERMISSION) ||
                (!driveBackupStatus.enabled && activeProductCount > 0)
            )
        if (showDriveBanner) {
            item {
                DashboardDriveBackupBanner(
                    status = driveBackupStatus,
                    onActionClick = onDriveBackupBannerClick
                )
            }
        }

        item {
            val canViewProfit = permissionSession.has(AppPermission.FINANCIAL_VIEW_PROFIT)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiCard(
                    title = if (canViewProfit && todaySnapshot?.hasUnresolvedProfit == true) "${strings.todayProfit}*" else strings.todayProfit,
                    value = if (canViewProfit) formatMoney(todaySnapshot?.netProfitCents ?: 0L, cur) else "••••••",
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    containerColor = if (canViewProfit) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (canViewProfit) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    isLocked = !canViewProfit,
                    subtitle = if (!canViewProfit) "Hidden by owner" else null,
                    modifier = Modifier.weight(1f).testTag("kpi_today_profit")
                )
                KpiCard(
                    title = profile.terms.activeItems.resolve(currentLanguage),
                    value = activeProductCount.toString(),
                    icon = Icons.Default.Inventory2,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val lowCount = todaySnapshot?.lowStockCount ?: 0
                KpiCard(
                    title = profile.terms.lowStockAlert.resolve(currentLanguage),
                    value = lowCount.toString(),
                    icon = Icons.Default.WarningAmber,
                    containerColor = if (lowCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (lowCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = strings.receivables,
                    value = formatMoney(todaySnapshot?.customerReceivablesCents ?: 0L, cur),
                    icon = Icons.Default.AttachMoney,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            DashboardModuleWidgetsSection(
                widgetIds = profile.dashboardWidgets.mapNotNull { key ->
                    com.example.core.category.DashboardWidgetId.entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
                },
                enabledModules = enabledModules,
                counters = moduleCounters,
                currency = cur,
                language = currentLanguage,
                onOpenPharmacy = { onNavigate(AppRoute.PharmacyHub) },
                onOpenElectronics = { onNavigate(AppRoute.ElectronicsHub) },
                onOpenVariants = { onNavigate(AppRoute.VariantsHub) },
                onOpenRestaurant = { onNavigate(AppRoute.RestaurantHub) },
                onOpenShiftsPromos = { onNavigate(AppRoute.ShiftsPromosHub) },
                onOpenInventory = { onNavigate(AppRoute.Inventory) },
                onOpenModulesSettings = { onNavigate(AppRoute.BusinessModulesSettings) }
            )
        }

        if (activeProductCount == 0) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = profile.terms.emptyCatalogTitle.resolve(currentLanguage),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = profile.terms.emptyCatalogSubtitle.resolve(currentLanguage),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onNavigate(AppRoute.Inventory) },
                                modifier = Modifier.testTag("empty_add_product_button")
                            ) {
                                Text(profile.terms.addItem.resolve(currentLanguage))
                            }
                            OutlinedButton(
                                onClick = onLoadSampleData,
                                modifier = Modifier.testTag("load_sample_catalog_button")
                            ) {
                                Text(strings.loadSampleData)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(strings.quickActions, style = MaterialTheme.typography.titleMedium)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = strings.suppliersAndPo,
                        icon = Icons.Default.LocalShipping,
                        locked = currentRole == UserRole.CASHIER,
                        onClick = { onNavigate(AppRoute.Suppliers) },
                        modifier = Modifier.weight(1f).testTag("qa_suppliers")
                    )
                    QuickActionTile(
                        title = strings.customersAndCredit,
                        icon = Icons.Default.People,
                        locked = false,
                        onClick = { onNavigate(AppRoute.Customers) },
                        modifier = Modifier.weight(1f).testTag("qa_customers")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = strings.expenses,
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        locked = false,
                        onClick = { onNavigate(AppRoute.Expenses) },
                        modifier = Modifier.weight(1f).testTag("qa_expenses")
                    )
                    QuickActionTile(
                        title = strings.reports,
                        icon = Icons.Default.Assessment,
                        locked = currentRole == UserRole.CASHIER,
                        onClick = { onNavigate(AppRoute.Reports) },
                        modifier = Modifier.weight(1f).testTag("qa_reports")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = profile.terms.addItem.resolve(currentLanguage),
                        icon = Icons.Default.AddBox,
                        locked = false,
                        onClick = { onNavigate(AppRoute.Inventory) },
                        modifier = Modifier.weight(1f).testTag("qa_inventory")
                    )
                    QuickActionTile(
                        title = strings.backupAndSecurity,
                        icon = Icons.Default.Security,
                        locked = currentRole == UserRole.CASHIER,
                        onClick = { onNavigate(AppRoute.SecurityBackup) },
                        modifier = Modifier.weight(1f).testTag("qa_security")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = strings.calculatorTitle,
                        icon = Icons.Default.Calculate,
                        locked = false,
                        onClick = onOpenCalculator,
                        modifier = Modifier.weight(1f).testTag("qa_calculator")
                    )
                }
            }
        }

        if (recentSales.isNotEmpty()) {
            item {
                Text(strings.salesHistoryTitle, style = MaterialTheme.typography.titleMedium)
            }
            items(
                items = recentSales.take(8),
                key = { it.id }
            ) { sale ->
                val timeStr = dateFormat.format(Date(sale.createdAt))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenReceipt(sale.id) },
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val saleStatusLabel = if (sale.status == "REFUNDED") strings.saleStatusRefunded else strings.saleStatusCompleted
                            Text(
                                text = "${sale.receiptNumber} ($saleStatusLabel)",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono)
                            )
                            Text(
                                text = "$timeStr • ${strings.localizePaymentMethod(sale.paymentMethod)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatMoney(sale.totalCents, cur),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (sale.status == "REFUNDED") MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.reprintReceipt,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (locked) {
                val strings = LocalAppStrings.current
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = strings.ownerLockedDesc,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
