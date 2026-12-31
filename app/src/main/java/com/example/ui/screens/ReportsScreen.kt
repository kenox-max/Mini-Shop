package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.category.LocalCategoryProfile
import com.example.core.export.formatMoney
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.LocalizedUnitSpec
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.core.i18n.localizeExpenseCategory
import com.example.core.i18n.localizePaymentMethod
import com.example.core.i18n.localizeStockReason
import com.example.core.security.AppPermission
import com.example.core.security.LocalPermissionSession
import com.example.core.security.ShopSettings
import com.example.core.time.EthiopianCalendar
import com.example.core.time.EthiopianDate
import com.example.core.time.GregorianDate
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.PendingReconciliationItem
import com.example.data.local.ProductEntity
import com.example.data.local.ReportSnapshot
import com.example.ui.ReportCalendarMode
import com.example.ui.ReportPeriod
import com.example.ui.theme.JetBrainsMono
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    settings: ShopSettings,
    period: ReportPeriod,
    snapshot: ReportSnapshot?,
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    calendarMode: ReportCalendarMode = ReportCalendarMode.GREGORIAN,
    measurementUnits: List<MeasurementUnitEntity> = emptyList(),
    pendingReconciliations: List<PendingReconciliationItem> = emptyList(),
    products: List<ProductEntity> = emptyList(),
    onSelectCalendarMode: (ReportCalendarMode) -> Unit = {},
    onReconcileItem: (saleItemId: Long, actualQtyMilli: Long) -> Unit = { _, _ -> },
    onSelectPeriod: (ReportPeriod, Long?, Long?) -> Unit,
    onExportCsv: (ReportSnapshot) -> Unit,
    onExportPdf: (ReportSnapshot) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profile = LocalCategoryProfile.current
    val permissionSession = LocalPermissionSession.current
    val canViewProfit = permissionSession.has(AppPermission.FINANCIAL_VIEW_PROFIT)
    val canViewCost = permissionSession.has(AppPermission.FINANCIAL_VIEW_PURCHASE_COST) || canViewProfit
    val cur = settings.currency
    val customUnitSpecs = remember(measurementUnits) {
        measurementUnits.map { LocalizedUnitSpec(it.unitId, it.nameEn, it.nameAm, it.nameOm, it.symbol, it.sortOrder) }
    }
    val productsById = remember(products) { products.associateBy { it.id } }
    var showDatePicker by remember { mutableStateOf(false) }
    var reconcilingItem by remember { mutableStateOf<PendingReconciliationItem?>(null) }
    val recDateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }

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
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("reports_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val periods = listOf(
                    ReportPeriod.TODAY to strings.periodToday,
                    ReportPeriod.YESTERDAY to strings.periodYesterday,
                    ReportPeriod.WEEK to strings.periodWeek,
                    ReportPeriod.MONTH to strings.periodMonth,
                    ReportPeriod.YEAR to strings.periodYear,
                    ReportPeriod.CUSTOM to strings.periodCustom
                )
                LazyRow(
                    modifier = Modifier.testTag("report_period_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.calendarModeLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                    FilterChip(
                        selected = calendarMode == ReportCalendarMode.GREGORIAN,
                        onClick = { onSelectCalendarMode(ReportCalendarMode.GREGORIAN) },
                        label = { Text(strings.calendarGregorian) },
                        modifier = Modifier.testTag("calendar_mode_gregorian")
                    )
                    FilterChip(
                        selected = calendarMode == ReportCalendarMode.ETHIOPIAN,
                        onClick = { onSelectCalendarMode(ReportCalendarMode.ETHIOPIAN) },
                        label = { Text(strings.calendarEthiopian) },
                        modifier = Modifier.testTag("calendar_mode_ethiopian")
                    )
                }
            }

            if (snapshot != null) {
                item {
                    val primaryRangeText = remember(snapshot.startMs, snapshot.endMs, calendarMode, currentLanguage) {
                        formatRangeSummary(snapshot.startMs, snapshot.endMs, calendarMode, currentLanguage)
                    }
                    val secondaryMode = if (calendarMode == ReportCalendarMode.ETHIOPIAN) {
                        ReportCalendarMode.GREGORIAN
                    } else {
                        ReportCalendarMode.ETHIOPIAN
                    }
                    val secondaryRangeText = remember(snapshot.startMs, snapshot.endMs, secondaryMode, currentLanguage) {
                        formatRangeSummary(snapshot.startMs, snapshot.endMs, secondaryMode, currentLanguage)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().testTag("active_report_period_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${strings.activePeriodLabel}: $primaryRangeText",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = secondaryRangeText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "${strings.realizedProfitTitle} (${settings.costingMethod})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (!canViewProfit) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = "Profit hidden by owner",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!canViewProfit) {
                                Text(
                                    text = "Profit & cost numbers are locked by the business owner.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canViewProfit && snapshot.hasUnresolvedProfit) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.WarningAmber,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = "${strings.unresolvedProfitWarning} (${snapshot.unresolvedItemsCount} • ${formatMoney(snapshot.unresolvedRevenueCents, cur)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                            ReportRow(strings.grossSales, formatMoney(snapshot.grossSalesCents, cur))
                            if (snapshot.flexibleSalesCount > 0 || snapshot.flexibleSalesRevenueCents > 0L) {
                                ReportRow(strings.normalSalesRevenueLabel, formatMoney(snapshot.normalSalesRevenueCents, cur))
                                ReportRow(
                                    "${strings.flexibleSalesRevenueLabel} (${snapshot.flexibleSalesCount})",
                                    formatMoney(snapshot.flexibleSalesRevenueCents, cur)
                                )
                            }
                            ReportRow(strings.discount, formatMoney(snapshot.totalDiscountsCents, cur))
                            ReportRow(strings.taxLabel, formatMoney(snapshot.taxCollectedCents, cur))
                            ReportRow(strings.netSales, formatMoney(snapshot.netSalesCents, cur), bold = true)
                            ReportRow(strings.cogs, if (canViewCost) formatMoney(snapshot.cogsCents, cur) else "••••••")
                            ReportRow(strings.grossProfit, if (canViewProfit) formatMoney(snapshot.grossProfitCents, cur) else "••••••")
                            ReportRow(strings.expenses, formatMoney(snapshot.expensesCents, cur))
                            HorizontalDivider()
                            ReportRow(
                                strings.netProfit,
                                if (canViewProfit) formatMoney(snapshot.netProfitCents, cur) else "••••••",
                                bold = true,
                                highlight = canViewProfit
                            )
                            ReportRow(
                                if (period == ReportPeriod.TODAY) profile.terms.soldToday.resolve(currentLanguage)
                                else strings.completedSales,
                                "${snapshot.completedSalesCount} (${strings.refundedCountLabel}: ${snapshot.refundedSalesCount})"
                            )
                        }
                    }
                }

                if (pendingReconciliations.isNotEmpty()) {
                    item {
                        Text(
                            text = "${strings.pendingReconciliationTitle} (${pendingReconciliations.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    items(pendingReconciliations, key = { "rec_${it.saleItemId}" }) { rec ->
                        val unitSym = MeasurementUnitsCatalog.symbolFor(rec.sellingUnitId, customUnitSpecs)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val recProductName = productsById[rec.productId]?.displayName(currentLanguage.code) ?: rec.productName
                                    Text(
                                        text = "$recProductName • ${rec.portionLabel.ifBlank { strings.portionPresetNameLabel }}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "#${rec.receiptNumber} • ${recDateFormat.format(Date(rec.saleCreatedAt))} • ${formatMoney(rec.lineTotalCents, cur)} ($unitSym)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { reconcilingItem = rec },
                                    modifier = Modifier.testTag("reconcile_item_${rec.saleItemId}")
                                ) {
                                    Text(strings.reconcileActionLabel)
                                }
                            }
                        }
                    }
                }

                item {
                    Card(modifier = Modifier.fillMaxWidth().testTag("inventory_movements_summary_card")) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(strings.inventoryMovementsSummaryTitle, style = MaterialTheme.typography.titleMedium)
                            ReportRow(strings.stockMovements, snapshot.stockMovementsCount.toString())
                            ReportRow(
                                "${strings.stockInLabel} / ${strings.stockOutLabel}",
                                "+${UnitConversionCalculator.formatScaledMilli(snapshot.stockInMilli)} / -${UnitConversionCalculator.formatScaledMilli(snapshot.stockOutMilli)}"
                            )
                            if (snapshot.recentMovements.isNotEmpty()) {
                                HorizontalDivider()
                                snapshot.recentMovements.take(5).forEach { mv ->
                                    val prefix = if (mv.deltaQtyMilli >= 0L) "+" else ""
                                    val dateStr = formatDateEpoch(mv.createdAt, calendarMode, currentLanguage)
                                    val mvProductName = productsById[mv.productId]?.displayName(currentLanguage.code) ?: mv.productNameSnapshot
                                    val localizedReason = strings.localizeStockReason(mv.reason)
                                    val actorLabel = when {
                                        mv.actorRole.isBlank() -> ""
                                        mv.actorRole.equals("OWNER", ignoreCase = true) -> " • Owner"
                                        else -> " • ${mv.actorRole}"
                                    }
                                    ReportRow(
                                        "$mvProductName • $localizedReason$actorLabel ($dateStr)",
                                        "$prefix${UnitConversionCalculator.formatScaledMilli(mv.deltaQtyMilli)}"
                                    )
                                }
                            }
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
                            ReportRow(strings.inventoryCostValue, if (canViewCost) formatMoney(snapshot.inventoryCostValuationCents, cur) else "••••••")
                            ReportRow(strings.inventoryRetailValue, formatMoney(snapshot.inventoryRetailValuationCents, cur))
                            ReportRow(strings.expectedTotalProfitLabel, if (canViewProfit) formatMoney(snapshot.expectedInventoryProfitCents, cur) else "••••••", bold = true, highlight = canViewProfit)
                            HorizontalDivider()
                            Text(strings.purchasesSummaryTitle, style = MaterialTheme.typography.titleMedium)
                            ReportRow(strings.ordersCountLabel, snapshot.purchasesCount.toString())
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
                                    ReportRow(strings.localizePaymentMethod(method), formatMoney(total, cur))
                                }
                            }
                        }
                    }
                }

                if (snapshot.lowStockProducts.isNotEmpty() || snapshot.expiringProducts.isNotEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (snapshot.lowStockProducts.isNotEmpty()) {
                                    Text(
                                        "${profile.terms.lowStockAlert.resolve(currentLanguage)} (${snapshot.lowStockCount})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    snapshot.lowStockProducts.take(8).forEach { prod ->
                                        val unitLabel = MeasurementUnitsCatalog.localize(prod.unit, currentLanguage, customUnitSpecs)
                                        Text("• ${prod.displayName(currentLanguage.code)}: ${UnitConversionCalculator.formatScaledMilli(prod.stockQtyMilli)} $unitLabel (min ${prod.lowStockThreshold})", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (profile.rules.tracksExpiry && snapshot.expiringProducts.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "${profile.terms.expiringAlert.resolve(currentLanguage)} (${snapshot.expiringSoonCount + snapshot.expiredCount})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    snapshot.expiringProducts.take(8).forEach { prod ->
                                        val expStr = prod.expiryDateMs?.let { formatDateEpoch(it, calendarMode, currentLanguage) } ?: ""
                                        val unitLabel = MeasurementUnitsCatalog.localize(prod.unit, currentLanguage, customUnitSpecs)
                                        Text("• ${prod.displayName(currentLanguage.code)}: $expStr (${UnitConversionCalculator.formatScaledMilli(prod.stockQtyMilli)} $unitLabel)", style = MaterialTheme.typography.bodyMedium)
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
                                            Text(strings.localizeExpenseCategory(cat.category), style = MaterialTheme.typography.bodyMedium)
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
                        Text(
                            "${profile.terms.itemSingular.resolve(currentLanguage)} Profit",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(snapshot.productProfits, key = { it.productId }) { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val profitProdName = productsById[item.productId]?.displayName(currentLanguage.code) ?: item.productName
                                        Text(profitProdName, style = MaterialTheme.typography.titleMedium)
                                        if (!item.isProfitComplete) {
                                            Badge { Text("${item.unresolvedCount} ${strings.unresolvedSaleBadge}") }
                                        }
                                    }
                                    val unitLabel = MeasurementUnitsCatalog.localize(item.sellingUnitId, currentLanguage, customUnitSpecs)
                                    val soldStr = UnitConversionCalculator.formatScaledMilli(item.unitsSoldMilli)
                                    Text(
                                        if (canViewCost) "$soldStr $unitLabel • ${formatMoney(item.revenueCents, cur)} • ${strings.cogs}: ${formatMoney(item.cogsCents, cur)}"
                                        else "$soldStr $unitLabel • ${formatMoney(item.revenueCents, cur)} • ${strings.cogs}: ••••",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        if (canViewProfit) formatMoney(item.profitCents, cur) else "••••••",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                        color = if (!canViewProfit) MaterialTheme.colorScheme.onSurfaceVariant
                                        else if (item.profitCents >= 0L) MaterialTheme.colorScheme.tertiary
                                        else MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        if (canViewProfit) "${String.format(Locale.US, "%.1f", item.marginPercent)}%" else "Locked",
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
        ReportDateRangeDialog(
            initialStartMs = snapshot?.startMs ?: System.currentTimeMillis(),
            initialEndMs = snapshot?.endMs ?: System.currentTimeMillis(),
            calendarMode = calendarMode,
            currentLanguage = currentLanguage,
            onDismiss = { showDatePicker = false },
            onApply = { startMs, endMs ->
                onSelectPeriod(ReportPeriod.CUSTOM, startMs, endMs)
                showDatePicker = false
            }
        )
    }

    reconcilingItem?.let { rec ->
        val prod = products.firstOrNull { it.id == rec.productId }
        val unitSym = MeasurementUnitsCatalog.symbolFor(rec.sellingUnitId, customUnitSpecs)
        var qtyInput by remember(rec.saleItemId) {
            mutableStateOf(
                if (prod != null && prod.defaultPortionQtyMilli > 0L) {
                    UnitConversionCalculator.formatScaledMilli(prod.defaultPortionQtyMilli)
                } else ""
            )
        }
        val parsedMilli = UnitConversionCalculator.parseDecimalToMilli(qtyInput)
        val allowNeg = settings.allowNegativeStock
        val stockOk = parsedMilli != null && parsedMilli > 0L &&
            (allowNeg || prod == null || parsedMilli <= prod.stockQtyMilli)

        Dialog(onDismissRequest = { reconcilingItem = null }) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.reconcileDialogTitle, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${prod?.displayName(currentLanguage.code) ?: rec.productName} (${rec.portionLabel}) • #${rec.receiptNumber}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${formatMoney(rec.lineTotalCents, cur)}" +
                            (prod?.let { " • ${strings.stockQty}: ${UnitConversionCalculator.formatScaledMilli(it.stockQtyMilli)} $unitSym" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = { Text("${strings.dispensedQtyLabel} ($unitSym)") },
                        placeholder = { Text(strings.placeholderQtySample) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reconcile_qty_input")
                    )
                    if (parsedMilli != null && parsedMilli > 0L && prod != null) {
                        val estCogs = BigDecimal(prod.costPriceCents)
                            .multiply(BigDecimal(parsedMilli))
                            .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                            .toLong()
                        val estProfit = rec.lineTotalCents - estCogs
                        val remStock = prod.stockQtyMilli - parsedMilli
                        val cogsText = if (canViewCost) formatMoney(estCogs, cur) else "••••••"
                        val profitText = if (canViewProfit) formatMoney(estProfit, cur) else "••••••"
                        Text(
                            text = "${strings.cogs}: $cogsText • ${strings.grossProfit}: $profitText • ${UnitConversionCalculator.formatScaledMilli(remStock)} $unitSym",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!stockOk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { reconcilingItem = null }) { Text(strings.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                parsedMilli?.let { qm ->
                                    onReconcileItem(rec.saleItemId, qm)
                                    reconcilingItem = null
                                }
                            },
                            enabled = stockOk,
                            modifier = Modifier.testTag("confirm_reconcile_button")
                        ) { Text(strings.confirm) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportDateRangeDialog(
    initialStartMs: Long,
    initialEndMs: Long,
    calendarMode: ReportCalendarMode,
    currentLanguage: AppLanguage,
    onDismiss: () -> Unit,
    onApply: (Long, Long) -> Unit
) {
    val strings = LocalAppStrings.current
    var dialogMode by remember(calendarMode) { mutableStateOf(calendarMode) }

    val initEthStart = remember(initialStartMs) { EthiopianCalendar.epochMillisToEthiopian(initialStartMs) }
    val initEthEnd = remember(initialEndMs) { EthiopianCalendar.epochMillisToEthiopian(initialEndMs) }
    val initGregStart = remember(initialStartMs) { EthiopianCalendar.epochMillisToGregorian(initialStartMs) }
    val initGregEnd = remember(initialEndMs) { EthiopianCalendar.epochMillisToGregorian(initialEndMs) }

    var startYear by remember(dialogMode) {
        mutableIntStateOf(if (dialogMode == ReportCalendarMode.ETHIOPIAN) initEthStart.year else initGregStart.year)
    }
    var startMonth by remember(dialogMode) {
        mutableIntStateOf(if (dialogMode == ReportCalendarMode.ETHIOPIAN) initEthStart.month else initGregStart.month)
    }
    var startDay by remember(dialogMode) {
        mutableIntStateOf(if (dialogMode == ReportCalendarMode.ETHIOPIAN) initEthStart.day else initGregStart.day)
    }

    var endYear by remember(dialogMode) {
        mutableIntStateOf(if (dialogMode == ReportCalendarMode.ETHIOPIAN) initEthEnd.year else initGregEnd.year)
    }
    var endMonth by remember(dialogMode) {
        mutableIntStateOf(if (dialogMode == ReportCalendarMode.ETHIOPIAN) initEthEnd.month else initGregEnd.month)
    }
    var endDay by remember(dialogMode) {
        mutableIntStateOf(if (dialogMode == ReportCalendarMode.ETHIOPIAN) initEthEnd.day else initGregEnd.day)
    }

    val clampedStartDay = if (dialogMode == ReportCalendarMode.ETHIOPIAN) {
        startDay.coerceIn(1, EthiopianCalendar.daysInEthiopianMonth(startYear, startMonth))
    } else {
        startDay.coerceIn(1, EthiopianCalendar.daysInGregorianMonth(startYear, startMonth))
    }
    val clampedEndDay = if (dialogMode == ReportCalendarMode.ETHIOPIAN) {
        endDay.coerceIn(1, EthiopianCalendar.daysInEthiopianMonth(endYear, endMonth))
    } else {
        endDay.coerceIn(1, EthiopianCalendar.daysInGregorianMonth(endYear, endMonth))
    }

    val startMs = if (dialogMode == ReportCalendarMode.ETHIOPIAN) {
        EthiopianCalendar.ethiopianToStartOfDayMillis(EthiopianDate(startYear, startMonth, clampedStartDay))
    } else {
        EthiopianCalendar.gregorianToStartOfDayMillis(GregorianDate(startYear, startMonth, clampedStartDay))
    }
    val endMs = if (dialogMode == ReportCalendarMode.ETHIOPIAN) {
        EthiopianCalendar.ethiopianToEndOfDayMillis(EthiopianDate(endYear, endMonth, clampedEndDay))
    } else {
        EthiopianCalendar.gregorianToEndOfDayMillis(GregorianDate(endYear, endMonth, clampedEndDay))
    }
    val isRangeValid = startMs <= endMs

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.selectDateRangeTitle, style = MaterialTheme.typography.titleLarge)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = dialogMode == ReportCalendarMode.GREGORIAN,
                        onClick = { dialogMode = ReportCalendarMode.GREGORIAN },
                        label = { Text(strings.calendarGregorian) },
                        modifier = Modifier.testTag("dialog_calendar_gregorian")
                    )
                    FilterChip(
                        selected = dialogMode == ReportCalendarMode.ETHIOPIAN,
                        onClick = { dialogMode = ReportCalendarMode.ETHIOPIAN },
                        label = { Text(strings.calendarEthiopian) },
                        modifier = Modifier.testTag("dialog_calendar_ethiopian")
                    )
                }

                CalendarDateSelectorBlock(
                    title = strings.startDateLabel,
                    year = startYear,
                    month = startMonth,
                    day = clampedStartDay,
                    isEthiopian = dialogMode == ReportCalendarMode.ETHIOPIAN,
                    language = currentLanguage,
                    tagPrefix = "start",
                    onYearChange = { startYear = it },
                    onMonthChange = { startMonth = it },
                    onDayChange = { startDay = it }
                )

                HorizontalDivider()

                CalendarDateSelectorBlock(
                    title = strings.endDateLabel,
                    year = endYear,
                    month = endMonth,
                    day = clampedEndDay,
                    isEthiopian = dialogMode == ReportCalendarMode.ETHIOPIAN,
                    language = currentLanguage,
                    tagPrefix = "end",
                    onYearChange = { endYear = it },
                    onMonthChange = { endMonth = it },
                    onDayChange = { endDay = it }
                )

                if (!isRangeValid) {
                    Text(
                        text = strings.invalidDateRangeError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onApply(startMs, endMs) },
                        enabled = isRangeValid,
                        modifier = Modifier.testTag("apply_custom_range_btn")
                    ) { Text(strings.apply) }
                }
            }
        }
    }
}

@Composable
private fun CalendarDateSelectorBlock(
    title: String,
    year: Int,
    month: Int,
    day: Int,
    isEthiopian: Boolean,
    language: AppLanguage,
    tagPrefix: String,
    onYearChange: (Int) -> Unit,
    onMonthChange: (Int) -> Unit,
    onDayChange: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    val maxMonth = if (isEthiopian) 13 else 12
    val maxDay = if (isEthiopian) {
        EthiopianCalendar.daysInEthiopianMonth(year, month)
    } else {
        EthiopianCalendar.daysInGregorianMonth(year, month)
    }
    var monthMenuExpanded by remember { mutableStateOf(false) }

    val primaryText = if (isEthiopian) {
        EthiopianCalendar.formatEthiopian(EthiopianDate(year, month, day), language)
    } else {
        EthiopianCalendar.formatGregorian(GregorianDate(year, month, day), language)
    }
    val equivalentText = if (isEthiopian) {
        EthiopianCalendar.formatGregorian(EthiopianCalendar.ethiopianToGregorian(EthiopianDate(year, month, day)), language)
    } else {
        EthiopianCalendar.formatEthiopian(EthiopianCalendar.gregorianToEthiopian(GregorianDate(year, month, day)), language)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(
            text = "$primaryText ($equivalentText)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Year stepper
            OutlinedButton(
                onClick = { onYearChange((year - 1).coerceAtLeast(1900)) },
                modifier = Modifier.testTag("${tagPrefix}_year_dec")
            ) { Text("-") }
            Text(
                text = "${strings.yearLabel}: $year",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            OutlinedButton(
                onClick = { onYearChange((year + 1).coerceAtMost(2150)) },
                modifier = Modifier.testTag("${tagPrefix}_year_inc")
            ) { Text("+") }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                val monthName = if (isEthiopian) {
                    EthiopianCalendar.ethiopianMonthName(month, language)
                } else {
                    EthiopianCalendar.gregorianMonthName(month, language)
                }
                OutlinedButton(
                    onClick = { monthMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth().testTag("${tagPrefix}_month_btn")
                ) {
                    Text("${strings.monthLabel}: $monthName ($month)")
                }
                DropdownMenu(
                    expanded = monthMenuExpanded,
                    onDismissRequest = { monthMenuExpanded = false }
                ) {
                    (1..maxMonth).forEach { m ->
                        val label = if (isEthiopian) {
                            EthiopianCalendar.ethiopianMonthName(m, language)
                        } else {
                            EthiopianCalendar.gregorianMonthName(m, language)
                        }
                        DropdownMenuItem(
                            text = { Text("$m. $label") },
                            onClick = {
                                onMonthChange(m)
                                monthMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(
                    onClick = { onDayChange(if (day > 1) day - 1 else maxDay) },
                    modifier = Modifier.testTag("${tagPrefix}_day_dec")
                ) { Text("-") }
                Text(
                    text = "${strings.dayLabel}: $day",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                OutlinedButton(
                    onClick = { onDayChange(if (day < maxDay) day + 1 else 1) },
                    modifier = Modifier.testTag("${tagPrefix}_day_inc")
                ) { Text("+") }
            }
        }
    }
}

private fun formatDateEpoch(
    epochMs: Long,
    calendarMode: ReportCalendarMode,
    language: AppLanguage
): String {
    return if (calendarMode == ReportCalendarMode.ETHIOPIAN) {
        EthiopianCalendar.formatEthiopian(EthiopianCalendar.epochMillisToEthiopian(epochMs), language)
    } else {
        EthiopianCalendar.formatGregorian(EthiopianCalendar.epochMillisToGregorian(epochMs), language)
    }
}

private fun formatRangeSummary(
    startMs: Long,
    endMs: Long,
    calendarMode: ReportCalendarMode,
    language: AppLanguage
): String = "${formatDateEpoch(startMs, calendarMode, language)} — ${formatDateEpoch(endMs, calendarMode, language)}"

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
