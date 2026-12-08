package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.R
import com.example.core.export.formatMoney
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.security.ShopSettings
import com.example.core.security.UserRole
import com.example.data.local.ReportSnapshot
import com.example.data.local.SaleEntity
import com.example.ui.components.KpiCard
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.RoleStatusChip
import com.example.ui.components.ThemeToggleButton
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
    onOpenReceipt: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val cur = settings.currency
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    val heroGradient = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xE80A0D0B),
                Color(0xC00B5D3A),
                Color(0x330F7A4D)
            )
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = settings.shopName,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOf(strings.appName, settings.currency).joinToString(" • "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onOpenCalculator,
                        modifier = Modifier.testTag("dashboard_calculator_button")
                    ) {
                        Icon(Icons.Default.Calculate, contentDescription = strings.calculatorTitle)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                    Spacer(Modifier.weight(1f))
                    RoleStatusChip(role = currentRole, onClick = onRoleChipClick)
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_shop_hero_1796410842778),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(heroGradient)
                        .padding(18.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.todaySales,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFB7F7D4)
                            )
                            Text(
                                text = formatMoney(todaySnapshot?.netSalesCents ?: 0L, cur),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMono
                                ),
                                color = Color.White
                            )
                        }
                        Button(
                            onClick = { onNavigate(AppRoute.Pos) },
                            modifier = Modifier.testTag("hero_new_sale_button")
                        ) {
                            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.newSale)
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

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiCard(
                    title = strings.todayProfit,
                    value = formatMoney(todaySnapshot?.netProfitCents ?: 0L, cur),
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = strings.activeProducts,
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
                    title = strings.lowStockAlert,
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
                        Text(strings.emptyShopTitle, style = MaterialTheme.typography.titleLarge)
                        Text(
                            strings.emptyShopSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onNavigate(AppRoute.Inventory) },
                                modifier = Modifier.testTag("empty_add_product_button")
                            ) {
                                Text(strings.addProduct)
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
                        title = strings.addProduct,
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
                    Spacer(Modifier.weight(1f))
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
                            Text(
                                text = "${sale.receiptNumber} (${sale.status})",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono)
                            )
                            Text(
                                text = "$timeStr • ${sale.paymentMethod}",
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
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (locked) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Owner locked",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
