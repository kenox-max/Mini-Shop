package com.example.ui.screens.modules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.category.BusinessCategoryProfile
import com.example.core.category.BusinessModuleId
import com.example.core.category.BusinessModuleRegistry
import com.example.core.category.ModuleStrings
import com.example.core.i18n.AppLanguage
import com.example.core.security.ShopSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessModulesSettingsScreen(
    language: AppLanguage,
    profile: BusinessCategoryProfile,
    settings: ShopSettings,
    enabledModules: Set<BusinessModuleId>,
    onToggleModule: (BusinessModuleId, Boolean) -> Unit,
    onSaveConfig: (serviceChargeBps: Int, terminalLabel: String, regulatoryNotes: String, customAttributes: List<String>) -> Unit,
    onBack: () -> Unit
) {
    val toggleableModules = remember(profile) { BusinessModuleRegistry.toggleableModulesFor(profile) }
    var serviceChargeText by remember(settings.serviceChargeBps) {
        val bps = if (settings.serviceChargeBps > 0) settings.serviceChargeBps else profile.rules.defaultServiceChargeBps
        mutableStateOf((bps / 100.0).toString())
    }
    var terminalText by remember(settings.activeTerminalLabel) { mutableStateOf(settings.activeTerminalLabel) }
    var regulatoryText by remember(settings.regulatoryNotes) { mutableStateOf(settings.regulatoryNotes) }
    var customAttrText by remember(settings.customAttributesConfig) { mutableStateOf(settings.customAttributesConfig.joinToString(", ")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ModuleStrings.configureModulesTitle(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("modules_settings_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = ModuleStrings.back(language))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Category, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Column {
                            Text(
                                profile.displayName.resolve(language),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                ModuleStrings.configureModulesSubtitle(language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    ModuleStrings.sectionOptional(language),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(toggleableModules, key = { it.id.key }) { spec ->
                val isEnabled = spec.id in enabledModules
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(spec.title.resolve(language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    spec.description.resolve(language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { onToggleModule(spec.id, it) },
                            modifier = Modifier.testTag("toggle_module_${spec.id.key}")
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            ModuleStrings.tr("Industry Settings", "የዘርፍ ቅንብሮች", "Qindaa'ina Damee", language),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (profile.rules.supportsServiceCharge || BusinessModuleId.RESTAURANT_TABLES_ORDERS in enabledModules) {
                            OutlinedTextField(
                                value = serviceChargeText,
                                onValueChange = { serviceChargeText = it },
                                label = { Text(ModuleStrings.serviceChargeLabel(language)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (BusinessModuleId.CASHIER_SHIFTS in enabledModules) {
                            OutlinedTextField(
                                value = terminalText,
                                onValueChange = { terminalText = it },
                                label = { Text(ModuleStrings.terminalLabel(language)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (BusinessModuleId.PHARMACY_RX in enabledModules || BusinessModuleId.BATCH_FEFO in enabledModules) {
                            OutlinedTextField(
                                value = regulatoryText,
                                onValueChange = { regulatoryText = it },
                                label = { Text(ModuleStrings.regulatoryTitle(language)) },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (profile.profileId == "other" || BusinessModuleId.PROJECT_SALES in enabledModules) {
                            OutlinedTextField(
                                value = customAttrText,
                                onValueChange = { customAttrText = it },
                                label = { Text(ModuleStrings.customAttrTitle(language)) },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Button(
                            onClick = {
                                val bps = ((serviceChargeText.toDoubleOrNull() ?: 0.0) * 100.0).toInt().coerceIn(0, 5000)
                                val customAttrs = customAttrText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                onSaveConfig(bps, terminalText.trim().ifBlank { "Terminal 1" }, regulatoryText.trim(), customAttrs)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("modules_settings_save_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Text(ModuleStrings.save(language), modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }
}
