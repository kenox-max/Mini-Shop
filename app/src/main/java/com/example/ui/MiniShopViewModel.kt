package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.ProductTranslationService
import com.example.core.ai.TranslatedProductNames
import com.example.core.backup.BackupInspection
import com.example.core.backup.BackupService
import com.example.core.export.ReceiptAndReportExporter
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalePreferences
import com.example.core.security.LicenseService
import com.example.core.security.LicenseVerificationState
import com.example.core.security.OwnerCredentialType
import com.example.core.security.OwnerSecurityService
import com.example.core.security.ShopSettings
import com.example.core.security.SupportSyncService
import com.example.core.security.UserRole
import com.example.core.security.VerifyPasswordResult
import com.example.data.local.AuditLogEntity
import com.example.data.local.CartRequestItem
import com.example.data.local.CategoryEntity
import com.example.data.local.CompletedSaleReceipt
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerStatement
import com.example.data.local.ExpenseEntity
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import com.example.data.local.PaymentEntity
import com.example.data.local.PaymentLeg
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.PurchaseOrderDraftItem
import com.example.data.local.PurchaseOrderEntity
import com.example.data.local.ReportSnapshot
import com.example.data.local.SaleEntity
import com.example.data.local.ShopUserEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.SupportTicketEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.UUID

enum class ReportPeriod { TODAY, WEEK, MONTH, YEAR, CUSTOM }

sealed class TranslationUiState {
    data object Idle : TranslationUiState()
    data object Translating : TranslationUiState()
    data class Success(val result: TranslatedProductNames) : TranslationUiState()
    data class Error(val message: String) : TranslationUiState()
}

data class CartLine(
    val product: ProductEntity,
    val quantity: Int
) {
    val lineTotalCents: Long get() = product.sellPriceCents * quantity
}

class MiniShopViewModel(application: Application) : AndroidViewModel(application) {
    private val db = MiniShopDatabase.getInstance(application)
    val repository = MiniShopRepository(db)
    val securityService = OwnerSecurityService(application)
    val licenseService = LicenseService(application)
    val backupService = BackupService(application)
    val exporter = ReceiptAndReportExporter(application)
    val supportSyncService = SupportSyncService(application)
    private val localePreferences = LocalePreferences(application)
    private val translationService = ProductTranslationService()

    val language: StateFlow<AppLanguage> = localePreferences.languageFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.ENGLISH)

    val themeMode: StateFlow<AppThemeMode> = localePreferences.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppThemeMode.LIGHT)

    val categories: StateFlow<List<CategoryEntity>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activeProducts: StateFlow<List<ProductEntity>> = repository.activeProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activeProductCount: StateFlow<Int> = repository.activeProductCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val allProducts: StateFlow<List<ProductEntity>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sales: StateFlow<List<SaleEntity>> = repository.sales
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recentSales: StateFlow<List<SaleEntity>> = repository.recentSales
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val payments: StateFlow<List<PaymentEntity>> = repository.payments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val stockMovements: StateFlow<List<StockMovementEntity>> = repository.stockMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val suppliers: StateFlow<List<SupplierEntity>> = repository.suppliers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val purchaseOrders: StateFlow<List<PurchaseOrderEntity>> = repository.purchaseOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val purchaseItems: StateFlow<List<PurchaseItemEntity>> = repository.purchaseItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val customers: StateFlow<List<CustomerEntity>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val expenses: StateFlow<List<ExpenseEntity>> = repository.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val shopUsers: StateFlow<List<ShopUserEntity>> = repository.shopUsers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val supportTickets: StateFlow<List<SupportTicketEntity>> = repository.supportTickets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isDeviceActivated = MutableStateFlow(securityService.isDeviceActivatedByDeveloper())
    val isDeviceActivated: StateFlow<Boolean> = _isDeviceActivated.asStateFlow()

    private val _isAppUnlockedForSession = MutableStateFlow(!securityService.isAppLaunchLockEnabled())
    val isAppUnlockedForSession: StateFlow<Boolean> = _isAppUnlockedForSession.asStateFlow()

    private val _currentRole = MutableStateFlow(securityService.getCurrentRole())
    val currentRole: StateFlow<UserRole> = _currentRole.asStateFlow()

    private val _activeCashierName = MutableStateFlow(securityService.getActiveCashierName())
    val activeCashierName: StateFlow<String> = _activeCashierName.asStateFlow()

    private val _isOwnerPasswordSet = MutableStateFlow(securityService.isOwnerPasswordSet())
    val isOwnerPasswordSet: StateFlow<Boolean> = _isOwnerPasswordSet.asStateFlow()

    private val _ownerCredentialType = MutableStateFlow(securityService.getOwnerCredentialType())
    val ownerCredentialType: StateFlow<OwnerCredentialType> = _ownerCredentialType.asStateFlow()

    private val _isAppLaunchLockEnabled = MutableStateFlow(securityService.isAppLaunchLockEnabled())
    val isAppLaunchLockEnabled: StateFlow<Boolean> = _isAppLaunchLockEnabled.asStateFlow()

    private val _shopSettings = MutableStateFlow(securityService.getShopSettings())
    val shopSettings: StateFlow<ShopSettings> = _shopSettings.asStateFlow()

    private val _licenseState = MutableStateFlow(licenseService.getCurrentState())
    val licenseState: StateFlow<LicenseVerificationState> = _licenseState.asStateFlow()

    private val _translationState = MutableStateFlow<TranslationUiState>(TranslationUiState.Idle)
    val translationState: StateFlow<TranslationUiState> = _translationState.asStateFlow()
    private var translationJob: Job? = null

    private val _cart = MutableStateFlow<List<CartLine>>(emptyList())
    val cart: StateFlow<List<CartLine>> = _cart.asStateFlow()

    private val _activeIdempotencyKey = MutableStateFlow(UUID.randomUUID().toString())

    private val _lastReceipt = MutableStateFlow<CompletedSaleReceipt?>(null)
    val lastReceipt: StateFlow<CompletedSaleReceipt?> = _lastReceipt.asStateFlow()

    private val _selectedStatement = MutableStateFlow<CustomerStatement?>(null)
    val selectedStatement: StateFlow<CustomerStatement?> = _selectedStatement.asStateFlow()

    private val _todaySnapshot = MutableStateFlow<ReportSnapshot?>(null)
    val todaySnapshot: StateFlow<ReportSnapshot?> = _todaySnapshot.asStateFlow()

    private val _reportPeriod = MutableStateFlow(ReportPeriod.TODAY)
    val reportPeriod: StateFlow<ReportPeriod> = _reportPeriod.asStateFlow()

    private val _reportSnapshot = MutableStateFlow<ReportSnapshot?>(null)
    val reportSnapshot: StateFlow<ReportSnapshot?> = _reportSnapshot.asStateFlow()

    private val _localBackups = MutableStateFlow<List<File>>(emptyList())
    val localBackups: StateFlow<List<File>> = _localBackups.asStateFlow()

    private val _pendingRestoreInspection = MutableStateFlow<BackupInspection?>(null)
    val pendingRestoreInspection: StateFlow<BackupInspection?> = _pendingRestoreInspection.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var refreshReportsJob: Job? = null

    init {
        refreshReports()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatus(msg: String) {
        _statusMessage.value = msg
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { localePreferences.setLanguage(lang) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { localePreferences.setThemeMode(mode) }
    }

    suspend fun activateDevice(developerPassword: String): VerifyPasswordResult {
        val result = withContext(Dispatchers.Default) {
            securityService.verifyAndActivateDevice(developerPassword)
        }
        if (result is VerifyPasswordResult.Success) {
            _isDeviceActivated.value = true
            viewModelScope.launch(Dispatchers.IO) {
                repository.logAudit(
                    action = "DEVICE_ACTIVATED",
                    entityType = "SECURITY",
                    entityId = securityService.getDeviceActivationId().take(24),
                    summary = "Device activated by developer",
                    actorRole = "DEVELOPER"
                )
            }
        }
        return result
    }

    suspend fun unlockAppLaunch(secret: String): VerifyPasswordResult {
        val result = withContext(Dispatchers.Default) {
            securityService.verifyOwnerPassword(secret)
        }
        if (result is VerifyPasswordResult.Success || result is VerifyPasswordResult.NotConfigured) {
            _isAppUnlockedForSession.value = true
            securityService.setCurrentRole(UserRole.OWNER)
            _currentRole.value = UserRole.OWNER
        }
        return result
    }

    fun lockOnAppBackground() {
        if (securityService.isOwnerPasswordSet() && _isAppLaunchLockEnabled.value) {
            _isAppUnlockedForSession.value = false
        }
    }

    fun saveShopSettings(settings: ShopSettings) {
        viewModelScope.launch(Dispatchers.IO) {
            securityService.saveShopSettings(settings)
            val saved = securityService.getShopSettings()
            withContext(Dispatchers.Main) {
                _shopSettings.value = saved
                _statusMessage.value = "Shop settings saved"
            }
            repository.logAudit(
                action = "SHOP_SETTINGS",
                entityType = "SETTINGS",
                entityId = "SHOP",
                summary = "Updated shop settings (${settings.shopName}, ${settings.currency}, tax=${settings.taxRateBps}bps)",
                actorRole = _currentRole.value.name
            )
        }
    }

    fun setActiveCashierName(name: String) {
        securityService.setActiveCashierName(name)
        _activeCashierName.value = securityService.getActiveCashierName()
    }

    fun saveShopUser(user: ShopUserEntity) {
        viewModelScope.launch {
            runCatching { repository.upsertShopUser(user, _currentRole.value.name) }
                .onSuccess { _statusMessage.value = "Saved user ${user.name}" }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun switchToCashier(cashierName: String = _activeCashierName.value) {
        if (securityService.isOwnerPasswordSet()) {
            securityService.setCurrentRole(UserRole.CASHIER)
            securityService.setActiveCashierName(cashierName)
            _currentRole.value = UserRole.CASHIER
            _activeCashierName.value = securityService.getActiveCashierName()
        }
    }

    suspend fun unlockOwner(password: String): VerifyPasswordResult {
        val result = withContext(Dispatchers.Default) {
            securityService.verifyOwnerPassword(password)
        }
        if (result is VerifyPasswordResult.Success) {
            securityService.setCurrentRole(UserRole.OWNER)
            _currentRole.value = UserRole.OWNER
        }
        return result
    }

    suspend fun setOwnerPassword(password: String): Result<Unit> {
        val result = withContext(Dispatchers.Default) {
            runCatching { securityService.setOwnerPassword(password) }
        }
        if (result.isSuccess) {
            _isOwnerPasswordSet.value = true
            _ownerCredentialType.value = OwnerCredentialType.PASSWORD
            _isAppLaunchLockEnabled.value = securityService.isAppLaunchLockEnabled()
            _currentRole.value = UserRole.OWNER
            viewModelScope.launch(Dispatchers.IO) {
                repository.logAudit(
                    action = "PASSWORD_CHANGE",
                    entityType = "SECURITY",
                    entityId = "OWNER",
                    summary = "Owner password updated",
                    actorRole = UserRole.OWNER.name
                )
            }
        }
        return result
    }

    suspend fun setOwnerPin(pin: String): Result<Unit> {
        val result = withContext(Dispatchers.Default) {
            runCatching { securityService.setOwnerPin(pin) }
        }
        if (result.isSuccess) {
            _isOwnerPasswordSet.value = true
            _ownerCredentialType.value = OwnerCredentialType.PIN
            _isAppLaunchLockEnabled.value = securityService.isAppLaunchLockEnabled()
            _currentRole.value = UserRole.OWNER
            viewModelScope.launch(Dispatchers.IO) {
                repository.logAudit(
                    action = "PIN_CHANGE",
                    entityType = "SECURITY",
                    entityId = "OWNER",
                    summary = "Owner PIN updated",
                    actorRole = UserRole.OWNER.name
                )
            }
        }
        return result
    }

    fun setAppLaunchLockEnabled(enabled: Boolean) {
        securityService.setAppLaunchLockEnabled(enabled)
        _isAppLaunchLockEnabled.value = securityService.isAppLaunchLockEnabled()
        viewModelScope.launch {
            repository.logAudit(
                action = "APP_LOCK_SETTING",
                entityType = "SECURITY",
                entityId = "OWNER",
                summary = "App launch lock set to ${_isAppLaunchLockEnabled.value}",
                actorRole = _currentRole.value.name
            )
        }
    }

    fun resetTranslationState() {
        translationJob?.cancel()
        _translationState.value = TranslationUiState.Idle
    }

    fun autoTranslateProductName(input: String) {
        val clean = input.trim()
        if (clean.isBlank()) {
            resetTranslationState()
            return
        }
        val localMatch = translationService.matchLocalGlossary(clean)
        if (localMatch != null) {
            translationJob?.cancel()
            _translationState.value = TranslationUiState.Success(localMatch)
            return
        }
        translationJob?.cancel()
        translationJob = viewModelScope.launch {
            _translationState.value = TranslationUiState.Translating
            translationService.translateProductName(clean)
                .onSuccess { translated ->
                    _translationState.value = TranslationUiState.Success(translated)
                }
                .onFailure { err ->
                    _translationState.value = TranslationUiState.Error(
                        err.localizedMessage ?: "Auto-translation unavailable. Enter names manually or retry."
                    )
                }
        }
    }

    private fun canAllowNegativeStock(): Boolean =
        _currentRole.value == UserRole.OWNER && _shopSettings.value.allowNegativeStock

    fun addToCart(product: ProductEntity) {
        val allowNegative = canAllowNegativeStock()
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val existing = current[idx]
            if (existing.quantity < product.stockQty || allowNegative) {
                current[idx] = existing.copy(quantity = existing.quantity + 1)
            } else {
                _statusMessage.value = "Only ${product.stockQty} in stock for ${product.name}"
            }
        } else {
            if (product.stockQty > 0 || allowNegative) {
                current += CartLine(product, 1)
            } else {
                _statusMessage.value = "${product.name} is out of stock"
            }
        }
        _cart.value = current
    }

    fun updateCartQty(productId: Long, nextQty: Int) {
        val allowNegative = canAllowNegativeStock()
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == productId }
        if (idx < 0) return
        val line = current[idx]
        if (nextQty <= 0) {
            current.removeAt(idx)
        } else if (nextQty <= line.product.stockQty || allowNegative) {
            current[idx] = line.copy(quantity = nextQty)
        } else {
            _statusMessage.value = "Max available stock: ${line.product.stockQty}"
        }
        _cart.value = current
    }

    fun clearCart() {
        _cart.value = emptyList()
        _activeIdempotencyKey.value = UUID.randomUUID().toString()
    }

    fun scanAndAddToCart(code: String, onNotFound: (String) -> Unit = {}) {
        viewModelScope.launch {
            val found = repository.findProductByCode(code)
            if (found != null) {
                addToCart(found)
            } else {
                onNotFound(code)
                _statusMessage.value = "No active product matches code: $code"
            }
        }
    }

    fun checkout(
        discountCents: Long,
        paymentMethod: String,
        paidCents: Long,
        customerId: Long?,
        notes: String = "",
        creditDueDateMs: Long? = null,
        paymentLegs: List<PaymentLeg> = emptyList(),
        onCompleted: (CompletedSaleReceipt) -> Unit = {}
    ) {
        val lines = _cart.value
        if (lines.isEmpty()) return
        val settings = _shopSettings.value
        val cashier = if (_currentRole.value == UserRole.OWNER) "OWNER" else _activeCashierName.value
        viewModelScope.launch {
            runCatching {
                repository.completeSale(
                    items = lines.map { CartRequestItem(it.product.id, it.quantity) },
                    discountCents = discountCents,
                    paymentMethod = paymentMethod,
                    paidCents = paidCents,
                    customerId = customerId,
                    cashierName = cashier,
                    idempotencyKey = _activeIdempotencyKey.value,
                    taxRateBps = settings.taxRateBps,
                    taxInclusive = settings.taxInclusive,
                    notes = notes,
                    creditDueDateMs = creditDueDateMs,
                    paymentLegs = paymentLegs,
                    allowNegativeStock = canAllowNegativeStock()
                )
            }.onSuccess { receipt ->
                _lastReceipt.value = receipt
                _cart.value = emptyList()
                _activeIdempotencyKey.value = UUID.randomUUID().toString()
                refreshReports()
                onCompleted(receipt)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Checkout failed"
            }
        }
    }

    fun openReceipt(saleId: Long) {
        viewModelScope.launch {
            _lastReceipt.value = repository.getSaleReceipt(saleId)
        }
    }

    fun refundSale(saleId: Long, reason: String) {
        viewModelScope.launch {
            runCatching {
                repository.refundSale(saleId, reason, _currentRole.value.name)
            }.onSuccess {
                refreshReports()
                _statusMessage.value = "Sale refunded & stock restored"
            }.onFailure {
                _statusMessage.value = it.message ?: "Refund failed"
            }
        }
    }

    fun dismissReceipt() {
        _lastReceipt.value = null
    }

    fun saveProduct(product: ProductEntity) {
        val activeLang = language.value
        val glossary = translationService.matchLocalGlossary(product.name)
        val trimmedName = product.name.trim()
        val prepared = product.copy(
            name = trimmedName,
            nameEn = product.nameEn.trim().ifBlank {
                when {
                    activeLang == AppLanguage.ENGLISH -> trimmedName
                    glossary != null -> glossary.english
                    else -> ""
                }
            },
            nameAm = product.nameAm.trim().ifBlank {
                when {
                    activeLang == AppLanguage.AMHARIC -> trimmedName
                    glossary != null -> glossary.amharic
                    else -> ""
                }
            },
            nameOm = product.nameOm.trim().ifBlank {
                when {
                    activeLang == AppLanguage.AFAAN_OROMO -> trimmedName
                    glossary != null -> glossary.afaanOromo
                    else -> ""
                }
            }
        )
        viewModelScope.launch {
            runCatching { repository.upsertProduct(prepared, _currentRole.value.name) }
                .onSuccess { savedId ->
                    refreshReports()
                    _statusMessage.value = "Saved ${prepared.displayName(activeLang.code)}"
                    val needsAi = prepared.nameEn.isBlank() || prepared.nameAm.isBlank() || prepared.nameOm.isBlank()
                    if (needsAi) {
                        launch {
                            translationService.translateProductName(trimmedName)
                                .onSuccess { t ->
                                    repository.updateProductTranslations(
                                        productId = savedId,
                                        nameEn = prepared.nameEn.ifBlank { t.english },
                                        nameAm = prepared.nameAm.ifBlank { t.amharic },
                                        nameOm = prepared.nameOm.ifBlank { t.afaanOromo }
                                    )
                                }
                        }
                    }
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun toggleProductActive(product: ProductEntity) {
        viewModelScope.launch {
            repository.setProductActive(product.id, !product.isActive, _currentRole.value.name)
            refreshReports()
        }
    }

    fun saveCategory(name: String, colorHex: String = "#115E59") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.upsertCategory(CategoryEntity(name = name.trim(), colorHex = colorHex))
        }
    }

    fun adjustStock(productId: Long, delta: Int, note: String, reasonLabel: String) {
        viewModelScope.launch {
            runCatching {
                repository.adjustStock(
                    productId = productId,
                    deltaQty = delta,
                    actorRole = _currentRole.value.name,
                    note = note,
                    reasonLabel = reasonLabel,
                    allowNegativeStock = canAllowNegativeStock()
                )
            }.onSuccess {
                refreshReports()
                _statusMessage.value = "Stock updated"
            }.onFailure {
                _statusMessage.value = it.message ?: "Stock adjustment failed"
            }
        }
    }

    fun saveSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            runCatching { repository.upsertSupplier(supplier) }
                .onSuccess { _statusMessage.value = "Supplier saved" }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun createPurchaseOrder(supplierId: Long, items: List<PurchaseOrderDraftItem>, note: String) {
        viewModelScope.launch {
            runCatching { repository.createPurchaseOrder(supplierId, items, note) }
                .onSuccess { _statusMessage.value = "Purchase order created" }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun receivePurchaseOrder(purchaseId: Long, paidNowCents: Long, method: String) {
        viewModelScope.launch {
            runCatching {
                repository.receivePurchaseOrder(purchaseId, paidNowCents, method, _currentRole.value.name)
            }.onSuccess {
                refreshReports()
                _statusMessage.value = "Stock received & inventory updated"
            }.onFailure { _statusMessage.value = it.message }
        }
    }

    fun paySupplier(supplierId: Long, amountCents: Long, method: String, note: String) {
        viewModelScope.launch {
            runCatching { repository.recordSupplierPayment(supplierId, amountCents, method, note) }
                .onSuccess {
                    refreshReports()
                    _statusMessage.value = "Supplier payment recorded"
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun saveCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            runCatching { repository.upsertCustomer(customer) }
                .onSuccess { _statusMessage.value = "Customer saved" }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun loadCustomerStatement(customerId: Long) {
        viewModelScope.launch {
            _selectedStatement.value = repository.getCustomerStatement(customerId)
        }
    }

    fun dismissCustomerStatement() {
        _selectedStatement.value = null
    }

    fun recordCustomerRepayment(customerId: Long, amountCents: Long, method: String, note: String) {
        viewModelScope.launch {
            runCatching { repository.recordCustomerRepayment(customerId, amountCents, method, note) }
                .onSuccess {
                    refreshReports()
                    _statusMessage.value = "Repayment recorded"
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun addExpense(category: String, description: String, amountCents: Long, method: String, incurredAt: Long, notes: String) {
        viewModelScope.launch {
            runCatching {
                repository.addExpense(
                    ExpenseEntity(
                        category = category.trim(),
                        description = description.trim(),
                        amountCents = amountCents,
                        paymentMethod = method,
                        notes = notes.trim(),
                        incurredAt = incurredAt
                    )
                )
            }.onSuccess {
                refreshReports()
                _statusMessage.value = "Expense recorded"
            }.onFailure { _statusMessage.value = it.message }
        }
    }

    fun loadSampleShopData() {
        viewModelScope.launch {
            repository.loadSampleShopData()
            refreshReports()
            _statusMessage.value = "Sample catalog loaded"
        }
    }

    fun selectReportPeriod(period: ReportPeriod, customStartMs: Long? = null, customEndMs: Long? = null) {
        _reportPeriod.value = period
        refreshReports(customStartMs, customEndMs)
    }

    fun refreshReports(customStartMs: Long? = null, customEndMs: Long? = null) {
        refreshReportsJob?.cancel()
        refreshReportsJob = viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val startOfToday = startOfDayMillis(now)
            val today = repository.computeReportSnapshot(startOfToday, now)

            val period = _reportPeriod.value
            val periodSnap = if (period == ReportPeriod.TODAY && customStartMs == null && customEndMs == null) {
                today
            } else {
                val (start, end) = when (period) {
                    ReportPeriod.TODAY -> startOfToday to now
                    ReportPeriod.WEEK -> (now - 7L * 86_400_000L) to now
                    ReportPeriod.MONTH -> (now - 30L * 86_400_000L) to now
                    ReportPeriod.YEAR -> (now - 365L * 86_400_000L) to now
                    ReportPeriod.CUSTOM -> (customStartMs ?: startOfToday) to (customEndMs ?: now)
                }
                repository.computeReportSnapshot(start, end)
            }
            withContext(Dispatchers.Main) {
                _todaySnapshot.value = today
                _reportSnapshot.value = periodSnap
            }
        }
    }

    fun refreshBackupsList() {
        viewModelScope.launch(Dispatchers.IO) {
            val files = backupService.listLocalBackups()
            withContext(Dispatchers.Main) {
                _localBackups.value = files
            }
        }
    }

    fun createEncryptedBackup(passphrase: String, onCreated: (File) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                val payload = repository.exportBackupSnapshot(_shopSettings.value.shopName)
                withContext(Dispatchers.IO) {
                    backupService.saveEncryptedBackupToAppStorage(passphrase, payload)
                }
            }.onSuccess { file ->
                refreshBackupsList()
                _statusMessage.value = "Encrypted backup created: ${file.name}"
                onCreated(file)
            }.onFailure {
                _statusMessage.value = it.message ?: "Backup failed"
            }
        }
    }

    fun exportEncryptedBackupToUri(passphrase: String, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val payload = repository.exportBackupSnapshot(_shopSettings.value.shopName)
                withContext(Dispatchers.IO) {
                    val encrypted = backupService.encryptBackup(passphrase, payload)
                    backupService.writeTextToUri(uri, encrypted)
                }
            }.onSuccess {
                _statusMessage.value = "Backup exported to selected file"
            }.onFailure {
                _statusMessage.value = it.message ?: "Export failed"
            }
        }
    }

    fun inspectBackupFile(passphrase: String, file: File) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val raw = file.readText(Charsets.UTF_8)
                    backupService.decryptAndInspectBackup(passphrase, raw)
                }
            }.onSuccess { inspection ->
                _pendingRestoreInspection.value = inspection
            }.onFailure {
                _statusMessage.value = "Decrypt failed: ${it.message ?: "Wrong passphrase or invalid file"}"
            }
        }
    }

    fun inspectBackupUri(passphrase: String, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val raw = backupService.readTextFromUri(uri)
                    backupService.decryptAndInspectBackup(passphrase, raw)
                }
            }.onSuccess { inspection ->
                _pendingRestoreInspection.value = inspection
            }.onFailure {
                _statusMessage.value = "Decrypt failed: ${it.message ?: "Wrong passphrase or invalid file"}"
            }
        }
    }

    fun cancelPendingRestore() {
        _pendingRestoreInspection.value = null
    }

    fun confirmAndRestorePendingBackup() {
        val inspection = _pendingRestoreInspection.value ?: return
        viewModelScope.launch {
            runCatching {
                repository.restoreBackupSnapshotTransactional(inspection.payload, _currentRole.value.name)
            }.onSuccess { verification ->
                _pendingRestoreInspection.value = null
                refreshReports()
                _statusMessage.value = if (verification.verified) {
                    "Verified restore: ${verification.actualTotalRecords}/${verification.expectedTotalRecords} records"
                } else {
                    "Restore verification mismatch (${verification.actualTotalRecords}/${verification.expectedTotalRecords})"
                }
            }.onFailure {
                _statusMessage.value = "Restore failed: ${it.message}"
            }
        }
    }

    fun shareReceiptPdf(receipt: CompletedSaleReceipt, title: String) {
        val settings = _shopSettings.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { exporter.generateReceiptPdf(settings, receipt) }
            }.onSuccess { pdf ->
                exporter.shareFile(pdf, "application/pdf", title)
            }.onFailure {
                _statusMessage.value = it.message ?: "Export failed"
            }
        }
    }

    fun printReceiptPdf(receipt: CompletedSaleReceipt) {
        val settings = _shopSettings.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { exporter.generateReceiptPdf(settings, receipt) }
            }.onSuccess { pdf ->
                exporter.printPdfFile("Receipt_${receipt.sale.receiptNumber}", pdf)
            }.onFailure {
                _statusMessage.value = it.message ?: "Print failed"
            }
        }
    }

    fun shareReportCsv(snapshot: ReportSnapshot, title: String) {
        val settings = _shopSettings.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { exporter.generateReportCsv(settings, snapshot) }
            }.onSuccess { csv ->
                exporter.shareFile(csv, "text/csv", title)
            }.onFailure {
                _statusMessage.value = it.message ?: "Export failed"
            }
        }
    }

    fun shareReportPdf(snapshot: ReportSnapshot, title: String) {
        val settings = _shopSettings.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { exporter.generateReportPdf(settings, snapshot) }
            }.onSuccess { pdf ->
                exporter.shareFile(pdf, "application/pdf", title)
            }.onFailure {
                _statusMessage.value = it.message ?: "Export failed"
            }
        }
    }

    fun shareCustomerStatementPdf(statement: CustomerStatement, title: String) {
        val settings = _shopSettings.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { exporter.generateCustomerStatementPdf(settings, statement) }
            }.onSuccess { pdf ->
                exporter.shareFile(pdf, "application/pdf", title)
            }.onFailure {
                _statusMessage.value = it.message ?: "Export failed"
            }
        }
    }

    fun verifyOfflineLicenseToken(token: String) {
        val res = licenseService.importAndVerifyToken(token)
        _licenseState.value = res
        _statusMessage.value = res.message
    }

    fun activateLicenseOnline(serverUrl: String, activationKey: String) {
        viewModelScope.launch {
            val res = licenseService.activateWithServer(serverUrl, activationKey)
            res.onSuccess {
                _licenseState.value = it
                _statusMessage.value = it.message
            }.onFailure {
                _statusMessage.value = it.message ?: "Activation request failed"
            }
        }
    }

    fun renewLicenseOnline(serverUrl: String, activationKey: String) {
        viewModelScope.launch {
            val res = licenseService.renewWithServer(serverUrl, activationKey)
            res.onSuccess {
                _licenseState.value = it
                _statusMessage.value = it.message
            }.onFailure {
                _statusMessage.value = it.message ?: "Renewal request failed"
            }
        }
    }

    fun clearLicense() {
        licenseService.clearLicense()
        _licenseState.value = licenseService.getCurrentState()
    }

    fun copySupportDeviceId() {
        val devId = licenseService.getDeviceId()
        supportSyncService.copyToClipboard("Device ID", devId)
        _statusMessage.value = "Copied Device ID: $devId"
    }

    fun submitSupportTicket(
        portalUrl: String,
        category: String,
        subject: String,
        message: String
    ) {
        val cleanPortal = portalUrl.trim()
        if (cleanPortal.isNotBlank()) {
            licenseService.setServerUrl(cleanPortal)
            _licenseState.value = licenseService.getCurrentState()
        }
        val settings = _shopSettings.value
        val deviceId = licenseService.getDeviceId()
        val code = "SUP-${(System.currentTimeMillis() / 1000L) % 1000000L}"
        val draft = SupportTicketEntity(
            ticketCode = code,
            deviceId = deviceId,
            shopName = settings.shopName,
            category = category,
            subject = subject.trim(),
            message = message.trim(),
            status = "OPEN_OFFLINE",
            portalUrl = cleanPortal
        )
        viewModelScope.launch {
            runCatching {
                val id = repository.upsertSupportTicket(draft)
                draft.copy(id = id)
            }.onSuccess { saved ->
                if (cleanPortal.isBlank()) {
                    _statusMessage.value = "Request saved offline ($code). Tap Share via App to send to developer."
                } else {
                    supportSyncService.submitTicketOnline(
                        portalUrl = cleanPortal,
                        ticket = saved,
                        ownerName = settings.ownerName,
                        phone = settings.phone
                    ).onSuccess { synced ->
                        repository.upsertSupportTicket(synced)
                        _statusMessage.value = "Support request submitted ($code)"
                    }.onFailure { err ->
                        _statusMessage.value = "Saved offline ($code); portal sync pending: ${err.message}"
                    }
                }
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Failed to save support request"
            }
        }
    }

    fun syncSupportTickets(portalUrl: String) {
        val cleanPortal = portalUrl.trim()
        if (cleanPortal.isBlank()) {
            _statusMessage.value = "Enter Developer Portal URL first"
            return
        }
        licenseService.setServerUrl(cleanPortal)
        _licenseState.value = licenseService.getCurrentState()
        viewModelScope.launch {
            supportSyncService.fetchTicketUpdates(cleanPortal, licenseService.getDeviceId())
                .onSuccess { updates ->
                    updates.forEach { reply ->
                        repository.applyDeveloperReply(
                            ticketCode = reply.ticketCode,
                            status = reply.status,
                            developerSolution = reply.developerSolution,
                            updatedAt = reply.updatedAt
                        )
                    }
                    _statusMessage.value = "Synced ${updates.size} support update(s)"
                }
                .onFailure { err ->
                    _statusMessage.value = err.message ?: "Unable to reach developer portal"
                }
        }
    }

    fun shareSupportTicket(ticket: SupportTicketEntity) {
        val settings = _shopSettings.value
        viewModelScope.launch {
            val (productCount, salesCount) = withContext(Dispatchers.IO) {
                repository.getProductAndSalesCount()
            }
            val body = supportSyncService.buildDiagnosticMessage(
                ticket = ticket,
                settings = settings,
                productCount = productCount,
                salesCount = salesCount
            )
            supportSyncService.shareSupportPacket("Support ${ticket.ticketCode}", body)
        }
    }

    fun saveManualDeveloperSolution(ticketCode: String, solutionText: String) {
        viewModelScope.launch {
            repository.applyDeveloperReply(
                ticketCode = ticketCode,
                status = "SOLVED",
                developerSolution = solutionText.trim()
            )
            _statusMessage.value = "Developer solution saved"
        }
    }

    fun deleteSupportTicket(id: Long) {
        viewModelScope.launch {
            repository.deleteSupportTicket(id)
        }
    }

    private fun startOfDayMillis(now: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
