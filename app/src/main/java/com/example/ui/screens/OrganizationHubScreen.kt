package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.core.subscription.BillingScope
import com.example.core.subscription.PaymentSubmissionRecord
import com.example.core.subscription.UserSubscription
import com.example.data.local.BranchEntity
import com.example.data.local.BranchInventoryEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.ConsolidatedBusinessSummary
import com.example.data.local.DepartmentEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ShopTypeEntity
import com.example.data.local.StockTransferEntity
import com.example.data.local.StockTransferItemEntity
import com.example.data.local.TransferDraftLine
import com.example.data.local.TransferStatus
import com.example.ui.components.BusinessAvatar
import com.example.ui.components.businessAccentColor
import java.util.Locale

private enum class OrgHubTab(val title: String) {
    BUSINESSES("Businesses"),
    BRANCHES("Branches"),
    BORROW_REQUESTS("Borrow Requests")
}

private fun fmtMoney(cents: Long, currency: String): String =
    String.format(Locale.US, "%s %.2f", currency.ifBlank { "ETB" }, cents / 100.0)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OrganizationHubScreen(
    currency: String,
    activeBusinessId: String,
    activeBranchKey: String = "",
    isOwner: Boolean = true,
    businesses: List<BusinessEntity>,
    branches: List<BranchEntity>,
    departments: List<DepartmentEntity>,
    products: List<ProductEntity>,
    branchInventory: List<BranchInventoryEntity>,
    transfers: List<StockTransferEntity>,
    transferItems: List<StockTransferItemEntity>,
    summary: ConsolidatedBusinessSummary?,
    allowMultiBusiness: Boolean = true,
    allowMultiBranch: Boolean = true,
    shopTypes: List<ShopTypeEntity> = emptyList(),
    scopedSubscriptions: Map<String, UserSubscription> = emptyMap(),
    availablePaidSlots: List<BillingScope> = emptyList(),
    pendingBusinessPayments: List<PaymentSubmissionRecord> = emptyList(),
    onRequireSubscriptionForNewBusiness: (desiredName: String) -> Unit = {},
    onOpenSubscription: () -> Unit = {},
    onCreateBusiness: (name: String, shopType: String, currency: String, paidSlotScopeKey: String?) -> Unit,
    onSwitchBusiness: (String) -> Unit,
    onSwitchBranch: (String) -> Unit = {},
    onSetBranchStock: (branchKey: String, product: ProductEntity, qtyMilli: Long) -> Unit,
    onCreateTransfer: (fromBranch: BranchEntity, toBranch: BranchEntity, items: List<TransferDraftLine>, notes: String) -> Unit,
    onRequestBorrow: (fromBranch: BranchEntity, toBranch: BranchEntity, items: List<TransferDraftLine>, notes: String) -> Unit = onCreateTransfer,
    onApproveBorrow: (Long) -> Unit = {},
    onDispatchTransfer: (Long) -> Unit,
    onReceiveTransfer: (Long, Map<Long, Long>) -> Unit,
    onRejectTransfer: (Long, String) -> Unit,
    onBack: () -> Unit
) {
    val tabs = remember(allowMultiBusiness, allowMultiBranch) {
        buildList {
            if (allowMultiBusiness) add(OrgHubTab.BUSINESSES)
            if (allowMultiBranch) {
                add(OrgHubTab.BRANCHES)
                add(OrgHubTab.BORROW_REQUESTS)
            }
        }
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    LaunchedEffect(tabs.size) {
        if (selectedTab >= tabs.size) selectedTab = 0
    }
    val safeSelectedTab = selectedTab.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val activeTab = tabs.getOrNull(safeSelectedTab)
    val screenTitle = when {
        allowMultiBusiness && allowMultiBranch -> "Businesses & Branches"
        allowMultiBusiness -> "My Businesses"
        allowMultiBranch -> "Branches & Borrow Requests"
        else -> "Organization"
    }

    var showNewBusinessDialog by remember { mutableStateOf(false) }
    var showSubscriptionGateDialog by remember { mutableStateOf(false) }
    var selectedPaidSlotKey by remember { mutableStateOf<String?>(null) }
    var showBranchStockDialog by remember { mutableStateOf(false) }
    var showNewTransferDialog by remember { mutableStateOf(false) }
    var receiveTarget by remember { mutableStateOf<StockTransferEntity?>(null) }
    var rejectTarget by remember { mutableStateOf<StockTransferEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(screenTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("org_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            when (activeTab) {
                OrgHubTab.BUSINESSES -> if (allowMultiBusiness && isOwner) {
                    val hasSlot = businesses.isEmpty() || availablePaidSlots.isNotEmpty()
                    FloatingActionButton(
                        onClick = {
                            if (hasSlot) {
                                selectedPaidSlotKey = availablePaidSlots.firstOrNull()?.scopeKey
                                showNewBusinessDialog = true
                            } else {
                                showSubscriptionGateDialog = true
                            }
                        },
                        modifier = Modifier.testTag("org_new_business_fab")
                    ) {
                        Icon(
                            if (hasSlot) Icons.Default.Add else Icons.Default.Lock,
                            contentDescription = "Add business account"
                        )
                    }
                }
                OrgHubTab.BRANCHES -> if (allowMultiBranch && branches.isNotEmpty() && products.isNotEmpty()) {
                    FloatingActionButton(
                        onClick = { showBranchStockDialog = true },
                        modifier = Modifier.testTag("org_set_branch_stock_fab")
                    ) {
                        Icon(Icons.Default.Inventory2, contentDescription = "Set branch stock")
                    }
                }
                OrgHubTab.BORROW_REQUESTS -> if (allowMultiBranch && branches.size >= 2 && products.isNotEmpty()) {
                    FloatingActionButton(
                        onClick = { showNewTransferDialog = true },
                        modifier = Modifier.testTag("org_new_borrow_fab")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Request stock borrow")
                    }
                }
                null -> Unit
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (tabs.size > 1) {
                PrimaryTabRow(selectedTabIndex = safeSelectedTab) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = safeSelectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(tab.title, maxLines = 1) },
                            modifier = Modifier.testTag("org_tab_${tab.title.lowercase()}")
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                summary?.let { s ->
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${s.businessName} — Consolidated Totals",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OrgMetricTile("Revenue", fmtMoney(s.totalRevenueCents, currency), Modifier.weight(1f))
                                    OrgMetricTile("Expenses", fmtMoney(s.totalExpensesCents, currency), Modifier.weight(1f))
                                    OrgMetricTile("Net", fmtMoney(s.totalNetCents, currency), Modifier.weight(1f))
                                }
                                Text(
                                    text = "${s.totalSalesCount} unique completed sale(s) • ${s.totalBranchSkus} branch stock record(s) (no double counting)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!allowMultiBusiness && !allowMultiBranch) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "Your shop is set up as a single business with a single branch to keep things simple. To manage multiple businesses or branches, turn them on in Settings → Profile.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                when (activeTab) {
                    OrgHubTab.BUSINESSES -> {
                        if (isOwner && availablePaidSlots.isNotEmpty()) {
                            items(availablePaidSlots, key = { "slot_${it.scopeKey}" }) { slot ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().testTag("org_paid_slot_${slot.scopeKey}"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "Paid Slot Ready!",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            Text(
                                                text = "Approved for \"${slot.label}\". Create your new independent business account.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                selectedPaidSlotKey = slot.scopeKey
                                                showNewBusinessDialog = true
                                            },
                                            modifier = Modifier.testTag("org_create_from_slot_btn")
                                        ) {
                                            Text("Create")
                                        }
                                    }
                                }
                            }
                        } else if (isOwner && pendingBusinessPayments.isNotEmpty()) {
                            item(key = "pending_biz_payments_card") {
                                val firstPending = pendingBusinessPayments.first()
                                Card(
                                    modifier = Modifier.fillMaxWidth().testTag("org_pending_payment_card"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text(
                                                    text = "Approval Pending",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Payment submitted for ${firstPending.scopeLabel.ifBlank { "new business" }}. Once admin approves, you can create it here.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                        TextButton(onClick = onOpenSubscription) {
                                            Text("View")
                                        }
                                    }
                                }
                            }
                        } else if (isOwner && businesses.isNotEmpty()) {
                            item(key = "add_business_subscription_info") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = "Extra business accounts require a paid, admin-approved subscription first.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(
                                            onClick = { showSubscriptionGateDialog = true },
                                            modifier = Modifier.testTag("org_pay_for_new_business_btn")
                                        ) {
                                            Text("Add")
                                        }
                                    }
                                }
                            }
                        }
                        items(businesses, key = { it.businessId }) { biz ->
                            val isSelected = biz.businessId == activeBusinessId
                            val bizIndex = businesses.indexOf(biz)
                            val isPrimary = bizIndex == 0 || biz.isDefault
                            val scopeKey = BillingScope.makeKey(biz.businessId, "", isPrimary)
                            val isPaid = isPrimary || scopedSubscriptions[scopeKey]?.isActiveNow() == true
                            val accent = businessAccentColor(biz.businessId, MaterialTheme.colorScheme.primary)
                            Card(
                                modifier = Modifier.fillMaxWidth().testTag("org_biz_${biz.businessId}"),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                border = if (isSelected) BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)) else null
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        BusinessAvatar(
                                            businessId = biz.businessId,
                                            name = biz.name,
                                            size = 44.dp,
                                            isActive = isSelected,
                                            showActiveBadge = true
                                        )
                                        Column {
                                            Text(biz.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${biz.shopType} • ${biz.currency}" +
                                                    (if (isSelected) " • Active" else "") +
                                                    (if (!isPaid) " • Unpaid" else ""),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (!isPaid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = accent)
                                    } else {
                                        OutlinedButton(onClick = { onSwitchBusiness(biz.businessId) }) {
                                            Text("Switch")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OrgHubTab.BRANCHES -> {
                        val rows = summary?.branches.orEmpty()
                        if (rows.isEmpty()) {
                            item {
                                Text(
                                    "No branches configured yet. Create branches under Employees & Roles to track branch stock and transfers.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(rows, key = { it.branchKey }) { row ->
                                val isRealBranch = branches.any { it.branchKey == row.branchKey }
                                val isActiveBranch = row.branchKey == activeBranchKey ||
                                    (activeBranchKey.isBlank() && isRealBranch && branches.firstOrNull()?.branchKey == row.branchKey)
                                Card(
                                    modifier = Modifier.fillMaxWidth().testTag("org_branch_${row.branchKey}"),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isActiveBranch) MaterialTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                Text(row.branchName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            }
                                            if (isRealBranch) {
                                                if (isActiveBranch) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = "Active branch", tint = MaterialTheme.colorScheme.primary)
                                                } else {
                                                    OutlinedButton(
                                                        onClick = { onSwitchBranch(row.branchKey) },
                                                        modifier = Modifier.testTag("switch_branch_${row.branchKey}")
                                                    ) {
                                                        Text("Switch")
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            "Sales: ${row.salesCount} (${fmtMoney(row.revenueCents, currency)}) • Expenses: ${fmtMoney(row.expensesCents, currency)} • Net: ${fmtMoney(row.netCents, currency)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "Branch SKUs: ${row.skuCount} • Stock: ${row.totalStockMilli / 1000.0} • Low stock: ${row.lowStockCount}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        if (branchInventory.isNotEmpty()) {
                            item {
                                Text("Branch Stock Balances", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            items(branchInventory, key = { it.id }) { bi ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(bi.productNameSnapshot, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Text("Branch: ${bi.branchKey}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            "${bi.stockQtyMilli / 1000.0}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (bi.stockQtyMilli <= bi.lowStockThresholdMilli) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OrgHubTab.BORROW_REQUESTS -> {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "Same-business branch borrowing only. Each branch keeps its own data — stock only moves after the owner approves the request.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        if (branches.size < 2) {
                            item {
                                Text(
                                    "Add at least 2 branches under Employees & Roles to apply for stock borrowing.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (products.isNotEmpty()) {
                            item {
                                Button(
                                    onClick = { showNewTransferDialog = true },
                                    modifier = Modifier.fillMaxWidth().testTag("apply_borrow_btn")
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Apply to Borrow Stock")
                                }
                            }
                        }
                        items(transfers, key = { it.id }) { tr ->
                            val lines = transferItems.filter { it.transferId == tr.id }
                            val statusLabel = when (tr.status) {
                                TransferStatus.REQUESTED -> "Pending Owner Approval"
                                TransferStatus.RECEIVED -> "Approved & Transferred"
                                TransferStatus.REJECTED -> "Rejected"
                                TransferStatus.DRAFT -> "Draft"
                                else -> tr.status
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth().testTag("org_transfer_${tr.id}"),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (tr.status == TransferStatus.REQUESTED) {
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                                    } else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Text(tr.transferCode, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        }
                                        Text(
                                            statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (tr.status == TransferStatus.REJECTED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        "${tr.toBranchName} borrows from ${tr.fromBranchName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    lines.forEach { ln ->
                                        Text(
                                            "• ${ln.productNameSnapshot}: ${ln.requestedQtyMilli / 1000.0} ${ln.unitId}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (tr.notes.isNotBlank()) {
                                        Text("Note: ${tr.notes}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (tr.rejectionReason.isNotBlank()) {
                                        Text("Rejected: ${tr.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (tr.status == TransferStatus.REQUESTED && isOwner) {
                                            Button(
                                                onClick = { onApproveBorrow(tr.id) },
                                                modifier = Modifier.testTag("approve_borrow_${tr.id}")
                                            ) { Text("Approve & Transfer") }
                                            OutlinedButton(onClick = { rejectTarget = tr }) { Text("Reject") }
                                        }
                                        if (tr.status == TransferStatus.DRAFT) {
                                            Button(onClick = { onDispatchTransfer(tr.id) }) { Text("Dispatch") }
                                            OutlinedButton(onClick = { rejectTarget = tr }) { Text("Reject") }
                                        }
                                        if (tr.status == TransferStatus.DISPATCHED || tr.status == TransferStatus.PARTIALLY_RECEIVED) {
                                            Button(onClick = { receiveTarget = tr }) { Text("Receive") }
                                            OutlinedButton(onClick = { rejectTarget = tr }) { Text("Reject") }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    null -> Unit
                }
            }
        }
    }

    if (showSubscriptionGateDialog && allowMultiBusiness) {
        var desiredName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSubscriptionGateDialog = false },
            icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Subscription Required") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "To create another independent business account, subscribe for that account first. Once the admin approves your payment, you can create and switch into it immediately.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = desiredName,
                        onValueChange = { desiredName = it },
                        label = { Text("New business name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("org_gate_business_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubscriptionGateDialog = false
                        onRequireSubscriptionForNewBusiness(desiredName.trim())
                    },
                    modifier = Modifier.testTag("org_go_to_subscription_btn")
                ) { Text("Go to Subscription") }
            },
            dismissButton = {
                TextButton(onClick = { showSubscriptionGateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showNewBusinessDialog && allowMultiBusiness) {
        val availableTypes = remember(shopTypes) {
            if (shopTypes.isNotEmpty()) shopTypes.map { it.name } else MeasurementUnitsCatalog.defaultShopTypes
        }
        val activeSlot = availablePaidSlots.firstOrNull { it.scopeKey == selectedPaidSlotKey } ?: availablePaidSlots.firstOrNull()
        var name by remember(activeSlot?.scopeKey) {
            val suggested = activeSlot?.label?.takeIf { !it.startsWith("New Business #") && it != "Paid Business Account" }.orEmpty()
            mutableStateOf(suggested)
        }
        var shopType by remember(availableTypes) { mutableStateOf(availableTypes.firstOrNull() ?: "General Store") }
        var curr by remember { mutableStateOf(currency.ifBlank { "ETB" }) }
        AlertDialog(
            onDismissRequest = { showNewBusinessDialog = false },
            title = { Text("Create Business") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeSlot != null) {
                        Text(
                            text = "Using approved paid slot: ${activeSlot.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Business type", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableTypes.forEach { t ->
                            FilterChip(
                                selected = shopType == t,
                                onClick = { shopType = t },
                                label = { Text(t) }
                            )
                        }
                    }
                    OutlinedTextField(value = curr, onValueChange = { curr = it.uppercase().take(5) }, label = { Text("Currency") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateBusiness(name, shopType, curr, activeSlot?.scopeKey)
                        showNewBusinessDialog = false
                    },
                    enabled = name.trim().length >= 2
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewBusinessDialog = false }) { Text("Cancel") } }
        )
    }

    if (showBranchStockDialog && branches.isNotEmpty() && products.isNotEmpty()) {
        var branchIdx by remember { mutableIntStateOf(0) }
        var prodIdx by remember { mutableIntStateOf(0) }
        var qtyText by remember { mutableStateOf("10") }
        var branchMenu by remember { mutableStateOf(false) }
        var prodMenu by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showBranchStockDialog = false },
            title = { Text("Set Branch Stock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(expanded = branchMenu, onExpandedChange = { branchMenu = it }) {
                        OutlinedTextField(
                            value = branches[branchIdx].name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Branch") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = branchMenu) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = branchMenu, onDismissRequest = { branchMenu = false }) {
                            branches.forEachIndexed { idx, b ->
                                DropdownMenuItem(text = { Text(b.name) }, onClick = { branchIdx = idx; branchMenu = false })
                            }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = prodMenu, onExpandedChange = { prodMenu = it }) {
                        OutlinedTextField(
                            value = products[prodIdx].name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Product") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = prodMenu) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = prodMenu, onDismissRequest = { prodMenu = false }) {
                            products.forEachIndexed { idx, p ->
                                DropdownMenuItem(text = { Text(p.name) }, onClick = { prodIdx = idx; prodMenu = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val qty = ((qtyText.toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
                    onSetBranchStock(branches[branchIdx].branchKey, products[prodIdx], qty.coerceAtLeast(0L))
                    showBranchStockDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showBranchStockDialog = false }) { Text("Cancel") } }
        )
    }

    if (showNewTransferDialog && branches.size >= 2 && products.isNotEmpty()) {
        val defaultBorrowIdx = branches.indexOfFirst { it.branchKey == activeBranchKey }.takeIf { it >= 0 } ?: 1
        var fromIdx by remember { mutableIntStateOf(if (defaultBorrowIdx == 0) 1 else 0) }
        var toIdx by remember { mutableIntStateOf(defaultBorrowIdx) }
        var prodIdx by remember { mutableIntStateOf(0) }
        var qtyText by remember { mutableStateOf("1") }
        var notes by remember { mutableStateOf("") }
        var fromMenu by remember { mutableStateOf(false) }
        var toMenu by remember { mutableStateOf(false) }
        var prodMenu by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showNewTransferDialog = false },
            title = { Text("Apply to Borrow Stock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Request stock from another branch in this business. The owner must approve before stock moves.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExposedDropdownMenuBox(expanded = fromMenu, onExpandedChange = { fromMenu = it }) {
                        OutlinedTextField(
                            value = branches[fromIdx].name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Borrow from (lending branch)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fromMenu) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = fromMenu, onDismissRequest = { fromMenu = false }) {
                            branches.forEachIndexed { idx, b ->
                                DropdownMenuItem(text = { Text(b.name) }, onClick = { fromIdx = idx; fromMenu = false })
                            }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = toMenu, onExpandedChange = { toMenu = it }) {
                        OutlinedTextField(
                            value = branches[toIdx].name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Deliver to (borrowing branch)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = toMenu) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = toMenu, onDismissRequest = { toMenu = false }) {
                            branches.forEachIndexed { idx, b ->
                                DropdownMenuItem(text = { Text(b.name) }, onClick = { toIdx = idx; toMenu = false })
                            }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = prodMenu, onExpandedChange = { prodMenu = it }) {
                        OutlinedTextField(
                            value = products[prodIdx].name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Product") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = prodMenu) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = prodMenu, onDismissRequest = { prodMenu = false }) {
                            products.forEachIndexed { idx, p ->
                                DropdownMenuItem(text = { Text(p.name) }, onClick = { prodIdx = idx; prodMenu = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Quantity needed") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Reason / notes (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = fromIdx != toIdx && (qtyText.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        val p = products[prodIdx]
                        val qtyMilli = ((qtyText.toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
                        if (qtyMilli > 0L) {
                            onRequestBorrow(
                                branches[fromIdx],
                                branches[toIdx],
                                listOf(TransferDraftLine(p.id, p.name, qtyMilli, p.unit, p.costPriceCents)),
                                notes
                            )
                        }
                        showNewTransferDialog = false
                    },
                    modifier = Modifier.testTag("submit_borrow_request_btn")
                ) { Text("Submit Request") }
            },
            dismissButton = { TextButton(onClick = { showNewTransferDialog = false }) { Text("Cancel") } }
        )
    }

    receiveTarget?.let { tr ->
        val items = transferItems.filter { it.transferId == tr.id }
        val inputs = remember(tr.id) {
            items.associate { it.id to mutableStateOf(((it.dispatchedQtyMilli - it.receivedQtyMilli) / 1000.0).toString()) }
        }
        AlertDialog(
            onDismissRequest = { receiveTarget = null },
            title = { Text("Receive ${tr.transferCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEach { item ->
                        val rem = (item.dispatchedQtyMilli - item.receivedQtyMilli) / 1000.0
                        if (rem > 0.0) {
                            OutlinedTextField(
                                value = inputs[item.id]?.value.orEmpty(),
                                onValueChange = { inputs[item.id]?.value = it },
                                label = { Text("${item.productNameSnapshot} (rem $rem)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val map = inputs.mapValues { (_, st) -> ((st.value.toDoubleOrNull() ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L) }
                    onReceiveTransfer(tr.id, map)
                    receiveTarget = null
                }) { Text("Confirm Receive") }
            },
            dismissButton = { TextButton(onClick = { receiveTarget = null }) { Text("Cancel") } }
        )
    }

    rejectTarget?.let { tr ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject ${tr.transferCode}") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (required)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRejectTransfer(tr.id, reason)
                        rejectTarget = null
                    },
                    enabled = reason.isNotBlank()
                ) { Text("Reject Transfer") }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun OrgMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
