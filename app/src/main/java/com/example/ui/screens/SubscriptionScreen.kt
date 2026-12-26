package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.subscription.GiftRecord
import com.example.core.subscription.PaymentMethodInfo
import com.example.core.subscription.PaymentSubmissionRecord
import com.example.core.subscription.SubscriptionPlan
import com.example.core.subscription.UserSubscription
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    shopName: String,
    ownerName: String,
    subscription: UserSubscription?,
    plans: List<SubscriptionPlan>,
    paymentMethods: List<PaymentMethodInfo>,
    submissions: List<PaymentSubmissionRecord>,
    gifts: List<GiftRecord>,
    isSubmitting: Boolean,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRefresh: () -> Unit = {},
    onSubmitPayment: (plan: SubscriptionPlan, method: PaymentMethodInfo, reference: String, phone: String, notes: String, onSuccess: () -> Unit) -> Unit,
    onSubmitGift: (senderName: String, method: PaymentMethodInfo, amountEtb: Double, reference: String, message: String, onSuccess: () -> Unit) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Plans & Pay", "History", "Gift")
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Subscription & Support") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("sub_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("sub_refresh_button")) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) },
                        modifier = Modifier.testTag("sub_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> PlansAndPayTab(
                    context = context,
                    subscription = subscription,
                    plans = plans,
                    paymentMethods = paymentMethods,
                    isSubmitting = isSubmitting,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    dateFmt = dateFmt,
                    onRefresh = onRefresh,
                    onSubmitPayment = onSubmitPayment,
                    onNotify = onNotify
                )
                1 -> HistoryTab(submissions = submissions, gifts = gifts, dateFmt = dateFmt)
                2 -> GiftTab(
                    defaultSender = ownerName.ifBlank { shopName },
                    paymentMethods = paymentMethods,
                    isSubmitting = isSubmitting,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    onRefresh = onRefresh,
                    onSubmitGift = onSubmitGift
                )
            }
        }
    }
}

@Composable
private fun PlansAndPayTab(
    context: Context,
    subscription: UserSubscription?,
    plans: List<SubscriptionPlan>,
    paymentMethods: List<PaymentMethodInfo>,
    isSubmitting: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    dateFmt: SimpleDateFormat,
    onRefresh: () -> Unit,
    onSubmitPayment: (SubscriptionPlan, PaymentMethodInfo, String, String, String, () -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    // Do NOT key remember() on plans/paymentMethods so live updates preserve the user's choice.
    var selectedPlanId by remember { mutableStateOf("") }
    var selectedMethodId by remember { mutableStateOf("") }
    var referenceText by remember { mutableStateOf("") }
    var phoneText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }

    val selectedPlan = plans.firstOrNull { it.id == selectedPlanId } ?: plans.firstOrNull()
    val selectedMethod = paymentMethods.firstOrNull { it.id == selectedMethodId } ?: paymentMethods.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            CurrentStatusCard(subscription = subscription, dateFmt = dateFmt)
        }

        if (!errorMessage.isNullOrBlank()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("sub_error_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        OutlinedButton(onClick = onRefresh, modifier = Modifier.testTag("sub_retry_button")) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }
            }
        }

        item {
            Text("1. Choose a Plan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }

        if (isLoading && plans.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Loading subscription plans...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else if (plans.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "No active subscription plans are available yet. Ensure plans are published in the Admin Portal and tap Retry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }
            }
        } else {
            items(plans, key = { it.id }) { plan ->
                val isSelected = selectedPlan?.id == plan.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedPlanId = plan.id }
                        .testTag("sub_plan_${plan.code.ifBlank { plan.id }}"),
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (plan.isLifetime) "One-time lifetime access" else "${plan.durationDays} days access",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (plan.description.isNotBlank()) {
                                Text(plan.description, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                String.format(Locale.US, "%.0f %s", plan.priceEtb, plan.currency),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (isSelected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Selected", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("2. Transfer Manually (No Screenshot Needed)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }

        if (isLoading && paymentMethods.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Loading payment accounts...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else if (paymentMethods.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "No payment accounts are available yet. Payment accounts are configured in the Admin Portal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }
            }
        } else {
            items(paymentMethods, key = { it.id }) { method ->
                val isSelected = selectedMethod?.id == method.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedMethodId = method.id }
                        .testTag("sub_method_${method.id}"),
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(method.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Account: ${method.accountNumber}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Name: ${method.accountHolder}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (method.instructions.isNotBlank()) {
                                Text(method.instructions, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText(method.name, method.accountNumber))
                                onNotify("Copied ${method.name} account number.")
                            },
                            modifier = Modifier.testTag("copy_method_${method.id}")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy account number")
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("3. Submit Payment Reference", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (selectedPlan == null || selectedMethod == null) {
                        Text(
                            "Select a subscription plan and payment method above (tap Retry if they haven't loaded yet) to submit your transaction reference.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        OutlinedTextField(
                            value = referenceText,
                            onValueChange = { referenceText = it },
                            label = { Text("Transaction Reference / Receipt ID") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sub_reference_input")
                        )
                        OutlinedTextField(
                            value = phoneText,
                            onValueChange = { phoneText = it },
                            label = { Text("Payer Phone (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sub_phone_input")
                        )
                        OutlinedTextField(
                            value = notesText,
                            onValueChange = { notesText = it },
                            label = { Text("Notes (optional)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val canSubmit = !isSubmitting && referenceText.isNotBlank()
                        Button(
                            onClick = {
                                onSubmitPayment(selectedPlan, selectedMethod, referenceText, phoneText, notesText) {
                                    referenceText = ""
                                    notesText = ""
                                }
                            },
                            enabled = canSubmit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sub_submit_button")
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isSubmitting) "Submitting..." else "Submit Payment for Verification")
                        }
                        if (!isSubmitting && referenceText.isBlank()) {
                            Text(
                                "Enter your transaction reference above to enable submission.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentStatusCard(subscription: UserSubscription?, dateFmt: SimpleDateFormat) {
    val active = subscription?.isActiveNow() == true
    val dueSoon = subscription?.isRenewalDueSoon() == true
    val expired = subscription?.isExpired() == true
    val containerColor = when {
        expired -> MaterialTheme.colorScheme.errorContainer
        dueSoon -> MaterialTheme.colorScheme.tertiaryContainer
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sub_status_card"),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    when {
                        expired -> "Expired: ${subscription.planName}"
                        active && dueSoon -> "Renew Soon: ${subscription.planName}"
                        active -> "Active: ${subscription.planName}"
                        else -> "No Active Subscription"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val subtitle = when {
                    expired -> subscription.renewalAlertMessage()
                    !active -> "Submit a manual payment reference below to activate or renew."
                    subscription.isLifetime -> "Lifetime access — never expires."
                    dueSoon -> subscription.renewalAlertMessage()
                    else -> "Valid until ${subscription.expiresAtMs?.let { dateFmt.format(Date(it)) } ?: "-"} (${subscription.daysRemaining()} days left)"
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            if (active && !dueSoon) {
                Icon(Icons.Default.Verified, contentDescription = "Active subscription", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun HistoryTab(
    submissions: List<PaymentSubmissionRecord>,
    gifts: List<GiftRecord>,
    dateFmt: SimpleDateFormat
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Payment Submissions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        if (submissions.isEmpty()) {
            item {
                Text("No payment submissions yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(submissions, key = { it.id }) { sub ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${sub.planName} · ${String.format(Locale.US, "%.0f %s", sub.amountEtb, sub.currency)}", fontWeight = FontWeight.SemiBold)
                            StatusPill(sub.status)
                        }
                        Text("${sub.methodName} • Ref: ${sub.transactionReference}", style = MaterialTheme.typography.bodySmall)
                        if (sub.createdAtMs > 0L) {
                            Text("Submitted ${dateFmt.format(Date(sub.createdAtMs))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (sub.adminNote.isNotBlank()) {
                            Text("Admin note: ${sub.adminNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        if (gifts.isNotEmpty()) {
            item {
                Spacer(Modifier.size(8.dp))
                Text("Gifts Sent (Separate from Subscriptions)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(gifts, key = { it.id }) { gift ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${String.format(Locale.US, "%.0f %s", gift.amountEtb, gift.currency)}", fontWeight = FontWeight.SemiBold)
                            StatusPill(gift.status)
                        }
                        Text("${gift.methodName} • Ref: ${gift.transactionReference}", style = MaterialTheme.typography.bodySmall)
                        if (gift.message.isNotBlank()) {
                            Text(gift.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GiftTab(
    defaultSender: String,
    paymentMethods: List<PaymentMethodInfo>,
    isSubmitting: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onSubmitGift: (String, PaymentMethodInfo, Double, String, String, () -> Unit) -> Unit
) {
    var sender by remember(defaultSender) { mutableStateOf(defaultSender) }
    var selectedMethodId by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var referenceText by remember { mutableStateOf("") }
    var messageText by remember { mutableStateOf("") }
    val selectedMethod = paymentMethods.firstOrNull { it.id == selectedMethodId } ?: paymentMethods.firstOrNull()
    val amountVal = amountText.trim().toDoubleOrNull() ?: 0.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(32.dp))
                    Column {
                        Text("Optional Support Gift", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Gifts help support ongoing development and are completely separate from subscription plans.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        OutlinedButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = sender,
                onValueChange = { sender = it },
                label = { Text("Your Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (isLoading && paymentMethods.isEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Loading payment methods...", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else if (paymentMethods.isEmpty()) {
            item {
                OutlinedButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Load Payment Methods")
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    paymentMethods.forEach { method ->
                        FilterChip(
                            selected = selectedMethod?.id == method.id,
                            onClick = { selectedMethodId = method.id },
                            label = { Text(method.name) }
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Gift Amount (ETB)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gift_amount_input")
            )
        }

        item {
            OutlinedTextField(
                value = referenceText,
                onValueChange = { referenceText = it },
                label = { Text("Transaction Reference") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gift_reference_input")
            )
        }

        item {
            OutlinedTextField(
                value = messageText,
                onValueChange = { messageText = it },
                label = { Text("Message (optional)") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            val canSubmitGift = !isSubmitting && selectedMethod != null && amountVal > 0.0 && referenceText.isNotBlank()
            Button(
                onClick = {
                    val m = selectedMethod ?: return@Button
                    onSubmitGift(sender, m, amountVal, referenceText, messageText) {
                        amountText = ""
                        referenceText = ""
                        messageText = ""
                    }
                },
                enabled = canSubmitGift,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gift_submit_button")
            ) {
                Text(if (isSubmitting) "Sending..." else "Record Gift")
            }
            if (!isSubmitting && !canSubmitGift) {
                val hint = when {
                    selectedMethod == null -> "Load and select a payment method above first."
                    amountVal <= 0.0 -> "Enter a gift amount greater than 0."
                    else -> "Enter your transaction reference above to submit."
                }
                Text(
                    hint,
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusPill(status: String) {
    val bg = when (status) {
        "APPROVED", "RECEIVED", "THANKED" -> MaterialTheme.colorScheme.primaryContainer
        "REJECTED", "NOT_FOUND" -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    Surface(color = bg, shape = MaterialTheme.shapes.small) {
        Text(
            status,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
