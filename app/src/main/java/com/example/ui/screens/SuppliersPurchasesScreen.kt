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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import com.example.core.export.formatMoney
import com.example.core.export.formatPlainMoney
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.LocalizedUnitSpec
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseOrderDraftItem
import com.example.data.local.PurchaseOrderEntity
import com.example.data.local.SupplierEntity
import com.example.ui.theme.JetBrainsMono
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersPurchasesScreen(
    currency: String,
    suppliers: List<SupplierEntity>,
    purchaseOrders: List<PurchaseOrderEntity>,
    products: List<ProductEntity>,
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    measurementUnits: List<MeasurementUnitEntity> = emptyList(),
    onSaveSupplier: (SupplierEntity) -> Unit,
    onCreatePurchaseOrder: (supplierId: Long, items: List<PurchaseOrderDraftItem>, note: String) -> Unit,
    onReceiveOrder: (purchaseId: Long, paidNowCents: Long, method: String) -> Unit,
    onPaySupplier: (supplierId: Long, amountCents: Long, method: String, note: String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var showCreatePo by remember { mutableStateOf(false) }
    var receivingOrder by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    var payingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.suppliersTitle) },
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
                    if (selectedTab == 0) {
                        editingSupplier = null
                        showSupplierDialog = true
                    } else {
                        showCreatePo = true
                    }
                },
                modifier = Modifier.testTag("suppliers_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(strings.suppliersTitle) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(strings.createPo) }
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(suppliers, key = { it.id }) { supplier ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(supplier.name, style = MaterialTheme.typography.titleMedium)
                                    val contactLine = listOf(supplier.phone, supplier.email, supplier.address)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                    if (contactLine.isNotBlank()) {
                                        Text(contactLine, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (supplier.notes.isNotBlank()) {
                                        Text(
                                            supplier.notes,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "${strings.balanceOwed}: ${formatMoney(supplier.balanceOwedCents, currency)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                        color = if (supplier.balanceOwedCents > 0) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        editingSupplier = supplier
                                        showSupplierDialog = true
                                    }) {
                                        Icon(Icons.Default.Edit, contentDescription = strings.save)
                                    }
                                    if (supplier.balanceOwedCents > 0) {
                                        Button(
                                            onClick = { payingSupplier = supplier },
                                            modifier = Modifier.testTag("pay_supplier_${supplier.id}")
                                        ) {
                                            Icon(Icons.Default.Payments, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.paySupplier)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(purchaseOrders, key = { it.id }) { po ->
                        val isReceived = po.status == "RECEIVED"
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(po.poNumber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono))
                                        Badge { Text(po.status) }
                                    }
                                    Text(po.supplierNameSnapshot, style = MaterialTheme.typography.bodyMedium)
                                    if (po.note.isNotBlank()) {
                                        Text(po.note, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text(
                                        "${strings.total}: ${formatMoney(po.totalCents, currency)} • ${strings.paidAmount}: ${formatMoney(po.paidCents, currency)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
                                    )
                                }
                                if (!isReceived) {
                                    Button(
                                        onClick = { receivingOrder = po },
                                        modifier = Modifier.testTag("receive_po_${po.id}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.receiveOrder)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSupplierDialog) {
        val initial = editingSupplier
        var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
        var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
        var email by remember(initial) { mutableStateOf(initial?.email ?: "") }
        var address by remember(initial) { mutableStateOf(initial?.address ?: "") }
        var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
        Dialog(onDismissRequest = { showSupplierDialog = false }) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.addSupplier, style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("supplier_name_input"))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phoneLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(strings.addressLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(strings.saleNotes) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { showSupplierDialog = false }) { Text(strings.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onSaveSupplier(
                                    (initial ?: SupplierEntity(name = "")).copy(
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        email = email.trim(),
                                        address = address.trim(),
                                        notes = notes.trim()
                                    )
                                )
                                showSupplierDialog = false
                            },
                            enabled = name.isNotBlank(),
                            modifier = Modifier.testTag("save_supplier_button")
                        ) { Text(strings.save) }
                    }
                }
            }
        }
    }

    if (showCreatePo) {
        CreatePurchaseOrderDialog(
            currency = currency,
            currentLanguage = currentLanguage,
            measurementUnits = measurementUnits,
            suppliers = suppliers,
            products = products,
            onCreate = { supId, items, note ->
                onCreatePurchaseOrder(supId, items, note)
                showCreatePo = false
            },
            onDismiss = { showCreatePo = false }
        )
    }

    receivingOrder?.let { order ->
        var paidText by remember(order) { mutableStateOf(formatPlainMoney(order.totalCents)) }
        var method by remember { mutableStateOf("CASH") }
        val methods = listOf("CASH" to strings.methodCash, "TELEBIRR" to strings.methodTelebirr, "BANK_TRANSFER" to strings.methodBank)
        Dialog(onDismissRequest = { receivingOrder = null }) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${strings.receiveOrder}: ${order.poNumber}", style = MaterialTheme.typography.titleLarge)
                    Text("${strings.total}: ${formatMoney(order.totalCents, currency)}", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(methods) { (code, label) ->
                            FilterChip(selected = method == code, onClick = { method = code }, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it },
                        label = { Text("${strings.paidAmount} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { receivingOrder = null }) { Text(strings.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val paid = ((paidText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
                                onReceiveOrder(order.id, paid, method)
                                receivingOrder = null
                            },
                            modifier = Modifier.testTag("confirm_receive_po_button")
                        ) { Text(strings.confirm) }
                    }
                }
            }
        }
    }

    payingSupplier?.let { sup ->
        var amountText by remember(sup) { mutableStateOf(formatPlainMoney(sup.balanceOwedCents)) }
        var method by remember { mutableStateOf("CASH") }
        var note by remember { mutableStateOf("") }
        val methods = listOf("CASH" to strings.methodCash, "TELEBIRR" to strings.methodTelebirr, "BANK_TRANSFER" to strings.methodBank)
        Dialog(onDismissRequest = { payingSupplier = null }) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${strings.paySupplier}: ${sup.name}", style = MaterialTheme.typography.titleLarge)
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
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(strings.saleNotes) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { payingSupplier = null }) { Text(strings.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val cents = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(1L)
                                onPaySupplier(sup.id, cents, method, note.ifBlank { "Supplier payment ($method)" })
                                payingSupplier = null
                            }
                        ) { Text(strings.confirm) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePurchaseOrderDialog(
    currency: String,
    currentLanguage: AppLanguage,
    measurementUnits: List<MeasurementUnitEntity>,
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    onCreate: (Long, List<PurchaseOrderDraftItem>, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val unitSpecs = remember(measurementUnits) {
        if (measurementUnits.isNotEmpty()) {
            measurementUnits.map { LocalizedUnitSpec(it.unitId, it.nameEn, it.nameAm, it.nameOm, it.symbol, it.sortOrder) }
        } else {
            MeasurementUnitsCatalog.defaultUnits
        }
    }
    var selectedSupplier by remember { mutableStateOf(suppliers.firstOrNull()) }
    var supExpanded by remember { mutableStateOf(false) }
    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var prodExpanded by remember { mutableStateOf(false) }
    var purchaseUnitId by remember {
        mutableStateOf(
            selectedProduct?.purchaseUnitId?.takeIf { it.isNotBlank() }
                ?: selectedProduct?.unit?.takeIf { it.isNotBlank() }
                ?: "package"
        )
    }
    var unitExpanded by remember { mutableStateOf(false) }
    var qtyText by remember { mutableStateOf("10") }
    var piecesPerPkgText by remember {
        mutableStateOf(
            selectedProduct?.piecesPerPackageScaled?.takeIf { it > 1000L }
                ?.let { UnitConversionCalculator.formatScaledMilli(it) }
                ?: if (MeasurementUnitsCatalog.isConvertibleBulkUnit(purchaseUnitId)) "24" else "1"
        )
    }
    var costText by remember { mutableStateOf(selectedProduct?.let { formatPlainMoney(it.costPriceCents) } ?: "") }
    var sellPriceText by remember { mutableStateOf(selectedProduct?.let { formatPlainMoney(it.sellPriceCents) } ?: "") }
    var poNote by remember { mutableStateOf("") }
    val draftItems = remember { mutableStateListOf<Triple<String, String, PurchaseOrderDraftItem>>() }

    val sellingUnitId = selectedProduct?.unit?.ifBlank { "piece" } ?: "piece"
    val showConversionFields = MeasurementUnitsCatalog.isConvertibleBulkUnit(purchaseUnitId) ||
        !purchaseUnitId.equals(sellingUnitId, ignoreCase = true)

    val liveCalc = remember(qtyText, piecesPerPkgText, costText, sellPriceText, showConversionFields) {
        val factor = if (showConversionFields) piecesPerPkgText else "1"
        UnitConversionCalculator.calculateFromDecimalStrings(
            packageQtyStr = qtyText,
            piecesPerPackageStr = factor,
            purchasePricePerPackageStr = costText,
            sellingPricePerPieceStr = sellPriceText
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.createPo, style = MaterialTheme.typography.titleLarge)
                ExposedDropdownMenuBox(expanded = supExpanded, onExpandedChange = { supExpanded = it }) {
                    OutlinedTextField(
                        value = selectedSupplier?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.suppliersTitle) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(supExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = supExpanded, onDismissRequest = { supExpanded = false }) {
                        suppliers.forEach { sup ->
                            DropdownMenuItem(
                                text = { Text(sup.name) },
                                onClick = {
                                    selectedSupplier = sup
                                    supExpanded = false
                                }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = it }) {
                    OutlinedTextField(
                        value = selectedProduct?.displayName(currentLanguage.code) ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.productName) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(prodExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                        products.forEach { prod ->
                            DropdownMenuItem(
                                text = { Text(prod.displayName(currentLanguage.code)) },
                                onClick = {
                                    selectedProduct = prod
                                    val nextPurchaseUnit = prod.purchaseUnitId.ifBlank { prod.unit }
                                    purchaseUnitId = nextPurchaseUnit
                                    piecesPerPkgText = if (prod.piecesPerPackageScaled > 1000L) {
                                        UnitConversionCalculator.formatScaledMilli(prod.piecesPerPackageScaled)
                                    } else if (MeasurementUnitsCatalog.isConvertibleBulkUnit(nextPurchaseUnit)) "24" else "1"
                                    costText = formatPlainMoney(prod.costPriceCents)
                                    sellPriceText = formatPlainMoney(prod.sellPriceCents)
                                    prodExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = unitExpanded, onExpandedChange = { unitExpanded = it }) {
                    OutlinedTextField(
                        value = MeasurementUnitsCatalog.localize(purchaseUnitId, currentLanguage, unitSpecs),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("${strings.purchaseUnitLabel} (${strings.sellingUnitLabel}: ${MeasurementUnitsCatalog.localize(sellingUnitId, currentLanguage, unitSpecs)})") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(unitExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth().testTag("po_purchase_unit_field")
                    )
                    ExposedDropdownMenu(expanded = unitExpanded, onDismissRequest = { unitExpanded = false }) {
                        unitSpecs.forEach { spec ->
                            DropdownMenuItem(
                                text = { Text("${spec.localizedName(currentLanguage)} (${spec.symbol})") },
                                onClick = {
                                    purchaseUnitId = spec.unitId
                                    if (!MeasurementUnitsCatalog.isConvertibleBulkUnit(spec.unitId) && spec.unitId == sellingUnitId) {
                                        piecesPerPkgText = "1"
                                    } else if ((piecesPerPkgText.toDoubleOrNull() ?: 1.0) <= 1.0 && MeasurementUnitsCatalog.isConvertibleBulkUnit(spec.unitId)) {
                                        piecesPerPkgText = "24"
                                    }
                                    unitExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qty (${MeasurementUnitsCatalog.localize(purchaseUnitId, currentLanguage, unitSpecs)})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("po_qty_input")
                    )
                    if (showConversionFields) {
                        OutlinedTextField(
                            value = piecesPerPkgText,
                            onValueChange = { piecesPerPkgText = it },
                            label = { Text(strings.piecesPerPackageLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("po_pieces_per_pkg_input")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = {
                            Text(
                                if (showConversionFields) "${strings.packageCostLabel} ($currency)"
                                else "${strings.costPrice} ($currency)"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("po_cost_input")
                    )
                    OutlinedTextField(
                        value = sellPriceText,
                        onValueChange = { sellPriceText = it },
                        label = { Text("${strings.sellPrice} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("po_sell_price_input")
                    )
                }

                if (liveCalc != null) {
                    Card(modifier = Modifier.fillMaxWidth().testTag("po_conversion_preview")) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "${strings.totalSellingUnitsLabel}: ${liveCalc.totalPiecesPurchased.toPlainString()} ${MeasurementUnitsCatalog.localize(sellingUnitId, currentLanguage, unitSpecs)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                "${strings.costPerSellingUnitLabel}: ${formatMoney(liveCalc.costPerPieceCentsRounded, currency)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "${strings.profitPerSellingUnitLabel}: ${formatMoney(liveCalc.profitPerPieceCentsRounded, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (liveCalc.profitPerPieceCentsRounded >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            Text(
                                "${strings.expectedTotalProfitLabel}: ${formatMoney(liveCalc.expectedTotalProfitCents, currency)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                color = if (liveCalc.expectedTotalProfitCents >= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = poNote,
                    onValueChange = { poNote = it },
                    label = { Text(strings.saleNotes) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        val prod = selectedProduct ?: return@OutlinedButton
                        val qty = qtyText.toIntOrNull() ?: 0
                        val cost = ((costText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                        val sellCents = ((sellPriceText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
                        val factorScaled = if (showConversionFields) {
                            UnitConversionCalculator.parseScaledMilli(piecesPerPkgText, 1000L)
                        } else 1000L
                        if (qty > 0 && cost >= 0) {
                            val localizedPkg = MeasurementUnitsCatalog.localize(purchaseUnitId, currentLanguage, unitSpecs)
                            draftItems += Triple(
                                prod.displayName(currentLanguage.code),
                                localizedPkg,
                                PurchaseOrderDraftItem(
                                    productId = prod.id,
                                    orderedQty = qty,
                                    unitCostCents = cost,
                                    purchaseUnitId = purchaseUnitId,
                                    piecesPerPackageScaled = factorScaled,
                                    sellingPricePerUnitCents = sellCents.takeIf { it > 0L }
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("po_add_line_button")
                ) {
                    Text("+ Add Line Item")
                }

                draftItems.forEach { (name, pkgLabel, item) ->
                    val totalPcs = (item.orderedQty * item.piecesPerPackageScaled) / 1000L
                    Text(
                        "• $name: ${item.orderedQty} $pkgLabel ($totalPcs base) × ${formatMoney(item.unitCostCents, currency)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val sup = selectedSupplier ?: return@Button
                            onCreate(sup.id, draftItems.map { it.third }, poNote.trim())
                        },
                        enabled = selectedSupplier != null && draftItems.isNotEmpty(),
                        modifier = Modifier.testTag("save_po_button")
                    ) { Text(strings.save) }
                }
            }
        }
    }
}
