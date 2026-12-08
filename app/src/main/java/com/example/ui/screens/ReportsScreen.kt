package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.export.formatMoney
import com.example.core.i18n.LocalAppStrings
import com.example.core.security.ShopSettings
import com.example.data.local.ReportSnapshot
import com.example.ui.ReportPeriod
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    settings: ShopSettings,
    period: ReportPeriod,
    snapshot: ReportSnapshot?,
    onSelectPeriod: (ReportPeriod, Long?, Long?) -> Unit,
    onExportCsv: (ReportSnapshot) -> Unit,
    onExportPdf: (ReportSnapshot) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val cur = settings.currency
    var showDatePicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.reportsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val periods = listOf(
                    ReportPeriod.TODAY to strings.periodToday,
                    ReportPeriod.WEEK to strings.periodWeek,
                    ReportPeriod.MONTH to strings.periodMonth,
                    ReportPeriod.YEAR to strings.periodYear,
                    ReportPeriod.CUSTOM to strings.periodCustom
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(periods) { (p, label) ->
                        FilterChip(
                            selected = period == p,
                            onClick = {
                                if (p == ReportPeriod.CUSTOM) {
                                    showDatePicker = true
                                } else {
                                    onSelectPeriod(p, null, null)
                                }
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("report_period_${p.name}")
                        )
                    }
                }
            }

            if (snapshot != null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportCsv(snapshot) },
                            modifier = Modifier.weight(1f).testTag("export_csv_button")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.exportCsv)
                        }
                        Button(
                            onClick = { onExportPdf(snapshot) },
                            modifier = Modifier.weight(1f).testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.exportPdf)
                        }
                    }
                }

                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "${strings.realizedProfitTitle} (${settings.costingMethod})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            ReportRow(strings.grossSales, formatMoney(snapshot.grossSalesCents, cur))
                            ReportRow(strings.discount, formatMoney(snapshot.totalDiscountsCents, cur))
                            ReportRow(strings.taxLabel, formatMoney(snapshot.taxCollectedCents, cur))
                            ReportRow(strings.netSales, formatMoney(snapshot.netSalesCents, cur), bold = true)
                            ReportRow(strings.cogs, formatMoney(snapshot.cogsCents, cur))
                            ReportRow(strings.grossProfit, formatMoney(snapshot.grossProfitCents, cur))
                            ReportRow(strings.expenses, formatMoney(snapshot.expensesCents, cur))
                            HorizontalDivider()
                            ReportRow(strings.netProfit, formatMoney(snapshot.netProfitCents, cur), bold = true, highlight = true)
                            ReportRow(strings.completedSales, "${snapshot.completedSalesCount} (Refunded: ${snapshot.refundedSalesCount})")
                        }
                    }
                }

                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(strings.expectedProfitTitle, style = MaterialTheme.typography.titleMedium)
                            ReportRow(strings.inventoryCostValue, formatMoney(snapshot.inventoryCostValuationCents, cur))
                            ReportRow(strings.inventoryRetailValue, formatMoney(snapshot.inventoryRetailValuationCents, cur))
                            ReportRow(strings.expectedTotalProfitLabel, formatMoney(snapshot.expectedInventoryProfitCents, cur), bold = true, highlight = true)
                            HorizontalDivider()
                            Text(strings.purchasesSummaryTitle, style = MaterialTheme.typography.titleMedium)
                            ReportRow("Orders", snapshot.purchasesCount.toString())
                            ReportRow(strings.total, formatMoney(snapshot.purchasesTotalCents, cur))
                            ReportRow(strings.paidAmount, formatMoney(snapshot.purchasesPaidCents, cur))
                            ReportRow(strings.receivables, formatMoney(snapshot.customerReceivablesCents, cur))
                            ReportRow(strings.payables, formatMoney(snapshot.supplierPayablesCents, cur))
                        }
                    }
                }

                if (snapshot.paymentMethodTotals.isNotEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(strings.paymentBreakdownTitle, style = MaterialTheme.typography.titleMedium)
                                snapshot.paymentMethodTotals.entries.sortedByDescending { it.value }.forEach { (method, total) ->
                                    ReportRow(method, formatMoney(total, cur))
                                }
                            }
                        }
                    }
                }

                if (snapshot.lowStockProducts.isNotEmpty() || snapshot.expiringProducts.isNotEmpty()) {
                    item {
                        val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (snapshot.lowStockProducts.isNotEmpty()) {
                                    Text("${strings.lowStockOnly} (${snapshot.lowStockCount})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                                    snapshot.lowStockProducts.take(8).forEach { prod ->
                                        Text("• ${prod.name}: ${prod.stockQty} ${prod.unit} (min ${prod.lowStockThreshold})", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (snapshot.expiringProducts.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("${strings.expiringSoonFilter} (${snapshot.expiringSoonCount + snapshot.expiredCount})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                                    snapshot.expiringProducts.take(8).forEach { prod ->
                                        val expStr = prod.expiryDateMs?.let { sdf.format(Date(it)) } ?: ""
                                        Text("• ${prod.name}: $expStr (${prod.stockQty} ${prod.unit})", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                if (snapshot.expenseByCategory.isNotEmpty()) {
                    item {
                        Text(strings.expenseBreakdownTitle, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        val maxExp = snapshot.expenseByCategory.maxOf { it.totalCents }.coerceAtLeast(1L)
                        val barColor = MaterialTheme.colorScheme.secondary
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                snapshot.expenseByCategory.forEach { cat ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(cat.category, style = MaterialTheme.typography.bodyMedium)
                                            Text(formatMoney(cat.totalCents, cur), style = MaterialTheme.typography.labelMedium)
                                        }
                                        val fraction = (cat.totalCents.toFloat() / maxExp.toFloat()).coerceIn(0.05f, 1f)
                                        Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
                                            drawRoundRect(
                                                color = trackColor,
                                                cornerRadius = CornerRadius(6f, 6f),
                                                size = Size(size.width, size.height)
                                            )
                                            drawRoundRect(
                                                color = barColor,
                                                cornerRadius = CornerRadius(6f, 6f),
                                                topLeft = Offset.Zero,
                                                size = Size(size.width * fraction, size.height)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (snapshot.productProfits.isNotEmpty()) {
                    item {
                        Text(strings.productProfitTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    items(snapshot.productProfits, key = { it.productId }) { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.productName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${item.unitsSold} units • Rev ${formatMoney(item.revenueCents, cur)} • COGS ${formatMoney(item.cogsCents, cur)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        formatMoney(item.profitCents, cur),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                    Text(
                                        "${String.format(Locale.US, "%.1f", item.marginPercent)}%",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val rangeState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val start = rangeState.selectedStartDateMillis
                    val end = rangeState.selectedEndDateMillis?.plus(86_399_999L)
                    if (start != null && end != null) {
                        onSelectPeriod(ReportPeriod.CUSTOM, start, end)
                    }
                    showDatePicker = false
                }) {
                    Text(strings.apply)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ReportRow(label: String, value: String, bold: Boolean = false, highlight: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge).copy(
                fontFamily = JetBrainsMono,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
