package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.category.BusinessCategoryProfile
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
import com.example.core.security.ShopSettings
import com.example.core.security.UserRole
import com.example.data.local.CategoryEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.PaymentLeg
import com.example.data.local.ProductEntity
import com.example.ui.CartLine
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.CalculatorDialog
import com.example.ui.theme.JetBrainsMono
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    settings: ShopSettings,
    currentRole: UserRole,
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    customers: List<CustomerEntity>,
    cart: List<CartLine>,
    measurementUnits: List<MeasurementUnitEntity> = emptyList(),
    canUseFlexibleSelling: Boolean = true,
    onRequestOwnerUnlock: () -> Unit = {},
    onAddProduct: (ProductEntity) -> Unit,
    onUpdateCartQty: (Long, Int) -> Unit,
    onToggleFlexible: (String, Boolean) -> Unit = { _, _ -> },
    onUpdateFlexibleLine: (String, Long?, Long?, Boolean, String) -> Unit = { _, _, _, _, _ -> },
    onAddFlexibleLine: (ProductEntity) -> Unit = {},
    onRemoveCartLine: (String) -> Unit = {},
    onClearCart: () -> Unit,
    onScanBarcode: (String) -> Unit,
    onCheckout: (
        discountCents: Long,
        paymentMethod: String,
        paidCents: Long,
        customerId: Long?,
        notes: String,
        creditDueDateMs: Long?,
        paymentLegs: List<PaymentLeg>
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val profile = LocalCategoryProfile.current
    val cur = settings.currency
    val customUnitSpecs = remember(measurementUnits) {
        measurementUnits.map { LocalizedUnitSpec(it.unitId, it.nameEn, it.nameAm, it.nameOm, it.symbol, it.sortOrder) }
    }
    val allowNeg = currentRole == UserRole.OWNER && settings.allowNegativeStock
    var query by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }
    var showCartSheet by remember { mutableStateOf(false) }

    val filteredProducts = remember(products, query, selectedCategoryId) {
        val q = query.trim().lowercase()
        products.filter { p ->
            val matchesCat = selectedCategoryId == null || p.categoryId == selectedCategoryId
            val matchesQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.nameEn.lowercase().contains(q) ||
                p.nameAm.lowercase().contains(q) ||
                p.nameOm.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.barcode.lowercase().contains(q) ||
                p.batchNumber.lowercase().contains(q) ||
                p.customAttributesJson.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { code ->
                showScanner = false
                onScanBarcode(code)
            },
            onDismiss = { showScanner = false }
        )
    }

    if (showCalculator) {
        CalculatorDialog(
            currency = cur,
            onDismiss = { showCalculator = false }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        val isWide = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(if (isWide) 1.35f else 1f)
                    .fillMaxHeight()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(profile.terms.searchItemsHint.resolve(currentLanguage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pos_search_input")
                    )
                    Button(
                        onClick = { showScanner = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("pos_scan_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode)
                    }
                    OutlinedButton(
                        onClick = { showCalculator = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("pos_calc_button")
                    ) {
                        Icon(Icons.Default.Calculate, contentDescription = strings.calculatorTitle)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            label = { Text(strings.allItems) }
                        )
                    }
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = if (isWide) 16.dp else 88.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredProducts, key = { it.id }) { product ->
                        val productLines = cart.filter { it.product.id == product.id }
                        val inCartCount = productLines.size
                        val normalQty = productLines.firstOrNull { !it.isFlexible }?.quantity ?: 0
                        val badgeLabel = when {
                            inCartCount == 0 -> null
                            else -> "${productLines.sumOf { it.quantity.coerceAtLeast(1) }}"
                        }
                        PosProductCard(
                            product = product,
                            displayName = product.displayName(currentLanguage.code),
                            localizedUnit = MeasurementUnitsCatalog.localize(product.unit, currentLanguage, customUnitSpecs),
                            currency = cur,
                            allowNegativeStock = allowNeg,
                            profile = profile,
                            currentLanguage = currentLanguage,
                            badgeText = badgeLabel,
                            onClick = {
                                if (inCartCount == 0) {
                                    onAddProduct(product)
                                }
                                if (!isWide) {
                                    showCartSheet = true
                                }
                            }
                        )
                    }
                }
            }

            if (isWide) {
                Surface(
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    PosCartPanel(
                        settings = settings,
                        currentLanguage = currentLanguage,
                        unitSpecs = customUnitSpecs,
                        cart = cart,
                        customers = customers,
                        allowNegativeStock = allowNeg,
                        canUseFlexibleSelling = canUseFlexibleSelling,
                        onRequestOwnerUnlock = onRequestOwnerUnlock,
                        onUpdateQty = onUpdateCartQty,
                        onToggleFlexible = onToggleFlexible,
                        onUpdateFlexibleLine = onUpdateFlexibleLine,
                        onAddFlexibleLine = onAddFlexibleLine,
                        onRemoveCartLine = onRemoveCartLine,
                        onClear = onClearCart,
                        onCheckout = onCheckout
                    )
                }
            }
        }

        if (!isWide) {
            val itemCount = cart.size
            val subtotal = cart.sumOf { it.lineTotalCents }
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 6.dp,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clickable { showCartSheet = true }
                    .testTag("pos_cart_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${strings.cartTitle} ($itemCount)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = formatMoney(subtotal, cur),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }

    if (showCartSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = sheetState,
            modifier = Modifier.testTag("pos_selling_sheet")
        ) {
            PosCartPanel(
                settings = settings,
                currentLanguage = currentLanguage,
                unitSpecs = customUnitSpecs,
                cart = cart,
                customers = customers,
                allowNegativeStock = allowNeg,
                canUseFlexibleSelling = canUseFlexibleSelling,
                onRequestOwnerUnlock = onRequestOwnerUnlock,
                onUpdateQty = onUpdateCartQty,
                onToggleFlexible = onToggleFlexible,
                onUpdateFlexibleLine = onUpdateFlexibleLine,
                onAddFlexibleLine = onAddFlexibleLine,
                onRemoveCartLine = onRemoveCartLine,
                onClear = {
                    onClearCart()
                    showCartSheet = false
                },
                onCheckout = { disc, method, paid, custId, notes, dueMs, legs ->
                    showCartSheet = false
                    onCheckout(disc, method, paid, custId, notes, dueMs, legs)
                }
            )
        }
    }
}

@Composable
private fun PosProductCard(
    product: ProductEntity,
    displayName: String,
    localizedUnit: String,
    currency: String,
    allowNegativeStock: Boolean,
    profile: BusinessCategoryProfile,
    currentLanguage: AppLanguage,
    badgeText: String?,
    onClick: () -> Unit
) {
    val expStatus = remember(product.expiryDateMs, profile.rules.warnsBeforeExpiryDays) {
        CategoryProfileRegistry.expiryStatus(
            product.expiryDateMs,
            warnBeforeDays = profile.rules.warnsBeforeExpiryDays
        )
    }
    val isUrgentExpiry = remember(product.expiryDateMs) {
        CategoryProfileRegistry.isWithinOneMonthOrExpired(product.expiryDateMs)
    }
    val expiryCountdown = remember(product.expiryDateMs) {
        CategoryProfileRegistry.formatExpiryCountdown(product.expiryDateMs)
    }
    val blockedByExpiry = profile.rules.blockExpiredSale && expStatus == ExpiryStatus.EXPIRED
    val outOfStock = (product.stockQtyMilli <= 0L && !allowNegativeStock) || blockedByExpiry
    val posAttrs = remember(product.customAttributesJson, profile.fields) {
        val map = CategoryProfileRegistry.parseAttributes(product.customAttributesJson)
        profile.fields
            .filter { it.showInPos }
            .mapNotNull { spec ->
                CategoryProfileRegistry.formatAttributeValue(spec, map[spec.key].orEmpty())
                    .takeIf { it.isNotBlank() }
            }
            .joinToString(" • ")
    }
    val cardContentColor = if (isUrgentExpiry) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = !outOfStock, onClick = onClick)
            .testTag("pos_product_${product.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = when {
                isUrgentExpiry -> MaterialTheme.colorScheme.errorContainer
                outOfStock -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isUrgentExpiry) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = cardContentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (badgeText != null) {
                    Badge { Text(badgeText) }
                }
            }
            if (posAttrs.isNotBlank()) {
                Text(
                    text = posAttrs,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUrgentExpiry) cardContentColor else MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${product.sku} • ${UnitConversionCalculator.formatScaledMilli(product.stockQtyMilli)} $localizedUnit",
                style = MaterialTheme.typography.labelSmall,
                color = if (product.isLowStock() || isUrgentExpiry) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (expiryCountdown != null) {
                Text(
                    text = if (blockedByExpiry) "$expiryCountdown • Blocked" else expiryCountdown,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isUrgentExpiry) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                )
            }
            Text(
                text = formatMoney(product.sellPriceCents, currency),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isUrgentExpiry) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PosCartPanel(
    settings: ShopSettings,
    currentLanguage: AppLanguage,
    unitSpecs: List<LocalizedUnitSpec> = emptyList(),
    cart: List<CartLine>,
    customers: List<CustomerEntity>,
    allowNegativeStock: Boolean,
    canUseFlexibleSelling: Boolean,
    onRequestOwnerUnlock: () -> Unit,
    onUpdateQty: (Long, Int) -> Unit,
    onToggleFlexible: (String, Boolean) -> Unit,
    onUpdateFlexibleLine: (String, Long?, Long?, Boolean, String) -> Unit,
    onAddFlexibleLine: (ProductEntity) -> Unit,
    onRemoveCartLine: (String) -> Unit,
    onClear: () -> Unit,
    onCheckout: (Long, String, Long, Long?, String, Long?, List<PaymentLeg>) -> Unit
) {
    val strings = LocalAppStrings.current
    val cur = settings.currency
    var discountInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("CASH") }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var paidInput by remember { mutableStateOf("") }
    var dueDaysOffset by remember { mutableStateOf(14) }
    var mixedCashInput by remember { mutableStateOf("") }
    var mixedTelebirrInput by remember { mutableStateOf("") }
    var mixedBankInput by remember { mutableStateOf("") }
    var customerMenuOpen by remember { mutableStateOf(false) }

    val subtotalCents = cart.sumOf { it.lineTotalCents }
    val discountCents = ((discountInput.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceIn(0L, subtotalCents)
    val afterDiscount = subtotalCents - discountCents
    val taxCents = if (settings.taxRateBps > 0) {
        if (settings.taxInclusive) (afterDiscount * settings.taxRateBps) / (10_000L + settings.taxRateBps)
        else (afterDiscount * settings.taxRateBps) / 10_000L
    } else 0L
    val totalCents = if (settings.taxInclusive) afterDiscount else afterDiscount + taxCents

    val mixedCashCents = ((mixedCashInput.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val mixedTelebirrCents = ((mixedTelebirrInput.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val mixedBankCents = ((mixedBankInput.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
    val mixedTotalCents = mixedCashCents + mixedTelebirrCents + mixedBankCents

    val needsCustomer = paymentMethod == "CREDIT" ||
        (paymentMethod == "MIXED" && mixedTotalCents < totalCents)

    val allFlexibleLinesValid = cart.all { line ->
        if (!line.isFlexible) {
            true
        } else {
            val validPrice = line.customPriceCents != null && line.customPriceCents > 0L
            val validQty = line.effectiveQuantityMilli > 0L
            validPrice && validQty
        }
    }

    val stockValid = allowNegativeStock || cart.groupBy { it.product.id }.all { (_, linesForProduct) ->
        val totalRequestedMilli = linesForProduct
            .filter { it.isQuantityKnown }
            .sumOf { it.quantityMilli ?: (it.quantity.toLong() * 1000L) }
        totalRequestedMilli <= linesForProduct.first().product.stockQtyMilli
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.cartTitle, style = MaterialTheme.typography.titleLarge)
            if (cart.isNotEmpty()) {
                IconButton(onClick = onClear, modifier = Modifier.testTag("clear_cart_button")) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = strings.delete)
                }
            }
        }

        if (cart.isEmpty()) {
            Text(
                text = strings.emptyCart,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        } else {
            cart.forEach { line ->
                val totalReservedForProd = cart
                    .filter { it.product.id == line.product.id && it.isQuantityKnown }
                    .sumOf { it.quantityMilli ?: (it.quantity.toLong() * 1000L) }
                val otherReservedMilli = (totalReservedForProd - (if (line.isQuantityKnown) (line.quantityMilli ?: 0L) else 0L)).coerceAtLeast(0L)
                val unitSym = MeasurementUnitsCatalog.symbolFor(line.product.unit, unitSpecs)

                if (!line.isFlexible) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    line.product.displayName(currentLanguage.code),
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${formatMoney(line.product.sellPriceCents, cur)}/$unitSym × ${line.quantity} $unitSym = ${formatMoney(line.lineTotalCents, cur)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onUpdateQty(line.product.id, line.quantity - 1) },
                                    modifier = Modifier.testTag("cart_qty_dec_${line.product.id}")
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = strings.decreaseDesc)
                                }
                                Text(
                                    text = "${line.quantity}",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.testTag("cart_qty_value_${line.product.id}")
                                )
                                IconButton(
                                    onClick = { onUpdateQty(line.product.id, line.quantity + 1) },
                                    modifier = Modifier.testTag("cart_qty_inc_${line.product.id}")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = strings.increaseDesc)
                                }
                            }
                        }
                        FilterChip(
                            selected = false,
                            onClick = {
                                if (canUseFlexibleSelling) {
                                    onToggleFlexible(line.lineId, true)
                                } else {
                                    onRequestOwnerUnlock()
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (canUseFlexibleSelling) Icons.Default.Tune else Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(strings.flexibleSaleLabel) },
                            modifier = Modifier.testTag("cart_toggle_flexible_${line.product.id}")
                        )
                    }
                } else {
                    FlexibleCartLineCard(
                        line = line,
                        unitSym = unitSym,
                        currency = cur,
                        displayName = line.product.displayName(currentLanguage.code),
                        otherReservedMilli = otherReservedMilli,
                        allowNegativeStock = allowNegativeStock,
                        onUpdateQty = { nextQty -> onUpdateQty(line.product.id, nextQty) },
                        onUpdateFlexible = { priceCents, qtyMilli ->
                            onUpdateFlexibleLine(line.lineId, priceCents, qtyMilli, true, "")
                        },
                        onResetToNormal = { onToggleFlexible(line.lineId, false) },
                        onRemoveLine = { onRemoveCartLine(line.lineId) }
                    )
                }
            }

            HorizontalDivider()

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = discountInput,
                    onValueChange = { discountInput = it },
                    label = { Text(strings.discount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("pos_discount_input")
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text(strings.saleNotes) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(strings.paymentMethod, style = MaterialTheme.typography.labelLarge)
            val methods = listOf(
                "CASH" to strings.methodCash,
                "TELEBIRR" to strings.methodTelebirr,
                "BANK_TRANSFER" to strings.methodBank,
                "CARD" to strings.methodCard,
                "CREDIT" to strings.methodCredit,
                "MIXED" to strings.methodMixed
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(methods) { (code, label) ->
                    FilterChip(
                        selected = paymentMethod == code,
                        onClick = { paymentMethod = code },
                        label = { Text(label) },
                        modifier = Modifier.testTag("pay_method_$code")
                    )
                }
            }

            if (paymentMethod == "MIXED") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = mixedCashInput,
                        onValueChange = { mixedCashInput = it },
                        label = { Text(strings.methodCash) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mixedTelebirrInput,
                        onValueChange = { mixedTelebirrInput = it },
                        label = { Text(strings.methodTelebirr) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mixedBankInput,
                        onValueChange = { mixedBankInput = it },
                        label = { Text(strings.methodBank) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "${strings.paidAmount}: ${formatMoney(mixedTotalCents, cur)} / ${formatMoney(totalCents, cur)}",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            if (needsCustomer) {
                Box {
                    OutlinedButton(
                        onClick = { customerMenuOpen = true },
                        modifier = Modifier.fillMaxWidth().testTag("pos_select_customer_button")
                    ) {
                        Text(selectedCustomer?.name ?: strings.selectCustomer)
                    }
                    DropdownMenu(expanded = customerMenuOpen, onDismissRequest = { customerMenuOpen = false }) {
                        customers.forEach { customer ->
                            DropdownMenuItem(
                                text = { Text("${customer.name} (${customer.phone})") },
                                onClick = {
                                    selectedCustomer = customer
                                    customerMenuOpen = false
                                }
                            )
                        }
                    }
                }
                if (paymentMethod == "CREDIT") {
                    OutlinedTextField(
                        value = paidInput,
                        onValueChange = { paidInput = it },
                        label = { Text(strings.paidAmount) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pos_paid_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.dueDateLabel, style = MaterialTheme.typography.labelMedium)
                    listOf(7, 14, 30).forEach { days ->
                        FilterChip(
                            selected = dueDaysOffset == days,
                            onClick = { dueDaysOffset = days },
                            label = { Text("+$days${strings.daysShort}") }
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.subtotal, style = MaterialTheme.typography.bodyMedium)
                Text(formatMoney(subtotalCents, cur), style = MaterialTheme.typography.labelMedium)
            }
            if (taxCents > 0) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${strings.taxLabel} (${settings.taxRateBps / 100.0}%)", style = MaterialTheme.typography.bodyMedium)
                    Text(formatMoney(taxCents, cur), style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.total, style = MaterialTheme.typography.titleLarge)
                Text(
                    formatMoney(totalCents, cur),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Button(
                onClick = {
                    val dueMs = if (needsCustomer) {
                        System.currentTimeMillis() + dueDaysOffset * 86_400_000L
                    } else null

                    if (paymentMethod == "MIXED") {
                        val legs = listOf(
                            PaymentLeg("CASH", mixedCashCents),
                            PaymentLeg("TELEBIRR", mixedTelebirrCents),
                            PaymentLeg("BANK_TRANSFER", mixedBankCents)
                        ).filter { it.amountCents > 0L }
                        onCheckout(discountCents, "MIXED", mixedTotalCents, selectedCustomer?.id, notesInput, dueMs, legs)
                    } else {
                        val paidCents = if (paymentMethod == "CREDIT") {
                            ((paidInput.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceIn(0L, totalCents)
                        } else {
                            totalCents
                        }
                        onCheckout(discountCents, paymentMethod, paidCents, selectedCustomer?.id, notesInput, dueMs, emptyList())
                    }
                },
                enabled = (!needsCustomer || selectedCustomer != null) && allFlexibleLinesValid && stockValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("complete_sale_button")
            ) {
                Text(strings.completeSale)
            }
        }
    }
}

@Composable
private fun FlexibleCartLineCard(
    line: CartLine,
    unitSym: String,
    currency: String,
    displayName: String,
    otherReservedMilli: Long,
    allowNegativeStock: Boolean,
    onUpdateQty: (Int) -> Unit,
    onUpdateFlexible: (Long?, Long?) -> Unit,
    onResetToNormal: () -> Unit,
    onRemoveLine: () -> Unit
) {
    val strings = LocalAppStrings.current
    var priceText by remember(line.lineId, line.isFlexible) {
        mutableStateOf(
            line.customPriceCents?.takeIf { it > 0L }?.let { formatPlainMoney(it) } ?: ""
        )
    }

    val parsedPriceCents = remember(priceText) {
        val bd = priceText.trim().toBigDecimalOrNull()
        if (bd != null && bd > BigDecimal.ZERO) {
            bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong().takeIf { it > 0L }
        } else null
    }
    val effectiveQtyMilli = line.effectiveQuantityMilli.coerceAtLeast(1000L)
    val availableForLineMilli = (line.product.stockQtyMilli - otherReservedMilli).coerceAtLeast(0L)
    val qtyExceedsStock = effectiveQtyMilli > availableForLineMilli && !allowNegativeStock
    val isPriceInvalid = parsedPriceCents == null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("flex_line_card_${line.product.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Badge { Text(strings.flexibleSaleLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatMoney(line.product.sellPriceCents, currency)}/$unitSym • ${strings.priceUnchangedNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onResetToNormal,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("cart_reset_normal_${line.product.id}")
                    ) {
                        Text(strings.resetToNormalLabel, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(
                        onClick = onRemoveLine,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.delete, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.quantityDisplayLabel}: ${UnitConversionCalculator.formatScaledMilli(effectiveQtyMilli)} $unitSym",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).testTag("flex_qty_display_${line.product.id}")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val currentWholeQty = UnitConversionCalculator.toCompatInt(effectiveQtyMilli).coerceAtLeast(1)
                    IconButton(
                        onClick = { onUpdateQty(currentWholeQty - 1) },
                        modifier = Modifier.testTag("cart_qty_dec_${line.product.id}")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = strings.decreaseDesc)
                    }
                    Text(
                        text = "$currentWholeQty",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.testTag("cart_qty_value_${line.product.id}")
                    )
                    IconButton(
                        onClick = { onUpdateQty(currentWholeQty + 1) },
                        modifier = Modifier.testTag("cart_qty_inc_${line.product.id}")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = strings.increaseDesc)
                    }
                }
            }

            OutlinedTextField(
                value = priceText,
                onValueChange = { next ->
                    priceText = next
                    val cents = next.trim().toBigDecimalOrNull()?.let { bd ->
                        if (bd > BigDecimal.ZERO) bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong().takeIf { it > 0L }
                        else null
                    }
                    onUpdateFlexible(cents, effectiveQtyMilli)
                },
                label = { Text("${strings.customSellingPriceLabel} ($currency)") },
                isError = isPriceInvalid,
                supportingText = if (isPriceInvalid) {
                    { Text(strings.customPriceRequiredError, color = MaterialTheme.colorScheme.error) }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("flex_price_input_${line.product.id}")
            )

            if (qtyExceedsStock) {
                Text(
                    text = "${strings.msgInsufficientStock} (${UnitConversionCalculator.formatScaledMilli(availableForLineMilli)} $unitSym)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (parsedPriceCents != null) {
                val estCostCents = BigDecimal(line.product.costPriceCents)
                    .multiply(BigDecimal(effectiveQtyMilli))
                    .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                    .toLong()
                val estProfitCents = parsedPriceCents - estCostCents
                val remainingAfter = availableForLineMilli - effectiveQtyMilli
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${strings.cogs}: ${formatMoney(estCostCents, currency)} • ${strings.balancePrefix}: ${UnitConversionCalculator.formatScaledMilli(remainingAfter)} $unitSym",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${strings.grossProfit}: ${formatMoney(estProfitCents, currency)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                        color = if (estProfitCents >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
