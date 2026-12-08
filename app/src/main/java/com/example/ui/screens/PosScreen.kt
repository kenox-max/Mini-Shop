package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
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
import com.example.core.export.formatMoney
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
    onAddProduct: (ProductEntity) -> Unit,
    onUpdateCartQty: (Long, Int) -> Unit,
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
                p.barcode.lowercase().contains(q)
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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
                        placeholder = { Text(strings.searchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                        val inCartQty = cart.firstOrNull { it.product.id == product.id }?.quantity ?: 0
                        PosProductCard(
                            product = product,
                            displayName = product.displayName(currentLanguage.code),
                            localizedUnit = MeasurementUnitsCatalog.localize(product.unit, currentLanguage, customUnitSpecs),
                            currency = cur,
                            allowNegativeStock = allowNeg,
                            inCartQty = inCartQty,
                            onClick = {
                                if (inCartQty == 0) {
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
                        cart = cart,
                        customers = customers,
                        onUpdateQty = onUpdateCartQty,
                        onClear = onClearCart,
                        onCheckout = onCheckout
                    )
                }
            }
        }

        if (!isWide) {
            val itemCount = cart.sumOf { it.quantity }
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
                cart = cart,
                customers = customers,
                onUpdateQty = onUpdateCartQty,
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
    inCartQty: Int,
    onClick: () -> Unit
) {
    val outOfStock = product.stockQty <= 0 && !allowNegativeStock
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = !outOfStock, onClick = onClick)
            .testTag("pos_product_${product.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (outOfStock) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (inCartQty > 0) {
                    Badge { Text("$inCartQty") }
                }
            }
            Text(
                text = "${product.sku} • ${product.stockQty} $localizedUnit",
                style = MaterialTheme.typography.labelSmall,
                color = if (product.stockQty <= product.lowStockThreshold) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatMoney(product.sellPriceCents, currency),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PosCartPanel(
    settings: ShopSettings,
    currentLanguage: AppLanguage,
    cart: List<CartLine>,
    customers: List<CustomerEntity>,
    onUpdateQty: (Long, Int) -> Unit,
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
                            "${formatMoney(line.product.sellPriceCents, cur)} × ${line.quantity} = ${formatMoney(line.lineTotalCents, cur)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onUpdateQty(line.product.id, line.quantity - 1) },
                            modifier = Modifier.testTag("cart_qty_dec_${line.product.id}")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease")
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
                            Icon(Icons.Default.Add, contentDescription = "Increase")
                        }
                    }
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
                            label = { Text("+${days}d") }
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
                enabled = !needsCustomer || selectedCustomer != null,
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
