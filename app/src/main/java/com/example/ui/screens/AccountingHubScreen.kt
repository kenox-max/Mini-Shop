package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.export.formatMoney
import com.example.data.local.AccountEntity
import com.example.data.local.AccountingPeriodEntity
import com.example.data.local.AccountingRepository
import com.example.data.local.BalanceSheetLine
import com.example.data.local.BalanceSheetReport
import com.example.data.local.CashFlowReport
import com.example.data.local.JournalEntryEntity
import com.example.data.local.JournalLineInput
import com.example.data.local.JournalStatus
import com.example.data.local.PeriodStatus
import com.example.data.local.PosReconciliationReport
import com.example.data.local.StandardAccounts
import com.example.data.local.TrialBalanceReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountingHubScreen(
    currency: String,
    accounts: List<AccountEntity>,
    journalEntries: List<JournalEntryEntity>,
    periods: List<AccountingPeriodEntity>,
    trialBalance: TrialBalanceReport?,
    balanceSheet: BalanceSheetReport?,
    cashFlow: CashFlowReport?,
    reconciliation: PosReconciliationReport?,
    isSyncing: Boolean,
    onSyncFromPos: () -> Unit,
    onPostManualEntry: (description: String, lines: List<JournalLineInput>) -> Unit,
    onReverseEntry: (entryId: Long, reason: String) -> Unit,
    onClosePeriod: (periodKey: String, notes: String) -> Unit,
    onReopenPeriod: (periodKey: String, reason: String) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Trial Balance", "Balance Sheet", "Cash Flow", "Journal")

    var showNewEntryDialog by remember { mutableStateOf(false) }
    var reverseTarget by remember { mutableStateOf<JournalEntryEntity?>(null) }
    var closePeriodTarget by remember { mutableStateOf<String?>(null) }
    var reopenPeriodTarget by remember { mutableStateOf<String?>(null) }

    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    val currentMonthKey = remember { AccountingRepository.periodKeyFor(System.currentTimeMillis()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Accounting & Ledger") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("accounting_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSyncFromPos,
                        enabled = !isSyncing,
                        modifier = Modifier.testTag("accounting_sync_pos_button")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = "Sync from POS")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewEntryDialog = true },
                modifier = Modifier.testTag("accounting_new_entry_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "New journal entry")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("accounting_tab_$index")
                    )
                }
            }

            when (selectedTab) {
                0 -> TrialBalanceTab(
                    currency = currency,
                    trialBalance = trialBalance,
                    reconciliation = reconciliation,
                    isSyncing = isSyncing,
                    onSyncFromPos = onSyncFromPos
                )
                1 -> BalanceSheetTab(currency = currency, report = balanceSheet)
                2 -> CashFlowTab(currency = currency, report = cashFlow)
                3 -> JournalAndPeriodsTab(
                    currentMonthKey = currentMonthKey,
                    entries = journalEntries,
                    periods = periods,
                    dateFormatter = dateFormatter,
                    onReverseClick = { reverseTarget = it },
                    onClosePeriodClick = { closePeriodTarget = it },
                    onReopenPeriodClick = { reopenPeriodTarget = it }
                )
            }
        }
    }

    if (showNewEntryDialog) {
        NewJournalEntryDialog(
            currency = currency,
            accounts = accounts,
            onDismiss = { showNewEntryDialog = false },
            onPost = { desc, lines ->
                onPostManualEntry(desc, lines)
                showNewEntryDialog = false
            }
        )
    }

    reverseTarget?.let { target ->
        ReasonDialog(
            title = "Reverse ${target.entryNumber}",
            label = "Reversal reason",
            confirmText = "Reverse Entry",
            confirmTag = "accounting_confirm_reverse_button",
            onDismiss = { reverseTarget = null },
            onConfirm = { reason ->
                onReverseEntry(target.id, reason)
                reverseTarget = null
            }
        )
    }

    closePeriodTarget?.let { periodKey ->
        ReasonDialog(
            title = "Close Period $periodKey",
            label = "Closing notes (optional)",
            confirmText = "Close Period",
            requireNonBlank = false,
            confirmTag = "accounting_confirm_close_period_button",
            onDismiss = { closePeriodTarget = null },
            onConfirm = { notes ->
                onClosePeriod(periodKey, notes)
                closePeriodTarget = null
            }
        )
    }

    reopenPeriodTarget?.let { periodKey ->
        ReasonDialog(
            title = "Reopen Period $periodKey",
            label = "Reason for reopening",
            confirmText = "Reopen Period",
            confirmTag = "accounting_confirm_reopen_period_button",
            onDismiss = { reopenPeriodTarget = null },
            onConfirm = { reason ->
                onReopenPeriod(periodKey, reason)
                reopenPeriodTarget = null
            }
        )
    }
}

@Composable
private fun TrialBalanceTab(
    currency: String,
    trialBalance: TrialBalanceReport?,
    reconciliation: PosReconciliationReport?,
    isSyncing: Boolean,
    onSyncFromPos: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ReconciliationBannerCard(
                currency = currency,
                reconciliation = reconciliation,
                isSyncing = isSyncing,
                onSyncFromPos = onSyncFromPos
            )
        }

        if (trialBalance == null || trialBalance.lines.isEmpty()) {
            item {
                AccountingEmptyState(
                    title = "No ledger activity yet",
                    subtitle = "Tap Sync from POS to post sales, refunds, and expenses into the double-entry ledger, or add a manual journal entry."
                )
            }
        } else {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("accounting_trial_balance_summary"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (trialBalance.isBalanced) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                if (trialBalance.isBalanced) "Trial Balance: Balanced" else "Trial Balance: Out of Balance",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Dr ${formatMoney(trialBalance.totalDebitsCents, currency)}  •  Cr ${formatMoney(trialBalance.totalCreditsCents, currency)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Icon(
                            if (trialBalance.isBalanced) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = if (trialBalance.isBalanced) "Balanced" else "Out of balance"
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Account", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1.6f))
                    Text("Debit", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    Text("Credit", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                }
            }

            items(trialBalance.lines, key = { it.accountCode }) { line ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.6f)) {
                            Text("${line.accountCode} · ${line.accountName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(line.accountType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            if (line.debitBalanceCents > 0L) formatMoney(line.debitBalanceCents, currency) else "—",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (line.creditBalanceCents > 0L) formatMoney(line.creditBalanceCents, currency) else "—",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReconciliationBannerCard(
    currency: String,
    reconciliation: PosReconciliationReport?,
    isSyncing: Boolean,
    onSyncFromPos: () -> Unit
) {
    val reconciled = reconciliation?.isReconciled == true
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("accounting_reconciliation_card"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (reconciled) Icons.Default.CheckCircle else Icons.Default.Sync,
                        contentDescription = null,
                        tint = if (reconciled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        when {
                            reconciliation == null -> "POS Reconciliation"
                            reconciled -> "POS Reconciled (100%)"
                            else -> "POS Variance Detected"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = onSyncFromPos,
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("accounting_sync_pos_inline_button")
                ) {
                    Text(if (isSyncing) "Syncing..." else "Sync POS")
                }
            }
            if (reconciliation != null) {
                Text(
                    "Net Revenue: POS ${formatMoney(reconciliation.posNetRevenueCents, currency)} / Ledger ${formatMoney(reconciliation.ledgerNetRevenueCents, currency)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "COGS: POS ${formatMoney(reconciliation.posCogsCents, currency)} / Ledger ${formatMoney(reconciliation.ledgerCogsCents, currency)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Expenses: POS ${formatMoney(reconciliation.posExpensesCents, currency)} / Ledger ${formatMoney(reconciliation.ledgerExpensesCents, currency)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun BalanceSheetTab(currency: String, report: BalanceSheetReport?) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (report == null) {
            item {
                AccountingEmptyState(
                    title = "Balance sheet unavailable",
                    subtitle = "Sync POS transactions or post a journal entry to generate your balance sheet."
                )
            }
            return@LazyColumn
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("accounting_balance_sheet_header"),
                colors = CardDefaults.cardColors(
                    containerColor = if (report.isBalanced) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (report.isBalanced) "Assets = Liabilities + Equity" else "Accounting Equation Variance",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${formatMoney(report.totalAssetsCents, currency)} = ${formatMoney(report.totalLiabilitiesCents, currency)} + ${formatMoney(report.totalEquityWithIncomeCents, currency)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        item {
            BalanceSheetSectionCard("Assets", report.assets, report.totalAssetsCents, currency)
        }
        item {
            BalanceSheetSectionCard("Liabilities", report.liabilities, report.totalLiabilitiesCents, currency)
        }
        item {
            val eqLines = report.equity + BalanceSheetLine("NET", "Current Period Net Income", report.retainedNetIncomeCents)
            BalanceSheetSectionCard("Equity & Retained Income", eqLines, report.totalEquityWithIncomeCents, currency)
        }
    }
}

@Composable
private fun BalanceSheetSectionCard(
    title: String,
    lines: List<BalanceSheetLine>,
    totalCents: Long,
    currency: String
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            if (lines.isEmpty()) {
                Text("No balances", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                lines.forEach { line ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${line.accountCode} · ${line.accountName}", style = MaterialTheme.typography.bodyMedium)
                        Text(formatMoney(line.balanceCents, currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                }
            }
            HorizontalDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total $title", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(formatMoney(totalCents, currency), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CashFlowTab(currency: String, report: CashFlowReport?) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (report == null) {
            item {
                AccountingEmptyState(
                    title = "No cash flow data",
                    subtitle = "Sync POS transactions to summarize cash inflows and outflows."
                )
            }
            return@LazyColumn
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("accounting_cash_flow_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Cash & Bank Movement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Inflows", style = MaterialTheme.typography.bodyMedium)
                        Text(formatMoney(report.cashInflowCents, currency), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Outflows", style = MaterialTheme.typography.bodyMedium)
                        Text("-${formatMoney(report.cashOutflowCents, currency)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Net Cash Change", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(formatMoney(report.netCashChangeCents, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalAndPeriodsTab(
    currentMonthKey: String,
    entries: List<JournalEntryEntity>,
    periods: List<AccountingPeriodEntity>,
    dateFormatter: SimpleDateFormat,
    onReverseClick: (JournalEntryEntity) -> Unit,
    onClosePeriodClick: (String) -> Unit,
    onReopenPeriodClick: (String) -> Unit
) {
    val currentPeriodStatus = periods.firstOrNull { it.periodKey.endsWith(":$currentMonthKey") }?.status ?: PeriodStatus.OPEN

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("accounting_current_period_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Period $currentMonthKey", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (currentPeriodStatus == PeriodStatus.CLOSED) "CLOSED — Posting locked" else "OPEN — Accepting entries",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (currentPeriodStatus == PeriodStatus.CLOSED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (currentPeriodStatus == PeriodStatus.CLOSED) onReopenPeriodClick(currentMonthKey)
                            else onClosePeriodClick(currentMonthKey)
                        },
                        modifier = Modifier.testTag("accounting_toggle_period_button")
                    ) {
                        Icon(
                            if (currentPeriodStatus == PeriodStatus.CLOSED) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (currentPeriodStatus == PeriodStatus.CLOSED) "Reopen" else "Close")
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            item {
                AccountingEmptyState(
                    title = "No journal entries",
                    subtitle = "Use the + button to post a balanced manual journal entry or sync from POS."
                )
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_entry_${entry.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.entryNumber, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Surface(
                                    color = if (entry.status == JournalStatus.REVERSED) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        entry.status,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Text(entry.description, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${entry.sourceType} · ${dateFormatter.format(Date(entry.entryDateMs))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (entry.status == JournalStatus.POSTED && entry.reversalOfEntryId == null) {
                            IconButton(
                                onClick = { onReverseClick(entry) },
                                modifier = Modifier.testTag("reverse_entry_${entry.id}")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Reverse journal entry")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountingEmptyState(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Default.AccountBalance,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.outline
        )
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class DraftJournalLine(
    val accountCode: String,
    val debitText: String = "",
    val creditText: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewJournalEntryDialog(
    currency: String,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onPost: (String, List<JournalLineInput>) -> Unit
) {
    val availableAccounts = accounts.ifEmpty { AccountingRepository.DEFAULT_CHART_OF_ACCOUNTS }
    var description by remember { mutableStateOf("") }
    val draftLines = remember {
        mutableStateListOf(
            DraftJournalLine(StandardAccounts.CASH_AND_BANK),
            DraftJournalLine(StandardAccounts.OWNERS_EQUITY)
        )
    }

    fun parseCents(text: String): Long =
        text.trim().toDoubleOrNull()?.let { (it * 100.0).roundToLong() } ?: 0L

    val totalDr = draftLines.sumOf { parseCents(it.debitText) }
    val totalCr = draftLines.sumOf { parseCents(it.creditText) }
    val isBalanced = totalDr > 0L && totalDr == totalCr
    val hasValidLines = draftLines.all { line ->
        val dr = parseCents(line.debitText)
        val cr = parseCents(line.creditText)
        (dr > 0L && cr == 0L) || (cr > 0L && dr == 0L)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post Manual Journal Entry") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_description_input")
                )

                draftLines.forEachIndexed { index, line ->
                    var expanded by remember(index) { mutableStateOf(false) }
                    val selectedAcc = availableAccounts.firstOrNull { it.accountCode == line.accountCode }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ExposedDropdownMenuBox(
                                    expanded = expanded,
                                    onExpandedChange = { expanded = !expanded },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = selectedAcc?.let { "${it.accountCode} · ${it.name}" } ?: line.accountCode,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Account") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                        availableAccounts.forEach { acc ->
                                            DropdownMenuItem(
                                                text = { Text("${acc.accountCode} · ${acc.name}") },
                                                onClick = {
                                                    draftLines[index] = line.copy(accountCode = acc.accountCode)
                                                    expanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                if (draftLines.size > 2) {
                                    IconButton(onClick = { draftLines.removeAt(index) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove line")
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = line.debitText,
                                    onValueChange = { draftLines[index] = line.copy(debitText = it, creditText = if (it.isNotBlank()) "" else line.creditText) },
                                    label = { Text("Debit ($currency)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("journal_line_${index}_debit")
                                )
                                OutlinedTextField(
                                    value = line.creditText,
                                    onValueChange = { draftLines[index] = line.copy(creditText = it, debitText = if (it.isNotBlank()) "" else line.debitText) },
                                    label = { Text("Credit ($currency)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("journal_line_${index}_credit")
                                )
                            }
                        }
                    }
                }

                TextButton(
                    onClick = { draftLines.add(DraftJournalLine(availableAccounts.first().accountCode)) },
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Line")
                }

                Spacer(Modifier.height(2.dp))
                Text(
                    "Dr ${formatMoney(totalDr, currency)}  |  Cr ${formatMoney(totalCr, currency)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isBalanced) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {
            Button(
                enabled = description.isNotBlank() && isBalanced && hasValidLines && draftLines.size >= 2,
                onClick = {
                    val inputs = draftLines.map {
                        JournalLineInput(
                            accountCode = it.accountCode,
                            debitCents = parseCents(it.debitText),
                            creditCents = parseCents(it.creditText)
                        )
                    }
                    onPost(description.trim(), inputs)
                },
                modifier = Modifier.testTag("journal_post_button")
            ) {
                Text("Post Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReasonDialog(
    title: String,
    label: String,
    confirmText: String,
    confirmTag: String,
    requireNonBlank: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("accounting_reason_input")
            )
        },
        confirmButton = {
            Button(
                enabled = !requireNonBlank || text.isNotBlank(),
                onClick = { onConfirm(text.trim()) },
                modifier = Modifier.testTag(confirmTag)
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
