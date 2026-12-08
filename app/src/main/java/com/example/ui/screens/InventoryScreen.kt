package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import com.example.core.export.formatMoney
import com.example.core.export.formatPlainMoney
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.LocalizedUnitSpec
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.core.security.ShopSettings
import com.example.core.security.UserRole
import com.example.data.local.CategoryEntity
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockMovementEntity
import com.example.ui.TranslationUiState
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

enum class InventoryFilter { ALL, LOW_STOCK, EXPIRING }

@Composable
fun InventoryScreen(
    settings: ShopSettings,
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    movements: List<StockMovementEntity>,
    currentRole: UserRole,
    measurementUnits: List<MeasurementUnitEntity> = emptyList(),
    translationState: TranslationUiState = TranslationUiState.Idle,
    onAutoTranslate: (String) -> Unit = {},
    onResetTranslationState: () -> Unit = {},
    onSaveProduct: (ProductEntity) -> Unit,
    onToggleActive: (ProductEntity) -> Unit,
    onSaveCategory: (String) -> Unit,
    onAdjustStock: (productId: Long, deltaQty: Int, note: String, reasonLabel: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val cur = settings.currency
    val customUnitSpecs = remember(measurementUnits) {
        measurementUnits.map {
            LocalizedUnitSpec(it.unitId, it.nameEn, it.nameAm, it.nameOm, it.symbol, it.sortOrder)
        }
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(InventoryFilter.ALL) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var adjustingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val movementDateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    val now = remember(products.size) { System.currentTimeMillis() }
    val thirtyDays = now + 30L * 86_400_000L

    val filtered = remember(products, search, filterMode) {
        val q = search.trim().lowercase()
        products.filter { p ->
            val matchesFilter = when (filterMode) {
                InventoryFilter.ALL -> true
                InventoryFilter.LOW_STOCK -> p.stockQty <= p.lowStockThreshold
                InventoryFilter.EXPIRING -> p.expiryDateMs != null && p.expiryDateMs <= thirtyDays
            }
            val matchesQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.nameEn.lowercase().contains(q) ||
                p.nameAm.lowercase().contains(q) ||
                p.nameOm.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.barcode.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            if (selectedTab == 0 && currentRole == UserRole.OWNER) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        onResetTranslationState()
                        showProductDialog = true
                    },
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.addProduct)
                }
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
                    text = { Text(strings.productsTitle) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(strings.stockMovements) }
                )
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(strings.searchHint) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("inventory_search_input")
                    )

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            FilterChip(
                                selected = filterMode == InventoryFilter.ALL,
                                onClick = { filterMode = InventoryFilter.ALL },
                                label = { Text(strings.allItems) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = filterMode == InventoryFilter.LOW_STOCK,
                                onClick = { filterMode = InventoryFilter.LOW_STOCK },
                                label = { Text(strings.lowStockOnly) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = filterMode == InventoryFilter.EXPIRING,
                                onClick = { filterMode = InventoryFilter.EXPIRING },
                                label = { Text(strings.expiringSoonFilter) }
                            )
                        }
                        if (currentRole == UserRole.OWNER) {
                            item {
                                OutlinedButton(onClick = { showCategoryDialog = true }) {
                                    Text("+ ${strings.category}")
                                }
                            }
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            val isLow = product.stockQty <= product.lowStockThreshold
                            val expiryText = product.expiryDateMs?.let { dateFormat.format(Date(it)) }
                            val localizedName = product.displayName(currentLanguage.code)
                            val altNames = listOf(product.nameEn, product.nameAm, product.nameOm)
                                .filter { it.isNotBlank() && it != localizedName }
                                .distinct()
                                .joinToString(" • ")
                            Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = localizedName + if (!product.isActive) " (Inactive)" else "",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        if (altNames.isNotBlank()) {
                                            Text(
                                                text = altNames,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Text(
                                            text = "SKU: ${product.sku}" +
                                                (if (product.barcode.isNotBlank()) " • ${product.barcode}" else "") +
                                                (if (expiryText != null) " • Exp: $expiryText" else ""),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (product.expiryDateMs != null && product.expiryDateMs <= thirtyDays)
                                                MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(
                                                text = "${strings.sellPrice}: ${formatMoney(product.sellPriceCents, cur)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (currentRole == UserRole.OWNER) {
                                                Text(
                                                    text = "${strings.costPrice}: ${formatMoney(product.costPriceCents, cur)}",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${strings.stockQty}: ${product.stockQty} ${MeasurementUnitsCatalog.localize(product.unit, currentLanguage, customUnitSpecs)}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                            color = if (isLow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = { adjustingProduct = product },
                                            modifier = Modifier.testTag("adjust_stock_${product.id}")
                                        ) {
                                            Icon(Icons.Default.Exposure, contentDescription = strings.adjustStock)
                                        }
                                        if (currentRole == UserRole.OWNER) {
                                            IconButton(
                                                onClick = { onToggleActive(product) }
                                            ) {
                                                Icon(
                                                    if (product.isActive) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                    contentDescription = strings.activeStatusLabel
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    editingProduct = product
                                                    onResetTranslationState()
                                                    showProductDialog = true
                                                },
                                                modifier = Modifier.testTag("edit_product_${product.id}")
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = strings.addProduct)
                                            }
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(movements, key = { it.id }) { mov ->
                        val dateStr = movementDateFormat.format(Date(mov.createdAt))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mov.productNameSnapshot, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${mov.reason} • $dateStr • ${mov.note}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    val prefix = if (mov.deltaQty > 0) "+" else ""
                                    Text(
                                        text = "$prefix${mov.deltaQty}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (mov.deltaQty >= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "Bal: ${mov.balanceAfter}",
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

    if (showProductDialog) {
        ProductEditorDialog(
            initial = editingProduct,
            categories = categories,
            currentLanguage = currentLanguage,
            unitSpecs = if (customUnitSpecs.isNotEmpty()) customUnitSpecs else MeasurementUnitsCatalog.defaultUnits,
            translationState = translationState,
            onAutoTranslate = onAutoTranslate,
            onResetTranslationState = onResetTranslationState,
            onSave = {
                onSaveProduct(it)
                onResetTranslationState()
                showProductDialog = false
            },
            onDismiss = {
                onResetTranslationState()
                showProductDialog = false
            }
        )
    }

    adjustingProduct?.let { prod ->
        StockAdjustmentDialog(
            product = prod,
            allowNegative = currentRole == UserRole.OWNER && settings.allowNegativeStock,
            onApply = { delta, note, reason ->
                onAdjustStock(prod.id, delta, note, reason)
                adjustingProduct = null
            },
            onDismiss = { adjustingProduct = null }
        )
    }

    if (showCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showCategoryDialog = false }) {
            Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(strings.category, style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it },
                        label = { Text(strings.category) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { showCategoryDialog = false }) { Text(strings.cancel) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onSaveCategory(catName)
                                showCategoryDialog = false
                            },
                            enabled = catName.isNotBlank()
                        ) { Text(strings.save) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProductEditorDialog(
    initial: ProductEntity?,
    categories: List<CategoryEntity>,
    currentLanguage: AppLanguage,
    unitSpecs: List<LocalizedUnitSpec>,
    translationState: TranslationUiState,
    onAutoTranslate: (String) -> Unit,
    onResetTranslationState: () -> Unit,
    onSave: (ProductEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val allUnitIds = remember(unitSpecs) { unitSpecs.map { it.unitId } }
    val quickSpecs = remember(unitSpecs) {
        val preferred = listOf("piece", "kilogram", "gram", "liter", "milliliter", "package", "box", "bottle")
        preferred.mapNotNull { id -> unitSpecs.firstOrNull { it.unitId == id } }.ifEmpty { unitSpecs.take(8) }
    }
    val unitFocusRequester = remember { FocusRequester() }

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var nameEn by remember { mutableStateOf(initial?.nameEn ?: "") }
    var nameAm by remember { mutableStateOf(initial?.nameAm ?: "") }
    var nameOm by remember { mutableStateOf(initial?.nameOm ?: "") }
    var lastAutoTranslatedInput by remember { mutableStateOf(initial?.name?.trim() ?: "") }
    var manuallyEditedTranslations by remember { mutableStateOf(false) }

    var sku by remember { mutableStateOf(initial?.sku ?: "") }
    var barcode by remember { mutableStateOf(initial?.barcode ?: "") }
    var selectedCategoryId by remember { mutableStateOf(initial?.categoryId) }
    var costText by remember { mutableStateOf(initial?.let { formatPlainMoney(it.costPriceCents) } ?: "") }
    var sellText by remember { mutableStateOf(initial?.let { formatPlainMoney(it.sellPriceCents) } ?: "") }
    var stockText by remember { mutableStateOf(initial?.stockQty?.toString() ?: "0") }
    var thresholdText by remember { mutableStateOf(initial?.lowStockThreshold?.toString() ?: "5") }
    val initialUnitId = remember(initial, unitSpecs) {
        initial?.unit?.let { MeasurementUnitsCatalog.normalizeToUnitId(it, unitSpecs) } ?: "piece"
    }
    var unit by remember { mutableStateOf(initialUnitId) }
    var customUnitSelected by remember {
        mutableStateOf(initial?.unit != null && initialUnitId !in allUnitIds)
    }
    var purchaseUnitId by remember {
        mutableStateOf(initial?.purchaseUnitId?.let { MeasurementUnitsCatalog.normalizeToUnitId(it, unitSpecs) } ?: "package")
    }
    var purchaseUnitExpanded by remember { mutableStateOf(false) }
    var piecesPerPkgText by remember {
        mutableStateOf(
            if (initial != null && initial.piecesPerPackageScaled != 1000L) {
                UnitConversionCalculator.formatScaledMilli(initial.piecesPerPackageScaled)
            } else "1"
        )
    }
    var unitExpanded by remember { mutableStateOf(false) }
    var expiryText by remember { mutableStateOf(initial?.expiryDateMs?.let { sdf.format(Date(it)) } ?: "") }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }
    var catExpanded by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }

    // Automatic translation whenever the user inputs/edits the product name
    LaunchedEffect(name) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            lastAutoTranslatedInput = ""
            if (!manuallyEditedTranslations) {
                nameEn = ""
                nameAm = ""
                nameOm = ""
            }
            onResetTranslationState()
            return@LaunchedEffect
        }
        val missingAny = nameEn.isBlank() || nameAm.isBlank() || nameOm.isBlank()
        if (trimmed.length < 2) return@LaunchedEffect
        if (trimmed == lastAutoTranslatedInput && !missingAny) return@LaunchedEffect
        if (manuallyEditedTranslations && !missingAny) return@LaunchedEffect

        delay(300L)
        lastAutoTranslatedInput = trimmed
        onAutoTranslate(trimmed)
    }

    LaunchedEffect(translationState) {
        if (translationState is TranslationUiState.Success && !manuallyEditedTranslations) {
            nameEn = translationState.result.english
            nameAm = translationState.result.amharic
            nameOm = translationState.result.afaanOromo
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = {
                barcode = it
                showScanner = false
            },
            onDismiss = { showScanner = false }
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
                Text(strings.addProduct, style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.productName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when (translationState) {
                            is TranslationUiState.Translating -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = strings.translatingLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            is TranslationUiState.Success -> {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.autoTranslatedStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            is TranslationUiState.Error -> {
                                Text(
                                    text = translationState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            TranslationUiState.Idle -> {
                                Text(
                                    text = strings.autoTranslate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            manuallyEditedTranslations = false
                            lastAutoTranslatedInput = name.trim()
                            onAutoTranslate(name)
                        },
                        enabled = name.isNotBlank() && translationState !is TranslationUiState.Translating,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("auto_translate_button")
                    ) {
                        Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.autoTranslate, style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = {
                        nameEn = it
                        manuallyEditedTranslations = true
                    },
                    label = { Text("English") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_en_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameAm,
                        onValueChange = {
                            nameAm = it
                            manuallyEditedTranslations = true
                        },
                        label = { Text("አማርኛ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_name_am_input")
                    )
                    OutlinedTextField(
                        value = nameOm,
                        onValueChange = {
                            nameOm = it
                            manuallyEditedTranslations = true
                        },
                        label = { Text("Afaan Oromoo") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_name_om_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text(strings.sku) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_sku_input")
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        val unitDisplay = if (customUnitSelected) {
                            unit
                        } else {
                            MeasurementUnitsCatalog.localize(unit, currentLanguage, unitSpecs)
                        }
                        OutlinedTextField(
                            value = if (customUnitSelected) unit else unitDisplay,
                            onValueChange = {
                                unit = it
                                customUnitSelected = MeasurementUnitsCatalog.normalizeToUnitId(it, unitSpecs) !in allUnitIds
                            },
                            label = { Text(strings.sellingUnitLabel) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { unitExpanded = true },
                                    modifier = Modifier.testTag("unit_dropdown_button")
                                ) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = strings.unitLabel)
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(unitFocusRequester)
                                .testTag("product_unit_input")
                        )
                        DropdownMenu(
                            expanded = unitExpanded,
                            onDismissRequest = { unitExpanded = false }
                        ) {
                            unitSpecs.forEach { spec ->
                                DropdownMenuItem(
                                    text = { Text("${spec.localizedName(currentLanguage)} (${spec.symbol})") },
                                    onClick = {
                                        unit = spec.unitId
                                        customUnitSelected = false
                                        unitExpanded = false
                                    },
                                    modifier = Modifier.testTag("unit_option_${spec.unitId}")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("${strings.customUnitOption}...") },
                                onClick = {
                                    customUnitSelected = true
                                    if (unit in allUnitIds) unit = ""
                                    unitExpanded = false
                                    unitFocusRequester.requestFocus()
                                },
                                modifier = Modifier.testTag("unit_option_custom")
                            )
                        }
                    }
                }
                Text(
                    text = strings.selectOrTypeUnitHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickSpecs.forEach { spec ->
                        val chipTag = if (spec.symbol.isNotBlank()) "unit_chip_${spec.symbol}" else "unit_chip_${spec.unitId}"
                        FilterChip(
                            selected = !customUnitSelected && unit.equals(spec.unitId, ignoreCase = true),
                            onClick = {
                                unit = spec.unitId
                                customUnitSelected = false
                            },
                            label = { Text(spec.localizedName(currentLanguage)) },
                            modifier = Modifier.testTag(chipTag)
                        )
                    }
                    FilterChip(
                        selected = customUnitSelected || MeasurementUnitsCatalog.normalizeToUnitId(unit, unitSpecs) !in allUnitIds,
                        onClick = {
                            customUnitSelected = true
                            if (unit in allUnitIds) unit = ""
                            unitFocusRequester.requestFocus()
                        },
                        label = { Text(strings.customUnitOption) },
                        modifier = Modifier.testTag("unit_chip_custom")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = purchaseUnitExpanded,
                        onExpandedChange = { purchaseUnitExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = MeasurementUnitsCatalog.localize(purchaseUnitId, currentLanguage, unitSpecs),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.purchaseUnitLabel) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(purchaseUnitExpanded) },
                            singleLine = true,
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = purchaseUnitExpanded, onDismissRequest = { purchaseUnitExpanded = false }) {
                            unitSpecs.forEach { spec ->
                                DropdownMenuItem(
                                    text = { Text("${spec.localizedName(currentLanguage)} (${spec.symbol})") },
                                    onClick = {
                                        purchaseUnitId = spec.unitId
                                        purchaseUnitExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = piecesPerPkgText,
                        onValueChange = { piecesPerPkgText = it },
                        label = { Text(strings.piecesPerPackageLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_pieces_per_package_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text(strings.barcode) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_barcode_input")
                    )
                    IconButton(onClick = { showScanner = true }) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode)
                    }
                }
                if (categories.isNotEmpty()) {
                    val catName = categories.firstOrNull { it.id == selectedCategoryId }?.name ?: ""
                    ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                        OutlinedTextField(
                            value = catName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.category) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            categories.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = {
                                        selectedCategoryId = c.id
                                        catExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text(strings.costPrice) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_cost_input")
                    )
                    OutlinedTextField(
                        value = sellText,
                        onValueChange = { sellText = it },
                        label = { Text(strings.sellPrice) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_sell_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it },
                        label = { Text(strings.stockQty) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = initial == null,
                        modifier = Modifier.weight(1f).testTag("product_stock_input")
                    )
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text(strings.lowStockThreshold) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = expiryText,
                    onValueChange = { expiryText = it },
                    label = { Text("${strings.expiryDateLabel} (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.activeStatusLabel, style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val costCents = ((costText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
                            val sellCents = ((sellText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
                            val qty = (stockText.toIntOrNull() ?: 0).coerceAtLeast(0)
                            val thresh = (thresholdText.toIntOrNull() ?: 5).coerceAtLeast(0)
                            val parsedExpiry = expiryText.trim().takeIf { it.isNotBlank() }?.let {
                                runCatching { sdf.parse(it)?.time }.getOrNull()
                            }
                            val entity = (initial ?: ProductEntity(
                                name = name.trim(),
                                nameEn = nameEn.trim(),
                                nameAm = nameAm.trim(),
                                nameOm = nameOm.trim(),
                                sku = sku.trim().ifBlank { "SKU-${System.currentTimeMillis() % 10000}" },
                                costPriceCents = costCents,
                                sellPriceCents = sellCents,
                                stockQty = qty
                            )).copy(
                                name = name.trim(),
                                nameEn = nameEn.trim(),
                                nameAm = nameAm.trim(),
                                nameOm = nameOm.trim(),
                                sku = sku.trim().ifBlank { initial?.sku ?: "SKU-${System.currentTimeMillis() % 10000}" },
                                barcode = barcode.trim(),
                                categoryId = selectedCategoryId,
                                costPriceCents = costCents,
                                sellPriceCents = sellCents,
                                stockQty = initial?.stockQty ?: qty,
                                lowStockThreshold = thresh,
                                unit = MeasurementUnitsCatalog.normalizeToUnitId(unit.trim().ifBlank { "piece" }, unitSpecs),
                                purchaseUnitId = purchaseUnitId,
                                piecesPerPackageScaled = UnitConversionCalculator.parseScaledMilli(piecesPerPkgText, 1000L),
                                expiryDateMs = parsedExpiry,
                                isActive = isActive
                            )
                            onSave(entity)
                        },
                        enabled = name.isNotBlank() && sellText.toDoubleOrNull() != null,
                        modifier = Modifier.testTag("save_product_button")
                    ) { Text(strings.save) }
                }
            }
        }
    }
}

@Composable
private fun StockAdjustmentDialog(
    product: ProductEntity,
    allowNegative: Boolean,
    onApply: (delta: Int, note: String, reasonLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var deltaText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var isAdd by remember { mutableStateOf(true) }
    val reasons = listOf("COUNT_CORRECTION", "DAMAGED", "EXPIRED", "RESTOCK", "OTHER")
    var selectedReason by remember { mutableStateOf(reasons.first()) }

    val parsedQty = deltaText.toIntOrNull() ?: 0
    val signedDelta = if (isAdd) parsedQty else -parsedQty
    val resultingStock = product.stockQty + signedDelta

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${strings.adjustStock}: ${product.name}", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${strings.stockQty}: ${product.stockQty} ${product.unit}",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isAdd, onClick = { isAdd = true }, label = { Text("+ Add") })
                    FilterChip(selected = !isAdd, onClick = { isAdd = false }, label = { Text("- Remove") })
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reasons) { r ->
                        FilterChip(
                            selected = selectedReason == r,
                            onClick = { selectedReason = r },
                            label = { Text(r) }
                        )
                    }
                }
                OutlinedTextField(
                    value = deltaText,
                    onValueChange = { deltaText = it },
                    label = { Text(strings.stockQty) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("stock_delta_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.description) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (resultingStock < 0 && !allowNegative) {
                    Text(
                        text = "Cannot drop below 0 (result: $resultingStock)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onApply(signedDelta, note, selectedReason) },
                        enabled = parsedQty > 0 && (resultingStock >= 0 || allowNegative),
                        modifier = Modifier.testTag("apply_stock_adjustment_button")
                    ) { Text(strings.apply) }
                }
            }
        }
    }
}
