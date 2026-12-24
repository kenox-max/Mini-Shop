package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.category.BusinessModuleId
import com.example.core.category.DashboardWidgetId
import com.example.core.category.ModuleStrings
import com.example.core.export.formatMoney
import com.example.core.i18n.AppLanguage
import com.example.data.local.ModuleDashboardCounters

@Composable
fun DashboardModuleWidgetsSection(
    widgetIds: List<DashboardWidgetId>,
    enabledModules: Set<BusinessModuleId>,
    counters: ModuleDashboardCounters,
    currency: String,
    language: AppLanguage,
    onOpenPharmacy: () -> Unit,
    onOpenElectronics: () -> Unit,
    onOpenVariants: () -> Unit,
    onOpenRestaurant: () -> Unit,
    onOpenShiftsPromos: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenModulesSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        widgetIds.distinct().forEach { widgetId ->
            when (widgetId) {
                DashboardWidgetId.PHARMACY_OPERATIONS_CARD -> {
                    if (BusinessModuleId.BATCH_FEFO in enabledModules || BusinessModuleId.PHARMACY_RX in enabledModules) {
                        ModuleSummaryCard(
                            icon = Icons.Default.Medication,
                            title = ModuleStrings.widgetPharmacyTitle(language),
                            stats = listOf(
                                "Expired: ${counters.batchExpiredCount}",
                                "Near Expiry: ${counters.batchExpiringSoonCount}",
                                "Recalled: ${counters.batchRecalledCount}",
                                "Pending Rx: ${counters.pendingRxCount}",
                                "Controlled: ${counters.controlledRxCount}"
                            ),
                            actionLabel = ModuleStrings.openWorkspace(language),
                            testTag = "widget_pharmacy_card",
                            onClick = onOpenPharmacy
                        )
                    }
                }
                DashboardWidgetId.ELECTRONICS_OPERATIONS_CARD -> {
                    if (BusinessModuleId.SERIAL_WARRANTY in enabledModules || BusinessModuleId.REPAIR_SERVICE in enabledModules) {
                        ModuleSummaryCard(
                            icon = Icons.Default.Build,
                            title = ModuleStrings.widgetElectronicsTitle(language),
                            stats = listOf(
                                "In Stock Units: ${counters.serialInStockCount}",
                                "Warranty <30d: ${counters.warrantyExpiringSoonCount}",
                                "Open Repairs: ${counters.openRepairCount}"
                            ),
                            actionLabel = ModuleStrings.openWorkspace(language),
                            testTag = "widget_electronics_card",
                            onClick = onOpenElectronics
                        )
                    }
                }
                DashboardWidgetId.VARIANTS_OVERVIEW_CARD -> {
                    if (BusinessModuleId.PRODUCT_VARIANTS in enabledModules) {
                        ModuleSummaryCard(
                            icon = Icons.Default.Style,
                            title = ModuleStrings.widgetVariantsTitle(language),
                            stats = listOf(
                                "Variants: ${counters.variantCount}",
                                "Low Stock: ${counters.lowStockVariantCount}"
                            ),
                            actionLabel = ModuleStrings.openWorkspace(language),
                            testTag = "widget_variants_card",
                            onClick = onOpenVariants
                        )
                    }
                }
                DashboardWidgetId.RESTAURANT_OPERATIONS_CARD -> {
                    if (BusinessModuleId.RESTAURANT_TABLES_ORDERS in enabledModules || BusinessModuleId.RECIPES_WASTE in enabledModules) {
                        ModuleSummaryCard(
                            icon = Icons.Default.Restaurant,
                            title = ModuleStrings.widgetRestaurantTitle(language),
                            stats = listOf(
                                "Active Orders: ${counters.activeOrderCount}",
                                "Pending Kitchen: ${counters.pendingKitchenCount}",
                                "Tables: ${counters.occupiedTableCount}/${counters.totalTableCount}",
                                "Waste Today: ${formatMoney(counters.wasteTodayCents, currency)}"
                            ),
                            actionLabel = ModuleStrings.openWorkspace(language),
                            testTag = "widget_restaurant_card",
                            onClick = onOpenRestaurant
                        )
                    }
                }
                DashboardWidgetId.SHIFTS_PROMOS_CARD -> {
                    if (BusinessModuleId.CASHIER_SHIFTS in enabledModules || BusinessModuleId.PROMOTIONS in enabledModules) {
                        ModuleSummaryCard(
                            icon = Icons.Default.PointOfSale,
                            title = ModuleStrings.widgetShiftsTitle(language),
                            stats = listOf(
                                "Open Shifts: ${counters.openShiftCount}",
                                "Active Promos: ${counters.activePromoCount}"
                            ),
                            actionLabel = ModuleStrings.openWorkspace(language),
                            testTag = "widget_shifts_card",
                            onClick = onOpenShiftsPromos
                        )
                    }
                }
                DashboardWidgetId.HARDWARE_PROJECTS_CARD -> {
                    ModuleSummaryCard(
                        icon = Icons.Default.Construction,
                        title = ModuleStrings.widgetHardwareTitle(language),
                        stats = listOf(
                            ModuleStrings.tr("Bulk units & dimensions enabled", "ጅምላ መለኪያ እና ልኬት ንቁ ነው", "Safartuun jumlaa banaa dha", language)
                        ),
                        actionLabel = ModuleStrings.openWorkspace(language),
                        testTag = "widget_hardware_card",
                        onClick = onOpenInventory
                    )
                }
                DashboardWidgetId.BOOKSHOP_CATALOG_CARD -> {
                    ModuleSummaryCard(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = ModuleStrings.widgetBookshopTitle(language),
                        stats = listOf(
                            ModuleStrings.tr("ISBN, author & bundles ready", "ISBN፣ ደራሲ እና ስብስቦች ዝግጁ ናቸው", "ISBN, barreessaa fi tuutni qophii dha", language)
                        ),
                        actionLabel = ModuleStrings.openWorkspace(language),
                        testTag = "widget_bookshop_card",
                        onClick = onOpenInventory
                    )
                }
                DashboardWidgetId.OTHER_PROFILE_CARD -> {
                    ModuleSummaryCard(
                        icon = Icons.Default.Extension,
                        title = ModuleStrings.widgetOtherTitle(language),
                        stats = listOf(
                            "${enabledModules.size} active modules"
                        ),
                        actionLabel = ModuleStrings.tr("Configure", "አስተካክል", "Qindeessi", language),
                        testTag = "widget_other_card",
                        onClick = onOpenModulesSettings
                    )
                }
                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleSummaryCard(
    icon: ImageVector,
    title: String,
    stats: List<String>,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onClick) {
                    Text(actionLabel)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                stats.forEach { stat ->
                    AssistChip(onClick = onClick, label = { Text(stat, style = MaterialTheme.typography.labelMedium) })
                }
            }
        }
    }
}
