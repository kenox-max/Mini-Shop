package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import com.example.core.category.BusinessCategoryProfile
import com.example.core.category.CategoryFieldInputType
import com.example.core.category.CategoryProfileRegistry
import com.example.core.category.ExpiryStatus
import com.example.core.category.LocalCategoryProfile
import com.example.core.export.formatMoney
import com.example.core.export.formatPlainMoney
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.LocalizedUnitSpec
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.core.i18n.localizeStockReason
import com.example.core.security.AppPermission
import com.example.core.security.LocalPermissionSession
import com.example.core.security.ShopSettings
import com.example.core.security.UserRole
import com.example.data.local.CategoryEntity
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StockMovementEntity
import com.example.ui.TranslationUiState
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.theme.JetBrainsMono
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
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
    onDeleteProduct: (ProductEntity) -> Unit = {},
    onSaveCategory: (String) -> Unit,
    onAdjustStock: (productId: Long, deltaQty: Int, note: String, reasonLabel: String) -> Unit,
    onAdjustStockMilli: (productId: Long, deltaQtyMilli: Long, note: String, reasonLabel: String) -> Unit = { id, dm, n, r ->
        onAdjustStock(id, UnitConversionCalculator.toCompatInt(dm), n, r)
    }
) {
    val strings = LocalAppStrings.current
    val profile = LocalCategoryProfile.current
    val permissionSession = LocalPermissionSession.current
    val canViewCost = currentRole == UserRole.OWNER || permissionSession.has(AppPermission.FINANCIAL_VIEW_PURCHASE_COST) || permissionSession.has(AppPermission.FINANCIAL_VIEW_PROFIT)
    val cur = settings.currency
    val customUnitSpecs = remember(measurementUnits) {
        measurementUnits.map {
            LocalizedUnitSpec(it.unitId, it.nameEn, it.nameAm, it.nameOm, it.symbol, it.sortOrder)
        }
    }
    val orderedUnitSpecs = remember(customUnitSpecs, profile) {
        val base = if (customUnitSpecs.isNotEmpty()) customUnitSpecs else MeasurementUnitsCatalog.defaultUnits
        val orderedIds = CategoryProfileRegistry.sortUnitIdsForProfile(base.map { it.unitId }, profile)
        val byId = base.associateBy { it.unitId }
        orderedIds.mapNotNull { byId[it] }
    }
    val productsById = remember(products) { products.associateBy { it.id } }
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(InventoryFilter.ALL) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var adjustingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var pendingDeleteProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var detailProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val movementDateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    val now = remember(products.size) { System.currentTimeMillis() }
    val warnDays = profile.rules.warnsBeforeExpiryDays

    val filtered = remember(products, search, filterMode, warnDays) {
        val q = search.trim().lowercase()
        products.filter { p ->
            val expStatus = CategoryProfileRegistry.expiryStatus(p.expiryDateMs, now, warnDays)
            val matchesFilter = when (filterMode) {
                InventoryFilter.ALL -> true
                InventoryFilter.LOW_STOCK -> p.isLowStock()
                InventoryFilter.EXPIRING -> expStatus == ExpiryStatus.EXPIRING_SOON || expStatus == ExpiryStatus.EXPIRED
            }
            val matchesQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.nameEn.lowercase().contains(q) ||
                p.nameAm.lowercase().contains(q) ||
                p.nameOm.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.barcode.lowercase().contains(q) ||
                p.batchNumber.lowercase().contains(q) ||
                p.customAttributesJson.lowercase().contains(q)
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
                    Icon(Icons.Default.Add, contentDescription = profile.terms.addItem.resolve(currentLanguage))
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
                    text = { Text(profile.terms.itemsPlural.resolve(currentLanguage)) }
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
                        placeholder = { Text(profile.terms.searchItemsHint.resolve(currentLanguage)) },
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
                                label = { Text(profile.terms.lowStockAlert.resolve(currentLanguage)) }
                            )
                        }
                        if (profile.rules.tracksExpiry) {
                            item {
                                FilterChip(
                                    selected = filterMode == InventoryFilter.EXPIRING,
                                    onClick = { filterMode = InventoryFilter.EXPIRING },
                                    label = { Text(profile.terms.expiringAlert.resolve(currentLanguage)) }
                                )
                            }
                        }
                        if (currentRole == UserRole.OWNER) {
                            item {
                                OutlinedButton(onClick = { showCategoryDialog = true }) {
                                    Text("+ ${profile.terms.categoryGroupLabel.resolve(currentLanguage)}")
                                }
                            }
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            val isLow = product.isLowStock()
                            val expiryText = product.expiryDateMs?.let { dateFormat.format(Date(it)) }
                            val localizedName = product.displayName(currentLanguage.code)
                            val expStatus = CategoryProfileRegistry.expiryStatus(
                                product.expiryDateMs,
                                now,
                                warnDays
                            )
                            val isUrgentExpiry = CategoryProfileRegistry.isWithinOneMonthOrExpired(product.expiryDateMs, now)
                            val expiryCountdown = CategoryProfileRegistry.formatExpiryCountdown(product.expiryDateMs, now)
                            val cardContentColor = if (isUrgentExpiry) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                            val sellingSymbol = MeasurementUnitsCatalog.symbolFor(product.unit, customUnitSpecs)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { detailProduct = product }
                                    .testTag("inventory_product_card_${product.id}"),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUrgentExpiry) MaterialTheme.colorScheme.errorContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                border = if (isUrgentExpiry) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = localizedName + if (!product.isActive) " (${strings.staffDisabledLabel})" else "",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = cardContentColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${product.sku} • ${UnitConversionCalculator.formatScaledMilli(product.stockQtyMilli)} $sellingSymbol",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                                    color = when {
                                                        isLow || isUrgentExpiry -> MaterialTheme.colorScheme.error
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (expiryCountdown != null) {
                                                    Text(
                                                        text = "• $expiryCountdown",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isUrgentExpiry) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = formatMoney(product.sellPriceCents, cur),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (isUrgentExpiry) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isUrgentExpiry && expStatus == ExpiryStatus.EXPIRED) {
                                                "Expired • Tap for details"
                                            } else {
                                                "Tap for details"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isUrgentExpiry) {
                                                MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                            },
                                            maxLines = 1
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { adjustingProduct = product },
                                                modifier = Modifier.testTag("adjust_stock_${product.id}")
                                            ) {
                                                Icon(
                                                    Icons.Default.Exposure,
                                                    contentDescription = strings.adjustStock,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            if (currentRole == UserRole.OWNER) {
                                                IconButton(
                                                    onClick = { onToggleActive(product) }
                                                ) {
                                                    Icon(
                                                        if (product.isActive) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                        contentDescription = strings.activeStatusLabel,
                                                        modifier = Modifier.size(19.dp)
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
                                                    Icon(
                                                        Icons.Default.Edit,
                                                        contentDescription = strings.addProduct,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { pendingDeleteProduct = product },
                                                    modifier = Modifier.testTag("delete_product_${product.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Delete item",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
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
                        val displayProdName = productsById[mov.productId]?.displayName(currentLanguage.code)
                            ?: mov.productNameSnapshot
                        val localizedReason = strings.localizeStockReason(mov.reason)
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(displayProdName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "$localizedReason • $dateStr • ${mov.note}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    val prefix = if (mov.deltaQtyMilli > 0L) "+" else ""
                                    Text(
                                        text = "$prefix${UnitConversionCalculator.formatScaledMilli(mov.deltaQtyMilli)}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (mov.deltaQtyMilli >= 0L) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "${strings.balancePrefix}: ${UnitConversionCalculator.formatScaledMilli(mov.balanceAfterMilli)}",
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
            currency = cur,
            categories = categories,
            currentLanguage = currentLanguage,
            profile = profile,
            unitSpecs = orderedUnitSpecs,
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
            displayProductName = prod.displayName(currentLanguage.code),
            localizedUnit = MeasurementUnitsCatalog.localize(prod.unit, currentLanguage, customUnitSpecs),
            allowNegative = currentRole == UserRole.OWNER && settings.allowNegativeStock,
            onApply = { deltaMilli, note, reason ->
                onAdjustStockMilli(prod.id, deltaMilli, note, reason)
                adjustingProduct = null
            },
            onDismiss = { adjustingProduct = null }
        )
    }

    detailProduct?.let { prod ->
        val localizedName = prod.displayName(currentLanguage.code)
        val altNames = listOf(prod.nameEn, prod.nameAm, prod.nameOm)
            .filter { it.isNotBlank() && it != localizedName }
            .distinct()
            .joinToString(" • ")
        val sellingUnitLabel = MeasurementUnitsCatalog.localize(prod.unit, currentLanguage, customUnitSpecs)
        val sellingSymbol = MeasurementUnitsCatalog.symbolFor(prod.unit, customUnitSpecs)
        val expDateStr = prod.expiryDateMs?.let { dateFormat.format(Date(it)) }
        val expStatus = CategoryProfileRegistry.expiryStatus(prod.expiryDateMs, now, warnDays)
        val isUrgent = CategoryProfileRegistry.isWithinOneMonthOrExpired(prod.expiryDateMs, now)
        val expCountdown = CategoryProfileRegistry.formatExpiryCountdown(prod.expiryDateMs, now)
        val attrMap = remember(prod.customAttributesJson) {
            CategoryProfileRegistry.parseAttributes(prod.customAttributesJson)
        }
        AlertDialog(
            onDismissRequest = { detailProduct = null },
            title = {
                Text(
                    text = localizedName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (altNames.isNotBlank()) {
                        Text(
                            text = altNames,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Surface(
                        color = if (isUrgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(strings.sellPrice, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    formatMoney(prod.sellPriceCents, cur),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                                    color = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(strings.costPrice, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    if (canViewCost) formatMoney(prod.costPriceCents, cur) else "••••",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono)
                                )
                            }
                        }
                    }
                    DetailInfoRow(strings.stockQty, "${UnitConversionCalculator.formatScaledMilli(prod.stockQtyMilli)} $sellingUnitLabel")
                    DetailInfoRow("SKU", prod.sku)
                    if (prod.barcode.isNotBlank()) DetailInfoRow("Barcode", prod.barcode)
                    DetailInfoRow("Status", if (prod.isActive) "Active" else strings.staffDisabledLabel)
                    if (prod.batchNumber.isNotBlank()) {
                        DetailInfoRow(profile.terms.batchLabel.resolve(currentLanguage), prod.batchNumber)
                    }
                    if (expDateStr != null) {
                        val label = if (expStatus == ExpiryStatus.EXPIRED) {
                            profile.terms.expiredLabel.resolve(currentLanguage)
                        } else {
                            profile.terms.expiryLabel.resolve(currentLanguage)
                        }
                        DetailInfoRow(label, listOfNotNull(expDateStr, expCountdown).joinToString(" • "), highlightError = isUrgent)
                    }
                    if (!prod.purchaseUnitId.equals(prod.unit, ignoreCase = true) && prod.piecesPerPackageScaled != 1000L) {
                        val purchaseLabel = MeasurementUnitsCatalog.localize(prod.purchaseUnitId, currentLanguage, customUnitSpecs)
                        val factorStr = UnitConversionCalculator.formatScaledMilli(prod.piecesPerPackageScaled)
                        DetailInfoRow("Unit Conversion", "1 $purchaseLabel = $factorStr $sellingSymbol")
                    }
                    if (prod.defaultPortionLabel.isNotBlank() && prod.defaultPortionQtyMilli > 0L) {
                        DetailInfoRow("Portion Preset", "1 ${prod.defaultPortionLabel} = ${UnitConversionCalculator.formatScaledMilli(prod.defaultPortionQtyMilli)} $sellingSymbol")
                    }
                    profile.fields.forEach { spec ->
                        val raw = attrMap[spec.key].orEmpty()
                        val formatted = CategoryProfileRegistry.formatAttributeValue(spec, raw)
                        if (formatted.isNotBlank()) {
                            DetailInfoRow(spec.label.resolve(currentLanguage), formatted)
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        detailProduct = null
                        adjustingProduct = prod
                    }) {
                        Text(strings.adjustStock)
                    }
                    if (currentRole == UserRole.OWNER) {
                        Button(onClick = {
                            detailProduct = null
                            editingProduct = prod
                            onResetTranslationState()
                            showProductDialog = true
                        }) {
                            Text("Edit")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { detailProduct = null }) {
                    Text(strings.close)
                }
            }
        )
    }

    pendingDeleteProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProduct = null },
            icon = {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete \"${prod.displayName(currentLanguage.code)}\"?") },
            text = {
                Text(
                    "Warning: This will permanently delete this item from your inventory " +
                        "(current stock: ${UnitConversionCalculator.formatScaledMilli(prod.stockQtyMilli)} " +
                        "${MeasurementUnitsCatalog.localize(prod.unit, currentLanguage, customUnitSpecs)}). " +
                        "Past sales receipts remain safe, but this action cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(prod)
                        pendingDeleteProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_product_button")
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteProduct = null },
                    modifier = Modifier.testTag("cancel_delete_product_button")
                ) {
                    Text(strings.cancel)
                }
            }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorDialog(
    initial: ProductEntity?,
    currency: String,
    categories: List<CategoryEntity>,
    currentLanguage: AppLanguage,
    profile: BusinessCategoryProfile,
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

    val initialUnitId = remember(initial, unitSpecs, profile) {
        initial?.unit?.let { MeasurementUnitsCatalog.normalizeToUnitId(it, unitSpecs) }
            ?: profile.defaultSellingUnitId.takeIf { id -> id in allUnitIds }
            ?: "piece"
    }
    var unit by remember { mutableStateOf(initialUnitId) }
    var customUnitSelected by remember {
        mutableStateOf(initial?.unit != null && initialUnitId !in allUnitIds)
    }

    val initialPurchaseUnitId = remember(initial, unitSpecs, initialUnitId, profile) {
        initial?.purchaseUnitId?.let { MeasurementUnitsCatalog.normalizeToUnitId(it, unitSpecs) }
            ?: profile.defaultPurchaseUnitId.takeIf { id -> id in allUnitIds }
            ?: initialUnitId
    }
    var purchaseUnitId by remember { mutableStateOf(initialPurchaseUnitId) }
    var purchaseUnitManuallySet by remember { mutableStateOf(initial != null) }

    val initialNeedsConversion = !initialPurchaseUnitId.equals(initialUnitId, ignoreCase = true)
    var piecesPerPkgText by remember {
        mutableStateOf(
            if (initial != null && initial.piecesPerPackageScaled != 1000L) {
                UnitConversionCalculator.formatScaledMilli(initial.piecesPerPackageScaled)
            } else if (initialNeedsConversion) {
                ""
            } else {
                "1"
            }
        )
    }
    var packageQtyText by remember { mutableStateOf("1") }
    var stockText by remember {
        mutableStateOf(initial?.let { UnitConversionCalculator.formatScaledMilli(it.stockQtyMilli) } ?: "0")
    }
    var defaultPortionLabel by remember { mutableStateOf(initial?.defaultPortionLabel ?: "") }
    var defaultPortionQtyText by remember {
        mutableStateOf(
            if (initial != null && initial.defaultPortionQtyMilli > 0L) {
                UnitConversionCalculator.formatScaledMilli(initial.defaultPortionQtyMilli)
            } else ""
        )
    }

    val initialCostFieldText = remember(initial) {
        if (initial == null) {
            ""
        } else if (!initialPurchaseUnitId.equals(initialUnitId, ignoreCase = true) && initial.piecesPerPackageScaled > 0L) {
            val pkgCostBd = BigDecimal(initial.costPriceCents)
                .multiply(BigDecimal(initial.piecesPerPackageScaled))
                .divide(BigDecimal(100_000L), 2, RoundingMode.HALF_UP)
            pkgCostBd.toPlainString()
        } else {
            formatPlainMoney(initial.costPriceCents)
        }
    }
    var costText by remember { mutableStateOf(initialCostFieldText) }
    var sellText by remember { mutableStateOf(initial?.let { formatPlainMoney(it.sellPriceCents) } ?: "") }
    var thresholdText by remember {
        mutableStateOf(initial?.lowStockThreshold?.toString() ?: profile.rules.defaultLowStockThreshold.toString())
    }
    var unitExpanded by remember { mutableStateOf(false) }
    var purchaseUnitExpanded by remember { mutableStateOf(false) }
    var expiryText by remember { mutableStateOf(initial?.expiryDateMs?.let { sdf.format(Date(it)) } ?: "") }
    var batchNumber by remember { mutableStateOf(initial?.batchNumber ?: "") }
    var customAttributes by remember {
        mutableStateOf(CategoryProfileRegistry.parseAttributes(initial?.customAttributesJson.orEmpty()))
    }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }
    var catExpanded by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }

    val normalizedSellingUnit = MeasurementUnitsCatalog.normalizeToUnitId(unit.trim().ifBlank { "piece" }, unitSpecs)
    val normalizedPurchaseUnit = MeasurementUnitsCatalog.normalizeToUnitId(purchaseUnitId.trim().ifBlank { normalizedSellingUnit }, unitSpecs)
    val needsConversion = !normalizedPurchaseUnit.equals(normalizedSellingUnit, ignoreCase = true)

    val sellingUnitDisplay = if (customUnitSelected && unit.isNotBlank()) {
        unit.trim()
    } else {
        MeasurementUnitsCatalog.localize(normalizedSellingUnit, currentLanguage, unitSpecs)
    }
    val sellingSymbol = if (customUnitSelected && unit.isNotBlank()) {
        unit.trim()
    } else {
        MeasurementUnitsCatalog.symbolFor(normalizedSellingUnit, unitSpecs)
    }
    val purchaseUnitDisplay = if (!needsConversion && customUnitSelected && unit.isNotBlank()) {
        unit.trim()
    } else {
        MeasurementUnitsCatalog.localize(normalizedPurchaseUnit, currentLanguage, unitSpecs)
    }

    val liveConversion = remember(
        initial,
        needsConversion,
        piecesPerPkgText,
        packageQtyText,
        stockText,
        costText,
        sellText
    ) {
        val sellBd = sellText.trim().toBigDecimalOrNull()
        val sellCents = sellBd?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val costBd = costText.trim().toBigDecimalOrNull()
        val pppBd = piecesPerPkgText.trim().toBigDecimalOrNull()
        if (needsConversion) {
            if (pppBd == null || pppBd <= BigDecimal.ZERO) {
                null
            } else if (initial == null) {
                val qtyBd = packageQtyText.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
                if (qtyBd > BigDecimal.ZERO && costBd != null && costBd >= BigDecimal.ZERO) {
                    val totalCostCents = costBd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong()
                    UnitConversionCalculator.calculateFromTotalPurchase(qtyBd, pppBd, totalCostCents, sellCents)
                } else if (costBd != null && costBd >= BigDecimal.ZERO) {
                    val pkgCostCents = costBd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong()
                    UnitConversionCalculator.calculate(BigDecimal.ONE, pppBd, pkgCostCents, sellCents)
                } else if (sellBd != null) {
                    UnitConversionCalculator.calculate(if (qtyBd > BigDecimal.ZERO) qtyBd else BigDecimal.ONE, pppBd, 0L, sellCents)
                } else {
                    null
                }
            } else {
                val pkgCostCents = costBd?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()?.coerceAtLeast(0L) ?: 0L
                val stockQtyBd = BigDecimal(initial.stockQty.coerceAtLeast(0))
                val basisPackages = if (stockQtyBd > BigDecimal.ZERO) {
                    stockQtyBd.divide(pppBd, 6, RoundingMode.HALF_UP)
                } else {
                    BigDecimal.ONE
                }
                if (costBd != null || sellBd != null) {
                    UnitConversionCalculator.calculate(basisPackages, pppBd, pkgCostCents, sellCents)
                } else {
                    null
                }
            }
        } else {
            val directQty = if (initial == null) {
                (stockText.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO).coerceAtLeast(BigDecimal.ZERO)
            } else {
                BigDecimal(initial.stockQty.coerceAtLeast(0))
            }
            if (initial == null && directQty > BigDecimal.ZERO && costBd != null && costBd >= BigDecimal.ZERO) {
                val totalCostCents = costBd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong()
                UnitConversionCalculator.calculateFromTotalPurchase(directQty, BigDecimal.ONE, totalCostCents, sellCents)
            } else if (costBd != null || sellBd != null) {
                val unitCostCents = costBd?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()?.coerceAtLeast(0L) ?: 0L
                val basisQty = if (directQty > BigDecimal.ZERO) directQty else BigDecimal.ONE
                UnitConversionCalculator.calculate(basisQty, BigDecimal.ONE, unitCostCents, sellCents)
            } else {
                null
            }
        }
    }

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
                Text(
                    text = if (initial == null) profile.terms.addItem.resolve(currentLanguage)
                    else profile.terms.itemSingular.resolve(currentLanguage),
                    style = MaterialTheme.typography.titleLarge
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(profile.terms.itemName.resolve(currentLanguage)) },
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text(strings.sku) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_sku_input")
                    )
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text(strings.barcode) },
                        trailingIcon = {
                            IconButton(onClick = { showScanner = true }) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_barcode_input")
                    )
                }

                if (categories.isNotEmpty()) {
                    val catName = categories.firstOrNull { it.id == selectedCategoryId }?.name ?: ""
                    ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                        OutlinedTextField(
                            value = catName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(profile.terms.categoryGroupLabel.resolve(currentLanguage)) },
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

                HorizontalDivider()
                Text(
                    text = strings.unitsAndPricingTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        val unitDisplay = if (customUnitSelected) {
                            unit
                        } else {
                            MeasurementUnitsCatalog.localize(unit, currentLanguage, unitSpecs)
                        }
                        OutlinedTextField(
                            value = unitDisplay,
                            onValueChange = { next ->
                                unit = next
                                val normalized = MeasurementUnitsCatalog.normalizeToUnitId(next, unitSpecs)
                                customUnitSelected = normalized !in allUnitIds
                                if (initial == null && !purchaseUnitManuallySet) {
                                    purchaseUnitId = normalized
                                }
                            },
                            readOnly = !customUnitSelected,
                            placeholder = if (customUnitSelected) ({ Text(strings.placeholderCustomUnit) }) else null,
                            label = { Text(strings.sellingUnitLabel) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { unitExpanded = true },
                                    modifier = Modifier.testTag("unit_dropdown_button")
                                ) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = strings.sellingUnitLabel)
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
                            unitSpecs.forEach { spec ->
                                DropdownMenuItem(
                                    text = { Text("${spec.localizedName(currentLanguage)} (${spec.symbol})") },
                                    onClick = {
                                        unit = spec.unitId
                                        customUnitSelected = false
                                        if (initial == null && !purchaseUnitManuallySet) {
                                            purchaseUnitId = spec.unitId
                                        }
                                        unitExpanded = false
                                    },
                                    modifier = Modifier.testTag("unit_option_${spec.unitId}")
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = purchaseUnitExpanded,
                        onExpandedChange = { purchaseUnitExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = purchaseUnitDisplay,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.purchaseUnitLabel) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(purchaseUnitExpanded) },
                            singleLine = true,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth()
                                .testTag("product_purchase_unit_field")
                        )
                        ExposedDropdownMenu(
                            expanded = purchaseUnitExpanded,
                            onDismissRequest = { purchaseUnitExpanded = false }
                        ) {
                            if (customUnitSelected && unit.isNotBlank()) {
                                val customId = unit.trim()
                                DropdownMenuItem(
                                    text = { Text(customId) },
                                    onClick = {
                                        purchaseUnitId = customId
                                        purchaseUnitManuallySet = true
                                        piecesPerPkgText = "1"
                                        purchaseUnitExpanded = false
                                    },
                                    modifier = Modifier.testTag("purchase_unit_option_custom")
                                )
                            }
                            unitSpecs.forEach { spec ->
                                DropdownMenuItem(
                                    text = { Text("${spec.localizedName(currentLanguage)} (${spec.symbol})") },
                                    onClick = {
                                        val switchingToSame = spec.unitId.equals(normalizedSellingUnit, ignoreCase = true)
                                        purchaseUnitId = spec.unitId
                                        purchaseUnitManuallySet = true
                                        if (switchingToSame) {
                                            piecesPerPkgText = "1"
                                        } else if (piecesPerPkgText == "1") {
                                            piecesPerPkgText = if (initial != null && initial.piecesPerPackageScaled > 1000L) {
                                                UnitConversionCalculator.formatScaledMilli(initial.piecesPerPackageScaled)
                                            } else ""
                                        }
                                        purchaseUnitExpanded = false
                                    },
                                    modifier = Modifier.testTag("purchase_unit_option_${spec.unitId}")
                                )
                            }
                        }
                    }
                }

                if (needsConversion) {
                    val pppValid = piecesPerPkgText.trim().toBigDecimalOrNull()?.let { it > BigDecimal.ZERO } == true
                    OutlinedTextField(
                        value = piecesPerPkgText,
                        onValueChange = { piecesPerPkgText = it },
                        label = { Text("$sellingUnitDisplay / $purchaseUnitDisplay") },
                        placeholder = { Text(strings.placeholderQtySample) },
                        isError = piecesPerPkgText.isNotBlank() && !pppValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_pieces_per_package_input")
                    )

                    val pkgQtyNum = packageQtyText.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (initial == null) {
                            OutlinedTextField(
                                value = packageQtyText,
                                onValueChange = { packageQtyText = it },
                                label = { Text("${strings.purchaseQuantityLabel} ($purchaseUnitDisplay)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("product_package_qty_input")
                            )
                        } else {
                            OutlinedTextField(
                                value = "$stockText $sellingSymbol",
                                onValueChange = {},
                                readOnly = true,
                                enabled = false,
                                label = { Text(strings.stockQty) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("product_stock_input")
                            )
                        }
                        OutlinedTextField(
                            value = costText,
                            onValueChange = { costText = it },
                            label = {
                                Text(
                                    if (initial == null && pkgQtyNum > BigDecimal.ZERO) {
                                        "${strings.totalPurchasePriceLabel} ($currency)"
                                    } else {
                                        "${strings.costPerPurchaseUnitLabel} ($currency)"
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("product_cost_input")
                        )
                    }
                } else {
                    Text(
                        text = strings.sameUnitDirectHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val directQty = stockText.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stockText,
                            onValueChange = { stockText = it },
                            label = {
                                Text(
                                    if (initial == null) "${strings.purchaseQuantityLabel} ($sellingSymbol)"
                                    else "${strings.stockQty} ($sellingSymbol)"
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = initial == null,
                            modifier = Modifier.weight(1f).testTag("product_stock_input")
                        )
                        OutlinedTextField(
                            value = costText,
                            onValueChange = { costText = it },
                            label = {
                                Text(
                                    if (initial == null && directQty > BigDecimal.ZERO) {
                                        "${strings.totalPurchasePriceLabel} ($currency)"
                                    } else {
                                        "${strings.costPrice} / $sellingSymbol ($currency)"
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("product_cost_input")
                        )
                    }
                }

                OutlinedTextField(
                    value = sellText,
                    onValueChange = { sellText = it },
                    label = { Text("${strings.sellPrice} / $sellingSymbol ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_sell_input")
                )

                if (liveConversion != null) {
                    val hasSell = sellText.trim().toBigDecimalOrNull() != null
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("product_conversion_preview"),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (needsConversion && initial == null && liveConversion.totalSellingUnitsRounded > 0) {
                                PreviewMetricRow(
                                    label = strings.totalSellingUnitsLabel,
                                    value = "${liveConversion.totalPiecesPurchased.toPlainString()} $sellingSymbol",
                                    valueTag = "preview_total_units"
                                )
                            }
                            PreviewMetricRow(
                                label = "${strings.costPerSellingUnitLabel} ($sellingSymbol)",
                                value = formatMoney(liveConversion.costPerPieceCentsRounded, currency),
                                valueTag = "preview_cost_per_unit"
                            )
                            if (hasSell) {
                                PreviewMetricRow(
                                    label = "${strings.profitPerSellingUnitLabel} ($sellingSymbol)",
                                    value = formatMoney(liveConversion.profitPerPieceCentsRounded, currency),
                                    valueColor = if (liveConversion.profitPerPieceCentsRounded >= 0L) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    valueTag = "preview_profit_per_unit"
                                )
                                if (liveConversion.totalSellingUnitsRounded > 0) {
                                    PreviewMetricRow(
                                        label = "${strings.expectedTotalProfitLabel} (${liveConversion.totalPiecesPurchased.toPlainString()} $sellingSymbol)",
                                        value = formatMoney(liveConversion.expectedTotalProfitCents, currency),
                                        valueColor = if (liveConversion.expectedTotalProfitCents >= 0L) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                        bold = true,
                                        valueTag = "preview_expected_total_profit"
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("${strings.lowStockThreshold} ($sellingSymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = expiryText,
                        onValueChange = { expiryText = it },
                        label = { Text("${profile.terms.expiryLabel.resolve(currentLanguage)} (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_expiry_input")
                    )
                }

                if (profile.rules.tracksBatchNumber || batchNumber.isNotBlank()) {
                    OutlinedTextField(
                        value = batchNumber,
                        onValueChange = { batchNumber = it },
                        label = { Text(profile.terms.batchLabel.resolve(currentLanguage)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_batch_input")
                    )
                }

                if (profile.fields.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "${profile.displayName.resolve(currentLanguage)} Details",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    profile.fields.forEach { spec ->
                        val currentVal = customAttributes[spec.key].orEmpty()
                        when (spec.inputType) {
                            CategoryFieldInputType.BOOLEAN -> {
                                val checked = currentVal.equals("true", ignoreCase = true) || currentVal == "1"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = spec.label.resolve(currentLanguage),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = checked,
                                        onCheckedChange = { next ->
                                            customAttributes = customAttributes.toMutableMap().apply {
                                                if (next) put(spec.key, "true") else remove(spec.key)
                                            }
                                        },
                                        modifier = Modifier.testTag("custom_field_${spec.key}")
                                    )
                                }
                            }
                            CategoryFieldInputType.SELECT -> {
                                var fieldExpanded by remember(spec.key) { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = fieldExpanded,
                                    onExpandedChange = { fieldExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = currentVal,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text(spec.label.resolve(currentLanguage)) },
                                        placeholder = if (spec.placeholder.en.isNotBlank()) {
                                            { Text(spec.placeholder.resolve(currentLanguage)) }
                                        } else null,
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fieldExpanded) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                            .fillMaxWidth()
                                            .testTag("custom_field_${spec.key}")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = fieldExpanded,
                                        onDismissRequest = { fieldExpanded = false }
                                    ) {
                                        spec.options.forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(option) },
                                                onClick = {
                                                    customAttributes = customAttributes.toMutableMap().apply {
                                                        put(spec.key, option)
                                                    }
                                                    fieldExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            CategoryFieldInputType.NUMBER, CategoryFieldInputType.TEXT -> {
                                OutlinedTextField(
                                    value = currentVal,
                                    onValueChange = { next ->
                                        customAttributes = customAttributes.toMutableMap().apply {
                                            if (next.isBlank()) remove(spec.key) else put(spec.key, next)
                                        }
                                    },
                                    label = { Text(spec.label.resolve(currentLanguage)) },
                                    placeholder = if (spec.placeholder.en.isNotBlank()) {
                                        { Text(spec.placeholder.resolve(currentLanguage)) }
                                    } else null,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (spec.inputType == CategoryFieldInputType.NUMBER) {
                                            KeyboardType.Number
                                        } else {
                                            KeyboardType.Text
                                        }
                                    ),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("custom_field_${spec.key}")
                                )
                            }
                        }
                    }
                }

                if (profile.rules.supportsPortionLabel || defaultPortionLabel.isNotBlank()) {
                    Text(
                        text = strings.portionPresetTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = defaultPortionLabel,
                            onValueChange = { defaultPortionLabel = it },
                            label = { Text(strings.portionPresetNameLabel) },
                            placeholder = { Text(strings.placeholderPortionSample) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("product_portion_label_input")
                        )
                        OutlinedTextField(
                            value = defaultPortionQtyText,
                            onValueChange = { defaultPortionQtyText = it },
                            label = { Text("${strings.portionPresetQtyLabel} ($sellingSymbol)") },
                            placeholder = { Text("0.1") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("product_portion_qty_input")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.activeStatusLabel, style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }

                val conversionValid = !needsConversion ||
                    (piecesPerPkgText.trim().toBigDecimalOrNull()?.let { it > BigDecimal.ZERO } == true)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val sellCents = ((sellText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
                            val costCents = liveConversion?.costPerPieceCentsRounded
                                ?: ((costText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
                            val computedStockMilli = if (initial != null) {
                                initial.stockQtyMilli
                            } else if (needsConversion) {
                                val pkgQty = packageQtyText.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
                                val ppp = piecesPerPkgText.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
                                pkgQty.multiply(ppp).multiply(BigDecimal(1000L))
                                    .setScale(0, RoundingMode.HALF_UP).toLong().coerceAtLeast(0L)
                            } else {
                                (UnitConversionCalculator.parseDecimalToMilli(stockText) ?: 0L).coerceAtLeast(0L)
                            }
                            val computedStockQty = UnitConversionCalculator.toCompatInt(computedStockMilli)
                            val thresh = (thresholdText.toIntOrNull() ?: 5).coerceAtLeast(0)
                            val parsedExpiry = expiryText.trim().takeIf { it.isNotBlank() }?.let {
                                runCatching { sdf.parse(it)?.time }.getOrNull()
                            }
                            val finalUnit = if (customUnitSelected) {
                                unit.trim().ifBlank { "piece" }
                            } else {
                                normalizedSellingUnit
                            }
                            val finalPurchaseUnit = if (needsConversion) {
                                normalizedPurchaseUnit
                            } else {
                                finalUnit
                            }
                            val finalScale = if (needsConversion) {
                                UnitConversionCalculator.parseScaledMilli(piecesPerPkgText, 1000L)
                            } else {
                                1000L
                            }
                            val portionMilli = UnitConversionCalculator.parseDecimalToMilli(defaultPortionQtyText)?.coerceAtLeast(0L) ?: 0L
                            val entity = (initial ?: ProductEntity(
                                name = name.trim(),
                                nameEn = nameEn.trim(),
                                nameAm = nameAm.trim(),
                                nameOm = nameOm.trim(),
                                sku = sku.trim().ifBlank { "SKU-${System.currentTimeMillis() % 10000}" },
                                costPriceCents = costCents,
                                sellPriceCents = sellCents,
                                stockQty = computedStockQty,
                                stockQtyMilli = computedStockMilli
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
                                stockQty = initial?.stockQty ?: computedStockQty,
                                stockQtyMilli = initial?.stockQtyMilli ?: computedStockMilli,
                                lowStockThreshold = thresh,
                                unit = finalUnit,
                                purchaseUnitId = finalPurchaseUnit,
                                piecesPerPackageScaled = finalScale,
                                expiryDateMs = parsedExpiry,
                                batchNumber = batchNumber.trim(),
                                customAttributesJson = CategoryProfileRegistry.encodeAttributes(customAttributes),
                                isActive = isActive,
                                defaultPortionLabel = defaultPortionLabel.trim(),
                                defaultPortionQtyMilli = if (defaultPortionLabel.isNotBlank() && portionMilli > 0L) portionMilli else 0L
                            )
                            onSave(entity)
                        },
                        enabled = name.isNotBlank() && sellText.toDoubleOrNull() != null && conversionValid,
                        modifier = Modifier.testTag("save_product_button")
                    ) { Text(strings.save) }
                }
            }
        }
    }
}

@Composable
private fun PreviewMetricRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false,
    valueTag: String = ""
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge).copy(
                fontFamily = JetBrainsMono,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = valueColor,
            modifier = if (valueTag.isNotEmpty()) Modifier.testTag(valueTag) else Modifier
        )
    }
}

@Composable
private fun StockAdjustmentDialog(
    product: ProductEntity,
    displayProductName: String,
    localizedUnit: String,
    allowNegative: Boolean,
    onApply: (deltaMilli: Long, note: String, reasonLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var deltaText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var isAdd by remember { mutableStateOf(true) }
    val reasons = listOf("COUNT_CORRECTION", "DAMAGED", "EXPIRED", "RESTOCK", "OTHER")
    var selectedReason by remember { mutableStateOf(reasons.first()) }

    val parsedMilli = UnitConversionCalculator.parseDecimalToMilli(deltaText) ?: 0L
    val signedDeltaMilli = if (isAdd) parsedMilli else -parsedMilli
    val resultingStockMilli = product.stockQtyMilli + signedDeltaMilli

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, tonalElevation = 6.dp) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${strings.adjustStock}: $displayProductName", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${strings.stockQty}: ${UnitConversionCalculator.formatScaledMilli(product.stockQtyMilli)} $localizedUnit",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isAdd, onClick = { isAdd = true }, label = { Text("+ ${strings.addButton}") })
                    FilterChip(selected = !isAdd, onClick = { isAdd = false }, label = { Text("- ${strings.removeLabel}") })
                }
                val reasonLabels = mapOf(
                    "COUNT_CORRECTION" to strings.reasonCountCorrection,
                    "DAMAGED" to strings.reasonDamaged,
                    "EXPIRED" to strings.reasonExpired,
                    "RESTOCK" to strings.reasonRestock,
                    "OTHER" to strings.reasonOther
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reasons) { r ->
                        FilterChip(
                            selected = selectedReason == r,
                            onClick = { selectedReason = r },
                            label = { Text(reasonLabels[r] ?: r) }
                        )
                    }
                }
                OutlinedTextField(
                    value = deltaText,
                    onValueChange = { deltaText = it },
                    label = { Text("${strings.stockQty} ($localizedUnit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                if (resultingStockMilli < 0L && !allowNegative) {
                    Text(
                        text = "${strings.cannotDropBelowZeroMsg} (${UnitConversionCalculator.formatScaledMilli(resultingStockMilli)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onApply(signedDeltaMilli, note, selectedReason) },
                        enabled = parsedMilli > 0L && (resultingStockMilli >= 0L || allowNegative),
                        modifier = Modifier.testTag("apply_stock_adjustment_button")
                    ) { Text(strings.apply) }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    highlightError: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlightError) FontWeight.Bold else FontWeight.Medium,
            color = if (highlightError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}

