package com.example.ui.screens.modules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import com.example.data.local.ProductEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.SerialUnitEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ElectronicsHubScreen(
    language: AppLanguage,
    currency: String,
    products: List<ProductEntity>,
    serialUnits: List<SerialUnitEntity>,
    repairOrders: List<RepairOrderEntity>,
    onSaveSerial: (SerialUnitEntity) -> Unit,
    onDeleteSerial: (Long) -> Unit,
    onSaveRepair: (RepairOrderEntity) -> Unit,
    onDeleteRepair: (Long) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    val filteredSerials = remember(serialUnits, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) serialUnits else serialUnits.filter {
            it.serialNumber.lowercase().contains(q) ||
                it.imei.lowercase().contains(q) ||
                it.productNameSnapshot.lowercase().contains(q) ||
                it.customerNameSnapshot.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ModuleStrings.electronicsTitle(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("electronics_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = ModuleStrings.back(language))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("electronics_add_fab")) {
                Icon(Icons.Default.Add, contentDescription = ModuleStrings.add(language))
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(ModuleStrings.tabSerials(language), maxLines = 1) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(ModuleStrings.tabRepairs(language), maxLines = 1) })
            }

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search serial, IMEI, model, customer...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                )
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (filteredSerials.isEmpty()) {
                        item { EmptyModuleCard(ModuleStrings.emptyState(language)) }
                    } else {
                        items(filteredSerials, key = { it.id }) { unit ->
                            val endText = unit.warrantyEndMs?.let { dateFmt.format(Date(it)) } ?: "-"
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text(unit.productNameSnapshot, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                Text("SN: ${unit.serialNumber}${if (unit.imei.isNotBlank()) " • IMEI: ${unit.imei}" else ""}", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        AssistChip(onClick = {}, label = { Text(unit.status) })
                                    }
                                    Text("Warranty: ${unit.warrantyMonths}m • Ends: $endText", style = MaterialTheme.typography.bodySmall)
                                    if (unit.customerNameSnapshot.isNotBlank()) {
                                        Text("Customer: ${unit.customerNameSnapshot}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            val next = when (unit.status) {
                                                "IN_STOCK" -> "SOLD"
                                                "SOLD" -> "WARRANTY_CLAIM"
                                                else -> "IN_STOCK"
                                            }
                                            onSaveSerial(unit.copy(status = next))
                                        }) {
                                            Text(
                                                when (unit.status) {
                                                    "IN_STOCK" -> "Mark ${ModuleStrings.sold(language)}"
                                                    "SOLD" -> ModuleStrings.warrantyClaim(language)
                                                    else -> "Return ${ModuleStrings.inStock(language)}"
                                                }
                                            )
                                        }
                                        IconButton(onClick = { onDeleteSerial(unit.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = ModuleStrings.delete(language))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (repairOrders.isEmpty()) {
                        item { EmptyModuleCard(ModuleStrings.emptyState(language)) }
                    } else {
                        items(repairOrders, key = { it.id }) { order ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text("${order.ticketCode} • ${order.deviceName}", style = MaterialTheme.typography.titleMedium)
                                                Text("${order.customerName} • ${order.issueDescription}", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        AssistChip(onClick = {}, label = { Text(order.status) })
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Est: ${formatMoney(order.estimatedCostCents, currency)}", style = MaterialTheme.typography.labelMedium)
                                        if (order.isWarrantyClaim) {
                                            AssistChip(onClick = {}, label = { Text(ModuleStrings.warrantyClaim(language)) })
                                        }
                                    }
                                    val nextStatus = when (order.status) {
                                        "RECEIVED" -> "DIAGNOSING"
                                        "DIAGNOSING" -> "REPAIRING"
                                        "REPAIRING" -> "READY"
                                        "READY" -> "DELIVERED"
                                        else -> null
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (nextStatus != null) {
                                            Button(onClick = { onSaveRepair(order.copy(status = nextStatus)) }) {
                                                Text("→ $nextStatus")
                                            }
                                        }
                                        IconButton(onClick = { onDeleteRepair(order.id) }) {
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
    }

    if (showAddDialog) {
        if (selectedTab == 0) {
            AddSerialDialog(language, products, { onSaveSerial(it); showAddDialog = false }, { showAddDialog = false })
        } else {
            AddRepairDialog(language, { onSaveRepair(it); showAddDialog = false }, { showAddDialog = false })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSerialDialog(
    language: AppLanguage,
    products: List<ProductEntity>,
    onSave: (SerialUnitEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(products.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }
    var serialNo by remember { mutableStateOf("") }
    var imei by remember { mutableStateOf("") }
    var warrantyMonths by remember { mutableStateOf("12") }
    var customer by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabSerials(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = selected?.displayName(language.code) ?: "Select device",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Device") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        products.forEach { p ->
                            DropdownMenuItem(text = { Text(p.displayName(language.code)) }, onClick = { selected = p; expanded = false })
                        }
                    }
                }
                OutlinedTextField(value = serialNo, onValueChange = { serialNo = it }, label = { Text("Serial Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = imei, onValueChange = { imei = it }, label = { Text("IMEI (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = warrantyMonths, onValueChange = { warrantyMonths = it }, label = { Text("Warranty (Months)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("Customer (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val prod = selected ?: return@Button
                    onSave(
                        SerialUnitEntity(
                            productId = prod.id,
                            productNameSnapshot = prod.displayName(language.code),
                            serialNumber = serialNo.trim(),
                            imei = imei.trim(),
                            warrantyMonths = warrantyMonths.toIntOrNull() ?: 12,
                            customerNameSnapshot = customer.trim()
                        )
                    )
                },
                enabled = selected != null && serialNo.isNotBlank()
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}

@Composable
private fun AddRepairDialog(
    language: AppLanguage,
    onSave: (RepairOrderEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var customer by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var device by remember { mutableStateOf("") }
    var serial by remember { mutableStateOf("") }
    var issue by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("0") }
    var warranty by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabRepairs(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = device, onValueChange = { device = it }, label = { Text("Device *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = serial, onValueChange = { serial = it }, label = { Text("Serial / IMEI") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = issue, onValueChange = { issue = it }, label = { Text("Issue *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = costText, onValueChange = { costText = it }, label = { Text("Estimated Cost") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(ModuleStrings.warrantyClaim(language))
                    Switch(checked = warranty, onCheckedChange = { warranty = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val estCents = ((costText.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
                    onSave(
                        RepairOrderEntity(
                            ticketCode = "RP-${System.currentTimeMillis() % 100000}",
                            customerName = customer.trim(),
                            customerPhone = phone.trim(),
                            deviceName = device.trim(),
                            serialNumber = serial.trim(),
                            issueDescription = issue.trim(),
                            isWarrantyClaim = warranty,
                            estimatedCostCents = estCents
                        )
                    )
                },
                enabled = device.isNotBlank() && customer.isNotBlank() && issue.isNotBlank()
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}
