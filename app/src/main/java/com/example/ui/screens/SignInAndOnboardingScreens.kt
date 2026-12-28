package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.example.core.category.CategoryProfileRegistry
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.firebase.CloudAgent
import com.example.core.firebase.CloudComplaintTicket
import com.example.core.firebase.CloudUserAccount
import com.example.core.firebase.ContactConfig
import com.example.core.firebase.GoogleAuthHelper
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.ShopTypeEntity
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.ThemeToggleButton
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoogleSignInScreen(
    currentLanguage: AppLanguage,
    themeMode: AppThemeMode,
    isSigningIn: Boolean,
    errorMessage: String?,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onSignInClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LanguageSelectorPill(currentLanguage = currentLanguage, onSelectLanguage = onSelectLanguage)
                Spacer(Modifier.width(8.dp))
                ThemeToggleButton(themeMode = themeMode, onToggle = onToggleTheme)
            }
            Spacer(Modifier.height(20.dp))
            Card(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.fen_shop_icon_1796753084439),
                        contentDescription = strings.appName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    Text(
                        text = strings.signInTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.signInSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    errorMessage?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Button(
                        onClick = onSignInClick,
                        enabled = !isSigningIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.signingInLabel)
                        } else {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.continueWithGoogle)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShopOnboardingScreen(
    email: String,
    initialShopName: String,
    initialOwnerName: String,
    initialShopType: String,
    initialCity: String,
    initialPhone: String,
    shopTypes: List<ShopTypeEntity>,
    activeAgents: List<CloudAgent> = emptyList(),
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    onCompleteSetup: (
        shopName: String,
        ownerName: String,
        shopType: String,
        city: String,
        phone: String,
        referredAgent: CloudAgent?,
        manualAgentCode: String,
        hasMultipleBusinesses: Boolean,
        selectedBusinessTypes: List<String>,
        hasMultipleBranches: Boolean,
        branchCount: Int
    ) -> Unit,
    onSignOut: () -> Unit,
    onRestoreFromGoogleDrive: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val availableTypes = remember(shopTypes) {
        if (shopTypes.isNotEmpty()) shopTypes.map { it.name } else MeasurementUnitsCatalog.defaultShopTypes
    }
    var shopName by remember { mutableStateOf(if (initialShopName == "Fen Shop" || initialShopName == "Mini Shop") "" else initialShopName) }
    var ownerName by remember { mutableStateOf(initialOwnerName) }
    var shopType by remember(availableTypes) {
        mutableStateOf(initialShopType.takeIf { it in availableTypes } ?: availableTypes.firstOrNull() ?: "General Store")
    }
    var city by remember { mutableStateOf(initialCity) }
    var phone by remember { mutableStateOf(initialPhone) }
    var typeExpanded by remember { mutableStateOf(false) }

    var hasMultipleBusinesses by remember { mutableStateOf(false) }
    var extraBusinessTypes by remember { mutableStateOf(setOf<String>()) }
    var hasMultipleBranches by remember { mutableStateOf(false) }
    var branchCount by remember { mutableIntStateOf(2) }

    var agentExpanded by remember { mutableStateOf(false) }
    var selectedAgent by remember { mutableStateOf<CloudAgent?>(null) }
    var manualAgentCode by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        if (email.isNotBlank()) {
                            AssistChip(onClick = onSignOut, label = { Text(email) })
                        }
                    }
                    Text(
                        text = strings.onboardingTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.onboardingSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it },
                        label = { Text("${strings.shopNameLabel} *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_shop_name_input")
                    )
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text("${strings.ownerNameLabel} *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_owner_name_input")
                    )
                    ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                        OutlinedTextField(
                            value = shopType,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("${strings.shopTypeLabel} *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth()
                                .testTag("onboarding_shop_type_field")
                        )
                        ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                            availableTypes.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t) },
                                    onClick = {
                                        shopType = t
                                        typeExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    val onboardingProfile = remember(shopType) { CategoryProfileRegistry.resolve(shopType) }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_category_preview")
                    ) {
                        Text(
                            text = "Adapts to ${CategoryProfileRegistry.profilePreviewLine(onboardingProfile, currentLanguage)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("${strings.cityLabel} *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_city_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(strings.phoneLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_phone_input")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Text(
                        text = "How is your business set up?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "We hide extra menus you don't need so the app stays simple. You can change this later in Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "Businesses",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = !hasMultipleBusinesses,
                            onClick = { hasMultipleBusinesses = false },
                            label = { Text("Single business") },
                            modifier = Modifier.testTag("onboarding_single_business_chip")
                        )
                        FilterChip(
                            selected = hasMultipleBusinesses,
                            onClick = { hasMultipleBusinesses = true },
                            label = { Text("Multiple businesses") },
                            modifier = Modifier.testTag("onboarding_multi_business_chip")
                        )
                    }

                    AnimatedVisibility(visible = hasMultipleBusinesses) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Select the other business types you run (your primary type is already included):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val otherTypes = remember(availableTypes, shopType) {
                                availableTypes.filter { !it.equals(shopType, ignoreCase = true) }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                otherTypes.forEach { t ->
                                    val chosen = t in extraBusinessTypes
                                    FilterChip(
                                        selected = chosen,
                                        onClick = {
                                            extraBusinessTypes = if (chosen) {
                                                extraBusinessTypes - t
                                            } else {
                                                extraBusinessTypes + t
                                            }
                                        },
                                        label = { Text(t) },
                                        modifier = Modifier.testTag("onboarding_extra_biz_${t.lowercase().replace(" ", "_")}")
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Branches / Locations",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = !hasMultipleBranches,
                            onClick = { hasMultipleBranches = false },
                            label = { Text("Single branch") },
                            modifier = Modifier.testTag("onboarding_single_branch_chip")
                        )
                        FilterChip(
                            selected = hasMultipleBranches,
                            onClick = { hasMultipleBranches = true },
                            label = { Text("Multiple branches") },
                            modifier = Modifier.testTag("onboarding_multi_branch_chip")
                        )
                    }

                    AnimatedVisibility(visible = hasMultipleBranches) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Number of branches",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "Creates Main Branch + ${branchCount - 1} more (rename anytime).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { if (branchCount > 2) branchCount-- },
                                        enabled = branchCount > 2,
                                        modifier = Modifier.testTag("onboarding_branch_minus")
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease branches")
                                    }
                                    Text(
                                        text = branchCount.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp).testTag("onboarding_branch_count")
                                    )
                                    IconButton(
                                        onClick = { if (branchCount < 20) branchCount++ },
                                        enabled = branchCount < 20,
                                        modifier = Modifier.testTag("onboarding_branch_plus")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase branches")
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Text(
                        text = strings.agentReferralQuestion,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.agentReferralHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (activeAgents.isNotEmpty()) {
                        ExposedDropdownMenuBox(expanded = agentExpanded, onExpandedChange = { agentExpanded = it }) {
                            OutlinedTextField(
                                value = selectedAgent?.let { "${it.name} (${it.agentCode})" } ?: strings.noAgentOption,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(strings.referringAgentLabel) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = agentExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                    .fillMaxWidth()
                                    .testTag("onboarding_agent_dropdown")
                            )
                            ExposedDropdownMenu(expanded = agentExpanded, onDismissRequest = { agentExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text(strings.noAgentOption) },
                                    onClick = {
                                        selectedAgent = null
                                        manualAgentCode = ""
                                        agentExpanded = false
                                    }
                                )
                                activeAgents.forEach { ag ->
                                    DropdownMenuItem(
                                        text = { Text("${ag.name} (${ag.agentCode})") },
                                        onClick = {
                                            selectedAgent = ag
                                            manualAgentCode = ag.agentCode
                                            agentExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = manualAgentCode,
                        onValueChange = { next ->
                            manualAgentCode = next
                            val trimmed = next.trim()
                            selectedAgent = if (trimmed.isBlank()) {
                                null
                            } else {
                                activeAgents.firstOrNull {
                                    it.agentCode.equals(trimmed, ignoreCase = true) ||
                                        it.name.equals(trimmed, ignoreCase = true)
                                }
                            }
                        },
                        label = { Text(strings.agentCodeLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_agent_code_input")
                    )

                    Button(
                        onClick = {
                            onCompleteSetup(
                                shopName,
                                ownerName,
                                shopType,
                                city,
                                phone,
                                selectedAgent,
                                manualAgentCode,
                                hasMultipleBusinesses,
                                if (hasMultipleBusinesses) {
                                    extraBusinessTypes.filter { !it.equals(shopType, ignoreCase = true) }
                                } else emptyList(),
                                hasMultipleBranches,
                                if (hasMultipleBranches) branchCount.coerceIn(2, 20) else 1
                            )
                        },
                        enabled = shopName.isNotBlank() && ownerName.isNotBlank() && city.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("complete_onboarding_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.completeSetupButton)
                    }

                    if (onRestoreFromGoogleDrive != null) {
                        OutlinedButton(
                            onClick = onRestoreFromGoogleDrive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_restore_drive_button")
                        ) {
                            Text(strings.driveRestoreExistingShopButton)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeactivatedAccountScreen(
    email: String,
    accountStatus: String = "INACTIVE",
    statusReason: String = "",
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isSuspended = accountStatus.uppercase() == "SUSPENDED"
    val title = if (isSuspended) strings.accountSuspendedTitle else strings.accountDeactivatedTitle
    val subtitle = if (isSuspended) strings.accountSuspendedSubtitle else strings.accountDeactivatedSubtitle

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (isSuspended) strings.statusSuspendedLabel else strings.statusInactiveLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (email.isNotBlank()) "$subtitle\n($email)" else subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    if (statusReason.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${strings.statusReasonPrefix}: $statusReason",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Button(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().testTag("suspended_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.signOutLabel)
                    }
                }
            }
        }
    }
}

private data class PendingStatusChange(
    val user: CloudUserAccount,
    val nextStatus: String,
    val actionLabel: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminConsoleScreen(
    users: List<CloudUserAccount>,
    agents: List<CloudAgent> = emptyList(),
    complaints: List<CloudComplaintTicket>,
    units: List<MeasurementUnitEntity>,
    shopTypes: List<ShopTypeEntity>,
    contactConfig: ContactConfig,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onChangeUserStatus: (uid: String, newStatus: String, reason: String) -> Unit,
    onSaveAgent: (CloudAgent) -> Unit = {},
    onUpdateComplaint: (ticketDocId: String, status: String, priority: String, adminResponse: String) -> Unit,
    onSaveUnit: (MeasurementUnitEntity) -> Unit,
    onSaveShopType: (typeId: String, name: String, active: Boolean, sortOrder: Int) -> Unit,
    onSaveContactConfig: (ContactConfig) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        strings.usersTabLabel,
        strings.agentsTabLabel,
        strings.complaintsTabLabel,
        strings.unitsTabLabel,
        strings.shopTypesTabLabel,
        strings.contactTabLabel
    )

    LaunchedEffect(Unit) { onRefresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.adminConsoleTitle)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = strings.refreshLabel)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
            if (isLoading) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            when (selectedTab) {
                0 -> AdminUsersTab(users = users, agents = agents, onChangeUserStatus = onChangeUserStatus)
                1 -> AdminAgentsTab(agents = agents, users = users, onSaveAgent = onSaveAgent)
                2 -> AdminComplaintsTab(complaints = complaints, onUpdateComplaint = onUpdateComplaint)
                3 -> AdminUnitsTab(units = units, onSaveUnit = onSaveUnit)
                4 -> AdminShopTypesTab(shopTypes = shopTypes, onSaveShopType = onSaveShopType)
                else -> AdminContactTab(config = contactConfig, onSaveContactConfig = onSaveContactConfig)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AdminUsersTab(
    users: List<CloudUserAccount>,
    agents: List<CloudAgent>,
    onChangeUserStatus: (String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var agentFilterCode by remember { mutableStateOf("") }
    var agentFilterExpanded by remember { mutableStateOf(false) }
    var pendingChange by remember { mutableStateOf<PendingStatusChange?>(null) }
    var statusReasonInput by remember { mutableStateOf("") }

    val agentOptions = remember(agents, users) {
        val map = linkedMapOf<String, String>()
        agents.forEach { ag ->
            val key = ag.agentCode.uppercase()
            if (key.isNotBlank()) map[key] = "${ag.name} ($key)"
        }
        users.forEach { u ->
            val code = u.referredByAgentCode.trim().uppercase()
            if (code.isNotBlank() && !map.containsKey(code)) {
                val nm = u.referredByAgentName.ifBlank { code }
                map[code] = "$nm ($code)"
            }
        }
        map.entries.toList()
    }

    val filtered = remember(users, search, statusFilter, agentFilterCode) {
        val q = search.trim().lowercase()
        users.filter { u ->
            val effectiveStatus = u.status.uppercase().takeIf { it in setOf("ACTIVE", "INACTIVE", "SUSPENDED") } ?: "ACTIVE"
            val matchesStatus = statusFilter == "ALL" || effectiveStatus == statusFilter
            val matchesAgent = agentFilterCode.isBlank() ||
                u.referredByAgentCode.equals(agentFilterCode, ignoreCase = true) ||
                u.referredByAgentId == agentFilterCode
            val matchesSearch = q.isEmpty() ||
                u.ownerName.lowercase().contains(q) ||
                u.shopName.lowercase().contains(q) ||
                u.city.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                u.referredByAgentName.lowercase().contains(q) ||
                u.referredByAgentCode.lowercase().contains(q)
            matchesStatus && matchesAgent && matchesSearch
        }
    }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(strings.searchUsersPlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_users_search")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "ALL" to strings.allItems,
                        "ACTIVE" to strings.statusActiveLabel,
                        "INACTIVE" to strings.statusInactiveLabel,
                        "SUSPENDED" to strings.statusSuspendedLabel
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = statusFilter == code,
                            onClick = { statusFilter = code },
                            label = { Text(label) }
                        )
                    }
                }
                ExposedDropdownMenuBox(expanded = agentFilterExpanded, onExpandedChange = { agentFilterExpanded = it }) {
                    val selectedLabel = if (agentFilterCode.isBlank()) {
                        strings.allAgentsFilter
                    } else {
                        agentOptions.firstOrNull { it.key == agentFilterCode }?.value ?: agentFilterCode
                    }
                    OutlinedTextField(
                        value = selectedLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.referringAgentLabel) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = agentFilterExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                            .fillMaxWidth()
                            .testTag("admin_users_agent_filter")
                    )
                    ExposedDropdownMenu(expanded = agentFilterExpanded, onDismissRequest = { agentFilterExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(strings.allAgentsFilter) },
                            onClick = {
                                agentFilterCode = ""
                                agentFilterExpanded = false
                            }
                        )
                        agentOptions.forEach { (code, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    agentFilterCode = code
                                    agentFilterExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
        items(filtered, key = { it.id }) { user ->
            val st = user.status.uppercase().takeIf { it in setOf("ACTIVE", "INACTIVE", "SUSPENDED") } ?: "ACTIVE"
            val isProtectedAdmin = user.email.equals(GoogleAuthHelper.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
            val badgeContainer = when (st) {
                "SUSPENDED" -> MaterialTheme.colorScheme.errorContainer
                "INACTIVE" -> MaterialTheme.colorScheme.surfaceVariant
                else -> MaterialTheme.colorScheme.primaryContainer
            }
            val badgeContent = when (st) {
                "SUSPENDED" -> MaterialTheme.colorScheme.onErrorContainer
                "INACTIVE" -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onPrimaryContainer
            }
            val statusLabel = when (st) {
                "SUSPENDED" -> strings.statusSuspendedLabel
                "INACTIVE" -> strings.statusInactiveLabel
                else -> strings.statusActiveLabel
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${user.shopName.ifBlank { strings.unnamedShopLabel }} • ${user.ownerName}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text("${user.shopType} • ${user.city} • ${user.email}", style = MaterialTheme.typography.bodySmall)
                        }
                        Surface(color = badgeContainer, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = badgeContent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (user.referredByAgentCode.isNotBlank() || user.referredByAgentName.isNotBlank()) {
                        val refName = user.referredByAgentName.ifBlank { user.referredByAgentCode }
                        val codePart = if (user.referredByAgentCode.isNotBlank()) " (${user.referredByAgentCode})" else ""
                        Text(
                            text = "${strings.referringAgentLabel}: $refName$codePart",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (user.statusChangedBy.isNotBlank() || user.statusReason.isNotBlank()) {
                        val timeText = user.statusChangedAt?.toDate()?.let { dateFmt.format(it) }.orEmpty()
                        val meta = buildString {
                            if (user.statusChangedBy.isNotBlank()) append(user.statusChangedBy)
                            if (timeText.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(timeText)
                            }
                            if (user.statusReason.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(user.statusReason)
                            }
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isProtectedAdmin) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Shield,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    strings.adminProtectedBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            when (st) {
                                "ACTIVE" -> {
                                    OutlinedButton(onClick = {
                                        statusReasonInput = ""
                                        pendingChange = PendingStatusChange(user, "INACTIVE", strings.actionDeactivate)
                                    }) {
                                        Text(strings.actionDeactivate)
                                    }
                                    Button(
                                        onClick = {
                                            statusReasonInput = ""
                                            pendingChange = PendingStatusChange(user, "SUSPENDED", strings.actionSuspend)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text(strings.actionSuspend)
                                    }
                                }
                                "INACTIVE" -> {
                                    Button(onClick = {
                                        statusReasonInput = ""
                                        pendingChange = PendingStatusChange(user, "ACTIVE", strings.actionActivate)
                                    }) {
                                        Text(strings.actionActivate)
                                    }
                                    OutlinedButton(onClick = {
                                        statusReasonInput = ""
                                        pendingChange = PendingStatusChange(user, "SUSPENDED", strings.actionSuspend)
                                    }) {
                                        Text(strings.actionSuspend)
                                    }
                                }
                                else -> {
                                    Button(onClick = {
                                        statusReasonInput = ""
                                        pendingChange = PendingStatusChange(user, "ACTIVE", strings.actionReactivate)
                                    }) {
                                        Text(strings.actionReactivate)
                                    }
                                    OutlinedButton(onClick = {
                                        statusReasonInput = ""
                                        pendingChange = PendingStatusChange(user, "INACTIVE", strings.actionDeactivate)
                                    }) {
                                        Text(strings.actionDeactivate)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingChange?.let { req ->
        AlertDialog(
            onDismissRequest = { pendingChange = null },
            title = { Text("${strings.confirmStatusChangeTitle}: ${req.actionLabel}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val nextStatusLabel = when (req.nextStatus.uppercase()) {
                        "SUSPENDED" -> strings.statusSuspendedLabel
                        "INACTIVE" -> strings.statusInactiveLabel
                        else -> strings.statusActiveLabel
                    }
                    Text(
                        "${req.user.shopName.ifBlank { strings.unnamedShopLabel }} (${req.user.email}) → $nextStatusLabel",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = statusReasonInput,
                        onValueChange = { statusReasonInput = it },
                        label = { Text(strings.statusChangeReasonLabel) },
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("status_change_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onChangeUserStatus(req.user.id, req.nextStatus, statusReasonInput.trim())
                        pendingChange = null
                    },
                    modifier = Modifier.testTag("confirm_status_change_btn")
                ) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingChange = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun AdminAgentsTab(
    agents: List<CloudAgent>,
    users: List<CloudUserAccount>,
    onSaveAgent: (CloudAgent) -> Unit
) {
    val strings = LocalAppStrings.current
    var editingId by remember { mutableStateOf("") }
    var agentCode by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(true) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.addAgentButton, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = agentCode,
                            onValueChange = { agentCode = it.uppercase() },
                            label = { Text("${strings.agentCodeLabel} *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("admin_agent_code_input")
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text(strings.phoneLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("${strings.agentNameLabel} *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_agent_name_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(strings.description) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.activeStatusLabel, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (editingId.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    editingId = ""
                                    agentCode = ""
                                    name = ""
                                    phone = ""
                                    notes = ""
                                    active = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.cancel)
                            }
                        }
                        Button(
                            onClick = {
                                onSaveAgent(
                                    CloudAgent(
                                        id = editingId,
                                        agentCode = agentCode.trim().uppercase(),
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        notes = notes.trim(),
                                        active = active
                                    )
                                )
                                editingId = ""
                                agentCode = ""
                                name = ""
                                phone = ""
                                notes = ""
                                active = true
                            },
                            enabled = agentCode.trim().length >= 2 && name.trim().isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("admin_save_agent_btn")
                        ) {
                            Text(strings.save)
                        }
                    }
                }
            }
        }
        items(agents, key = { it.id.ifBlank { it.agentCode } }) { ag ->
            val refCount = users.count {
                it.referredByAgentCode.equals(ag.agentCode, ignoreCase = true) ||
                    (ag.id.isNotBlank() && it.referredByAgentId == ag.id)
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${ag.name} (${ag.agentCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            listOfNotNull(
                                ag.phone.takeIf { it.isNotBlank() },
                                ag.notes.takeIf { it.isNotBlank() },
                                "${strings.referralsCountLabel}: $refCount"
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = {
                            editingId = ag.id
                            agentCode = ag.agentCode
                            name = ag.name
                            phone = ag.phone
                            notes = ag.notes
                            active = ag.active
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = strings.save)
                        }
                        Switch(
                            checked = ag.active,
                            onCheckedChange = { onSaveAgent(ag.copy(active = it)) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminComplaintsTab(
    complaints: List<CloudComplaintTicket>,
    onUpdateComplaint: (String, String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val statuses = listOf("SUBMITTED", "UNDER_REVIEW", "AWAITING_USER_RESPONSE", "RESOLVED", "CLOSED")
    val priorities = listOf("LOW", "MEDIUM", "HIGH", "URGENT")
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(complaints, key = { it.id }) { item ->
            var replyText by remember(item.id, item.adminResponse) { mutableStateOf(item.adminResponse) }
            var status by remember(item.id, item.status) { mutableStateOf(item.status) }
            var priority by remember(item.id, item.priority) { mutableStateOf(item.priority) }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${item.ticketCode} — ${item.subject}", style = MaterialTheme.typography.titleMedium)
                    Text("${item.shopName} (${item.userEmail}) • ${item.category}", style = MaterialTheme.typography.labelSmall)
                    Text(item.description, style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        statuses.forEach { st ->
                            val stLabel = when (st) {
                                "SUBMITTED" -> strings.ticketStatusSubmitted
                                "UNDER_REVIEW" -> strings.ticketStatusUnderReview
                                "AWAITING_USER_RESPONSE" -> strings.ticketStatusAwaitingReply
                                "RESOLVED" -> strings.ticketStatusResolved
                                "CLOSED" -> strings.ticketStatusClosed
                                else -> st
                            }
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(stLabel) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        priorities.forEach { pr ->
                            val prLabel = when (pr) {
                                "LOW" -> strings.priorityLow
                                "HIGH" -> strings.priorityHigh
                                "URGENT" -> strings.priorityUrgent
                                else -> strings.priorityMedium
                            }
                            FilterChip(selected = priority == pr, onClick = { priority = pr }, label = { Text(prLabel) })
                        }
                    }
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        label = { Text(strings.adminResponseLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateComplaint(item.id, status, priority, replyText) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(strings.updateTicketLabel) }
                }
            }
        }
    }
}

@Composable
private fun AdminUnitsTab(
    units: List<MeasurementUnitEntity>,
    onSaveUnit: (MeasurementUnitEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var unitId by remember { mutableStateOf("") }
    var en by remember { mutableStateOf("") }
    var am by remember { mutableStateOf("") }
    var om by remember { mutableStateOf("") }
    var sym by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.addOrUpdateUnitLabel, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = unitId, onValueChange = { unitId = it }, label = { Text(strings.unitIdLabel) }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = sym, onValueChange = { sym = it }, label = { Text(strings.symbolLabel) }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = en, onValueChange = { en = it }, label = { Text(strings.englishLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = am, onValueChange = { am = it }, label = { Text(strings.amharicLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = om, onValueChange = { om = it }, label = { Text(strings.afaanOromoLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = {
                            onSaveUnit(
                                MeasurementUnitEntity(
                                    unitId = unitId.trim().lowercase(),
                                    nameEn = en.trim(),
                                    nameAm = am.trim(),
                                    nameOm = om.trim(),
                                    symbol = sym.trim(),
                                    isActive = true,
                                    sortOrder = units.size + 1
                                )
                            )
                            unitId = ""; en = ""; am = ""; om = ""; sym = ""
                        },
                        enabled = unitId.isNotBlank() && en.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(strings.saveUnitLabel) }
                }
            }
        }
        items(units, key = { it.unitId }) { u ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${u.unitId} (${u.symbol})", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono))
                    Text("EN: ${u.nameEn} • AM: ${u.nameAm} • OM: ${u.nameOm}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun AdminShopTypesTab(
    shopTypes: List<ShopTypeEntity>,
    onSaveShopType: (String, String, Boolean, Int) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.newShopCategoryLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = {
                            onSaveShopType(name.lowercase().replace(Regex("[^a-z0-9]+"), "_"), name, true, shopTypes.size + 1)
                            name = ""
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(strings.addCategoryLabel) }
                }
            }
        }
        items(shopTypes, key = { it.typeId }) { st ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(st.name, style = MaterialTheme.typography.titleMedium)
                    Switch(checked = st.isActive, onCheckedChange = { onSaveShopType(st.typeId, st.name, it, st.sortOrder) })
                }
            }
        }
    }
}

@Composable
private fun AdminContactTab(
    config: ContactConfig,
    onSaveContactConfig: (ContactConfig) -> Unit
) {
    val strings = LocalAppStrings.current
    var email by remember(config) { mutableStateOf(config.officialEmail) }
    var phone by remember(config) { mutableStateOf(config.supportPhone) }
    var website by remember(config) { mutableStateOf(config.websiteUrl) }
    var telegram by remember(config) { mutableStateOf(config.telegramUrl) }
    var facebook by remember(config) { mutableStateOf(config.facebookUrl) }
    var tiktok by remember(config) { mutableStateOf(config.tiktokUrl) }
    var xUrl by remember(config) { mutableStateOf(config.xUrl) }
    var instagram by remember(config) { mutableStateOf(config.instagramUrl) }
    var youtube by remember(config) { mutableStateOf(config.youtubeUrl) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(strings.officialEmailLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.supportPhoneLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text(strings.officialWebsiteLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = telegram, onValueChange = { telegram = it }, label = { Text(strings.telegramUrlLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = facebook, onValueChange = { facebook = it }, label = { Text(strings.facebookUrlLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = tiktok, onValueChange = { tiktok = it }, label = { Text(strings.tiktokUrlLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = xUrl, onValueChange = { xUrl = it }, label = { Text(strings.xTwitterUrlLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = instagram, onValueChange = { instagram = it }, label = { Text(strings.instagramUrlLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = youtube, onValueChange = { youtube = it }, label = { Text(strings.youtubeUrlLabel) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        HorizontalDivider()
        Button(
            onClick = {
                onSaveContactConfig(
                    ContactConfig(
                        officialEmail = email.trim(),
                        supportPhone = phone.trim(),
                        websiteUrl = website.trim(),
                        telegramUrl = telegram.trim(),
                        facebookUrl = facebook.trim(),
                        tiktokUrl = tiktok.trim(),
                        xUrl = xUrl.trim(),
                        instagramUrl = instagram.trim(),
                        youtubeUrl = youtube.trim()
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(strings.publishContactConfigLabel) }
    }
}
