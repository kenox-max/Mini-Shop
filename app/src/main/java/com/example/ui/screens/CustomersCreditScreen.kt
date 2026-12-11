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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.export.formatMoney
import com.example.core.export.formatPlainMoney
import com.example.core.i18n.LocalAppStrings
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerStatement
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersCreditScreen(
    currency: String,
    customers: List<CustomerEntity>,
    selectedStatement: CustomerStatement?,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onRecordRepayment: (customerId: Long, amountCents: Long, method: String, note: String) -> Unit,
    onViewStatement: (Long) -> Unit,
    onShareStatementPdf: (CustomerStatement) -> Unit,
    onDismissStatement: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showCustomerDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var repayCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.customersTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showCustomerDialog = true
                },
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.addCustomer)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(customers, key = { it.id }) { customer ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(customer.name, style = MaterialTheme.typography.titleMedium)
                                val sub = listOf(customer.phone, customer.address)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(sub, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (customer.note.isNotBlank()) {
                                    Text(
                                        customer.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${strings.creditBalance}: ${formatMoney(customer.creditBalanceCents, currency)}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (customer.creditBalanceCents > 0) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.tertiary
                                )
                            }
                            IconButton(onClick = {
                                editingCustomer = customer
                                showCustomerDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = strings.save)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onViewStatement(customer.id) },
                                modifier = Modifier.weight(1f).testTag("statement_customer_${customer.id}")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.customerStatement)
                            }
                            if (customer.creditBalanceCents > 0) {
                                Button(
                                    onClick = { repayCustomer = customer },
                                    modifier = Modifier.weight(1f).testTag("repay_customer_${customer.id}")
                                ) {
                                    Icon(Icons.Default.Payments, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.recordRepayment)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomerDialog) {
        val initial = editingCustomer
        var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
        var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
        var address by remember(initial) { mutableStateOf(initial?.address ?: "") }
        var note by remember(initial) { mutableStateOf(initial?.note ?: "") }
        Dialog(onDismissRequest = { showCustomerDialog = false }) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.addCustomer, style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.nameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("customer_name_input"))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phoneLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(strings.addressLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(strings.saleNotes) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { showCustomerDialog = false }) { Text(strings.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onSaveCustomer(
                                    (initial ?: CustomerEntity(name = "")).copy(
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        address = address.trim(),
                                        note = note.trim()
                                    )
                                )
                                showCustomerDialog = false
                            },
                            enabled = name.isNotBlank(),
                            modifier = Modifier.testTag("save_customer_button")
                        ) { Text(strings.save) }
                    }
                }
            }
        }
    }

    repayCustomer?.let { cust ->
        var amountText by remember(cust) { mutableStateOf(formatPlainMoney(cust.creditBalanceCents)) }
        var method by remember { mutableStateOf("CASH") }
        var note by remember { mutableStateOf("") }
        val methods = listOf("CASH" to strings.methodCash, "TELEBIRR" to strings.methodTelebirr, "BANK_TRANSFER" to strings.methodBank)
        Dialog(onDismissRequest = { repayCustomer = null }) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${strings.recordRepayment}: ${cust.name}", style = MaterialTheme.typography.titleLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(methods) { (code, label) ->
                            FilterChip(selected = method == code, onClick = { method = code }, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("${strings.amount} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("repay_amount_input")
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(strings.description) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { repayCustomer = null }) { Text(strings.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val cents = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(1L)
                                onRecordRepayment(cust.id, cents, method, note)
                                repayCustomer = null
                            },
                            modifier = Modifier.testTag("confirm_repayment_button")
                        ) { Text(strings.confirm) }
                    }
                }
            }
        }
    }

    selectedStatement?.let { statement ->
        val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
        Dialog(onDismissRequest = onDismissStatement) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${strings.customerStatement}: ${statement.customer.name}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${strings.creditBalance}: ${formatMoney(statement.customer.creditBalanceCents, currency)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                        color = if (statement.customer.creditBalanceCents > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                    )
                    HorizontalDivider()
                    Text(strings.invoicesTitle, style = MaterialTheme.typography.labelLarge)
                    if (statement.creditSales.isEmpty()) {
                        Text(strings.noInvoicesYet, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        statement.creditSales.take(20).forEach { sale ->
                            val dueStr = sale.creditDueDateMs?.let { " • ${strings.dueDateLabel} ${sdf.format(Date(it))}" } ?: ""
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${sale.receiptNumber} (${sdf.format(Date(sale.createdAt))}$dueStr)",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${formatMoney(sale.paidCents, currency)}/${formatMoney(sale.totalCents, currency)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono)
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                    Text(strings.repaymentsTitle, style = MaterialTheme.typography.labelLarge)
                    val repaymentsOnly = statement.repayments.filter { it.method == "CREDIT_REPAYMENT" }
                    if (repaymentsOnly.isEmpty()) {
                        Text(strings.noRepaymentsYet, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        repaymentsOnly.take(20).forEach { pay ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${sdf.format(Date(pay.createdAt))} • ${pay.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    formatMoney(pay.amountCents, currency),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono)
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismissStatement, modifier = Modifier.weight(1f)) {
                            Text(strings.close)
                        }
                        Button(
                            onClick = { onShareStatementPdf(statement) },
                            modifier = Modifier.weight(1f).testTag("share_statement_pdf_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.sharePdf)
                        }
                    }
                }
            }
        }
    }
}
