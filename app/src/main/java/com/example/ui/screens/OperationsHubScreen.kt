package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.export.formatMoney
import com.example.data.local.CashDrawerMovementEntity
import com.example.data.local.CashDrawerTotalsRow
import com.example.data.local.CashDrawerType
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseReturnEntity
import com.example.data.local.RecurrenceFrequency
import com.example.data.local.RecurringExpenseEntity
import com.example.data.local.StockCountEntity
import com.example.data.local.StockWriteOffEntity
import com.example.data.local.WriteOffReason
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperationsHubScreen(
    currency: String,
    products: List<ProductEntity>,
    stockCounts: List<StockCountEntity>,
    writeOffs: List<StockWriteOffEntity>,
    purchaseReturns: List<PurchaseReturnEntity>,
    cashDrawerMovements: List<CashDrawerMovementEntity>,
    cashDrawerTotals: CashDrawerTotalsRow,
    recurringExpenses: List<RecurringExpenseEntity>,
    onCreateStockCount: (productId: Long, countedQtyMilli: Long, notes: String) -> Unit,
    onCreateWriteOff: (productId: Long, qtyMilli: Long, reason: String, notes: String) -> Unit,
    onCreatePurchaseReturn: (productId: Long, qtyMilli: Long, creditCents: Long, reason: String) -> Unit,
    onRecordCashMovement: (type: String, amountCents: Long, reason: String) -> Unit,
    onCreateRecurringExpense: (category: String, description: String, amountCents: Long, frequency: String) -> Unit,
    onToggleRecurringExpense: (id: Long, active: Boolean) -> Unit,
    onRunDueRecurring: () -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Counts", "Write-Offs", "Drawer", "Recurring")
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    var showCountDialog by remember { mutableStateOf(false) }
    var showWriteOffDialog by remember { mutableStateOf(false) }
    var showReturnDialog by remember { mutableStateOf(false) }
    var showDrawerDialog by remember { mutableStateOf(false) }
    var showRecurringDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Daily Operations") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ops_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> showCountDialog = true
                        1 -> showWriteOffDialog = true
                        2 -> showDrawerDialog = true
                        else -> showRecurringDialog = true
                    }
                },
                modifier = Modifier.testTag("ops_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add operation")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("ops_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> StockCountsTab(stockCounts, dateFmt)
                1 -> WriteOffsAndReturnsTab(currency, writeOffs, purchaseReturns, dateFmt, onNewReturn = { showReturnDialog = true })
                2 -> CashDrawerTab(currency, cashDrawerTotals, cashDrawerMovements, dateFmt)
                3 -> RecurringExpensesTab(currency, recurringExpenses, onToggleRecurringExpense, onRunDueRecurring)
            }
        }
    }

    if (showCountDialog && products.isNotEmpty()) {
        ProductQtyDialog(
            title = "Finalize Stock Count",
            qtyLabel = "Actual Counted Quantity",
            products = products,
            onDismiss = { showCountDialog = false },
            onConfirm = { pId, qtyMilli, notes ->
                onCreateStockCount(pId, qtyMilli, notes)
                showCountDialog = false
            }
        )
    }
    if (showWriteOffDialog && products.isNotEmpty()) {
        WriteOffDialog(
            products = products,
            onDismiss = { showWriteOffDialog = false },
            onConfirm = { pId, qtyMilli, reason, notes ->
                onCreateWriteOff(pId, qtyMilli, reason, notes)
                showWriteOffDialog = false
            }
        )
    }
    if (showReturnDialog && products.isNotEmpty()) {
        PurchaseReturnDialog(
            currency = currency,
            products = products,
            onDismiss = { showReturnDialog = false },
            onConfirm = { pId, qtyMilli, creditCents, reason ->
                onCreatePurchaseReturn(pId, qtyMilli, creditCents, reason)
                showReturnDialog = false
            }
        )
    }
    if (showDrawerDialog) {
        CashDrawerDialog(
            currency = currency,
            onDismiss = { showDrawerDialog = false },
            onConfirm = { type, amountCents, reason ->
                onRecordCashMovement(type, amountCents, reason)
                showDrawerDialog = false
            }
        )
    }
    if (showRecurringDialog) {
        RecurringExpenseDialog(
            currency = currency,
            onDismiss = { showRecurringDialog = false },
            onConfirm = { cat, desc, cents, freq ->
                onCreateRecurringExpense(cat, desc, cents, freq)
                showRecurringDialog = false
            }
        )
    }
}

@Composable
private fun StockCountsTab(counts: List<StockCountEntity>, dateFmt: SimpleDateFormat) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (counts.isEmpty()) {
            item { Text("No stock counts yet. Tap + to count and reconcile inventory.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(counts, key = { it.id }) { c ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(c.countCode, fontWeight = FontWeight.SemiBold)
                            if (c.notes.isNotBlank()) Text(c.notes, style = MaterialTheme.typography.bodySmall)
                            Text(dateFmt.format(Date(c.createdAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                            Text(c.status, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WriteOffsAndReturnsTab(
    currency: String,
    writeOffs: List<StockWriteOffEntity>,
    returns: List<PurchaseReturnEntity>,
    dateFmt: SimpleDateFormat,
    onNewReturn: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Damaged / Expired Write-Offs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = onNewReturn, modifier = Modifier.testTag("ops_new_return_button")) {
                    Text("Purchase Return")
                }
            }
        }
        if (writeOffs.isEmpty()) {
            item { Text("No write-offs recorded.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(writeOffs, key = { "wo_${it.id}" }) { w ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("${w.productNameSnapshot} (${w.reason})", fontWeight = FontWeight.SemiBold)
                            Text("Qty: ${w.qtyMilli / 1000.0} • ${dateFmt.format(Date(w.createdAt))}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("-${formatMoney(w.costLossCents, currency)}", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (returns.isNotEmpty()) {
            item {
                Text("Purchase Returns", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            }
            items(returns, key = { "pr_${it.id}" }) { r ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(r.productNameSnapshot, fontWeight = FontWeight.SemiBold)
                            Text("Returned: ${r.returnedQtyMilli / 1000.0} • ${r.reason}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(formatMoney(r.creditAmountCents, currency), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CashDrawerTab(
    currency: String,
    totals: CashDrawerTotalsRow,
    movements: List<CashDrawerMovementEntity>,
    dateFmt: SimpleDateFormat
) {
    val net = totals.totalCashInCents - totals.totalCashOutCents
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Cash In", style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(totals.totalCashInCents, currency), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Column {
                        Text("Cash Out", style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(totals.totalCashOutCents, currency), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Net Drawer", style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(net, currency), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        items(movements, key = { it.id }) { m ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(m.reason, fontWeight = FontWeight.SemiBold)
                        Text("${m.movementType} • ${dateFmt.format(Date(m.createdAt))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val isIn = m.movementType == CashDrawerType.CASH_IN
                    Text(
                        "${if (isIn) "+" else "-"}${formatMoney(m.amountCents, currency)}",
                        color = if (isIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun RecurringExpensesTab(
    currency: String,
    items: List<RecurringExpenseEntity>,
    onToggle: (Long, Boolean) -> Unit,
    onRunDue: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(onClick = onRunDue, modifier = Modifier.fillMaxWidth().testTag("ops_run_recurring_button")) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Generate Due Expenses Now")
            }
        }
        items(items, key = { it.id }) { rec ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${rec.category}: ${rec.description}", fontWeight = FontWeight.SemiBold)
                        Text("${formatMoney(rec.amountCents, currency)} • ${rec.frequency}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = rec.isActive, onCheckedChange = { onToggle(rec.id, it) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductPickerField(
    products: List<ProductEntity>,
    selectedId: Long,
    onSelect: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = products.firstOrNull { it.id == selectedId } ?: products.first()
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = "${selected.name} (${selected.stockQtyMilli / 1000.0})",
            onValueChange = {},
            readOnly = true,
            label = { Text("Product") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            products.take(40).forEach { p ->
                DropdownMenuItem(
                    text = { Text("${p.name} (Stock: ${p.stockQtyMilli / 1000.0})") },
                    onClick = { onSelect(p.id); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun ProductQtyDialog(
    title: String,
    qtyLabel: String,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, String) -> Unit
) {
    var productId by remember { mutableStateOf(products.first().id) }
    var qtyText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val qtyMilli = qtyText.toDoubleOrNull()?.let { (it * 1000.0).roundToLong() } ?: -1L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProductPickerField(products, productId) { productId = it }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text(qtyLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = qtyMilli >= 0L, onClick = { onConfirm(productId, qtyMilli, notes) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun WriteOffDialog(
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, String, String) -> Unit
) {
    var productId by remember { mutableStateOf(products.first().id) }
    var qtyText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf(WriteOffReason.DAMAGED) }
    var notes by remember { mutableStateOf("") }
    val qtyMilli = qtyText.toDoubleOrNull()?.let { (it * 1000.0).roundToLong() } ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Stock Write-Off") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProductPickerField(products, productId) { productId = it }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(WriteOffReason.DAMAGED, WriteOffReason.EXPIRED, WriteOffReason.LOSS).forEach { r ->
                        FilterChip(selected = reason == r, onClick = { reason = r }, label = { Text(r) })
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = qtyMilli > 0L, onClick = { onConfirm(productId, qtyMilli, reason, notes) }) { Text("Write Off") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PurchaseReturnDialog(
    currency: String,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, Long, String) -> Unit
) {
    var productId by remember { mutableStateOf(products.first().id) }
    var qtyText by remember { mutableStateOf("") }
    var creditText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val qtyMilli = qtyText.toDoubleOrNull()?.let { (it * 1000.0).roundToLong() } ?: 0L
    val creditCents = creditText.toDoubleOrNull()?.let { (it * 100.0).roundToLong() } ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Purchase Return") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ProductPickerField(products, productId) { productId = it }
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Return Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = creditText, onValueChange = { creditText = it }, label = { Text("Supplier Credit ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = qtyMilli > 0L, onClick = { onConfirm(productId, qtyMilli, creditCents, reason) }) { Text("Return") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CashDrawerDialog(
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, String) -> Unit
) {
    var type by remember { mutableStateOf(CashDrawerType.CASH_IN) }
    var amountText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val cents = amountText.toDoubleOrNull()?.let { (it * 100.0).roundToLong() } ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cash Drawer Movement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == CashDrawerType.CASH_IN, onClick = { type = CashDrawerType.CASH_IN }, label = { Text("Cash In") })
                    FilterChip(selected = type == CashDrawerType.CASH_OUT, onClick = { type = CashDrawerType.CASH_OUT }, label = { Text("Cash Out") })
                }
                OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Amount ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = cents > 0L && reason.isNotBlank(), onClick = { onConfirm(type, cents, reason) }) { Text("Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RecurringExpenseDialog(
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long, String) -> Unit
) {
    var category by remember { mutableStateOf("Rent") }
    var desc by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var freq by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
    val cents = amountText.toDoubleOrNull()?.let { (it * 100.0).roundToLong() } ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Recurring Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Amount ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(RecurrenceFrequency.DAILY, RecurrenceFrequency.WEEKLY, RecurrenceFrequency.MONTHLY).forEach { f ->
                        FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(f) })
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = category.isNotBlank() && desc.isNotBlank() && cents > 0L, onClick = { onConfirm(category, desc, cents, freq) }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
