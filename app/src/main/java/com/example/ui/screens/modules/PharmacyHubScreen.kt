package com.example.ui.screens.modules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import com.example.core.category.CategoryProfileRegistry
import com.example.core.category.ModuleStrings
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.core.security.UserRole
import com.example.data.local.ModuleBusinessRules
import com.example.data.local.PatientProfileEntity
import com.example.data.local.PrescriptionRecordEntity
import com.example.data.local.ProductBatchEntity
import com.example.data.local.ProductEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PharmacyHubScreen(
    language: AppLanguage,
    currentRole: UserRole,
    products: List<ProductEntity>,
    batches: List<ProductBatchEntity>,
    prescriptions: List<PrescriptionRecordEntity>,
    patients: List<PatientProfileEntity>,
    regulatoryNotes: String,
    onSaveBatch: (ProductBatchEntity) -> Unit,
    onDeleteBatch: (Long) -> Unit,
    onSavePatient: (PatientProfileEntity) -> Unit,
    onDeletePatient: (Long) -> Unit,
    onSavePrescription: (PrescriptionRecordEntity) -> Unit,
    onTransitionRx: (PrescriptionRecordEntity, String, String) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var revealPatients by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val nowMs = System.currentTimeMillis()
    val isOwner = currentRole == UserRole.OWNER

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ModuleStrings.pharmacyTitle(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pharmacy_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = ModuleStrings.back(language))
                    }
                },
                actions = {
                    if (selectedTab == 2) {
                        IconButton(onClick = { revealPatients = !revealPatients }, modifier = Modifier.testTag("pharmacy_privacy_toggle")) {
                            Icon(
                                if (revealPatients) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = ModuleStrings.privacyMasked(language)
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("pharmacy_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = ModuleStrings.add(language))
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ModuleStrings.pharmacySafetyNote(language),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (regulatoryNotes.isNotBlank()) {
                            Text(
                                text = "${ModuleStrings.regulatoryTitle(language)}: $regulatoryNotes",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(ModuleStrings.tabBatches(language), maxLines = 1) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(ModuleStrings.tabPrescriptions(language), maxLines = 1) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(ModuleStrings.tabPatients(language), maxLines = 1) })
            }

            when (selectedTab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (batches.isEmpty()) {
                        item { EmptyModuleCard(ModuleStrings.emptyState(language)) }
                    } else {
                        items(batches, key = { it.id }) { batch ->
                            val isExpired = ModuleBusinessRules.isBatchExpired(batch.expiryDateMs, nowMs)
                            val isUrgentExpiry = CategoryProfileRegistry.isWithinOneMonthOrExpired(batch.expiryDateMs, nowMs)
                            val countdown = CategoryProfileRegistry.formatExpiryCountdown(batch.expiryDateMs, nowMs)
                            val isRecalled = batch.recallStatus != "ACTIVE"
                            val alertCard = isExpired || isRecalled || isUrgentExpiry
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        alertCard -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                ),
                                border = if (alertCard) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val textColor = if (alertCard) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(batch.productNameSnapshot, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = textColor)
                                            Text("Batch: ${batch.batchNumber}", style = MaterialTheme.typography.bodySmall, color = textColor)
                                        }
                                        val statusLabel = when {
                                            isRecalled -> batch.recallStatus
                                            isExpired -> ModuleStrings.batchExpired(language)
                                            isUrgentExpiry -> countdown ?: "Expiring soon"
                                            else -> ModuleStrings.batchActive(language)
                                        }
                                        AssistChip(onClick = {}, label = { Text(statusLabel) })
                                    }
                                    val expText = batch.expiryDateMs?.let { dateFmt.format(Date(it)) } ?: "-"
                                    val mfgText = batch.mfgDateMs?.let { dateFmt.format(Date(it)) } ?: "-"
                                    Text(
                                        "Qty: ${UnitConversionCalculator.formatScaledMilli(batch.quantityMilli)} • Exp: $expText • Mfg: $mfgText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textColor
                                    )
                                    if (countdown != null) {
                                        Text(
                                            text = countdown,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (alertCard) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    if (batch.supplierNameSnapshot.isNotBlank()) {
                                        Text("Supplier: ${batch.supplierNameSnapshot}", style = MaterialTheme.typography.labelSmall, color = textColor)
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val next = if (batch.recallStatus == "ACTIVE") "RECALLED" else "ACTIVE"
                                                onSaveBatch(batch.copy(recallStatus = next))
                                            }
                                        ) {
                                            Text(if (batch.recallStatus == "ACTIVE") ModuleStrings.batchRecall(language) else "Restore")
                                        }
                                        IconButton(onClick = { onDeleteBatch(batch.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = ModuleStrings.delete(language))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (prescriptions.isEmpty()) {
                        item { EmptyModuleCard(ModuleStrings.emptyState(language)) }
                    } else {
                        items(prescriptions, key = { it.id }) { rx ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Default.Medication, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text("${rx.rxNumber} • ${rx.medicineNameSnapshot}", style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    "Patient: ${ModuleBusinessRules.maskPatientName(rx.patientNameSnapshot.ifBlank { "Walk-in" }, !revealPatients && !isOwner)}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                        AssistChip(onClick = {}, label = { Text(rx.status) })
                                    }
                                    if (rx.prescriberName.isNotBlank() || rx.dosageInstructions.isNotBlank()) {
                                        Text("${rx.prescriberName} • ${rx.dosageInstructions}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Qty: ${UnitConversionCalculator.formatScaledMilli(rx.qtyMilli)}", style = MaterialTheme.typography.labelMedium)
                                        if (rx.isControlled) {
                                            AssistChip(onClick = {}, label = { Text(ModuleStrings.controlledTag(language)) })
                                        }
                                        if (rx.batchNumberSnapshot.isNotBlank()) {
                                            Text("Batch: ${rx.batchNumberSnapshot}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    if (rx.reviewedBy.isNotBlank()) {
                                        Text("Reviewed by: ${rx.reviewedBy}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (rx.status == "PENDING_REVIEW") {
                                            Button(onClick = { onTransitionRx(rx, "APPROVED", "Reviewed") }, enabled = isOwner) {
                                                if (!isOwner) {
                                                    Icon(Icons.Default.Lock, contentDescription = null)
                                                    Spacer(Modifier.width(4.dp))
                                                }
                                                Text(ModuleStrings.approveRx(language))
                                            }
                                        }
                                        if (rx.status in setOf("PENDING_REVIEW", "APPROVED")) {
                                            Button(onClick = { onTransitionRx(rx, "DISPENSED", "Dispensed") }, enabled = isOwner) {
                                                Text(ModuleStrings.dispenseRx(language))
                                            }
                                        }
                                        if (rx.status == "DISPENSED") {
                                            OutlinedButton(onClick = { onTransitionRx(rx, "RETURNED", "Medicine returned") }) {
                                                Text(ModuleStrings.returnRx(language))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (patients.isEmpty()) {
                        item { EmptyModuleCard(ModuleStrings.emptyState(language)) }
                    } else {
                        items(patients, key = { it.id }) { p ->
                            val masked = p.isPrivacyMasked && !revealPatients
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            "${p.patientCode} • ${ModuleBusinessRules.maskPatientName(p.fullName, masked)}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            if (masked) "Phone hidden • ${ModuleStrings.privacyMasked(language)}" else "Phone: ${p.phone.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (p.allergiesNote.isNotBlank()) {
                                            Text(
                                                "Allergies: ${if (masked) "***" else p.allergiesNote}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDeletePatient(p.id) }) {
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
        when (selectedTab) {
            0 -> AddBatchDialog(
                language = language,
                products = products,
                onSave = { onSaveBatch(it); showAddDialog = false },
                onDismiss = { showAddDialog = false }
            )
            1 -> AddPrescriptionDialog(
                language = language,
                products = products,
                batches = batches,
                patients = patients,
                onSave = { onSavePrescription(it); showAddDialog = false },
                onDismiss = { showAddDialog = false }
            )
            else -> AddPatientDialog(
                language = language,
                onSave = { onSavePatient(it); showAddDialog = false },
                onDismiss = { showAddDialog = false }
            )
        }
    }
}

@Composable
fun EmptyModuleCard(message: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBatchDialog(
    language: AppLanguage,
    products: List<ProductEntity>,
    onSave: (ProductBatchEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }
    var batchNumber by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("10") }
    var supplier by remember { mutableStateOf("") }
    var expiryDaysText by remember { mutableStateOf("180") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabBatches(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = selectedProduct?.displayName(language.code) ?: "Select product",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Medicine / Product") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        products.forEach { p ->
                            DropdownMenuItem(text = { Text(p.displayName(language.code)) }, onClick = { selectedProduct = p; expanded = false })
                        }
                    }
                }
                OutlinedTextField(value = batchNumber, onValueChange = { batchNumber = it }, label = { Text("Batch No. *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = expiryDaysText, onValueChange = { expiryDaysText = it }, label = { Text("Expires in days (negative = expired)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val prod = selectedProduct ?: return@Button
                    val qtyMilli = ((qtyText.toDoubleOrNull() ?: 1.0) * 1000.0).toLong().coerceAtLeast(1L)
                    val days = expiryDaysText.toLongOrNull()
                    val expMs = days?.let { System.currentTimeMillis() + it * 86_400_000L }
                    onSave(
                        ProductBatchEntity(
                            productId = prod.id,
                            productNameSnapshot = prod.displayName(language.code),
                            batchNumber = batchNumber.trim(),
                            expiryDateMs = expMs,
                            supplierNameSnapshot = supplier.trim(),
                            quantityMilli = qtyMilli,
                            unitCostCents = prod.costPriceCents
                        )
                    )
                },
                enabled = selectedProduct != null && batchNumber.isNotBlank()
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}

@Composable
private fun AddPatientDialog(
    language: AppLanguage,
    onSave: (PatientProfileEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("PT-${(System.currentTimeMillis() % 10000)}") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var allergies by remember { mutableStateOf("") }
    var masked by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabPatients(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Patient Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = allergies, onValueChange = { allergies = it }, label = { Text("Allergies / Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(ModuleStrings.privacyMasked(language))
                    Switch(checked = masked, onCheckedChange = { masked = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        PatientProfileEntity(
                            patientCode = code.trim(),
                            fullName = name.trim(),
                            phone = phone.trim(),
                            allergiesNote = allergies.trim(),
                            isPrivacyMasked = masked
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddPrescriptionDialog(
    language: AppLanguage,
    products: List<ProductEntity>,
    batches: List<ProductBatchEntity>,
    patients: List<PatientProfileEntity>,
    onSave: (PrescriptionRecordEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var rxNumber by remember { mutableStateOf("RX-${System.currentTimeMillis() % 100000}") }
    var medicine by remember { mutableStateOf(products.firstOrNull()?.displayName(language.code).orEmpty()) }
    var selectedBatch by remember { mutableStateOf(batches.firstOrNull { it.recallStatus == "ACTIVE" }) }
    var batchExpanded by remember { mutableStateOf(false) }
    var patientName by remember { mutableStateOf(patients.firstOrNull()?.fullName.orEmpty()) }
    var prescriber by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var controlled by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabPrescriptions(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = rxNumber, onValueChange = { rxNumber = it }, label = { Text("Rx Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = medicine, onValueChange = { medicine = it }, label = { Text("Medicine Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = patientName, onValueChange = { patientName = it }, label = { Text("Patient Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = prescriber, onValueChange = { prescriber = it }, label = { Text("Prescriber") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dosage, onValueChange = { dosage = it }, label = { Text("Dosage Instructions") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (batches.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = batchExpanded, onExpandedChange = { batchExpanded = it }) {
                        OutlinedTextField(
                            value = selectedBatch?.let { "${it.batchNumber} (${it.productNameSnapshot})" } ?: "No batch selected",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Batch") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(batchExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = batchExpanded, onDismissRequest = { batchExpanded = false }) {
                            batches.forEach { b ->
                                DropdownMenuItem(
                                    text = { Text("${b.batchNumber} • ${b.productNameSnapshot} (${b.recallStatus})") },
                                    onClick = { selectedBatch = b; batchExpanded = false }
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(ModuleStrings.controlledTag(language))
                    Switch(checked = controlled, onCheckedChange = { controlled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qtyMilli = ((qtyText.toDoubleOrNull() ?: 1.0) * 1000.0).toLong().coerceAtLeast(1000L)
                    onSave(
                        PrescriptionRecordEntity(
                            rxNumber = rxNumber.trim(),
                            patientNameSnapshot = patientName.trim(),
                            prescriberName = prescriber.trim(),
                            productId = selectedBatch?.productId,
                            medicineNameSnapshot = medicine.trim(),
                            dosageInstructions = dosage.trim(),
                            qtyMilli = qtyMilli,
                            batchId = selectedBatch?.id,
                            batchNumberSnapshot = selectedBatch?.batchNumber.orEmpty(),
                            isControlled = controlled
                        )
                    )
                },
                enabled = medicine.isNotBlank()
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}
