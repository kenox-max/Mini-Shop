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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.category.ModuleStrings
import com.example.core.export.formatMoney
import com.example.core.i18n.AppLanguage
import com.example.data.local.CashierShiftEntity
import com.example.data.local.ModuleBusinessRules
import com.example.data.local.PromotionRuleEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftsPromosHubScreen(
    language: AppLanguage,
    currency: String,
    defaultTerminalLabel: String,
    shifts: List<CashierShiftEntity>,
    promotions: List<PromotionRuleEntity>,
    onSaveShift: (CashierShiftEntity) -> Unit,
    onSavePromotion: (PromotionRuleEntity) -> Unit,
    onDeletePromotion: (Long) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var closingShift by remember { mutableStateOf<CashierShiftEntity?>(null) }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ModuleStrings.shiftsTitle(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("shifts_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = ModuleStrings.back(language))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("shifts_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = ModuleStrings.add(language))
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(ModuleStrings.tabShifts(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("shifts_tab_shifts")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(ModuleStrings.tabPromos(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("shifts_tab_promos")
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (shifts.isEmpty()) {
                        item {
                            Text(
                                ModuleStrings.emptyState(language),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                    items(shifts, key = { it.id }) { shift ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.PointOfSale, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column {
                                            Text("${shift.terminalLabel} • ${shift.cashierName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            Text(dateFmt.format(Date(shift.openedAt)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    AssistChip(onClick = {}, label = { Text(shift.status) })
                                }
                                Text(
                                    "Opening: ${formatMoney(shift.openingCashCents, currency)}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (shift.status == "CLOSED") {
                                    val variance = ModuleBusinessRules.computeShiftVariance(shift.expectedCashCents, shift.countedCashCents)
                                    Text(
                                        "Expected: ${formatMoney(shift.expectedCashCents, currency)} • Counted: ${formatMoney(shift.countedCashCents, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "${ModuleStrings.varianceLabel(language)}: ${formatMoney(variance, currency)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (variance == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    OutlinedButton(onClick = { closingShift = shift }) {
                                        Text(ModuleStrings.closeShift(language))
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (promotions.isEmpty()) {
                        item {
                            Text(
                                ModuleStrings.emptyState(language),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                    items(promotions, key = { it.id }) { promo ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(promo.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${promo.discountPercentBps / 100.0}% off • ${promo.targetLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = promo.isActive,
                                        onCheckedChange = { onSavePromotion(promo.copy(isActive = it)) }
                                    )
                                    IconButton(onClick = { onDeletePromotion(promo.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = ModuleStrings.delete(language))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        if (selectedTab == 0) {
            OpenShiftDialog(
                language = language,
                currency = currency,
                defaultTerminalLabel = defaultTerminalLabel,
                onDismiss = { showAddDialog = false },
                onSave = {
                    onSaveShift(it)
                    showAddDialog = false
                }
            )
        } else {
            AddPromotionDialog(
                language = language,
                onDismiss = { showAddDialog = false },
                onSave = {
                    onSavePromotion(it)
                    showAddDialog = false
                }
            )
        }
    }

    closingShift?.let { shift ->
        CloseShiftDialog(
            shift = shift,
            language = language,
            currency = currency,
            onDismiss = { closingShift = null },
            onConfirm = {
                onSaveShift(it)
                closingShift = null
            }
        )
    }
}

@Composable
private fun OpenShiftDialog(
    language: AppLanguage,
    currency: String,
    defaultTerminalLabel: String,
    onDismiss: () -> Unit,
    onSave: (CashierShiftEntity) -> Unit
) {
    var terminal by remember { mutableStateOf(defaultTerminalLabel.ifBlank { "Terminal 1" }) }
    var cashier by remember { mutableStateOf("Owner") }
    var openingText by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.openShift(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = terminal, onValueChange = { terminal = it }, label = { Text(ModuleStrings.terminalLabel(language)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cashier, onValueChange = { cashier = it }, label = { Text("Cashier Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text("Opening Cash ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = cashier.isNotBlank(),
                onClick = {
                    val cents = ((openingText.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
                    onSave(
                        CashierShiftEntity(
                            terminalLabel = terminal.trim().ifBlank { "Terminal 1" },
                            cashierName = cashier.trim(),
                            openingCashCents = cents,
                            expectedCashCents = cents,
                            status = "OPEN"
                        )
                    )
                }
            ) { Text(ModuleStrings.openShift(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}

@Composable
private fun CloseShiftDialog(
    shift: CashierShiftEntity,
    language: AppLanguage,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (CashierShiftEntity) -> Unit
) {
    var expectedText by remember { mutableStateOf((shift.openingCashCents / 100.0).toString()) }
    var countedText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val expectedCents = ((expectedText.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
    val countedCents = ((countedText.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
    val varianceCents = ModuleBusinessRules.computeShiftVariance(expectedCents, countedCents)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.closeShift(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = expectedText,
                    onValueChange = { expectedText = it },
                    label = { Text("Expected Cash ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = countedText,
                    onValueChange = { countedText = it },
                    label = { Text("Counted Cash ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "${ModuleStrings.varianceLabel(language)}: ${formatMoney(varianceCents, currency)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (varianceCents == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Reconciliation notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        shift.copy(
                            expectedCashCents = expectedCents,
                            countedCashCents = countedCents,
                            varianceCents = varianceCents,
                            closedAt = System.currentTimeMillis(),
                            status = "CLOSED",
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}

@Composable
private fun AddPromotionDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (PromotionRuleEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("All Products") }
    var percentText by remember { mutableStateOf("10") }
    var minQtyText by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabPromos(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Promotion Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Target / Department") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = percentText,
                        onValueChange = { percentText = it },
                        label = { Text("Discount %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minQtyText,
                        onValueChange = { minQtyText = it },
                        label = { Text("Min Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val bps = ((percentText.toDoubleOrNull() ?: 0.0) * 100.0).toInt().coerceIn(0, 9000)
                    val minMilli = ((minQtyText.toDoubleOrNull() ?: 1.0) * 1000.0).toLong().coerceAtLeast(1000L)
                    onSave(
                        PromotionRuleEntity(
                            name = name.trim(),
                            targetLabel = target.trim().ifBlank { "All Products" },
                            discountPercentBps = bps,
                            minQtyMilli = minMilli,
                            isActive = true
                        )
                    )
                }
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}
