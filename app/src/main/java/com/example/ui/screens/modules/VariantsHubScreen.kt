package com.example.ui.screens.modules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Style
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.category.ModuleStrings
import com.example.core.export.formatMoney
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.data.local.ProductEntity
import com.example.data.local.ProductVariantEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VariantsHubScreen(
    language: AppLanguage,
    currency: String,
    products: List<ProductEntity>,
    variants: List<ProductVariantEntity>,
    onSaveVariant: (ProductVariantEntity) -> Unit,
    onDeleteVariant: (Long) -> Unit,
    onBack: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }

    val filtered = remember(variants, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) variants else variants.filter {
            it.productNameSnapshot.lowercase().contains(q) ||
                it.variantLabel.lowercase().contains(q) ||
                it.size.lowercase().contains(q) ||
                it.colorOrShade.lowercase().contains(q) ||
                it.sku.lowercase().contains(q) ||
                it.barcode.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ModuleStrings.variantsTitle(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("variants_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = ModuleStrings.back(language))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, modifier = Modifier.testTag("variants_add_fab")) {
                Icon(Icons.Default.Add, contentDescription = ModuleStrings.add(language))
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search SKU, barcode, size, color, shade...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            )
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (filtered.isEmpty()) {
                    item { EmptyModuleCard(ModuleStrings.emptyState(language)) }
                } else {
                    items(filtered, key = { it.id }) { v ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Style, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${v.productNameSnapshot} • ${v.variantLabel}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        val details = listOfNotNull(
                                            v.size.takeIf { it.isNotBlank() }?.let { "${ModuleStrings.sizeLabel(language)}: $it" },
                                            v.colorOrShade.takeIf { it.isNotBlank() }?.let { "${ModuleStrings.colorShadeLabel(language)}: $it" },
                                            v.seasonOrLine.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")
                                        if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.bodySmall)
                                        Text("SKU: ${v.sku.ifBlank { "-" }} • Barcode: ${v.barcode.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            "Stock: ${UnitConversionCalculator.formatScaledMilli(v.stockQtyMilli)} • ${formatMoney(v.sellPriceCents, currency)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (v.stockQtyMilli <= 3000L) {
                                    AssistChip(onClick = {}, label = { Text("Low") })
                                }
                                IconButton(onClick = { onDeleteVariant(v.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = ModuleStrings.delete(language))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var selected by remember { mutableStateOf(products.firstOrNull()) }
        var expanded by remember { mutableStateOf(false) }
        var size by remember { mutableStateOf("") }
        var color by remember { mutableStateOf("") }
        var style by remember { mutableStateOf("") }
        var season by remember { mutableStateOf("") }
        var sku by remember { mutableStateOf("") }
        var barcode by remember { mutableStateOf("") }
        var stockText by remember { mutableStateOf("5") }
        var priceText by remember { mutableStateOf(((selected?.sellPriceCents ?: 0L) / 100.0).toString()) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(ModuleStrings.variantsTitle(language)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(
                            value = selected?.displayName(language.code) ?: "Select product",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Base Product") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            products.forEach { p ->
                                DropdownMenuItem(text = { Text(p.displayName(language.code)) }, onClick = { selected = p; priceText = (p.sellPriceCents / 100.0).toString(); expanded = false })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = size, onValueChange = { size = it }, label = { Text(ModuleStrings.sizeLabel(language)) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text(ModuleStrings.colorShadeLabel(language)) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = style, onValueChange = { style = it }, label = { Text(ModuleStrings.styleLabel(language)) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = season, onValueChange = { season = it }, label = { Text(ModuleStrings.seasonLabel(language)) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = stockText, onValueChange = { stockText = it }, label = { Text("Stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val prod = selected ?: return@Button
                        val label = listOf(size, color, style).map { it.trim() }.filter { it.isNotBlank() }.joinToString(" / ").ifBlank { "Standard" }
                        onSaveVariant(
                            ProductVariantEntity(
                                productId = prod.id,
                                productNameSnapshot = prod.displayName(language.code),
                                variantLabel = label,
                                sku = sku.trim().ifBlank { "${prod.sku}-${size.ifBlank { "V" }}${color.take(2)}".uppercase() },
                                barcode = barcode.trim(),
                                size = size.trim(),
                                colorOrShade = color.trim(),
                                styleOrModel = style.trim(),
                                seasonOrLine = season.trim(),
                                stockQtyMilli = ((stockText.toDoubleOrNull() ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L),
                                sellPriceCents = ((priceText.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L),
                                costPriceCents = prod.costPriceCents
                            )
                        )
                        showAdd = false
                    },
                    enabled = selected != null
                ) { Text(ModuleStrings.save(language)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(ModuleStrings.cancel(language)) } }
        )
    }
}
