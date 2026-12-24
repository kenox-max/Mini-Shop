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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.TableRestaurant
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
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.data.local.FoodWasteLogEntity
import com.example.data.local.KitchenOrderEntity
import com.example.data.local.ModuleBusinessRules
import com.example.data.local.ProductEntity
import com.example.data.local.RecipeIngredientEntity
import com.example.data.local.RestaurantTableEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RestaurantHubScreen(
    language: AppLanguage,
    currency: String,
    serviceChargeBps: Int,
    taxRateBps: Int,
    products: List<ProductEntity>,
    tables: List<RestaurantTableEntity>,
    kitchenOrders: List<KitchenOrderEntity>,
    recipes: List<RecipeIngredientEntity>,
    wasteLogs: List<FoodWasteLogEntity>,
    onSaveTable: (RestaurantTableEntity) -> Unit,
    onDeleteTable: (Long) -> Unit,
    onSaveKitchenOrder: (KitchenOrderEntity) -> Unit,
    onAdvanceKitchenOrder: (KitchenOrderEntity, String) -> Unit,
    onSaveRecipe: (RecipeIngredientEntity) -> Unit,
    onDeleteRecipe: (Long) -> Unit,
    onConsumeRecipe: (Long) -> Unit,
    onRecordWaste: (FoodWasteLogEntity) -> Unit,
    onDeleteWaste: (Long) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ModuleStrings.restaurantTitle(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("restaurant_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = ModuleStrings.back(language))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("restaurant_add_fab")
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
                    text = { Text(ModuleStrings.tabOrders(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("restaurant_tab_orders")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(ModuleStrings.tabTables(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("restaurant_tab_tables")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text(ModuleStrings.tabRecipes(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("restaurant_tab_recipes")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text(ModuleStrings.tabWaste(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("restaurant_tab_waste")
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (kitchenOrders.isEmpty()) {
                            item {
                                Text(
                                    ModuleStrings.emptyState(language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                        items(kitchenOrders, key = { it.id }) { order ->
                            KitchenOrderCard(
                                order = order,
                                currency = currency,
                                timeText = timeFmt.format(Date(order.createdAt)),
                                language = language,
                                onAdvance = onAdvanceKitchenOrder
                            )
                        }
                    }
                }
                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (tables.isEmpty()) {
                            item {
                                Text(
                                    ModuleStrings.emptyState(language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                        items(tables, key = { it.id }) { table ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Default.TableRestaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text(
                                                    "${table.tableNumber} - ${table.label}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    "Seats: ${table.capacity}${if (table.activeOrderCode.isNotBlank()) " • Order ${table.activeOrderCode}" else ""}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteTable(table.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = ModuleStrings.delete(language))
                                        }
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("AVAILABLE", "OCCUPIED", "RESERVED").forEach { st ->
                                            FilterChip(
                                                selected = table.status == st,
                                                onClick = { onSaveTable(table.copy(status = st, activeOrderCode = if (st == "AVAILABLE") "" else table.activeOrderCode)) },
                                                label = { Text(st) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    val grouped = remember(recipes) { recipes.groupBy { it.menuProductId } }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (grouped.isEmpty()) {
                            item {
                                Text(
                                    ModuleStrings.emptyState(language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                        grouped.forEach { (menuId, lines) ->
                            val dishName = lines.firstOrNull()?.menuProductNameSnapshot ?: "Menu Item"
                            item(key = "menu_$menuId") {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Default.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                Text(dishName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            }
                                            OutlinedButton(
                                                onClick = { onConsumeRecipe(menuId) },
                                                modifier = Modifier.testTag("recipe_deduct_$menuId")
                                            ) {
                                                Text(ModuleStrings.tr("Deduct 1x", "1x ቀንስ", "1x Hir'isi", language))
                                            }
                                        }
                                        lines.forEach { line ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "• ${line.ingredientNameSnapshot}: ${UnitConversionCalculator.formatScaledMilli(line.quantityMilli)} ${line.unitId}",
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                IconButton(onClick = { onDeleteRecipe(line.id) }) {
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
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (wasteLogs.isEmpty()) {
                            item {
                                Text(
                                    ModuleStrings.emptyState(language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                        items(wasteLogs, key = { it.id }) { log ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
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
                                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        Column {
                                            Text(log.itemNameSnapshot, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${UnitConversionCalculator.formatScaledMilli(log.quantityMilli)} ${log.unitId} • ${formatMoney(log.estimatedCostCents, currency)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (log.reason.isNotBlank()) {
                                                Text(log.reason, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    IconButton(onClick = { onDeleteWaste(log.id) }) {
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
            0 -> AddKitchenOrderDialog(
                language = language,
                currency = currency,
                serviceChargeBps = serviceChargeBps,
                taxRateBps = taxRateBps,
                tables = tables,
                onDismiss = { showAddDialog = false },
                onSave = {
                    onSaveKitchenOrder(it)
                    showAddDialog = false
                }
            )
            1 -> AddTableDialog(
                language = language,
                onDismiss = { showAddDialog = false },
                onSave = {
                    onSaveTable(it)
                    showAddDialog = false
                }
            )
            2 -> AddRecipeDialog(
                language = language,
                products = products,
                onDismiss = { showAddDialog = false },
                onSave = {
                    onSaveRecipe(it)
                    showAddDialog = false
                }
            )
            else -> AddWasteDialog(
                language = language,
                products = products,
                onDismiss = { showAddDialog = false },
                onSave = {
                    onRecordWaste(it)
                    showAddDialog = false
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KitchenOrderCard(
    order: KitchenOrderEntity,
    currency: String,
    timeText: String,
    language: AppLanguage,
    onAdvance: (KitchenOrderEntity, String) -> Unit
) {
    val nextStatus = when (order.status) {
        "PENDING" -> "PREPARING"
        "PREPARING" -> "READY"
        "READY" -> "SERVED"
        else -> null
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Kitchen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("${order.orderNumber} • $timeText", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${if (order.orderType == "TAKEAWAY") ModuleStrings.takeaway(language) else ModuleStrings.dineIn(language)}${if (order.tableLabel.isNotBlank()) " • ${order.tableLabel}" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AssistChip(onClick = {}, label = { Text(order.status) })
            }
            Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
            Text(
                "Subtotal ${formatMoney(order.subtotalCents, currency)} • Service ${formatMoney(order.serviceChargeCents, currency)} • Tax ${formatMoney(order.taxCents, currency)} • Total ${formatMoney(order.totalCents, currency)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (nextStatus != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onAdvance(order, nextStatus) }) {
                        Text("Mark $nextStatus")
                    }
                    OutlinedButton(onClick = { onAdvance(order, "CANCELLED") }) {
                        Text(ModuleStrings.cancel(language))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddKitchenOrderDialog(
    language: AppLanguage,
    currency: String,
    serviceChargeBps: Int,
    taxRateBps: Int,
    tables: List<RestaurantTableEntity>,
    onDismiss: () -> Unit,
    onSave: (KitchenOrderEntity) -> Unit
) {
    var orderType by remember { mutableStateOf("DINE_IN") }
    var selectedTable by remember { mutableStateOf<RestaurantTableEntity?>(tables.firstOrNull { it.status == "AVAILABLE" } ?: tables.firstOrNull()) }
    var tableExpanded by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf("") }
    var subtotalText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val subtotalCents = ((subtotalText.toDoubleOrNull() ?: 0.0) * 100).toLong().coerceAtLeast(0L)
    val serviceCents = ModuleBusinessRules.computeServiceChargeCents(subtotalCents, serviceChargeBps)
    val taxCents = ModuleBusinessRules.computeServiceChargeCents(subtotalCents, taxRateBps)
    val totalCents = subtotalCents + serviceCents + taxCents

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabOrders(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = orderType == "DINE_IN", onClick = { orderType = "DINE_IN" }, label = { Text(ModuleStrings.dineIn(language)) })
                    FilterChip(selected = orderType == "TAKEAWAY", onClick = { orderType = "TAKEAWAY" }, label = { Text(ModuleStrings.takeaway(language)) })
                }
                if (orderType == "DINE_IN" && tables.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = tableExpanded, onExpandedChange = { tableExpanded = !tableExpanded }) {
                        OutlinedTextField(
                            value = selectedTable?.let { "${it.tableNumber} - ${it.label}" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(ModuleStrings.tabTables(language)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(tableExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = tableExpanded, onDismissRequest = { tableExpanded = false }) {
                            tables.forEach { tbl ->
                                DropdownMenuItem(
                                    text = { Text("${tbl.tableNumber} - ${tbl.label} (${tbl.status})") },
                                    onClick = {
                                        selectedTable = tbl
                                        tableExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Items (e.g. 2x Shiro, 1x Tea)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = subtotalText,
                    onValueChange = { subtotalText = it },
                    label = { Text("Subtotal ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Service (${serviceChargeBps / 100.0}%): ${formatMoney(serviceCents, currency)} • Total: ${formatMoney(totalCents, currency)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Kitchen notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = summary.isNotBlank(),
                onClick = {
                    val code = "ORD-${(System.currentTimeMillis() % 100_000L).toString().padStart(5, '0')}"
                    onSave(
                        KitchenOrderEntity(
                            orderNumber = code,
                            orderType = orderType,
                            tableId = if (orderType == "DINE_IN") selectedTable?.id else null,
                            tableLabel = if (orderType == "DINE_IN") selectedTable?.tableNumber.orEmpty() else "",
                            itemsSummary = summary.trim(),
                            subtotalCents = subtotalCents,
                            serviceChargeCents = serviceCents,
                            taxCents = taxCents,
                            totalCents = totalCents,
                            status = "PENDING",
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
private fun AddTableDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (RestaurantTableEntity) -> Unit
) {
    var tableNumber by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("Main Hall") }
    var capacityText by remember { mutableStateOf("4") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabTables(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = tableNumber, onValueChange = { tableNumber = it }, label = { Text("Table # (e.g. T1)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Zone / Label") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = capacityText,
                    onValueChange = { capacityText = it },
                    label = { Text("Seats") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = tableNumber.isNotBlank(),
                onClick = {
                    onSave(
                        RestaurantTableEntity(
                            tableNumber = tableNumber.trim(),
                            label = label.trim().ifBlank { "Dining" },
                            capacity = capacityText.toIntOrNull()?.coerceAtLeast(1) ?: 4
                        )
                    )
                }
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRecipeDialog(
    language: AppLanguage,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onSave: (RecipeIngredientEntity) -> Unit
) {
    var menuProduct by remember { mutableStateOf(products.firstOrNull()) }
    var ingredientProduct by remember { mutableStateOf(products.getOrNull(1) ?: products.firstOrNull()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var ingExpanded by remember { mutableStateOf(false) }
    var qtyText by remember { mutableStateOf("100") }
    var unitId by remember { mutableStateOf("gram") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabRecipes(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = menuExpanded, onExpandedChange = { menuExpanded = !menuExpanded }) {
                    OutlinedTextField(
                        value = menuProduct?.name ?: "Select dish",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Menu Item") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menuExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        products.forEach { p ->
                            DropdownMenuItem(text = { Text(p.name) }, onClick = { menuProduct = p; menuExpanded = false })
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = ingExpanded, onExpandedChange = { ingExpanded = !ingExpanded }) {
                    OutlinedTextField(
                        value = ingredientProduct?.name ?: "Select ingredient",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Ingredient") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(ingExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = ingExpanded, onDismissRequest = { ingExpanded = false }) {
                        products.forEach { p ->
                            DropdownMenuItem(text = { Text(p.name) }, onClick = { ingredientProduct = p; unitId = p.unit; ingExpanded = false })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qty/serving") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(value = unitId, onValueChange = { unitId = it }, label = { Text("Unit") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = menuProduct != null && ingredientProduct != null,
                onClick = {
                    val m = menuProduct ?: return@Button
                    val ing = ingredientProduct ?: return@Button
                    val milli = ((qtyText.toDoubleOrNull() ?: 0.0) * 1000.0).toLong().coerceAtLeast(1L)
                    onSave(
                        RecipeIngredientEntity(
                            menuProductId = m.id,
                            menuProductNameSnapshot = m.name,
                            ingredientProductId = ing.id,
                            ingredientNameSnapshot = ing.name,
                            quantityMilli = milli,
                            unitId = unitId.trim().ifBlank { ing.unit }
                        )
                    )
                }
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddWasteDialog(
    language: AppLanguage,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onSave: (FoodWasteLogEntity) -> Unit
) {
    var selectedProduct by remember { mutableStateOf<ProductEntity?>(products.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }
    var itemName by remember { mutableStateOf(products.firstOrNull()?.name.orEmpty()) }
    var qtyText by remember { mutableStateOf("1") }
    var costText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("Spoilage") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ModuleStrings.tabWaste(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (products.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = selectedProduct?.name ?: "Manual entry",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Inventory item (optional)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            products.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p.name) },
                                    onClick = {
                                        selectedProduct = p
                                        itemName = p.name
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(value = itemName, onValueChange = { itemName = it }, label = { Text("Item name") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text("Est. Cost") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = itemName.isNotBlank(),
                onClick = {
                    val milli = ((qtyText.toDoubleOrNull() ?: 1.0) * 1000.0).toLong().coerceAtLeast(1L)
                    val costCents = ((costText.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
                    onSave(
                        FoodWasteLogEntity(
                            productId = selectedProduct?.id,
                            itemNameSnapshot = itemName.trim(),
                            quantityMilli = milli,
                            unitId = selectedProduct?.unit ?: "piece",
                            estimatedCostCents = costCents,
                            reason = reason.trim()
                        )
                    )
                }
            ) { Text(ModuleStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(ModuleStrings.cancel(language)) } }
    )
}
