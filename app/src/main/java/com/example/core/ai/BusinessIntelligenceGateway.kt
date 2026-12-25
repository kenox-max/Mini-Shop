package com.example.core.ai

import com.example.core.export.formatMoney
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.localizeExpenseCategory
import com.example.core.i18n.localizePaymentMethod
import com.example.core.i18n.stringsFor
import com.example.core.security.AppPermission
import com.example.core.security.PermissionSession
import com.example.core.time.EthiopianCalendar
import com.example.core.time.EthiopianDate
import com.example.data.local.MiniShopRepository
import com.example.data.local.ReportSnapshot
import com.example.ui.MiniShopViewModel
import com.example.ui.ReportCalendarMode
import com.example.ui.ReportPeriod
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface BiQueryResult {
    data class Success(val factPack: VerifiedBusinessFactPack) : BiQueryResult
    data class Denied(val missingPermissions: List<AppPermission>) : BiQueryResult
    data class NotFound(val message: String) : BiQueryResult
}

/**
 * Read-only, PermissionSession-gated facade over Fen Shop's authoritative repositories.
 * - Never executes arbitrary SQL or modifies data.
 * - Never exposes pharmacy patient/prescription records or customer contact PII.
 * - Reuses MiniShopRepository.computeReportSnapshot and UnitConversionCalculator directly.
 */
class BusinessIntelligenceGateway(
    private val repository: MiniShopRepository
) {
    suspend fun execute(
        intent: AiQueryIntent,
        session: PermissionSession,
        language: AppLanguage,
        currency: String,
        calendarMode: ReportCalendarMode,
        nowMs: Long = System.currentTimeMillis()
    ): BiQueryResult {
        val text = AiAssistantStrings.get(language)
        if (!session.isActive) {
            return BiQueryResult.Denied(listOf(AppPermission.REPORTS_SALES))
        }

        return when (intent) {
            is AiQueryIntent.GeneralConversation ->
                BiQueryResult.NotFound(text.noDataForPeriod)

            is AiQueryIntent.SalesSummary -> {
                if (!session.hasAny(AppPermission.SALES_VIEW_HISTORY, AppPermission.REPORTS_SALES, AppPermission.FINANCIAL_VIEW_REVENUE)) {
                    return BiQueryResult.Denied(listOf(AppPermission.SALES_VIEW_HISTORY, AppPermission.REPORTS_SALES))
                }
                val (start, end, label) = resolveBounds(intent.period, calendarMode, nowMs, text)
                val snap = repository.computeReportSnapshot(start, end)
                buildSalesSummaryPack(snap, label, currency, text, language)
            }

            is AiQueryIntent.TopSellingProducts -> {
                if (!session.hasAny(AppPermission.SALES_VIEW_HISTORY, AppPermission.REPORTS_SALES)) {
                    return BiQueryResult.Denied(listOf(AppPermission.SALES_VIEW_HISTORY, AppPermission.REPORTS_SALES))
                }
                val (start, end, label) = resolveBounds(intent.period, calendarMode, nowMs, text)
                val snap = repository.computeReportSnapshot(start, end)
                val top = snap.productProfits.sortedByDescending { it.unitsSoldMilli }.take(8)
                val rows = top.map { p ->
                    FactRow(
                        title = p.productName,
                        subtitle = "${UnitConversionCalculator.formatScaledMilli(p.unitsSoldMilli)} ${p.sellingUnitId}",
                        value = formatMoney(p.revenueCents, currency)
                    )
                }
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = text.suggestedTopProducts,
                        periodLabel = label,
                        currency = currency,
                        metrics = listOf(
                            FactMetric(text.labelNetSales, formatMoney(snap.netSalesCents, currency), isPositiveHighlight = true),
                            FactMetric(text.labelCompletedSales, snap.completedSalesCount.toString())
                        ),
                        rows = rows,
                        dataNotes = if (rows.isEmpty()) text.noDataForPeriod else ""
                    )
                )
            }

            is AiQueryIntent.SalesTrend -> {
                if (!session.hasAny(AppPermission.SALES_VIEW_HISTORY, AppPermission.REPORTS_SALES)) {
                    return BiQueryResult.Denied(listOf(AppPermission.SALES_VIEW_HISTORY, AppPermission.REPORTS_SALES))
                }
                val (start, end, label) = resolveBounds(intent.period, calendarMode, nowMs, text)
                val snap = repository.computeReportSnapshot(start, end)
                val daily = repository.getDailySalesTotalsBetween(start, end)
                val df = SimpleDateFormat("MM/dd", Locale.US)
                val points = daily.takeLast(14).map { (dayMs, cents) ->
                    TrendBarPoint(
                        label = df.format(Date(dayMs)),
                        valueCents = cents,
                        formattedValue = formatMoney(cents, currency)
                    )
                }
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = text.labelNetSales,
                        periodLabel = label,
                        currency = currency,
                        metrics = listOf(
                            FactMetric(text.labelNetSales, formatMoney(snap.netSalesCents, currency), isPositiveHighlight = true),
                            FactMetric(text.labelCompletedSales, snap.completedSalesCount.toString())
                        ),
                        trendPoints = points,
                        dataNotes = if (points.isEmpty()) text.noDataForPeriod else ""
                    )
                )
            }

            is AiQueryIntent.ProfitSummary -> {
                if (!session.hasAny(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL)) {
                    return BiQueryResult.Denied(listOf(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL))
                }
                val (start, end, label) = resolveBounds(intent.period, calendarMode, nowMs, text)
                val snap = repository.computeReportSnapshot(start, end)
                val warnings = if (snap.hasUnresolvedProfit) listOf(text.unresolvedProfitWarning) else emptyList()
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = text.labelNetProfit,
                        periodLabel = label,
                        currency = currency,
                        metrics = listOf(
                            FactMetric(text.labelNetSales, formatMoney(snap.netSalesCents, currency)),
                            FactMetric(text.labelCogs, formatMoney(snap.cogsCents, currency)),
                            FactMetric(text.labelGrossProfit, formatMoney(snap.grossProfitCents, currency), isPositiveHighlight = snap.grossProfitCents >= 0L),
                            FactMetric(text.labelExpenses, formatMoney(snap.expensesCents, currency)),
                            FactMetric(text.labelNetProfit, formatMoney(snap.netProfitCents, currency), isPositiveHighlight = snap.netProfitCents >= 0L, isWarningHighlight = snap.netProfitCents < 0L)
                        ),
                        warnings = warnings
                    )
                )
            }

            is AiQueryIntent.ProfitMonthComparison -> {
                if (!session.hasAny(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL)) {
                    return BiQueryResult.Denied(listOf(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL))
                }
                val (curStart, curEnd, curLabel) = resolveBounds(AiTimePeriod.MONTH, calendarMode, nowMs, text)
                val (prevStart, prevEnd, prevLabel) = resolveBounds(AiTimePeriod.PREVIOUS_MONTH, calendarMode, nowMs, text)
                val curSnap = repository.computeReportSnapshot(curStart, curEnd)
                val prevSnap = repository.computeReportSnapshot(prevStart, prevEnd)
                val diff = curSnap.netProfitCents - prevSnap.netProfitCents
                val pctText = if (prevSnap.netProfitCents != 0L) {
                    val pct = BigDecimal(diff)
                        .multiply(BigDecimal(100))
                        .divide(BigDecimal(prevSnap.netProfitCents).abs(), 1, RoundingMode.HALF_UP)
                        .toPlainString()
                    " (${if (diff >= 0) "+" else ""}$pct%)"
                } else ""
                val warnings = buildList {
                    if (curSnap.hasUnresolvedProfit) add("$curLabel: ${text.unresolvedProfitWarning}")
                    if (prevSnap.hasUnresolvedProfit) add("$prevLabel: ${text.unresolvedProfitWarning}")
                }
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = "${text.labelNetProfit} — $curLabel vs $prevLabel",
                        periodLabel = "$curLabel vs $prevLabel",
                        currency = currency,
                        metrics = listOf(
                            FactMetric(text.labelThisMonth, formatMoney(curSnap.netProfitCents, currency), isPositiveHighlight = curSnap.netProfitCents >= 0L),
                            FactMetric(text.labelLastMonth, formatMoney(prevSnap.netProfitCents, currency)),
                            FactMetric(
                                text.labelChange,
                                "${if (diff >= 0) "+" else ""}${formatMoney(diff, currency)}$pctText",
                                isPositiveHighlight = diff >= 0L,
                                isWarningHighlight = diff < 0L
                            ),
                            FactMetric("${text.labelNetSales} ($curLabel)", formatMoney(curSnap.netSalesCents, currency)),
                            FactMetric("${text.labelNetSales} ($prevLabel)", formatMoney(prevSnap.netSalesCents, currency))
                        ),
                        warnings = warnings
                    )
                )
            }

            is AiQueryIntent.TopProfitProducts -> {
                if (!session.hasAny(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL)) {
                    return BiQueryResult.Denied(listOf(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL))
                }
                val (start, end, label) = resolveBounds(intent.period, calendarMode, nowMs, text)
                val snap = repository.computeReportSnapshot(start, end)
                val rows = snap.productProfits.take(8).map { p ->
                    val marginStr = String.format(Locale.US, "%.1f%%", p.marginPercent)
                    val note = if (!p.isProfitComplete) " · *" else ""
                    FactRow(
                        title = p.productName,
                        subtitle = "${UnitConversionCalculator.formatScaledMilli(p.unitsSoldMilli)} ${p.sellingUnitId} · $marginStr$note",
                        value = formatMoney(p.profitCents, currency)
                    )
                }
                val warnings = if (snap.hasUnresolvedProfit) listOf(text.unresolvedProfitWarning) else emptyList()
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = text.labelGrossProfit,
                        periodLabel = label,
                        currency = currency,
                        metrics = listOf(
                            FactMetric(text.labelGrossProfit, formatMoney(snap.grossProfitCents, currency), isPositiveHighlight = snap.grossProfitCents >= 0L)
                        ),
                        rows = rows,
                        warnings = warnings,
                        dataNotes = if (rows.isEmpty()) text.noDataForPeriod else ""
                    )
                )
            }

            is AiQueryIntent.ExpensesSummary -> {
                if (!session.hasAny(AppPermission.FINANCIAL_VIEW_EXPENSES, AppPermission.REPORTS_FINANCIAL)) {
                    return BiQueryResult.Denied(listOf(AppPermission.FINANCIAL_VIEW_EXPENSES, AppPermission.REPORTS_FINANCIAL))
                }
                val (start, end, label) = resolveBounds(intent.period, calendarMode, nowMs, text)
                val snap = repository.computeReportSnapshot(start, end)
                val appStrings = stringsFor(language)
                val rows = snap.expenseByCategory.take(8).map { cat ->
                    FactRow(
                        title = appStrings.localizeExpenseCategory(cat.category),
                        value = formatMoney(cat.totalCents, currency)
                    )
                }
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = text.labelExpenses,
                        periodLabel = label,
                        currency = currency,
                        metrics = listOf(
                            FactMetric(text.labelExpenses, formatMoney(snap.expensesCents, currency), isWarningHighlight = snap.expensesCents > 0L)
                        ),
                        rows = rows,
                        dataNotes = if (rows.isEmpty()) text.noDataForPeriod else ""
                    )
                )
            }

            is AiQueryIntent.LargestExpenses -> {
                if (!session.hasAny(AppPermission.FINANCIAL_VIEW_EXPENSES, AppPermission.REPORTS_FINANCIAL)) {
                    return BiQueryResult.Denied(listOf(AppPermission.FINANCIAL_VIEW_EXPENSES, AppPermission.REPORTS_FINANCIAL))
                }
                val (start, end, label) = resolveBounds(intent.period, calendarMode, nowMs, text)
                val largest = repository.getLargestExpensesBetween(start, end, limit = 8)
                val appStrings = stringsFor(language)
                val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val rows = largest.map { e ->
                    FactRow(
                        title = e.description.ifBlank { appStrings.localizeExpenseCategory(e.category) },
                        subtitle = "${appStrings.localizeExpenseCategory(e.category)} · ${df.format(Date(e.incurredAt))}",
                        value = formatMoney(e.amountCents, currency)
                    )
                }
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = text.labelExpenses,
                        periodLabel = label,
                        currency = currency,
                        metrics = listOf(
                            FactMetric(text.labelExpenses, formatMoney(largest.sumOf { it.amountCents }, currency))
                        ),
                        rows = rows,
                        dataNotes = if (rows.isEmpty()) text.noDataForPeriod else ""
                    )
                )
            }

            is AiQueryIntent.LowStockProducts -> {
                if (!session.hasAny(AppPermission.INVENTORY_VIEW, AppPermission.REPORTS_INVENTORY)) {
                    return BiQueryResult.Denied(listOf(AppPermission.INVENTORY_VIEW, AppPermission.REPORTS_INVENTORY))
                }
                val (start, end, _) = resolveBounds(AiTimePeriod.TODAY, calendarMode, nowMs, text)
                val snap = repository.computeReportSnapshot(start, end)
                val rows = snap.lowStockProducts
                    .sortedBy { it.stockQtyMilli }
                    .take(12)
                    .map { p ->
                        FactRow(
                            title = p.displayName(language.code),
                            subtitle = "Threshold: ${p.lowStockThreshold} ${p.unit}",
                            value = "${UnitConversionCalculator.formatScaledMilli(p.stockQtyMilli)} ${p.unit}"
                        )
                    }
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = text.labelLowStockCount,
                        periodLabel = text.periodToday,
                        currency = currency,
                        metrics = listOf(
                            FactMetric(
                                text.labelLowStockCount,
                                snap.lowStockCount.toString(),
                                isWarningHighlight = snap.lowStockCount > 0
                            ),
                            FactMetric(
                                text.labelExpiringCount,
                                (snap.expiringSoonCount + snap.expiredCount).toString(),
                                isWarningHighlight = (snap.expiringSoonCount + snap.expiredCount) > 0
                            )
                        ),
                        rows = rows,
                        dataNotes = if (rows.isEmpty()) text.noDataForPeriod else ""
                    )
                )
            }

            is AiQueryIntent.InventoryValuation -> {
                if (!session.hasAny(AppPermission.INVENTORY_VIEW, AppPermission.REPORTS_INVENTORY)) {
                    return BiQueryResult.Denied(listOf(AppPermission.INVENTORY_VIEW, AppPermission.REPORTS_INVENTORY))
                }
                val canSeeCost = session.has(AppPermission.FINANCIAL_VIEW_PURCHASE_COST)
                val canSeeProfit = session.hasAny(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL)
                val (start, end, _) = resolveBounds(AiTimePeriod.TODAY, calendarMode, nowMs, text)
                val snap = repository.computeReportSnapshot(start, end)
                val metrics = buildList {
                    add(FactMetric(text.labelInvRetailValue, formatMoney(snap.inventoryRetailValuationCents, currency), isPositiveHighlight = true))
                    if (canSeeCost) {
                        add(FactMetric(text.labelInvCostValue, formatMoney(snap.inventoryCostValuationCents, currency)))
                    } else {
                        add(FactMetric(text.labelInvCostValue, text.labelHiddenRestricted, isWarningHighlight = true))
                    }
                    if (canSeeCost && canSeeProfit) {
                        add(FactMetric(text.labelExpectedInvProfit, formatMoney(snap.expectedInventoryProfitCents, currency)))
                    }
                    add(FactMetric(text.labelLowStockCount, snap.lowStockCount.toString()))
                }
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = text.labelInvRetailValue,
                        periodLabel = text.periodToday,
                        currency = currency,
                        metrics = metrics
                    )
                )
            }

            is AiQueryIntent.UnsoldProducts -> {
                if (!session.hasAny(AppPermission.INVENTORY_VIEW, AppPermission.REPORTS_INVENTORY)) {
                    return BiQueryResult.Denied(listOf(AppPermission.INVENTORY_VIEW, AppPermission.REPORTS_INVENTORY))
                }
                val sinceMs = nowMs - intent.days.toLong() * 86_400_000L
                val unsold = repository.getUnsoldActiveProductsSince(sinceMs)
                val rows = unsold.take(12).map { p ->
                    FactRow(
                        title = p.displayName(language.code),
                        subtitle = p.sku.ifBlank { p.barcode },
                        value = "${UnitConversionCalculator.formatScaledMilli(p.stockQtyMilli)} ${p.unit}"
                    )
                }
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = "${text.labelLowStockCount} / ${text.last30Days}",
                        periodLabel = text.last30Days,
                        currency = currency,
                        metrics = listOf(
                            FactMetric(text.last30Days, unsold.size.toString(), isWarningHighlight = unsold.isNotEmpty())
                        ),
                        rows = rows,
                        dataNotes = if (rows.isEmpty()) text.noDataForPeriod else ""
                    )
                )
            }

            is AiQueryIntent.ProductStockLookup -> {
                if (!session.hasAny(AppPermission.INVENTORY_VIEW, AppPermission.PRODUCTS_VIEW)) {
                    return BiQueryResult.Denied(listOf(AppPermission.INVENTORY_VIEW, AppPermission.PRODUCTS_VIEW))
                }
                val matches = repository.findActiveProductsByQuery(intent.productQuery, limit = 5)
                if (matches.isEmpty()) return BiQueryResult.NotFound(text.noMatchingProduct)
                val rows = matches.map { p ->
                    FactRow(
                        title = p.displayName(language.code),
                        subtitle = p.sku.ifBlank { p.barcode },
                        value = "${UnitConversionCalculator.formatScaledMilli(p.stockQtyMilli)} ${p.unit}"
                    )
                }
                val first = matches.first()
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = first.displayName(language.code),
                        periodLabel = text.periodToday,
                        currency = currency,
                        metrics = listOf(
                            FactMetric(
                                text.labelStockRemaining,
                                "${UnitConversionCalculator.formatScaledMilli(first.stockQtyMilli)} ${first.unit}",
                                isWarningHighlight = first.isLowStock(),
                                isPositiveHighlight = !first.isLowStock()
                            )
                        ),
                        rows = rows
                    )
                )
            }

            is AiQueryIntent.ProductPriceInfo -> {
                if (!session.has(AppPermission.PRODUCTS_VIEW)) {
                    return BiQueryResult.Denied(listOf(AppPermission.PRODUCTS_VIEW))
                }
                val matches = repository.findActiveProductsByQuery(intent.productQuery, limit = 5)
                if (matches.isEmpty()) return BiQueryResult.NotFound(text.noMatchingProduct)
                val canSeeCost = session.has(AppPermission.FINANCIAL_VIEW_PURCHASE_COST)
                val canSeeProfit = session.hasAny(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL)
                val p = matches.first()
                val metrics = buildList {
                    add(FactMetric(text.labelSellingPrice, formatMoney(p.sellPriceCents, currency), isPositiveHighlight = true))
                    if (canSeeCost) {
                        add(FactMetric(text.labelPurchasePrice, formatMoney(p.costPriceCents, currency)))
                    } else {
                        add(FactMetric(text.labelPurchasePrice, text.labelHiddenRestricted, isWarningHighlight = true))
                    }
                    if (canSeeCost && canSeeProfit) {
                        val unitProfit = p.sellPriceCents - p.costPriceCents
                        val marginPct = if (p.sellPriceCents > 0L) {
                            BigDecimal(unitProfit)
                                .multiply(BigDecimal(100))
                                .divide(BigDecimal(p.sellPriceCents), 1, RoundingMode.HALF_UP)
                                .toPlainString() + "%"
                        } else "0.0%"
                        add(FactMetric(text.labelUnitProfit, formatMoney(unitProfit, currency), isPositiveHighlight = unitProfit >= 0L, isWarningHighlight = unitProfit < 0L))
                        add(FactMetric(text.labelUnitMargin, marginPct))
                    }
                    add(FactMetric(text.labelStockRemaining, "${UnitConversionCalculator.formatScaledMilli(p.stockQtyMilli)} ${p.unit}"))
                }
                val otherRows = if (matches.size > 1) {
                    matches.drop(1).map { alt ->
                        FactRow(
                            title = alt.displayName(language.code),
                            subtitle = "${UnitConversionCalculator.formatScaledMilli(alt.stockQtyMilli)} ${alt.unit}",
                            value = formatMoney(alt.sellPriceCents, currency)
                        )
                    }
                } else emptyList()
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = p.displayName(language.code),
                        periodLabel = text.periodToday,
                        currency = currency,
                        metrics = metrics,
                        rows = otherRows
                    )
                )
            }

            is AiQueryIntent.BusinessOverview -> {
                val (start, end, label) = resolveBounds(intent.period, calendarMode, nowMs, text)
                val snap = repository.computeReportSnapshot(start, end)
                val canSales = session.hasAny(AppPermission.SALES_VIEW_HISTORY, AppPermission.REPORTS_SALES, AppPermission.FINANCIAL_VIEW_REVENUE)
                val canProfit = session.hasAny(AppPermission.FINANCIAL_VIEW_PROFIT, AppPermission.REPORTS_FINANCIAL)
                val canExpenses = session.hasAny(AppPermission.FINANCIAL_VIEW_EXPENSES, AppPermission.REPORTS_FINANCIAL)
                val canInv = session.hasAny(AppPermission.INVENTORY_VIEW, AppPermission.REPORTS_INVENTORY)
                if (!canSales && !canProfit && !canExpenses && !canInv) {
                    return BiQueryResult.Denied(listOf(AppPermission.REPORTS_SALES))
                }
                val metrics = buildList {
                    if (canSales) {
                        add(FactMetric(text.labelNetSales, formatMoney(snap.netSalesCents, currency), isPositiveHighlight = true))
                        add(FactMetric(text.labelCompletedSales, snap.completedSalesCount.toString()))
                    }
                    if (canProfit) {
                        add(FactMetric(text.labelGrossProfit, formatMoney(snap.grossProfitCents, currency)))
                        add(FactMetric(text.labelNetProfit, formatMoney(snap.netProfitCents, currency), isPositiveHighlight = snap.netProfitCents >= 0L, isWarningHighlight = snap.netProfitCents < 0L))
                    }
                    if (canExpenses) {
                        add(FactMetric(text.labelExpenses, formatMoney(snap.expensesCents, currency)))
                    }
                    if (canInv) {
                        add(FactMetric(text.labelLowStockCount, snap.lowStockCount.toString(), isWarningHighlight = snap.lowStockCount > 0))
                    }
                }
                val warnings = if (canProfit && snap.hasUnresolvedProfit) listOf(text.unresolvedProfitWarning) else emptyList()
                BiQueryResult.Success(
                    VerifiedBusinessFactPack(
                        title = text.screenTitle,
                        periodLabel = label,
                        currency = currency,
                        metrics = metrics,
                        warnings = warnings
                    )
                )
            }
        }
    }

    private fun buildSalesSummaryPack(
        snap: ReportSnapshot,
        label: String,
        currency: String,
        text: AiAssistantText,
        language: AppLanguage
    ): BiQueryResult.Success {
        val appStrings = stringsFor(language)
        val rows = snap.paymentMethodTotals.entries
            .sortedByDescending { it.value }
            .map { (method, cents) ->
                FactRow(
                    title = appStrings.localizePaymentMethod(method),
                    value = formatMoney(cents, currency)
                )
            }
        return BiQueryResult.Success(
            VerifiedBusinessFactPack(
                title = text.labelNetSales,
                periodLabel = label,
                currency = currency,
                metrics = listOf(
                    FactMetric(text.labelGrossSales, formatMoney(snap.grossSalesCents, currency)),
                    FactMetric(text.labelDiscounts, formatMoney(snap.totalDiscountsCents, currency)),
                    FactMetric(text.labelTax, formatMoney(snap.taxCollectedCents, currency)),
                    FactMetric(text.labelNetSales, formatMoney(snap.netSalesCents, currency), isPositiveHighlight = true),
                    FactMetric(text.labelCompletedSales, snap.completedSalesCount.toString()),
                    FactMetric(text.labelRefunds, snap.refundedSalesCount.toString())
                ),
                rows = rows,
                dataNotes = if (snap.completedSalesCount == 0) text.noDataForPeriod else ""
            )
        )
    }

    companion object {
        fun resolveBounds(
            period: AiTimePeriod,
            calendarMode: ReportCalendarMode,
            nowMs: Long,
            text: AiAssistantText
        ): Triple<Long, Long, String> {
            return when (period) {
                AiTimePeriod.TODAY -> {
                    val (s, e) = MiniShopViewModel.resolvePeriodBounds(ReportPeriod.TODAY, calendarMode, nowMs)
                    Triple(s, e, text.periodToday)
                }
                AiTimePeriod.YESTERDAY -> {
                    val (s, e) = MiniShopViewModel.resolvePeriodBounds(ReportPeriod.YESTERDAY, calendarMode, nowMs)
                    Triple(s, e, text.periodYesterday)
                }
                AiTimePeriod.WEEK -> {
                    val (s, e) = MiniShopViewModel.resolvePeriodBounds(ReportPeriod.WEEK, calendarMode, nowMs)
                    Triple(s, e, text.periodWeek)
                }
                AiTimePeriod.MONTH -> {
                    val (s, e) = MiniShopViewModel.resolvePeriodBounds(ReportPeriod.MONTH, calendarMode, nowMs)
                    Triple(s, e, text.periodMonth)
                }
                AiTimePeriod.PREVIOUS_MONTH -> {
                    val (s, e) = previousMonthBounds(calendarMode, nowMs)
                    Triple(s, e, text.periodPrevMonth)
                }
                AiTimePeriod.YEAR -> {
                    val (s, e) = MiniShopViewModel.resolvePeriodBounds(ReportPeriod.YEAR, calendarMode, nowMs)
                    Triple(s, e, text.periodYear)
                }
            }
        }

        fun previousMonthBounds(calendarMode: ReportCalendarMode, nowMs: Long): Pair<Long, Long> {
            return if (calendarMode == ReportCalendarMode.ETHIOPIAN) {
                val ethToday = EthiopianCalendar.epochMillisToEthiopian(nowMs)
                val prevYear = if (ethToday.month == 1) ethToday.year - 1 else ethToday.year
                val prevMonth = if (ethToday.month == 1) 13 else ethToday.month - 1
                val days = EthiopianCalendar.daysInEthiopianMonth(prevYear, prevMonth)
                val start = EthiopianCalendar.ethiopianToStartOfDayMillis(EthiopianDate(prevYear, prevMonth, 1))
                val end = EthiopianCalendar.ethiopianToEndOfDayMillis(EthiopianDate(prevYear, prevMonth, days))
                start to end
            } else {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = MiniShopViewModel.startOfDayMillis(nowMs)
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -1)
                }
                val start = cal.timeInMillis
                val endCal = Calendar.getInstance().apply {
                    timeInMillis = start
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                start to endCal.timeInMillis
            }
        }
    }
}
