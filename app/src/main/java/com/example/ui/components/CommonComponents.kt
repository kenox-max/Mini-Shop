package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.export.formatMoney
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.core.i18n.localizePaymentMethod
import com.example.core.security.OwnerCredentialType
import com.example.core.security.ShopSettings
import com.example.core.security.UserRole
import com.example.core.security.VerifyPasswordResult
import com.example.data.local.CompletedSaleReceipt
import com.example.data.local.ProductEntity
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false,
    subtitle: String? = null
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 16.sp),
                    color = contentColor.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (isLocked) Icons.Default.Lock else icon,
                    contentDescription = if (isLocked) "Locked by owner" else null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val baseStyle = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
                val fittedSize = when {
                    value.length > 14 || maxWidth < 120.dp -> 14.sp
                    value.length > 10 -> 17.sp
                    else -> baseStyle.fontSize
                }
                Text(
                    text = value,
                    style = baseStyle.copy(
                        fontSize = fittedSize,
                        lineHeight = fittedSize * 1.15f
                    ),
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RoleStatusChip(
    role: UserRole,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isOwner = role == UserRole.OWNER
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isOwner) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("role_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isOwner) Icons.Default.VerifiedUser else Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = if (isOwner) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = if (isOwner) strings.roleOwner else strings.roleCashier,
                style = MaterialTheme.typography.labelLarge,
                color = if (isOwner) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun LanguageSelectorPill(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { expanded = true }
                .testTag("language_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = currentLanguage.nativeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AppLanguage.entries.forEach { lang ->
                DropdownMenuItem(
                    text = { Text(lang.nativeLabel) },
                    onClick = {
                        expanded = false
                        onSelectLanguage(lang)
                    },
                    modifier = Modifier.testTag("lang_option_${lang.code}")
                )
            }
        }
    }
}

@Composable
fun ThemeToggleButton(
    themeMode: AppThemeMode,
    onToggle: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isDark = themeMode == AppThemeMode.DARK
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onToggle)
            .testTag("theme_toggle_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                contentDescription = if (isDark) strings.themeLight else strings.themeDark,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (isDark) strings.themeLight else strings.themeDark,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun OwnerUnlockDialog(
    credentialType: OwnerCredentialType = OwnerCredentialType.PASSWORD,
    onVerify: suspend (String) -> VerifyPasswordResult,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit,
    showBiometricButton: Boolean = false,
    biometricButtonLabel: String = "Unlock with Biometrics",
    onBiometricClick: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val isPin = credentialType == OwnerCredentialType.PIN
    var password by remember { mutableStateOf("") }
    var isVerifying by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(strings.unlockOwnerTitle, style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = strings.unlockOwnerSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { next ->
                        password = if (isPin) next.filter { it.isDigit() }.take(8) else next
                        errorMsg = null
                    },
                    label = { Text(if (isPin) strings.enterOwnerPin else strings.enterOwnerPassword) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_unlock_password_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (showBiometricButton) {
                    OutlinedButton(
                        onClick = onBiometricClick,
                        enabled = !isVerifying,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_unlock_biometric_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(biometricButtonLabel)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss, enabled = !isVerifying) {
                        Text(strings.cancel)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isVerifying) return@Button
                            scope.launch {
                                isVerifying = true
                                val res = onVerify(password)
                                isVerifying = false
                                when (res) {
                                    is VerifyPasswordResult.Success,
                                    is VerifyPasswordResult.NotConfigured -> onUnlocked()
                                    is VerifyPasswordResult.WrongPassword -> {
                                        errorMsg = "${strings.wrongPasswordPrefix} ${res.attemptsRemaining}"
                                    }
                                    is VerifyPasswordResult.LockedOut -> {
                                        errorMsg = "${strings.lockedOutPrefix} ${res.remainingSeconds}s"
                                    }
                                }
                            }
                        },
                        enabled = !isVerifying && password.isNotEmpty(),
                        modifier = Modifier.testTag("owner_unlock_submit_button")
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text(strings.unlock)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptPreviewDialog(
    settings: ShopSettings,
    receipt: CompletedSaleReceipt,
    canRefund: Boolean,
    onPrint: () -> Unit,
    onSharePdf: () -> Unit,
    onRefund: (String) -> Unit,
    onDismiss: () -> Unit,
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    products: List<ProductEntity> = emptyList()
) {
    val strings = LocalAppStrings.current
    val cur = settings.currency
    val productsById = remember(products) { products.associateBy { it.id } }
    val dateStr = remember(receipt.sale.createdAt) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(receipt.sale.createdAt))
    }
    var showRefundPrompt by remember { mutableStateOf(false) }
    var refundReason by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.receiptTitle,
                    style = MaterialTheme.typography.titleLarge
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = settings.shopName.uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono)
                    )
                    if (settings.address.isNotBlank() || settings.phone.isNotBlank()) {
                        Text(
                            text = listOf(settings.address, settings.phone).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    val saleStatusLabel = if (receipt.sale.status == "REFUNDED") strings.saleStatusRefunded else strings.saleStatusCompleted
                    Text(
                        text = "#${receipt.sale.receiptNumber}  •  $dateStr • $saleStatusLabel",
                        style = MaterialTheme.typography.labelSmall
                    )
                    val sellerLabel = when {
                        receipt.sale.cashierName.isBlank() -> "Owner"
                        receipt.sale.cashierName.equals("OWNER", ignoreCase = true) -> "Owner"
                        else -> receipt.sale.cashierName
                    }
                    Text(
                        text = "Sold by: $sellerLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    receipt.sale.customerNameSnapshot?.let {
                        Text(
                            text = "${strings.selectCustomer}: $it",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    receipt.items.forEach { item ->
                        val unitSym = MeasurementUnitsCatalog.symbolFor(item.sellingUnitId)
                        val displayName = productsById[item.productId]?.displayName(currentLanguage.code)
                            ?: item.productNameSnapshot
                        val lineTitle = when {
                            !item.isQuantityKnown -> {
                                val pLabel = item.portionLabel.ifBlank { strings.informalPortionLabel }
                                "$pLabel • $displayName (${strings.unresolvedSaleBadge})"
                            }
                            item.isFlexibleSale -> {
                                val qtyStr = UnitConversionCalculator.formatScaledMilli(item.quantityMilli)
                                val portionSuffix = if (item.portionLabel.isNotBlank()) " [${item.portionLabel}]" else ""
                                "$qtyStr $unitSym $displayName$portionSuffix (${strings.flexibleSaleLabel})"
                            }
                            else -> {
                                val qtyStr = UnitConversionCalculator.formatScaledMilli(item.quantityMilli)
                                "${qtyStr}x $displayName"
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = lineTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatMoney(item.lineTotalCents, cur),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    if (receipt.sale.hasUnresolvedItems) {
                        Text(
                            text = strings.unresolvedProfitWarning,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.subtotal, style = MaterialTheme.typography.bodyMedium)
                        Text(formatMoney(receipt.sale.subtotalCents, cur), style = MaterialTheme.typography.labelMedium)
                    }
                    if (receipt.sale.discountCents > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.discount, style = MaterialTheme.typography.bodyMedium)
                            Text("-${formatMoney(receipt.sale.discountCents, cur)}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (receipt.sale.taxCents > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.taxLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(formatMoney(receipt.sale.taxCents, cur), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.total, style = MaterialTheme.typography.titleMedium)
                        Text(
                            formatMoney(receipt.sale.totalCents, cur),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.localizePaymentMethod(receipt.sale.paymentMethod), style = MaterialTheme.typography.labelSmall)
                        Text(
                            "${strings.paidAmount}: ${formatMoney(receipt.sale.paidCents, cur)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    receipt.payments.forEach { leg ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("  • ${strings.localizePaymentMethod(leg.method)}", style = MaterialTheme.typography.labelSmall)
                            Text(formatMoney(leg.amountCents, cur), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (receipt.sale.notes.isNotBlank()) {
                        Text(receipt.sale.notes, style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (showRefundPrompt) {
                    OutlinedTextField(
                        value = refundReason,
                        onValueChange = { refundReason = it },
                        label = { Text(strings.refundReasonHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("refund_reason_input")
                    )
                    Button(
                        onClick = {
                            onRefund(refundReason)
                            showRefundPrompt = false
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("confirm_refund_button")
                    ) {
                        Text(strings.confirm)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPrint,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("print_receipt_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.printReceipt, maxLines = 1)
                    }
                    Button(
                        onClick = onSharePdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_receipt_pdf_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.sharePdf, maxLines = 1)
                    }
                }

                if (canRefund && receipt.sale.status == "COMPLETED" && !showRefundPrompt) {
                    OutlinedButton(
                        onClick = { showRefundPrompt = true },
                        modifier = Modifier.fillMaxWidth().testTag("refund_sale_button")
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.refundSale)
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.close)
                }
            }
        }
    }
}
