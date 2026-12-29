package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.subscription.BillingScope
import com.example.core.subscription.GiftRecord
import com.example.core.subscription.PaymentMethodInfo
import com.example.core.subscription.PaymentSubmissionRecord
import com.example.core.subscription.SubscriptionPlan
import com.example.core.subscription.UserNotificationRecord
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
    notifications: List<UserNotificationRecord> = emptyList(),
    loadError: String? = null,
    isSubmitting: Boolean,
    onSubmitPayment: (
        plan: SubscriptionPlan,
        method: PaymentMethodInfo,
        payerPhone: String,
        payerAccountName: String,
        reference: String,
        notes: String,
        onResult: (Boolean) -> Unit
    ) -> Unit,
    onMarkNotificationRead: (String) -> Unit = {},
    onSubmitGift: (senderName: String, method: PaymentMethodInfo, amountEtb: Double, reference: String, message: String) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit,
    isCloudEmployee: Boolean = false,
    employeeEmail: String = "",
    billingScopes: List<BillingScope> = emptyList(),
    scopedSubscriptions: Map<String, UserSubscription> = emptyMap(),
    initialScopeKey: String = BillingScope.PRIMARY_SCOPE_KEY,
    onSubmitPaymentForScope: ((
        scope: BillingScope,
        plan: SubscriptionPlan,
        method: PaymentMethodInfo,
        payerPhone: String,
        payerAccountName: String,
        reference: String,
        notes: String,
        onResult: (Boolean) -> Unit
    ) -> Unit)? = null
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val unreadCount = remember(notifications) { notifications.count { !it.read } }
    val tabs = listOf("Plans & Pay", if (unreadCount > 0) "History ($unreadCount)" else "History", "Gift")
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isCloudEmployee) "Account Access" else "Subscription & Support") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("sub_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (isCloudEmployee) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("employee_free_access_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Free employee access",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Free Employee Access",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "You are signed into ${shopName.ifBlank { "your owner's shop" }} as a staff member. Your access is already paid and covered by the business owner.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (employeeEmail.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Registered email: $employeeEmail",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                        Text(
                            text = "No separate subscription or payment is needed as long as you sign in with this owner-approved email. What you can view or do is controlled by the owner's permissions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
            return@Scaffold
        }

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
                    defaultOwnerName = ownerName,
                    subscription = subscription,
                    billingScopes = billingScopes,
                    scopedSubscriptions = scopedSubscriptions,
                    initialScopeKey = initialScopeKey,
                    plans = plans,
                    paymentMethods = paymentMethods,
                    loadError = loadError,
                    isSubmitting = isSubmitting,
                    dateFmt = dateFmt,
                    onSubmitPayment = { scope, plan, method, phone, acctName, ref, notes, cb ->
                        if (onSubmitPaymentForScope != null && scope != null) {
                            onSubmitPaymentForScope(scope, plan, method, phone, acctName, ref, notes, cb)
                        } else {
                            onSubmitPayment(plan, method, phone, acctName, ref, notes, cb)
                        }
                    },
                    onSubmittedSuccess = { selectedTab = 1 },
                    onNotify = onNotify
                )
                1 -> HistoryTab(
                    submissions = submissions,
                    gifts = gifts,
                    notifications = notifications,
                    dateFmt = dateFmt,
                    onMarkNotificationRead = onMarkNotificationRead
                )
                2 -> GiftTab(
                    defaultSender = ownerName.ifBlank { shopName },
                    paymentMethods = paymentMethods,
                    isSubmitting = isSubmitting,
                    onSubmitGift = onSubmitGift
                )
            }
        }
    }
}

@Composable
private fun PlansAndPayTab(
    context: Context,
    defaultOwnerName: String,
    subscription: UserSubscription?,
    billingScopes: List<BillingScope>,
    scopedSubscriptions: Map<String, UserSubscription>,
    initialScopeKey: String,
    plans: List<SubscriptionPlan>,
    paymentMethods: List<PaymentMethodInfo>,
    loadError: String?,
    isSubmitting: Boolean,
    dateFmt: SimpleDateFormat,
    onSubmitPayment: (BillingScope?, SubscriptionPlan, PaymentMethodInfo, String, String, String, String, (Boolean) -> Unit) -> Unit,
    onSubmittedSuccess: () -> Unit,
    onNotify: (String) -> Unit
) {
    var currentStep by rememberSaveable { mutableIntStateOf(1) }
    var selectedScopeKey by rememberSaveable(initialScopeKey) { mutableStateOf(initialScopeKey) }
    var selectedPlanId by rememberSaveable { mutableStateOf("") }
    var selectedMethodId by rememberSaveable { mutableStateOf("") }
    var payerAccountNameText by rememberSaveable { mutableStateOf(defaultOwnerName) }
    var referenceText by rememberSaveable { mutableStateOf("") }
    var phoneText by rememberSaveable { mutableStateOf("") }
    var notesText by rememberSaveable { mutableStateOf("") }

    val activeScope = remember(billingScopes, selectedScopeKey) {
        billingScopes.firstOrNull { it.scopeKey == selectedScopeKey } ?: billingScopes.firstOrNull()
    }
    val effectiveSubscription = remember(activeScope, scopedSubscriptions, subscription) {
        when {
            activeScope == null || activeScope.isPrimary -> scopedSubscriptions[BillingScope.PRIMARY_SCOPE_KEY] ?: subscription
            else -> scopedSubscriptions[activeScope.scopeKey]
        }
    }

    LaunchedEffect(defaultOwnerName) {
        if (payerAccountNameText.isBlank() && defaultOwnerName.isNotBlank()) {
            payerAccountNameText = defaultOwnerName
        }
    }

    val selectedPlan = plans.firstOrNull { it.id == selectedPlanId }
    val selectedMethod = paymentMethods.firstOrNull { it.id == selectedMethodId }
    val effectiveStep = when {
        currentStep >= 3 && selectedPlan != null && selectedMethod != null -> 3
        currentStep >= 2 && selectedPlan != null -> 2
        else -> 1
    }

    BackHandler(enabled = effectiveStep > 1) {
        currentStep = (effectiveStep - 1).coerceAtLeast(1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CurrentStatusCard(subscription = effectiveSubscription, dateFmt = dateFmt)

        PaymentStepProgressBar(
            currentStep = effectiveStep,
            hasPlan = selectedPlan != null,
            hasMethod = selectedMethod != null,
            onStepClick = { step ->
                if (step < effectiveStep ||
                    (step == 2 && selectedPlan != null) ||
                    (step == 3 && selectedPlan != null && selectedMethod != null)
                ) {
                    currentStep = step
                }
            }
        )

        AnimatedContent(
            targetState = effectiveStep,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                val forward = targetState > initialState
                (fadeIn(tween(240)) +
                    slideInHorizontally(tween(260)) { full -> if (forward) full / 3 else -full / 3 } +
                    scaleIn(initialScale = 0.96f, animationSpec = tween(240))) togetherWith
                    (fadeOut(tween(180)) +
                        slideOutHorizontally(tween(220)) { full -> if (forward) -full / 4 else full / 4 })
            },
            label = "subscription_step_transition"
        ) { step ->
            when (step) {
                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (billingScopes.size > 1) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth().testTag("billing_scope_selector_card"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "Choose Business or Branch to Pay",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "Each business and branch has its own plan. Owner-invited employees join free.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    billingScopes.forEach { scope ->
                                        val scopeSub = if (scope.isPrimary) {
                                            scopedSubscriptions[BillingScope.PRIMARY_SCOPE_KEY] ?: subscription
                                        } else {
                                            scopedSubscriptions[scope.scopeKey]
                                        }
                                        val statusLabel = when {
                                            scopeSub?.isActiveNow() == true && scopeSub.isRenewalDueSoon() -> "Due Soon"
                                            scopeSub?.isActiveNow() == true -> "Active"
                                            scopeSub?.isExpired() == true -> "Expired"
                                            else -> "Plan Needed"
                                        }
                                        val selected = activeScope?.scopeKey == scope.scopeKey
                                        Surface(
                                            onClick = { selectedScopeKey = scope.scopeKey },
                                            shape = MaterialTheme.shapes.small,
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                            modifier = Modifier.fillMaxWidth().testTag("billing_scope_${scope.scopeKey}")
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = scope.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = statusLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = when (statusLabel) {
                                                        "Active" -> MaterialTheme.colorScheme.primary
                                                        "Due Soon" -> MaterialTheme.colorScheme.tertiary
                                                        else -> MaterialTheme.colorScheme.error
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                if (activeScope != null && billingScopes.size > 1) "Choose a Plan for ${activeScope.label}" else "Choose a Plan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Select a plan to reveal payment account options.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (plans.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (!loadError.isNullOrBlank()) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                )
                            ) {
                                Text(
                                    loadError ?: "Plans are loading or not yet published by the administrator. Connect to the internet to refresh.",
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (!loadError.isNullOrBlank()) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    } else {
                        items(plans, key = { it.id }) { plan ->
                            val isSelected = selectedPlan?.id == plan.id
                            Card(
                                onClick = {
                                    selectedPlanId = plan.id
                                    currentStep = 2
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sub_plan_${plan.code.ifBlank { plan.id }}"),
                                border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            plan.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            if (plan.isLifetime) "One-time lifetime access" else "${plan.durationDays} days access",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (plan.description.isNotBlank()) {
                                            Text(plan.description, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            String.format(Locale.US, "%.0f %s", plan.priceEtb, plan.currency),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = if (isSelected) "Selected" else "Continue with plan",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    selectedPlan?.let { plan ->
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Selected Plan",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            "${plan.name} · ${String.format(Locale.US, "%.0f %s", plan.priceEtb, plan.currency)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    TextButton(
                                        onClick = { currentStep = 1 },
                                        modifier = Modifier.testTag("sub_change_plan_button")
                                    ) {
                                        Text("Change")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Choose Payment Method",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Transfer manually (no screenshot needed), then tap the method to continue.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (paymentMethods.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (!loadError.isNullOrBlank()) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                )
                            ) {
                                Text(
                                    loadError ?: "Payment accounts are managed in the Admin Portal and will appear here when online.",
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (!loadError.isNullOrBlank()) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    } else {
                        items(paymentMethods, key = { it.id }) { method ->
                            val isSelected = selectedMethod?.id == method.id
                            Card(
                                onClick = {
                                    selectedMethodId = method.id
                                    currentStep = 3
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sub_method_${method.id}"),
                                border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                )
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 6.dp, top = 14.dp, bottom = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                method.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "Account: ${method.accountNumber}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                "Name: ${method.accountHolder}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (method.instructions.isNotBlank()) {
                                                Text(method.instructions, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                selectedMethodId = method.id
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText(method.name, method.accountNumber))
                                                onNotify("Copied ${method.name} account. Pay now, then tap Continue to Submit.")
                                            },
                                            modifier = Modifier.testTag("copy_method_${method.id}")
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy account number")
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (isSelected) "Selected — tap to submit payment proof" else "I paid with ${method.name} — Continue to Submit",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Continue to Submit",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        selectedMethod?.let { chosen ->
                            item {
                                Button(
                                    onClick = { currentStep = 3 },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sub_step2_continue_button")
                                ) {
                                    Text("I Paid (${chosen.name}) — Continue to Submit")
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = { currentStep = 1 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sub_step2_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Back to Plans")
                        }
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (selectedPlan != null && selectedMethod != null) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "${selectedPlan.name} · ${String.format(Locale.US, "%.0f %s", selectedPlan.priceEtb, selectedPlan.currency)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "${selectedMethod.name} (${selectedMethod.accountNumber})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText(selectedMethod.name, selectedMethod.accountNumber))
                                            onNotify("Copied ${selectedMethod.name} account number.")
                                        },
                                        modifier = Modifier.testTag("copy_method_step3")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy account number")
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        "Confirm Your Payment Details",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    OutlinedTextField(
                                        value = payerAccountNameText,
                                        onValueChange = { payerAccountNameText = it },
                                        label = { Text("Sender Account Owner Name *") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sub_payer_name_input")
                                    )
                                    OutlinedTextField(
                                        value = phoneText,
                                        onValueChange = { phoneText = it },
                                        label = { Text("Sender Account / Phone Number *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sub_phone_input")
                                    )
                                    OutlinedTextField(
                                        value = referenceText,
                                        onValueChange = { referenceText = it },
                                        label = { Text("Transaction Reference / Receipt ID (optional)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sub_reference_input")
                                    )
                                    OutlinedTextField(
                                        value = notesText,
                                        onValueChange = { notesText = it },
                                        label = { Text("Notes (optional)") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (payerAccountNameText.isBlank() || phoneText.isBlank()) {
                                        Text(
                                            "Enter both the sender account owner name and account/phone number to enable submit.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            onSubmitPayment(
                                                activeScope,
                                                selectedPlan,
                                                selectedMethod,
                                                phoneText,
                                                payerAccountNameText,
                                                referenceText,
                                                notesText
                                            ) { ok ->
                                                if (ok) {
                                                    referenceText = ""
                                                    notesText = ""
                                                    selectedPlanId = ""
                                                    selectedMethodId = ""
                                                    currentStep = 1
                                                    onSubmittedSuccess()
                                                }
                                            }
                                        },
                                        enabled = !isSubmitting &&
                                            payerAccountNameText.isNotBlank() &&
                                            phoneText.isNotBlank(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sub_submit_button")
                                    ) {
                                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (isSubmitting) "Submitting..." else "Submit Payment for Verification")
                                    }
                                    OutlinedButton(
                                        onClick = { currentStep = 2 },
                                        enabled = !isSubmitting,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sub_step3_back_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Change Payment Method")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentStepProgressBar(
    currentStep: Int,
    hasPlan: Boolean,
    hasMethod: Boolean,
    onStepClick: (Int) -> Unit
) {
    val steps = listOf(1 to "Plan", 2 to "Pay", 3 to "Submit")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEach { (stepNum, label) ->
            val completed = stepNum < currentStep
            val active = stepNum == currentStep
            val unlocked = stepNum == 1 || (stepNum == 2 && hasPlan) || (stepNum == 3 && hasPlan && hasMethod)
            val bg = when {
                active -> MaterialTheme.colorScheme.primaryContainer
                completed -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            val dotBg = when {
                active || completed -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            Surface(
                color = bg,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = unlocked) { onStepClick(stepNum) }
                    .testTag("sub_step_indicator_$stepNum")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(dotBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (completed) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        } else {
                            Text(
                                text = stepNum.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
    val suspended = subscription?.isSuspended() == true
    val containerColor = when {
        suspended || expired -> MaterialTheme.colorScheme.errorContainer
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
                        suspended -> "Suspended: ${subscription.planName.ifBlank { "Subscription" }}"
                        expired -> "Expired: ${subscription.planName}"
                        active && dueSoon -> "Renew Soon: ${subscription.planName}"
                        active -> "Active: ${subscription.planName}"
                        else -> "No Active Subscription"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val subtitle = when {
                    suspended || expired -> subscription.renewalAlertMessage()
                    !active -> "Choose a plan below to submit payment for verification."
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
    notifications: List<UserNotificationRecord>,
    dateFmt: SimpleDateFormat,
    onMarkNotificationRead: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (notifications.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Updates & Notifications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            items(notifications, key = { it.id }) { notif ->
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("sub_notification_${notif.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (notif.read) {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(notif.message, style = MaterialTheme.typography.bodySmall)
                            if (notif.createdAtMs > 0L) {
                                Text(
                                    dateFmt.format(Date(notif.createdAtMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!notif.read) {
                            TextButton(onClick = { onMarkNotificationRead(notif.id) }) {
                                Text("Mark read")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.size(4.dp)) }
        }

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
                        val detailParts = buildList {
                            add(sub.methodName)
                            if (sub.payerAccountName.isNotBlank()) add("From: ${sub.payerAccountName}")
                            if (sub.payerPhone.isNotBlank()) add(sub.payerPhone)
                            if (sub.transactionReference.isNotBlank()) add("Ref: ${sub.transactionReference}")
                        }
                        Text(detailParts.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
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
    onSubmitGift: (String, PaymentMethodInfo, Double, String, String) -> Unit
) {
    var sender by remember(defaultSender) { mutableStateOf(defaultSender) }
    var selectedMethodId by remember(paymentMethods) { mutableStateOf(paymentMethods.firstOrNull()?.id.orEmpty()) }
    var amountText by remember { mutableStateOf("") }
    var referenceText by remember { mutableStateOf("") }
    var messageText by remember { mutableStateOf("") }
    val selectedMethod = paymentMethods.firstOrNull { it.id == selectedMethodId } ?: paymentMethods.firstOrNull()
    val amountVal = amountText.trim().toDoubleOrNull() ?: 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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

        item {
            OutlinedTextField(
                value = sender,
                onValueChange = { sender = it },
                label = { Text("Your Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (paymentMethods.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Button(
                onClick = {
                    val m = selectedMethod ?: return@Button
                    onSubmitGift(sender, m, amountVal, referenceText, messageText)
                    amountText = ""
                    referenceText = ""
                    messageText = ""
                },
                enabled = !isSubmitting && selectedMethod != null && amountVal > 0.0 && referenceText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gift_submit_button")
            ) {
                Text(if (isSubmitting) "Sending..." else "Record Gift")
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
