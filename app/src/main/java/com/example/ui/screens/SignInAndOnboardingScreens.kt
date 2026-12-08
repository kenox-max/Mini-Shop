package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.firebase.CloudComplaintTicket
import com.example.core.firebase.CloudUserAccount
import com.example.core.firebase.ContactConfig
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.ShopTypeEntity
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.ThemeToggleButton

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
                    Icon(
                        imageVector = Icons.Default.Storefront,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopOnboardingScreen(
    email: String,
    initialShopName: String,
    initialOwnerName: String,
    initialShopType: String,
    initialCity: String,
    initialPhone: String,
    shopTypes: List<ShopTypeEntity>,
    onCompleteSetup: (shopName: String, ownerName: String, shopType: String, city: String, phone: String) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val availableTypes = remember(shopTypes) {
        if (shopTypes.isNotEmpty()) shopTypes.map { it.name } else MeasurementUnitsCatalog.defaultShopTypes
    }
    var shopName by remember { mutableStateOf(if (initialShopName == "Mini Shop") "" else initialShopName) }
    var ownerName by remember { mutableStateOf(initialOwnerName) }
    var shopType by remember(availableTypes) {
        mutableStateOf(initialShopType.takeIf { it in availableTypes } ?: availableTypes.firstOrNull() ?: "General Store")
    }
    var city by remember { mutableStateOf(initialCity) }
    var phone by remember { mutableStateOf(initialPhone) }
    var typeExpanded by remember { mutableStateOf(false) }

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
                    Button(
                        onClick = { onCompleteSetup(shopName, ownerName, shopType, city, phone) },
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
                }
            }
        }
    }
}

@Composable
fun DeactivatedAccountScreen(
    email: String,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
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
                    Text(
                        text = strings.accountSuspendedTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${strings.accountSuspendedSubtitle}\n($email)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminConsoleScreen(
    users: List<CloudUserAccount>,
    complaints: List<CloudComplaintTicket>,
    units: List<MeasurementUnitEntity>,
    shopTypes: List<ShopTypeEntity>,
    contactConfig: ContactConfig,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onToggleUserActive: (uid: String, active: Boolean) -> Unit,
    onUpdateComplaint: (ticketDocId: String, status: String, priority: String, adminResponse: String) -> Unit,
    onSaveUnit: (MeasurementUnitEntity) -> Unit,
    onSaveShopType: (typeId: String, name: String, active: Boolean, sortOrder: Int) -> Unit,
    onSaveContactConfig: (ContactConfig) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Users", "Complaints", "Units", "Types", "Contact")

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
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label) })
                }
            }
            if (isLoading) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            when (selectedTab) {
                0 -> AdminUsersTab(users = users, onToggleUserActive = onToggleUserActive)
                1 -> AdminComplaintsTab(complaints = complaints, onUpdateComplaint = onUpdateComplaint)
                2 -> AdminUnitsTab(units = units, onSaveUnit = onSaveUnit)
                3 -> AdminShopTypesTab(shopTypes = shopTypes, onSaveShopType = onSaveShopType)
                else -> AdminContactTab(config = contactConfig, onSaveContactConfig = onSaveContactConfig)
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<CloudUserAccount>,
    onToggleUserActive: (String, Boolean) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(users, search) {
        val q = search.trim().lowercase()
        users.filter {
            q.isEmpty() || it.ownerName.lowercase().contains(q) ||
                it.shopName.lowercase().contains(q) ||
                it.city.lowercase().contains(q) ||
                it.email.lowercase().contains(q)
        }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search users / shops / city") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filtered, key = { it.id }) { user ->
            val active = user.status != "INACTIVE"
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${user.shopName.ifBlank { "Unnamed Shop" }} • ${user.ownerName}", style = MaterialTheme.typography.titleMedium)
                        Text("${user.shopType} • ${user.city} • ${user.email}", style = MaterialTheme.typography.bodySmall)
                        Text("Status: ${user.status}", style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(checked = active, onCheckedChange = { onToggleUserActive(user.id, it) })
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
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        priorities.forEach { pr ->
                            FilterChip(selected = priority == pr, onClick = { priority = pr }, label = { Text(pr) })
                        }
                    }
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        label = { Text("Administrator response") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateComplaint(item.id, status, priority, replyText) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Update Ticket") }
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
    var unitId by remember { mutableStateOf("") }
    var en by remember { mutableStateOf("") }
    var am by remember { mutableStateOf("") }
    var om by remember { mutableStateOf("") }
    var sym by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add / Update Measurement Unit", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = unitId, onValueChange = { unitId = it }, label = { Text("Unit ID") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = sym, onValueChange = { sym = it }, label = { Text("Symbol") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = en, onValueChange = { en = it }, label = { Text("English") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = am, onValueChange = { am = it }, label = { Text("Amharic") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = om, onValueChange = { om = it }, label = { Text("Afaan Oromo") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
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
                    ) { Text("Save Unit") }
                }
            }
        }
        items(units, key = { it.unitId }) { u ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${u.unitId} (${u.symbol})", style = MaterialTheme.typography.titleSmall)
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
    var name by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("New Shop Category") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = {
                            onSaveShopType(name.lowercase().replace(Regex("[^a-z0-9]+"), "_"), name, true, shopTypes.size + 1)
                            name = ""
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Category") }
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
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Official Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Support Phone") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("Website URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = telegram, onValueChange = { telegram = it }, label = { Text("Telegram URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = facebook, onValueChange = { facebook = it }, label = { Text("Facebook URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = tiktok, onValueChange = { tiktok = it }, label = { Text("TikTok URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = xUrl, onValueChange = { xUrl = it }, label = { Text("X (Twitter) URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = instagram, onValueChange = { instagram = it }, label = { Text("Instagram URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = youtube, onValueChange = { youtube = it }, label = { Text("YouTube URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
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
        ) { Text("Publish Contact Config") }
    }
}
