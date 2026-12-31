package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.core.export.formatMoney
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.localizeExpenseCategory
import com.example.core.i18n.localizePaymentMethod
import com.example.data.local.ExpenseEntity
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    currency: String,
    expenses: List<ExpenseEntity>,
    onAddExpense: (category: String, description: String, amountCents: Long, method: String, incurredAt: Long, notes: String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.expensesTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.addExpense)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(expenses, key = { it.id }) { exp ->
                val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(exp.incurredAt))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.localizeExpenseCategory(exp.category), style = MaterialTheme.typography.titleMedium)
                            if (exp.description.isNotBlank()) {
                                Text(exp.description, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (exp.notes.isNotBlank()) {
                                Text(
                                    exp.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "$dateStr • ${strings.localizePaymentMethod(exp.paymentMethod)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "-${formatMoney(exp.amountCents, currency)}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        val presets = listOf(
            "Rent" to strings.expenseRent,
            "Utilities" to strings.expenseUtilities,
            "Transport" to strings.expenseTransport,
            "Wages" to strings.expenseWages,
            "Supplies" to strings.expenseSupplies,
            "Other" to strings.expenseOther
        )
        val methods = listOf("CASH" to strings.methodCash, "TELEBIRR" to strings.methodTelebirr, "BANK_TRANSFER" to strings.methodBank)
        var category by remember { mutableStateOf(presets.first().first) }
        var isCustomCategory by remember { mutableStateOf(false) }
        var customCategoryText by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("CASH") }
        var description by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var incurredAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var showDatePicker by remember { mutableStateOf(false) }

        val dateFmt = remember(incurredAt) {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(incurredAt))
        }
        val finalCategory = if (isCustomCategory) customCategoryText.trim() else category
        val canSave = (amountText.toDoubleOrNull() ?: 0.0) > 0.0 && finalCategory.isNotBlank()

        Dialog(onDismissRequest = { showAdd = false }) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.addExpense, style = MaterialTheme.typography.titleLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { (code, label) ->
                            FilterChip(
                                selected = !isCustomCategory && category == code,
                                onClick = {
                                    isCustomCategory = false
                                    category = code
                                },
                                label = { Text(label) }
                            )
                        }
                        item(key = "custom_expense_category_chip") {
                            FilterChip(
                                selected = isCustomCategory,
                                onClick = { isCustomCategory = true },
                                label = { Text("Custom") },
                                modifier = Modifier.testTag("expense_custom_category_chip")
                            )
                        }
                    }
                    if (isCustomCategory) {
                        OutlinedTextField(
                            value = customCategoryText,
                            onValueChange = { customCategoryText = it },
                            label = { Text("Custom expense type") },
                            placeholder = { Text("e.g., Internet, Packaging, Security") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("expense_custom_category_input")
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(methods) { (code, label) ->
                            FilterChip(
                                selected = method == code,
                                onClick = { method = code },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("${strings.amount} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(strings.description) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("expense_desc_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(strings.saleNotes) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("${strings.expenseDatePrefix}: $dateFmt")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { showAdd = false }) { Text(strings.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val cents = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                                if (cents > 0 && finalCategory.isNotBlank()) {
                                    onAddExpense(finalCategory, description, cents, method, incurredAt, notes)
                                    showAdd = false
                                }
                            },
                            enabled = canSave,
                            modifier = Modifier.testTag("save_expense_button")
                        ) { Text(strings.save) }
                    }
                }
            }
        }

        if (showDatePicker) {
            val pickerState = rememberDatePickerState(initialSelectedDateMillis = incurredAt)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        pickerState.selectedDateMillis?.let { incurredAt = it }
                        showDatePicker = false
                    }) { Text(strings.confirm) }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) }
                }
            ) {
                DatePicker(state = pickerState)
            }
        }
    }
}
