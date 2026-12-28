package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.category.CategoryProfileRegistry
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.core.security.ShopSettings
import com.example.data.local.AuditLogEntity
import com.example.data.local.ShopTypeEntity
import com.example.data.local.ShopUserEntity
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShopProfileSettingsCard(
    settings: ShopSettings,
    currentLanguage: AppLanguage,
    shopTypes: List<ShopTypeEntity> = emptyList(),
    onSelectLanguage: (AppLanguage) -> Unit,
    onSaveShopSettings: (ShopSettings) -> Unit
) {
    val strings = LocalAppStrings.current
    val availableTypes = remember(shopTypes) {
        if (shopTypes.isNotEmpty()) shopTypes.map { it.name } else MeasurementUnitsCatalog.defaultShopTypes
    }
    var shopName by remember(settings) { mutableStateOf(settings.shopName) }
    var ownerName by remember(settings) { mutableStateOf(settings.ownerName) }
    var shopType by remember(settings, availableTypes) {
        mutableStateOf(settings.shopType.ifBlank { availableTypes.firstOrNull() ?: "General Store" })
    }
    var city by remember(settings) { mutableStateOf(settings.city) }
    var costingMethod by remember(settings) { mutableStateOf(settings.costingMethod.ifBlank { "FIFO" }) }
    var shopTypeExpanded by remember { mutableStateOf(false) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var currency by remember(settings) { mutableStateOf(settings.currency) }
    var taxPercentText by remember(settings) {
        mutableStateOf(String.format(Locale.US, "%.2f", settings.taxRateBps / 100.0))
    }
    var taxInclusive by remember(settings) { mutableStateOf(settings.taxInclusive) }
    var receiptHeader by remember(settings) { mutableStateOf(settings.receiptHeader) }
    var receiptFooter by remember(settings) { mutableStateOf(settings.receiptFooter) }
    var allowNegativeStock by remember(settings) { mutableStateOf(settings.allowNegativeStock) }
    var allowCashierFlexibleSelling by remember(settings) { mutableStateOf(settings.allowCashierFlexibleSelling) }
    var hasMultipleBusinesses by remember(settings) { mutableStateOf(settings.hasMultipleBusinesses) }
    var extraBusinessTypes by remember(settings) { mutableStateOf(settings.selectedBusinessTypes.toSet()) }
    var hasMultipleBranches by remember(settings) { mutableStateOf(settings.hasMultipleBranches) }
    var branchCount by remember(settings) {
        mutableIntStateOf(if (settings.branchCount >= 2) settings.branchCount.coerceIn(2, 20) else 2)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(strings.shopSetupTitle, style = MaterialTheme.typography.titleMedium)
            }
            Text(strings.languageTitle, style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AppLanguage.entries) { lang ->
                    FilterChip(
                        selected = currentLanguage == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.nativeLabel) },
                        modifier = Modifier.testTag("settings_lang_${lang.code}")
                    )
                }
            }
            OutlinedTextField(
                value = shopName,
                onValueChange = { shopName = it },
                label = { Text(strings.shopNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("shop_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text(strings.ownerNameLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.phoneLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(
                    expanded = shopTypeExpanded,
                    onExpandedChange = { shopTypeExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = shopType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.shopTypeLabel) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = shopTypeExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                            .fillMaxWidth()
                            .testTag("settings_shop_type_field")
                    )
                    ExposedDropdownMenu(
                        expanded = shopTypeExpanded,
                        onDismissRequest = { shopTypeExpanded = false }
                    ) {
                        availableTypes.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t) },
                                onClick = {
                                    shopType = t
                                    shopTypeExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text(strings.cityLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("settings_city_input")
                )
            }
            val selectedProfile = remember(shopType) { CategoryProfileRegistry.resolve(shopType) }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth().testTag("settings_category_profile_preview")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${selectedProfile.displayName.resolve(currentLanguage)} Profile • ${selectedProfile.terms.itemsPlural.resolve(currentLanguage)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = CategoryProfileRegistry.profilePreviewLine(selectedProfile, currentLanguage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    val unitSummary = selectedProfile.preferredUnitIds.take(4).joinToString(", ") {
                        MeasurementUnitsCatalog.symbolFor(it)
                    }
                    val ruleTags = buildList {
                        if (selectedProfile.rules.tracksExpiry) add("Expiry (${selectedProfile.rules.warnsBeforeExpiryDays}d)")
                        if (selectedProfile.rules.blockExpiredSale) add("Blocks Expired Sales")
                        if (selectedProfile.rules.tracksBatchNumber) add(selectedProfile.terms.batchLabel.resolve(currentLanguage))
                        if (selectedProfile.fields.isNotEmpty()) add("${selectedProfile.fields.size} Custom Fields")
                    }.joinToString(" • ")
                    Text(
                        text = "Units: $unitSummary${if (ruleTags.isNotBlank()) " • $ruleTags" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Adapts labels, fields, units & rules dynamically. Existing shop data is preserved.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(strings.addressLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (settings.referredByAgentName.isNotBlank() || settings.referredByAgentCode.isNotBlank()) {
                val displayAgent = buildString {
                    append(settings.referredByAgentName.ifBlank { settings.referredByAgentCode })
                    if (settings.referredByAgentCode.isNotBlank() && settings.referredByAgentName.isNotBlank()) {
                        append(" (${settings.referredByAgentCode})")
                    }
                }
                OutlinedTextField(
                    value = displayAgent,
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text(strings.referringAgentLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it.uppercase().take(5) },
                    label = { Text(strings.currencyLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = taxPercentText,
                    onValueChange = { taxPercentText = it },
                    label = { Text(strings.taxPercentLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(strings.costingMethodLabel, style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = costingMethod != "WEIGHTED_AVG",
                    onClick = { costingMethod = "FIFO" },
                    label = { Text(strings.fifoLabel) },
                    modifier = Modifier.testTag("costing_fifo_chip")
                )
                FilterChip(
                    selected = costingMethod == "WEIGHTED_AVG",
                    onClick = { costingMethod = "WEIGHTED_AVG" },
                    label = { Text(strings.weightedAvgLabel) },
                    modifier = Modifier.testTag("costing_wavg_chip")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.taxInclusiveLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
            }
            OutlinedTextField(
                value = receiptHeader,
                onValueChange = { receiptHeader = it },
                label = { Text(strings.receiptHeaderLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = receiptFooter,
                onValueChange = { receiptFooter = it },
                label = { Text(strings.receiptFooterLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    strings.allowNegativeStockLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = allowNegativeStock,
                    onCheckedChange = { allowNegativeStock = it },
                    modifier = Modifier.testTag("allow_negative_stock_switch")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    strings.allowCashierFlexibleSellingLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = allowCashierFlexibleSelling,
                    onCheckedChange = { allowCashierFlexibleSelling = it },
                    modifier = Modifier.testTag("allow_cashier_flexible_switch")
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                "Business Structure",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Keep the app simple by hiding multi-business or multi-branch screens you don't use. Switching back to Single hides extra menus without deleting your data.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Businesses", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !hasMultipleBusinesses,
                    onClick = { hasMultipleBusinesses = false },
                    label = { Text("Single business") },
                    modifier = Modifier.testTag("settings_single_business_chip")
                )
                FilterChip(
                    selected = hasMultipleBusinesses,
                    onClick = { hasMultipleBusinesses = true },
                    label = { Text("Multiple businesses") },
                    modifier = Modifier.testTag("settings_multi_business_chip")
                )
            }
            AnimatedVisibility(visible = hasMultipleBusinesses) {
                val otherTypes = remember(availableTypes, shopType) {
                    availableTypes.filter { it != shopType }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Additional business types (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (otherTypes.isEmpty()) {
                        Text(
                            "More business types added from the admin site will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            otherTypes.forEach { t ->
                                val selected = t in extraBusinessTypes
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        extraBusinessTypes = if (selected) extraBusinessTypes - t else extraBusinessTypes + t
                                    },
                                    label = { Text(t) }
                                )
                            }
                        }
                    }
                }
            }
            Text("Branches / Locations", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !hasMultipleBranches,
                    onClick = { hasMultipleBranches = false },
                    label = { Text("Single branch") },
                    modifier = Modifier.testTag("settings_single_branch_chip")
                )
                FilterChip(
                    selected = hasMultipleBranches,
                    onClick = { hasMultipleBranches = true },
                    label = { Text("Multiple branches") },
                    modifier = Modifier.testTag("settings_multi_branch_chip")
                )
            }
            AnimatedVisibility(visible = hasMultipleBranches) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Number of branches",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { branchCount = (branchCount - 1).coerceAtLeast(2) },
                            enabled = branchCount > 2,
                            modifier = Modifier.testTag("settings_branch_minus_btn")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease branches")
                        }
                        Text(
                            text = "$branchCount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("settings_branch_count_text")
                        )
                        IconButton(
                            onClick = { branchCount = (branchCount + 1).coerceAtMost(20) },
                            enabled = branchCount < 20,
                            modifier = Modifier.testTag("settings_branch_plus_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Increase branches")
                        }
                    }
                }
            }
            Button(
                onClick = {
                    val bps = ((taxPercentText.toDoubleOrNull() ?: 0.0) * 100.0).roundToInt().coerceIn(0, 5000)
                    onSaveShopSettings(
                        settings.copy(
                            shopName = shopName.trim().ifBlank { "Fen Shop" },
                            ownerName = ownerName.trim(),
                            shopType = shopType.trim().ifBlank { "General Store" },
                            city = city.trim(),
                            phone = phone.trim(),
                            address = address.trim(),
                            currency = currency.trim().ifBlank { "ETB" },
                            taxRateBps = bps,
                            taxInclusive = taxInclusive,
                            receiptHeader = receiptHeader.trim(),
                            receiptFooter = receiptFooter.trim(),
                            allowNegativeStock = allowNegativeStock,
                            allowCashierFlexibleSelling = allowCashierFlexibleSelling,
                            costingMethod = costingMethod,
                            hasMultipleBusinesses = hasMultipleBusinesses,
                            selectedBusinessTypes = if (hasMultipleBusinesses) {
                                extraBusinessTypes.filter { it != shopType }.sorted()
                            } else {
                                emptyList()
                            },
                            hasMultipleBranches = hasMultipleBranches,
                            branchCount = if (hasMultipleBranches) branchCount.coerceIn(2, 20) else 1
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("save_shop_settings_button")
            ) {
                Text(strings.save)
            }
        }
    }
}

@Composable
fun StaffAndCashiersCard(
    shopUsers: List<ShopUserEntity>,
    activeCashierName: String,
    onSaveShopUser: (ShopUserEntity) -> Unit,
    onSelectActiveCashier: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var showAddDialog by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.People, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(strings.usersTitle, style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_staff_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addButton)
                }
            }
            Text("${strings.activeCashierPrefix}: $activeCashierName", style = MaterialTheme.typography.labelLarge)
            if (shopUsers.isEmpty()) {
                Text(strings.noStaffProfiles, style = MaterialTheme.typography.bodyMedium)
            } else {
                shopUsers.forEach { user ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val roleLabel = if (user.role == "OWNER") strings.roleOwner else strings.roleCashier
                            val stateLabel = if (user.isActive) strings.statusActiveLabel else strings.staffDisabledLabel
                            Text(user.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("$roleLabel • $stateLabel", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (user.isActive && user.role == "CASHIER") {
                                OutlinedButton(onClick = { onSelectActiveCashier(user.name) }) {
                                    Text(if (activeCashierName == user.name) strings.selectedLabel else strings.useLabel)
                                }
                            }
                            Switch(
                                checked = user.isActive,
                                onCheckedChange = { onSaveShopUser(user.copy(isActive = it)) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("CASHIER") }
        Dialog(onDismissRequest = { showAddDialog = false }) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.usersTitle, style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.nameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("staff_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = role == "CASHIER", onClick = { role = "CASHIER" }, label = { Text(strings.roleCashier) })
                        FilterChip(selected = role == "OWNER", onClick = { role = "OWNER" }, label = { Text(strings.roleOwner) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { showAddDialog = false }) { Text(strings.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onSaveShopUser(ShopUserEntity(name = name.trim(), role = role))
                                showAddDialog = false
                            },
                            enabled = name.isNotBlank(),
                            modifier = Modifier.testTag("save_staff_button")
                        ) { Text(strings.save) }
                    }
                }
            }
        }
    }
}

@Composable
fun AuditLogsCard(auditLogs: List<AuditLogEntity>) {
    val strings = LocalAppStrings.current
    val sdf = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(strings.auditLogsTitle, style = MaterialTheme.typography.titleMedium)
            }
            if (auditLogs.isEmpty()) {
                Text(strings.noAuditLogs, style = MaterialTheme.typography.bodyMedium)
            } else {
                auditLogs.take(25).forEachIndexed { idx, log ->
                    if (idx > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Badge { Text(log.action) }
                                Text(log.actorRole, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono))
                            }
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            sdf.format(Date(log.createdAt)),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
