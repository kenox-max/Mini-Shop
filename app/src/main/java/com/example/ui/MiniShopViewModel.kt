package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.ProductTranslationService
import com.example.core.ai.TranslatedProductNames
import com.example.core.backup.BackupInspection
import com.example.core.backup.BackupService
import com.example.core.sync.FirestoreSyncTransport
import com.example.core.sync.SyncQueueRepository
import com.example.core.sync.SyncStatusSummary
import com.example.core.sync.SyncWorkScheduler
import com.example.data.local.SyncEntityType
import com.example.data.local.SyncOperationEntity
import com.example.data.local.SyncOperationType
import com.example.data.local.BranchInventoryEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.ConsolidatedBusinessSummary
import com.example.data.local.OrganizationRepository
import com.example.data.local.StockTransferEntity
import com.example.data.local.StockTransferItemEntity
import com.example.data.local.TransferDraftLine
import com.example.data.local.TransferStatus
import com.example.core.backup.DriveAuthException
import com.example.core.backup.DriveAuthOutcome
import com.example.core.backup.DriveBackupFileMeta
import com.example.core.backup.DriveSyncExecutionResult
import com.example.core.backup.GoogleDriveAuthHelper
import com.example.core.backup.GoogleDriveBackupClient
import com.example.core.backup.GoogleDriveBackupScheduler
import com.example.core.backup.GoogleDriveBackupSyncRunner
import com.example.core.category.BusinessCategoryProfile
import com.example.core.category.BusinessModuleId
import com.example.core.category.BusinessModuleRegistry
import com.example.core.category.CategoryProfileRegistry
import com.example.core.category.ExpiryStatus
import com.example.core.export.ReceiptAndReportExporter
import com.example.core.finance.UnitConversionCalculator
import com.example.core.firebase.AccountBootstrapState
import com.example.core.firebase.CloudAgent
import com.example.core.firebase.CloudComplaintTicket
import com.example.core.firebase.CloudUserAccount
import com.example.core.firebase.ContactConfig
import com.example.core.firebase.ContactConfigStore
import com.example.core.firebase.EmployeeCloudSyncRepository
import com.example.core.firebase.FirestoreSyncRepository
import com.example.core.firebase.GoogleAuthHelper
import com.example.core.firebase.GoogleSignInOutcome
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalePreferences
import com.example.core.i18n.stringsFor
import com.example.core.security.AccountType
import com.example.core.security.AppPermission
import com.example.core.security.AuthorizationDeniedException
import com.example.core.security.BiometricAuthManager
import com.example.core.security.BiometricAuthStrength
import com.example.core.security.BiometricAutoLockTimeout
import com.example.core.security.BiometricAvailability
import com.example.core.security.BiometricPolicy
import com.example.core.security.BiometricPromptOutcome
import com.example.core.security.BiometricSecurityUiState
import com.example.core.security.BiometricStrings
import com.example.core.security.DriveBackupStatusSnapshot
import com.example.core.security.DriveBackupSyncStatus
import com.example.core.security.EmployeeAccountStatus
import com.example.core.security.LicenseService
import com.example.core.security.LicenseVerificationState
import com.example.core.security.OwnerCredentialType
import com.example.core.security.OwnerSecurityService
import com.example.core.security.PermissionSession
import com.example.core.security.ShopSettings
import com.example.core.security.SupportSyncService
import com.example.core.security.UserRole
import com.example.core.security.VerifyPasswordResult
import com.example.core.time.EthiopianCalendar
import com.example.core.time.EthiopianDate
import com.example.core.subscription.BillingScope
import com.example.core.subscription.GiftRecord
import com.example.core.subscription.PaymentMethodInfo
import com.example.core.subscription.PaymentSubmissionRecord
import com.example.core.subscription.SubscriptionPlan
import com.example.core.subscription.SubscriptionRepository
import com.example.core.subscription.UserNotificationRecord
import com.example.core.subscription.UserSubscription
import com.example.core.update.AppUpdateCheckWorker
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateUiState
import com.example.data.local.AccessControlRepository
import com.example.data.local.AccountEntity
import com.example.data.local.AccountingPeriodEntity
import com.example.data.local.AccountingRepository
import com.example.data.local.AuditLogEntity
import com.example.data.local.BalanceSheetReport
import com.example.data.local.BranchEntity
import com.example.data.local.CashDrawerMovementEntity
import com.example.data.local.CashDrawerTotalsRow
import com.example.data.local.CashFlowReport
import com.example.data.local.JournalEntryEntity
import com.example.data.local.JournalLineInput
import com.example.data.local.OperationsRepository
import com.example.data.local.PosReconciliationReport
import com.example.data.local.PurchaseReturnEntity
import com.example.data.local.RecurringExpenseEntity
import com.example.data.local.StockCountDraftLine
import com.example.data.local.StockCountEntity
import com.example.data.local.StockWriteOffEntity
import com.example.data.local.TrialBalanceReport
import com.example.data.local.CartRequestItem
import com.example.data.local.CategoryEntity
import com.example.data.local.ComplaintMessageEntity
import com.example.data.local.CompletedSaleReceipt
import com.example.data.local.CustomRoleEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerStatement
import com.example.data.local.DepartmentEntity
import com.example.data.local.EmployeeActivitySnapshot
import com.example.data.local.ExpenseEntity
import com.example.data.local.MeasurementUnitEntity
import com.example.data.local.CashierShiftEntity
import com.example.data.local.FoodWasteLogEntity
import com.example.data.local.KitchenOrderEntity
import com.example.data.local.MiniShopDatabase
import com.example.data.local.MiniShopRepository
import com.example.data.local.ModuleBusinessRules
import com.example.data.local.ModuleDashboardCounters
import com.example.data.local.ModuleOperationsRepository
import com.example.data.local.PatientProfileEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.PaymentLeg
import com.example.data.local.PendingReconciliationItem
import com.example.data.local.PrescriptionRecordEntity
import com.example.data.local.ProductBatchEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ProductVariantEntity
import com.example.data.local.PromotionRuleEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.PurchaseOrderDraftItem
import com.example.data.local.PurchaseOrderEntity
import com.example.data.local.RecipeIngredientEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ReportSnapshot
import com.example.data.local.RestaurantTableEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SerialUnitEntity
import com.example.data.local.ShopTypeEntity
import com.example.data.local.ShopUserEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.SupportTicketEntity
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import com.example.ui.components.BusinessSwitchNotice
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import java.util.UUID

enum class ReportPeriod { TODAY, YESTERDAY, WEEK, MONTH, YEAR, CUSTOM }

enum class ReportCalendarMode { GREGORIAN, ETHIOPIAN }

sealed class TranslationUiState {
    data object Idle : TranslationUiState()
    data object Translating : TranslationUiState()
    data class Success(val result: TranslatedProductNames) : TranslationUiState()
    data class Error(val message: String) : TranslationUiState()
}

data class CartLine(
    val product: ProductEntity,
    val quantity: Int = 1,
    val lineId: String = "${product.id}_normal",
    val quantityMilli: Long? = null,
    val isFlexible: Boolean = false,
    val customPriceCents: Long? = null,
    val isQuantityKnown: Boolean = true,
    val portionLabel: String = ""
) {
    val effectiveQuantityMilli: Long
        get() = quantityMilli ?: (quantity.toLong() * 1000L)

    val lineTotalCents: Long
        get() = if (isFlexible) {
            customPriceCents ?: 0L
        } else {
            BigDecimal(product.sellPriceCents)
                .multiply(BigDecimal(effectiveQuantityMilli))
                .divide(BigDecimal(1000L), 0, RoundingMode.HALF_UP)
                .toLong()
        }
}

class MiniShopViewModel(application: Application) : AndroidViewModel(application) {
    private val db = MiniShopDatabase.getInstance(application)
    val repository = MiniShopRepository(db)
    val moduleRepository = ModuleOperationsRepository(db)
    val accessControlRepository = AccessControlRepository(db)
    val securityService = OwnerSecurityService(application)
    val biometricManager = BiometricAuthManager(application)
    val licenseService = LicenseService(application)
    val backupService = BackupService(application)
    val exporter = ReceiptAndReportExporter(application)
    val supportSyncService = SupportSyncService(application)
    private val firestoreRepo = FirestoreSyncRepository(application)
    private val employeeCloudSync = EmployeeCloudSyncRepository(application)
    val syncQueueRepository = SyncQueueRepository(db.syncDao())
    val syncStatusSummary: StateFlow<SyncStatusSummary> = syncQueueRepository.observeStatusSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SyncStatusSummary())
    val syncOperations: StateFlow<List<SyncOperationEntity>> = syncQueueRepository.observeRecentOperations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _isSyncingQueue = MutableStateFlow(false)
    val isSyncingQueue: StateFlow<Boolean> = _isSyncingQueue.asStateFlow()
    val organizationRepository = OrganizationRepository(db)
    private val _activeBusinessId = MutableStateFlow(securityService.getShopSettings().activeBusinessId)
    val activeBusinessId: StateFlow<String> = _activeBusinessId.asStateFlow()
    private val _activeBranchKey = MutableStateFlow(securityService.getShopSettings().activeBranchKey)
    val activeBranchKey: StateFlow<String> = _activeBranchKey.asStateFlow()
    val businesses: StateFlow<List<BusinessEntity>> = organizationRepository.activeBusinesses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _businessSwitchNotice = MutableStateFlow<BusinessSwitchNotice?>(null)
    val businessSwitchNotice: StateFlow<BusinessSwitchNotice?> = _businessSwitchNotice.asStateFlow()
    private var switchNoticeJob: Job? = null
    private val _pendingNewBusinessScope = MutableStateFlow<BillingScope?>(null)
    val pendingNewBusinessScope: StateFlow<BillingScope?> = _pendingNewBusinessScope.asStateFlow()
    private val _stockTransfers = MutableStateFlow<List<StockTransferEntity>>(emptyList())
    val stockTransfers: StateFlow<List<StockTransferEntity>> = _stockTransfers.asStateFlow()
    val pendingBorrowCount: StateFlow<Int> = _stockTransfers
        .map { list -> list.count { it.status == TransferStatus.REQUESTED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val stockTransferItems: StateFlow<List<StockTransferItemEntity>> = organizationRepository.allTransferItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _organizationSummary = MutableStateFlow<ConsolidatedBusinessSummary?>(null)
    val organizationSummary: StateFlow<ConsolidatedBusinessSummary?> = _organizationSummary.asStateFlow()
    val accountingRepository = AccountingRepository(db)
    val accounts: StateFlow<List<AccountEntity>> = accountingRepository.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _journalEntries = MutableStateFlow<List<JournalEntryEntity>>(emptyList())
    val journalEntries: StateFlow<List<JournalEntryEntity>> = _journalEntries.asStateFlow()
    private val _accountingPeriods = MutableStateFlow<List<AccountingPeriodEntity>>(emptyList())
    val accountingPeriods: StateFlow<List<AccountingPeriodEntity>> = _accountingPeriods.asStateFlow()
    private val _trialBalance = MutableStateFlow<TrialBalanceReport?>(null)
    val trialBalance: StateFlow<TrialBalanceReport?> = _trialBalance.asStateFlow()
    private val _balanceSheet = MutableStateFlow<BalanceSheetReport?>(null)
    val balanceSheet: StateFlow<BalanceSheetReport?> = _balanceSheet.asStateFlow()
    private val _cashFlowReport = MutableStateFlow<CashFlowReport?>(null)
    val cashFlowReport: StateFlow<CashFlowReport?> = _cashFlowReport.asStateFlow()
    private val _posReconciliation = MutableStateFlow<PosReconciliationReport?>(null)
    val posReconciliation: StateFlow<PosReconciliationReport?> = _posReconciliation.asStateFlow()
    private val _isSyncingAccounting = MutableStateFlow(false)
    val isSyncingAccounting: StateFlow<Boolean> = _isSyncingAccounting.asStateFlow()
    private val subscriptionRepository by lazy { SubscriptionRepository(application) }
    private val _subscriptionPlans = MutableStateFlow<List<SubscriptionPlan>>(emptyList())
    val subscriptionPlans: StateFlow<List<SubscriptionPlan>> = _subscriptionPlans.asStateFlow()
    private val _subscriptionMethods = MutableStateFlow<List<PaymentMethodInfo>>(emptyList())
    val subscriptionMethods: StateFlow<List<PaymentMethodInfo>> = _subscriptionMethods.asStateFlow()
    private val _userSubscription = MutableStateFlow<UserSubscription?>(null)
    val userSubscription: StateFlow<UserSubscription?> = _userSubscription.asStateFlow()
    private val _scopedSubscriptions = MutableStateFlow<Map<String, UserSubscription>>(emptyMap())
    val scopedSubscriptions: StateFlow<Map<String, UserSubscription>> = _scopedSubscriptions.asStateFlow()
    private val _paymentSubmissions = MutableStateFlow<List<PaymentSubmissionRecord>>(emptyList())
    val paymentSubmissions: StateFlow<List<PaymentSubmissionRecord>> = _paymentSubmissions.asStateFlow()
    private val _giftRecords = MutableStateFlow<List<GiftRecord>>(emptyList())
    val giftRecords: StateFlow<List<GiftRecord>> = _giftRecords.asStateFlow()
    private val _subscriptionNotifications = MutableStateFlow<List<UserNotificationRecord>>(emptyList())
    val subscriptionNotifications: StateFlow<List<UserNotificationRecord>> = _subscriptionNotifications.asStateFlow()
    private val _subscriptionLoadError = MutableStateFlow<String?>(null)
    val subscriptionLoadError: StateFlow<String?> = _subscriptionLoadError.asStateFlow()
    private val _isSubmittingSubscription = MutableStateFlow(false)
    val isSubmittingSubscription: StateFlow<Boolean> = _isSubmittingSubscription.asStateFlow()
    private var subscriptionListenerJob: kotlinx.coroutines.Job? = null
    private var liveRoleObserverJob: kotlinx.coroutines.Job? = null
    private var twoWaySyncJobs: MutableList<kotlinx.coroutines.Job> = mutableListOf()
    val operationsRepository = OperationsRepository(db)
    val stockCounts: StateFlow<List<StockCountEntity>> = operationsRepository.stockCounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val stockWriteOffs: StateFlow<List<StockWriteOffEntity>> = operationsRepository.writeOffs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val purchaseReturns: StateFlow<List<PurchaseReturnEntity>> = operationsRepository.purchaseReturns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val cashDrawerMovements: StateFlow<List<CashDrawerMovementEntity>> = operationsRepository.cashDrawerMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _cashDrawerTotals = MutableStateFlow(CashDrawerTotalsRow(0L, 0L))
    val cashDrawerTotals: StateFlow<CashDrawerTotalsRow> = _cashDrawerTotals.asStateFlow()
    val recurringExpenses: StateFlow<List<RecurringExpenseEntity>> = operationsRepository.recurringExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val contactConfigStore = ContactConfigStore(application)
    private val localePreferences = LocalePreferences(application)
    private val translationService = ProductTranslationService()
    private val driveBackupClient = GoogleDriveBackupClient()
    private val appUpdateManager = AppUpdateManager(application)
    val appUpdateState: StateFlow<AppUpdateUiState> = appUpdateManager.state

    val language: StateFlow<AppLanguage> = localePreferences.languageFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.ENGLISH)

    val themeMode: StateFlow<AppThemeMode> = localePreferences.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppThemeMode.LIGHT)

    val categories: StateFlow<List<CategoryEntity>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val measurementUnits: StateFlow<List<MeasurementUnitEntity>> = repository.measurementUnits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val shopTypes: StateFlow<List<ShopTypeEntity>> = repository.shopTypes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val payments: StateFlow<List<PaymentEntity>> = repository.payments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val stockMovements: StateFlow<List<StockMovementEntity>> = repository.stockMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val purchaseOrders: StateFlow<List<PurchaseOrderEntity>> = repository.purchaseOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val purchaseItems: StateFlow<List<PurchaseItemEntity>> = repository.purchaseItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val customRoles: StateFlow<List<CustomRoleEntity>> = accessControlRepository.roles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val branches: StateFlow<List<BranchEntity>> = accessControlRepository.branches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val departments: StateFlow<List<DepartmentEntity>> = accessControlRepository.departments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedEmployeeActivity = MutableStateFlow<EmployeeActivitySnapshot?>(null)
    val selectedEmployeeActivity: StateFlow<EmployeeActivitySnapshot?> = _selectedEmployeeActivity.asStateFlow()
    private val _employeePresenceMap = MutableStateFlow<Map<String, com.example.core.firebase.EmployeePresenceSnapshot>>(emptyMap())
    val employeePresenceMap: StateFlow<Map<String, com.example.core.firebase.EmployeePresenceSnapshot>> = _employeePresenceMap.asStateFlow()
    private val _isEmployeeOnWork = MutableStateFlow(false)
    val isEmployeeOnWork: StateFlow<Boolean> = _isEmployeeOnWork.asStateFlow()
    private val _employeeWorkStartedAtMs = MutableStateFlow(0L)
    val employeeWorkStartedAtMs: StateFlow<Long> = _employeeWorkStartedAtMs.asStateFlow()
    val supportTickets: StateFlow<List<SupportTicketEntity>> = repository.supportTickets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val unreadSupportCount: StateFlow<Int> = repository.unreadSupportCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val complaintMessages: StateFlow<List<ComplaintMessageEntity>> = repository.complaintMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pendingReconciliationItems: StateFlow<List<PendingReconciliationItem>> = repository.pendingReconciliationItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _firebaseUser = MutableStateFlow<FirebaseUser?>(null)
    val firebaseUser: StateFlow<FirebaseUser?> = _firebaseUser.asStateFlow()

    private val _accountBootstrapState = MutableStateFlow<AccountBootstrapState?>(null)
    val accountBootstrapState: StateFlow<AccountBootstrapState?> = _accountBootstrapState.asStateFlow()

    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn.asStateFlow()

    private val _signInError = MutableStateFlow<String?>(null)
    val signInError: StateFlow<String?> = _signInError.asStateFlow()

    private val _pendingProfileCloudSync = MutableStateFlow(securityService.isPendingProfileCloudSync())
    val pendingProfileCloudSync: StateFlow<Boolean> = _pendingProfileCloudSync.asStateFlow()

    private val _cloudSyncError = MutableStateFlow<String?>(null)
    val cloudSyncError: StateFlow<String?> = _cloudSyncError.asStateFlow()

    private val _contactConfig = MutableStateFlow(contactConfigStore.getCached())
    val contactConfig: StateFlow<ContactConfig> = _contactConfig.asStateFlow()

    private val _activeAgents = MutableStateFlow<List<CloudAgent>>(emptyList())
    val activeAgents: StateFlow<List<CloudAgent>> = _activeAgents.asStateFlow()

    private val _adminUsers = MutableStateFlow<List<CloudUserAccount>>(emptyList())
    val adminUsers: StateFlow<List<CloudUserAccount>> = _adminUsers.asStateFlow()

    private val _adminAgents = MutableStateFlow<List<CloudAgent>>(emptyList())
    val adminAgents: StateFlow<List<CloudAgent>> = _adminAgents.asStateFlow()

    private val _adminComplaints = MutableStateFlow<List<CloudComplaintTicket>>(emptyList())
    val adminComplaints: StateFlow<List<CloudComplaintTicket>> = _adminComplaints.asStateFlow()

    private val _adminLoading = MutableStateFlow(false)
    val adminLoading: StateFlow<Boolean> = _adminLoading.asStateFlow()

    private val initialBoundBioUid = biometricManager.configStore.getLastBoundUid()
    private val initialBioConfig = initialBoundBioUid?.let { biometricManager.configStore.getConfig(it) }
    private val initialBioLockActive = initialBioConfig?.enabled == true &&
        initialBioConfig.requireOnReopen &&
        biometricManager.checkAvailability().isReady

    private val _isAppUnlockedForSession = MutableStateFlow(
        !securityService.isAppLaunchLockEnabled() && !initialBioLockActive
    )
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

    private val _biometricState = MutableStateFlow(
        BiometricSecurityUiState(
            accountUid = initialBoundBioUid.orEmpty(),
            availability = biometricManager.checkAvailability(),
            config = initialBioConfig ?: com.example.core.security.BiometricUserConfig()
        )
    )
    val biometricState: StateFlow<BiometricSecurityUiState> = _biometricState.asStateFlow()

    private val _biometricStatusMessage = MutableStateFlow<String?>(null)
    val biometricStatusMessage: StateFlow<String?> = _biometricStatusMessage.asStateFlow()

    private val _showBiometricEnrollPrompt = MutableStateFlow(false)
    val showBiometricEnrollPrompt: StateFlow<Boolean> = _showBiometricEnrollPrompt.asStateFlow()

    private var lastBackgroundedAtMs: Long = 0L
    private var lastSignInWasInteractive: Boolean = false

    private val _shopSettings = MutableStateFlow(securityService.getShopSettings())
    val shopSettings: StateFlow<ShopSettings> = _shopSettings.asStateFlow()

    private fun isDefaultActiveBusiness(bizId: String, bizList: List<BusinessEntity>): Boolean {
        if (bizId.isBlank()) return true
        val match = bizList.firstOrNull { it.businessId == bizId }
        return match?.isDefault == true || bizList.isEmpty() || bizList.firstOrNull()?.businessId == bizId
    }

    private fun isMainActiveBranch(branchKey: String, branchList: List<BranchEntity>): Boolean {
        if (branchKey.isBlank()) return true
        return branchList.isEmpty() || branchList.sortedBy { it.createdAt }.firstOrNull()?.branchKey == branchKey
    }

    private fun effectiveBranchKey(branchKey: String, branchList: List<BranchEntity>): String =
        branchKey.ifBlank { branchList.sortedBy { it.createdAt }.firstOrNull()?.branchKey.orEmpty() }

    private fun effectiveMultiBranch(): Boolean =
        _shopSettings.value.hasMultipleBranches || branches.value.size > 1

    private data class ScopeContext(
        val bizId: String,
        val isDefaultBiz: Boolean,
        val branchKey: String,
        val isMainBranch: Boolean,
        val multiBranch: Boolean
    )

    private val activeScopeFlow = combine(
        _activeBusinessId,
        _activeBranchKey,
        businesses,
        branches,
        _shopSettings
    ) { bizId, rawBranchKey, bizList, branchList, settings ->
        val effBiz = bizId.ifBlank {
            bizList.firstOrNull { it.isDefault }?.businessId
                ?: bizList.firstOrNull()?.businessId
                ?: currentBusinessId().ifBlank { "default_business" }
        }
        val effBranch = effectiveBranchKey(rawBranchKey, branchList)
        ScopeContext(
            bizId = effBiz,
            isDefaultBiz = isDefaultActiveBusiness(effBiz, bizList),
            branchKey = effBranch,
            isMainBranch = isMainActiveBranch(effBranch, branchList),
            multiBranch = settings.hasMultipleBranches || branchList.size > 1
        )
    }

    val branchInventory: StateFlow<List<BranchInventoryEntity>> = combine(
        db.organizationDao().observeAllBranchInventory(),
        activeScopeFlow
    ) { allInv, scope ->
        allInv.filter {
            scope.bizId.isBlank() || it.businessId == scope.bizId || (scope.isDefaultBiz && it.businessId.isBlank())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val businessProducts: StateFlow<List<ProductEntity>> = combine(
        repository.allProducts,
        activeScopeFlow
    ) { products, scope ->
        products.filter {
            scope.bizId.isBlank() || it.businessId == scope.bizId || (scope.isDefaultBiz && it.businessId.isBlank())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProducts: StateFlow<List<ProductEntity>> = combine(
        repository.allProducts,
        db.organizationDao().observeAllBranchInventory(),
        activeScopeFlow
    ) { products, allBranchInv, scope ->
        val scopedProducts = products.filter {
            scope.bizId.isBlank() || it.businessId == scope.bizId || (scope.isDefaultBiz && it.businessId.isBlank())
        }
        if (!scope.multiBranch || scope.branchKey.isBlank()) {
            scopedProducts
        } else {
            val bizBranchInv = allBranchInv.filter {
                scope.bizId.isBlank() || it.businessId == scope.bizId || (scope.isDefaultBiz && it.businessId.isBlank())
            }
            val assignedProductIds = bizBranchInv.mapTo(HashSet()) { it.productId }
            val stockInCurrentBranch = bizBranchInv
                .filter { it.branchKey == scope.branchKey }
                .associateBy { it.productId }
            scopedProducts.mapNotNull { p ->
                val bi = stockInCurrentBranch[p.id]
                when {
                    bi != null -> p.copy(
                        stockQtyMilli = bi.stockQtyMilli,
                        stockQty = UnitConversionCalculator.toCompatInt(bi.stockQtyMilli)
                    )
                    p.id in assignedProductIds -> null
                    scope.isMainBranch -> p
                    else -> null
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProducts: StateFlow<List<ProductEntity>> = allProducts
        .map { list -> list.filter { it.isActive } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProductCount: StateFlow<Int> = activeProducts
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val sales: StateFlow<List<SaleEntity>> = combine(
        repository.sales,
        activeScopeFlow
    ) { list, scope ->
        list.filter { s ->
            val bizMatch = scope.bizId.isBlank() || s.businessId == scope.bizId || (scope.isDefaultBiz && s.businessId.isBlank())
            val branchMatch = !scope.multiBranch || scope.branchKey.isBlank() || s.branchId == scope.branchKey || (scope.isMainBranch && s.branchId.isBlank())
            bizMatch && branchMatch
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSales: StateFlow<List<SaleEntity>> = sales
        .map { it.take(20) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = combine(
        repository.expenses,
        activeScopeFlow
    ) { list, scope ->
        list.filter { e ->
            val bizMatch = scope.bizId.isBlank() || e.businessId == scope.bizId || (scope.isDefaultBiz && e.businessId.isBlank())
            val branchMatch = !scope.multiBranch || scope.branchKey.isBlank() || e.branchId == scope.branchKey || (scope.isMainBranch && e.branchId.isBlank())
            bizMatch && branchMatch
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> = combine(
        repository.suppliers,
        activeScopeFlow
    ) { list, scope ->
        list.filter { scope.bizId.isBlank() || it.businessId == scope.bizId || (scope.isDefaultBiz && it.businessId.isBlank()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = combine(
        repository.customers,
        activeScopeFlow
    ) { list, scope ->
        list.filter { scope.bizId.isBlank() || it.businessId == scope.bizId || (scope.isDefaultBiz && it.businessId.isBlank()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shopUsers: StateFlow<List<ShopUserEntity>> = combine(
        repository.shopUsers,
        activeScopeFlow,
        _firebaseUser
    ) { list, scope, fbUser ->
        val ownerUid = fbUser?.uid.orEmpty()
        list.filter { emp ->
            scope.bizId.isBlank() ||
                emp.businessId == scope.bizId ||
                (scope.isDefaultBiz && (emp.businessId.isBlank() || emp.businessId == "default_business" || (ownerUid.isNotBlank() && emp.businessId == ownerUid)))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _permissionSession = MutableStateFlow(
        securityService.getCachedEmployeeSession() ?: if (_currentRole.value == UserRole.CASHIER && _isOwnerPasswordSet.value) {
            PermissionSession.localCashier(
                name = _activeCashierName.value,
                allowFlexibleSelling = _shopSettings.value.allowCashierFlexibleSelling
            )
        } else {
            PermissionSession.owner(
                name = _shopSettings.value.ownerName.ifBlank { "Owner" },
                email = _shopSettings.value.ownerEmail
            )
        }
    )
    val permissionSession: StateFlow<PermissionSession> = _permissionSession.asStateFlow()

    val activeCategoryProfile: StateFlow<BusinessCategoryProfile> = _shopSettings
        .map { CategoryProfileRegistry.resolve(it.shopType) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            CategoryProfileRegistry.resolve(_shopSettings.value.shopType)
        )

    val enabledModules: StateFlow<Set<BusinessModuleId>> = combine(
        activeCategoryProfile,
        _shopSettings
    ) { profile, settings ->
        BusinessModuleRegistry.resolveEnabledModules(
            profile = profile,
            enabledOverrides = settings.enabledModulesOverride,
            disabledOverrides = settings.disabledModulesOverride
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        BusinessModuleRegistry.resolveEnabledModules(
            profile = activeCategoryProfile.value,
            enabledOverrides = _shopSettings.value.enabledModulesOverride,
            disabledOverrides = _shopSettings.value.disabledModulesOverride
        )
    )

    val batches: StateFlow<List<ProductBatchEntity>> = moduleRepository.batches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val variants: StateFlow<List<ProductVariantEntity>> = moduleRepository.variants
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val serialUnits: StateFlow<List<SerialUnitEntity>> = moduleRepository.serialUnits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val repairOrders: StateFlow<List<RepairOrderEntity>> = moduleRepository.repairOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val patients: StateFlow<List<PatientProfileEntity>> = moduleRepository.patients
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val prescriptions: StateFlow<List<PrescriptionRecordEntity>> = moduleRepository.prescriptions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tables: StateFlow<List<RestaurantTableEntity>> = moduleRepository.tables
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val kitchenOrders: StateFlow<List<KitchenOrderEntity>> = moduleRepository.kitchenOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recipes: StateFlow<List<RecipeIngredientEntity>> = moduleRepository.recipes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val foodWasteLogs: StateFlow<List<FoodWasteLogEntity>> = moduleRepository.foodWasteLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val shifts: StateFlow<List<CashierShiftEntity>> = moduleRepository.shifts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val promotions: StateFlow<List<PromotionRuleEntity>> = moduleRepository.promotions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val moduleCounters: StateFlow<ModuleDashboardCounters> = combine(
        combine(batches, prescriptions, variants) { b, rx, v -> Triple(b, rx, v) },
        combine(serialUnits, repairOrders) { s, r -> s to r },
        combine(tables, kitchenOrders, foodWasteLogs) { t, o, w -> Triple(t, o, w) },
        combine(shifts, promotions) { sh, pr -> sh to pr }
    ) { (b, rx, v), (s, r), (t, o, w), (sh, pr) ->
        val now = System.currentTimeMillis()
        val soonCutoff = now + 30L * 86_400_000L
        val todayStart = startOfDayMillis(now)
        ModuleDashboardCounters(
            batchExpiredCount = b.count { ModuleBusinessRules.isBatchExpired(it.expiryDateMs, now) && it.quantityMilli > 0L },
            batchExpiringSoonCount = b.count {
                val exp = it.expiryDateMs ?: 0L
                exp > now && exp <= soonCutoff && it.quantityMilli > 0L && it.recallStatus == "ACTIVE"
            },
            batchRecalledCount = b.count { it.recallStatus != "ACTIVE" },
            pendingRxCount = rx.count { it.status == "PENDING_REVIEW" },
            controlledRxCount = rx.count { it.isControlled },
            variantCount = v.count { it.isActive },
            lowStockVariantCount = v.count { it.isActive && it.stockQtyMilli <= 5000L },
            serialInStockCount = s.count { it.status == "IN_STOCK" },
            warrantyExpiringSoonCount = s.count {
                val end = it.warrantyEndMs ?: 0L
                end > now && end <= soonCutoff && it.status == "SOLD"
            },
            openRepairCount = r.count { it.status != "DELIVERED" },
            occupiedTableCount = t.count { it.status == "OCCUPIED" },
            totalTableCount = t.size,
            pendingKitchenCount = o.count { it.status == "PENDING" || it.status == "PREPARING" },
            activeOrderCount = o.count { it.status !in setOf("SERVED", "CANCELLED") },
            wasteTodayCents = w.filter { it.createdAt >= todayStart }.sumOf { it.estimatedCostCents },
            openShiftCount = sh.count { it.status == "OPEN" },
            activePromoCount = pr.count { it.isActive }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ModuleDashboardCounters())

    private val _licenseState = MutableStateFlow(licenseService.getCurrentState())
    val licenseState: StateFlow<LicenseVerificationState> = _licenseState.asStateFlow()

    private val _translationState = MutableStateFlow<TranslationUiState>(TranslationUiState.Idle)
    val translationState: StateFlow<TranslationUiState> = _translationState.asStateFlow()
    private var translationJob: Job? = null

    private val _cart = MutableStateFlow<List<CartLine>>(emptyList())
    val cart: StateFlow<List<CartLine>> = _cart.asStateFlow()

    private val _isCheckingOut = MutableStateFlow(false)
    val isCheckingOut: StateFlow<Boolean> = _isCheckingOut.asStateFlow()

    private val _activeIdempotencyKey = MutableStateFlow(UUID.randomUUID().toString())

    private val _lastReceipt = MutableStateFlow<CompletedSaleReceipt?>(null)
    val lastReceipt: StateFlow<CompletedSaleReceipt?> = _lastReceipt.asStateFlow()

    private val _selectedStatement = MutableStateFlow<CustomerStatement?>(null)
    val selectedStatement: StateFlow<CustomerStatement?> = _selectedStatement.asStateFlow()

    private val _todaySnapshot = MutableStateFlow<ReportSnapshot?>(null)
    val todaySnapshot: StateFlow<ReportSnapshot?> = _todaySnapshot.asStateFlow()

    private val _reportPeriod = MutableStateFlow(ReportPeriod.TODAY)
    val reportPeriod: StateFlow<ReportPeriod> = _reportPeriod.asStateFlow()

    private val _reportCalendarMode = MutableStateFlow(ReportCalendarMode.GREGORIAN)
    val reportCalendarMode: StateFlow<ReportCalendarMode> = _reportCalendarMode.asStateFlow()

    private val _reportSnapshot = MutableStateFlow<ReportSnapshot?>(null)
    val reportSnapshot: StateFlow<ReportSnapshot?> = _reportSnapshot.asStateFlow()

    private var lastCustomStartMs: Long? = null
    private var lastCustomEndMs: Long? = null

    private val _localBackups = MutableStateFlow<List<File>>(emptyList())
    val localBackups: StateFlow<List<File>> = _localBackups.asStateFlow()

    private val _pendingRestoreInspection = MutableStateFlow<BackupInspection?>(null)
    val pendingRestoreInspection: StateFlow<BackupInspection?> = _pendingRestoreInspection.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _driveBackupStatus = MutableStateFlow(securityService.getDriveBackupStatus())
    val driveBackupStatus: StateFlow<DriveBackupStatusSnapshot> = _driveBackupStatus.asStateFlow()

    private val _isDriveBusy = MutableStateFlow(false)
    val isDriveBusy: StateFlow<Boolean> = _isDriveBusy.asStateFlow()

    private val _driveBackupsList = MutableStateFlow<List<DriveBackupFileMeta>>(emptyList())
    val driveBackupsList: StateFlow<List<DriveBackupFileMeta>> = _driveBackupsList.asStateFlow()

    private val _showDriveSetupPasswordDialog = MutableStateFlow(false)
    val showDriveSetupPasswordDialog: StateFlow<Boolean> = _showDriveSetupPasswordDialog.asStateFlow()

    private val _showDriveRestoreDialog = MutableStateFlow(false)
    val showDriveRestoreDialog: StateFlow<Boolean> = _showDriveRestoreDialog.asStateFlow()

    private val _driveRestoreError = MutableStateFlow<String?>(null)
    val driveRestoreError: StateFlow<String?> = _driveRestoreError.asStateFlow()

    private val _freshInstallDrivePromptBackup = MutableStateFlow<DriveBackupFileMeta?>(null)
    val freshInstallDrivePromptBackup: StateFlow<DriveBackupFileMeta?> = _freshInstallDrivePromptBackup.asStateFlow()

    private val _pendingDriveConsentIntent = MutableStateFlow<IntentSender?>(null)
    val pendingDriveConsentIntent: StateFlow<IntentSender?> = _pendingDriveConsentIntent.asStateFlow()

    private var cachedDriveAccessToken: String? = null
    private var pendingDriveConsentCallback: ((String) -> Unit)? = null
    private var hasCheckedFreshInstallDrive = false

    private var refreshReportsJob: Job? = null
    private var cloudSyncJobs: MutableList<Job> = mutableListOf()
    private var messageObserverJob: Job? = null
    private val profileSyncMutex = Mutex()
    @Volatile
    private var lastSyncWasPermissionDenied = false

    private val connectivityManager: ConnectivityManager? =
        runCatching { application.getSystemService(ConnectivityManager::class.java) }.getOrNull()
    private var networkCallbackRegistered = false
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            onNetworkRestored()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                onNetworkRestored()
            }
        }
    }

    private fun s() = stringsFor(language.value)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureDefaultCatalogsSeeded()
            accessControlRepository.ensureTemplateRolesSeeded()
        }
        if (_driveBackupStatus.value.enabled) {
            runCatching { GoogleDriveBackupScheduler.ensureDailyBackupScheduled(getApplication()) }
        }
        registerNetworkCallback()
        appUpdateManager.startObservingReleases()
        AppUpdateCheckWorker.schedule(getApplication())
        refreshReports()
    }

    private fun registerNetworkCallback() {
        val cm = connectivityManager ?: return
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, networkCallback)
            networkCallbackRegistered = true
        }.onFailure { err ->
            Log.w(TAG, "Unable to register network callback for pending sync retry", err)
        }
    }

    private fun onNetworkRestored() {
        if (_firebaseUser.value != null &&
            securityService.isPendingProfileCloudSync() &&
            !lastSyncWasPermissionDenied &&
            _accountBootstrapState.value?.isRestricted != true
        ) {
            retryPendingProfileCloudSync(isAutoRetry = true)
        }
    }

    override fun onCleared() {
        if (networkCallbackRegistered) {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
            networkCallbackRegistered = false
        }
        cancelCloudListeners()
        appUpdateManager.stopObservingReleases()
        super.onCleared()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatus(msg: String) {
        _statusMessage.value = msg
    }

    fun checkForAppUpdates(isManual: Boolean) {
        appUpdateManager.checkForUpdates(isManual = isManual)
    }

    fun startAppUpdate() {
        appUpdateManager.startUpdate()
    }

    fun dismissAppUpdateBanner() {
        appUpdateManager.dismissBanner()
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { localePreferences.setLanguage(lang) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { localePreferences.setThemeMode(mode) }
    }

    suspend fun unlockAppLaunch(secret: String): VerifyPasswordResult {
        val result = withContext(Dispatchers.Default) {
            securityService.verifyOwnerPassword(secret)
        }
        if (result is VerifyPasswordResult.Success || result is VerifyPasswordResult.NotConfigured) {
            _isAppUnlockedForSession.value = true
            val isCloudEmp = _permissionSession.value.accountType == AccountType.EMPLOYEE &&
                _permissionSession.value.roleId != "local_cashier"
            if (isCloudEmp) {
                _currentRole.value = UserRole.CASHIER
            } else {
                securityService.setCurrentRole(UserRole.OWNER)
                _currentRole.value = UserRole.OWNER
                if (_permissionSession.value.roleId == "local_cashier" || _permissionSession.value.isOwner) {
                    val u = _firebaseUser.value
                    _permissionSession.value = PermissionSession.owner(
                        businessId = u?.uid.orEmpty(),
                        uid = u?.uid.orEmpty(),
                        name = _shopSettings.value.ownerName.ifBlank { "Owner" },
                        email = u?.email.orEmpty().ifBlank { _shopSettings.value.ownerEmail }
                    )
                }
            }
        }
        return result
    }

    fun lockOnAppBackground() {
        val now = System.currentTimeMillis()
        lastBackgroundedAtMs = now
        val bio = _biometricState.value
        val bioReopenActive = bio.isActiveForUnlock && bio.config.requireOnReopen
        val ownerPinActive = securityService.isOwnerPasswordSet() && _isAppLaunchLockEnabled.value
        if (BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = now,
                nowMs = now,
                timeout = bio.config.autoLockTimeout,
                isBiometricReopenLockActive = bioReopenActive,
                isOwnerPinLaunchLockActive = ownerPinActive
            )
        ) {
            _biometricStatusMessage.value = null
            _isAppUnlockedForSession.value = false
        }
    }

    fun onAppForegrounded() {
        val prevBg = lastBackgroundedAtMs
        lastBackgroundedAtMs = 0L
        refreshBiometricState(offerEnrollmentAfterLogin = false)
        val bio = _biometricState.value
        val bioReopenActive = bio.isActiveForUnlock && bio.config.requireOnReopen
        val ownerPinActive = securityService.isOwnerPasswordSet() && _isAppLaunchLockEnabled.value
        if (prevBg > 0L && BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = prevBg,
                nowMs = System.currentTimeMillis(),
                timeout = bio.config.autoLockTimeout,
                isBiometricReopenLockActive = bioReopenActive,
                isOwnerPinLaunchLockActive = ownerPinActive
            )
        ) {
            _biometricStatusMessage.value = null
            _isAppUnlockedForSession.value = false
        }
        val session = _permissionSession.value
        if (session.accountType == AccountType.EMPLOYEE && session.roleId != "local_cashier" && session.isActive) {
            syncMyEmployeePresence(_isEmployeeOnWork.value)
        }
    }

    private fun currentBiometricUid(): String {
        val liveUser = _firebaseUser.value ?: GoogleAuthHelper.currentUserOrNull(getApplication())
        return BiometricPolicy.resolveActiveAccountUid(
            firebaseUid = liveUser?.uid,
            firebaseReady = GoogleAuthHelper.isFirebaseReady(getApplication())
        )
    }

    fun refreshBiometricState(
        offerEnrollmentAfterLogin: Boolean = false,
        keyInvalidatedNotice: String? = _biometricState.value.keyInvalidatedNotice
    ) {
        val liveUser = _firebaseUser.value ?: GoogleAuthHelper.currentUserOrNull(getApplication())
        val uid = currentBiometricUid()
        val availability = biometricManager.checkAvailability()
        val config = if (uid.isNotBlank()) biometricManager.configStore.getConfig(uid) else com.example.core.security.BiometricUserConfig()
        val dismissed = if (uid.isNotBlank()) biometricManager.configStore.isPromptDismissed(uid) else false
        val session = _permissionSession.value
        val isCloudEmp = session.accountType == AccountType.EMPLOYEE && session.roleId != "local_cashier"
        val isRestricted = _accountBootstrapState.value?.isRestricted == true || !session.isActive
        val email = liveUser?.email.orEmpty().ifBlank { _shopSettings.value.ownerEmail }

        val effectiveNotice = if (config.enabled) null else keyInvalidatedNotice
        _biometricState.value = BiometricSecurityUiState(
            accountUid = uid,
            accountEmail = email,
            isEmployee = isCloudEmp,
            availability = availability,
            config = config,
            enrollmentPromptDismissed = dismissed,
            keyInvalidatedNotice = effectiveNotice
        )

        if (uid.isNotBlank() && config.enabled && !isRestricted) {
            biometricManager.configStore.setLastBoundUid(uid)
        }

        if (offerEnrollmentAfterLogin) {
            val shouldOffer = BiometricPolicy.canOfferEnrollment(
                availability = availability,
                alreadyEnabled = config.enabled,
                dismissedForAccount = dismissed,
                isAccountAuthenticated = uid.isNotBlank(),
                isAccountRestricted = isRestricted
            )
            if (shouldOffer) {
                _showBiometricEnrollPrompt.value = true
            }
        }
    }

    fun dismissBiometricEnrollPrompt(permanentlyForAccount: Boolean = true) {
        _showBiometricEnrollPrompt.value = false
        if (permanentlyForAccount) {
            val uid = currentBiometricUid()
            if (uid.isNotBlank()) {
                biometricManager.configStore.setPromptDismissed(uid, true)
            }
        }
        refreshBiometricState(offerEnrollmentAfterLogin = false)
    }

    fun completeBiometricEnrollment(strength: BiometricAuthStrength) {
        val uid = currentBiometricUid()
        if (uid.isBlank() || strength == BiometricAuthStrength.NONE) return
        val existing = biometricManager.configStore.getConfig(uid)
        val updated = existing.copy(
            enabled = true,
            requireOnReopen = true,
            enrolledAtMs = System.currentTimeMillis(),
            allowWeakFallback = if (strength == BiometricAuthStrength.WEAK_FALLBACK) true else existing.allowWeakFallback,
            strength = strength
        )
        biometricManager.configStore.saveConfig(uid, updated)
        biometricManager.configStore.setLastBoundUid(uid)
        biometricManager.configStore.setPromptDismissed(uid, false)
        _showBiometricEnrollPrompt.value = false
        _biometricStatusMessage.value = null
        refreshBiometricState(offerEnrollmentAfterLogin = false, keyInvalidatedNotice = null)
        val bs = BiometricStrings.get(language.value)
        _statusMessage.value = bs.enabledSuccessMessage
        viewModelScope.launch(Dispatchers.IO) {
            repository.logAudit(
                action = "BIOMETRIC_ENABLED",
                entityType = "SECURITY",
                entityId = BiometricPolicy.accountScopeHash(uid),
                summary = "Biometric unlock enabled (${strength.name})",
                actorRole = _currentRole.value.name
            )
        }
    }

    fun disableBiometricForCurrentAccount() {
        val uid = currentBiometricUid()
        if (uid.isBlank()) return
        biometricManager.disableForAccount(uid)
        _biometricStatusMessage.value = null
        refreshBiometricState(offerEnrollmentAfterLogin = false, keyInvalidatedNotice = null)
        _statusMessage.value = BiometricStrings.get(language.value).disabledMessage
        viewModelScope.launch(Dispatchers.IO) {
            repository.logAudit(
                action = "BIOMETRIC_DISABLED",
                entityType = "SECURITY",
                entityId = BiometricPolicy.accountScopeHash(uid),
                summary = "Biometric unlock disabled",
                actorRole = _currentRole.value.name
            )
        }
    }

    fun setBiometricRequireOnReopen(enabled: Boolean) {
        val uid = currentBiometricUid()
        if (uid.isBlank()) return
        val existing = biometricManager.configStore.getConfig(uid)
        biometricManager.configStore.saveConfig(uid, existing.copy(requireOnReopen = enabled))
        refreshBiometricState(offerEnrollmentAfterLogin = false)
    }

    fun setBiometricAutoLockTimeout(timeout: BiometricAutoLockTimeout) {
        val uid = currentBiometricUid()
        if (uid.isBlank()) return
        val existing = biometricManager.configStore.getConfig(uid)
        biometricManager.configStore.saveConfig(uid, existing.copy(autoLockTimeout = timeout))
        refreshBiometricState(offerEnrollmentAfterLogin = false)
    }

    fun setBiometricRequireForSensitiveOps(enabled: Boolean) {
        val uid = currentBiometricUid()
        if (uid.isBlank()) return
        val existing = biometricManager.configStore.getConfig(uid)
        biometricManager.configStore.saveConfig(uid, existing.copy(requireForSensitiveOps = enabled))
        refreshBiometricState(offerEnrollmentAfterLogin = false)
    }

    fun setBiometricAllowWeakFallback(allowed: Boolean) {
        val uid = currentBiometricUid()
        if (uid.isBlank()) return
        val existing = biometricManager.configStore.getConfig(uid)
        if (!allowed && existing.strength == BiometricAuthStrength.WEAK_FALLBACK) {
            biometricManager.disableForAccount(uid)
        }
        val currentAfter = biometricManager.configStore.getConfig(uid)
        biometricManager.configStore.saveConfig(uid, currentAfter.copy(allowWeakFallback = allowed))
        refreshBiometricState(offerEnrollmentAfterLogin = false)
    }

    fun handleBiometricUnlockOutcome(outcome: BiometricPromptOutcome) {
        val bs = BiometricStrings.get(language.value)
        when (outcome) {
            BiometricPromptOutcome.Success -> {
                _biometricStatusMessage.value = null
                _isAppUnlockedForSession.value = true
                val session = _permissionSession.value
                val isCloudEmp = session.accountType == AccountType.EMPLOYEE && session.roleId != "local_cashier"
                if (!isCloudEmp) {
                    securityService.setCurrentRole(UserRole.OWNER)
                    _currentRole.value = UserRole.OWNER
                    if (session.roleId == "local_cashier" || session.isOwner) {
                        val u = _firebaseUser.value
                        _permissionSession.value = PermissionSession.owner(
                            businessId = u?.uid.orEmpty(),
                            uid = u?.uid.orEmpty(),
                            name = _shopSettings.value.ownerName.ifBlank { "Owner" },
                            email = u?.email.orEmpty().ifBlank { _shopSettings.value.ownerEmail }
                        )
                    }
                }
                val uid = currentBiometricUid()
                viewModelScope.launch(Dispatchers.IO) {
                    repository.logAudit(
                        action = "BIOMETRIC_UNLOCK",
                        entityType = "SECURITY",
                        entityId = if (uid.isNotBlank()) BiometricPolicy.accountScopeHash(uid) else "LOCAL",
                        summary = "App unlocked via biometric verification",
                        actorRole = _currentRole.value.name
                    )
                }
            }
            BiometricPromptOutcome.Cancelled -> {
                _biometricStatusMessage.value = bs.cancelledMessage
            }
            BiometricPromptOutcome.FallbackRequested -> {
                _biometricStatusMessage.value = null
            }
            BiometricPromptOutcome.KeyInvalidated -> {
                _biometricStatusMessage.value = bs.keyInvalidatedMessage
                refreshBiometricState(
                    offerEnrollmentAfterLogin = false,
                    keyInvalidatedNotice = bs.keyInvalidatedMessage
                )
            }
            BiometricPromptOutcome.NoBoundAccount -> {
                _biometricStatusMessage.value = bs.keyInvalidatedMessage
                refreshBiometricState(offerEnrollmentAfterLogin = false)
            }
            is BiometricPromptOutcome.Error -> {
                _biometricStatusMessage.value = if (outcome.isLockout) {
                    bs.lockoutMessage
                } else {
                    outcome.message.ifBlank { bs.cancelledMessage }
                }
            }
        }
    }

    fun handleBiometricEnrollmentError(outcome: BiometricPromptOutcome) {
        val bs = BiometricStrings.get(language.value)
        when (outcome) {
            BiometricPromptOutcome.Cancelled -> _statusMessage.value = bs.cancelledMessage
            BiometricPromptOutcome.KeyInvalidated -> {
                _statusMessage.value = bs.keyInvalidatedMessage
                refreshBiometricState(offerEnrollmentAfterLogin = false, keyInvalidatedNotice = bs.keyInvalidatedMessage)
            }
            is BiometricPromptOutcome.Error -> _statusMessage.value = if (outcome.isLockout) bs.lockoutMessage else outcome.message
            else -> Unit
        }
    }

    fun unlockOwnerViaBiometric() {
        val currentSession = _permissionSession.value
        if (currentSession.accountType == AccountType.EMPLOYEE && currentSession.roleId != "local_cashier") {
            _isAppUnlockedForSession.value = true
            return
        }
        securityService.setCurrentRole(UserRole.OWNER)
        _currentRole.value = UserRole.OWNER
        val u = _firebaseUser.value
        _permissionSession.value = PermissionSession.owner(
            businessId = u?.uid.orEmpty(),
            uid = u?.uid.orEmpty(),
            name = _shopSettings.value.ownerName.ifBlank { "Owner" },
            email = u?.email.orEmpty().ifBlank { _shopSettings.value.ownerEmail }
        )
        viewModelScope.launch(Dispatchers.IO) {
            repository.logAudit(
                action = "OWNER_UNLOCK_BIOMETRIC",
                entityType = "SECURITY",
                entityId = "OWNER",
                summary = "Owner role unlocked with biometrics",
                actorRole = UserRole.OWNER.name
            )
        }
    }

    fun signOutAndSwitchAccount(context: Context) {
        _isAppUnlockedForSession.value = !securityService.isAppLaunchLockEnabled()
        signOut(context)
    }

    fun saveShopSettings(settings: ShopSettings) {
        if (!requirePermissionOrToast(AppPermission.SETTINGS_BUSINESS)) return
        viewModelScope.launch(Dispatchers.IO) {
            securityService.saveShopSettings(settings)
            val saved = securityService.getShopSettings()
            withContext(Dispatchers.Main) {
                _shopSettings.value = saved
                _statusMessage.value = s().msgShopSettingsSaved
            }
            if (saved.onboardingCompleted) {
                lastSyncWasPermissionDenied = false
                setPendingCloudSyncState(pending = true, error = null)
                val user = _firebaseUser.value
                if (user != null) {
                    performCloudProfileSync(
                        user = user,
                        settings = saved,
                        bootstrapState = _accountBootstrapState.value,
                        showSuccessToast = false
                    )
                }
            }
            repository.logAudit(
                action = "SHOP_SETTINGS",
                entityType = "SETTINGS",
                entityId = "SHOP",
                summary = "Updated shop settings (${settings.shopName}, ${settings.currency}, tax=${settings.taxRateBps}bps)",
                actorRole = _currentRole.value.name
            )
            seedBusinessStructureIfNeeded(saved)
            notifyDriveBackupDirty()
        }
    }

    fun setActiveCashierName(name: String) {
        securityService.setActiveCashierName(name)
        _activeCashierName.value = securityService.getActiveCashierName()
    }

    fun saveShopUser(user: ShopUserEntity) {
        viewModelScope.launch {
            val scopedUser = if (user.businessId.isBlank()) {
                user.copy(businessId = activeWorkspaceBusinessId())
            } else user
            runCatching { repository.upsertShopUser(scopedUser, _currentRole.value.name) }
                .onSuccess {
                    _statusMessage.value = "${s().msgSavedUser}: ${scopedUser.name}"
                    notifyDriveBackupDirty()
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun switchToCashier(cashierName: String = _activeCashierName.value) {
        if (securityService.isOwnerPasswordSet() && _permissionSession.value.isOwner) {
            securityService.setCurrentRole(UserRole.CASHIER)
            securityService.setActiveCashierName(cashierName)
            _currentRole.value = UserRole.CASHIER
            _activeCashierName.value = securityService.getActiveCashierName()
            _permissionSession.value = PermissionSession.localCashier(
                name = _activeCashierName.value,
                allowFlexibleSelling = _shopSettings.value.allowCashierFlexibleSelling
            )
        }
    }

    suspend fun unlockOwner(password: String): VerifyPasswordResult {
        if (_permissionSession.value.accountType == AccountType.EMPLOYEE && _permissionSession.value.roleId != "local_cashier") {
            return VerifyPasswordResult.WrongPassword(0)
        }
        val result = withContext(Dispatchers.Default) {
            securityService.verifyOwnerPassword(password)
        }
        if (result is VerifyPasswordResult.Success) {
            securityService.setCurrentRole(UserRole.OWNER)
            _currentRole.value = UserRole.OWNER
            val u = _firebaseUser.value
            _permissionSession.value = PermissionSession.owner(
                businessId = u?.uid.orEmpty(),
                uid = u?.uid.orEmpty(),
                name = _shopSettings.value.ownerName.ifBlank { "Owner" },
                email = u?.email.orEmpty().ifBlank { _shopSettings.value.ownerEmail }
            )
        }
        return result
    }

    suspend fun setOwnerPassword(password: String): Result<Unit> {
        val isCloudEmp = _permissionSession.value.accountType == AccountType.EMPLOYEE &&
            _permissionSession.value.roleId != "local_cashier"
        val result = withContext(Dispatchers.Default) {
            runCatching { securityService.setOwnerPassword(password, keepEmployeeRole = isCloudEmp) }
        }
        if (result.isSuccess) {
            _isOwnerPasswordSet.value = true
            _ownerCredentialType.value = OwnerCredentialType.PASSWORD
            _isAppLaunchLockEnabled.value = securityService.isAppLaunchLockEnabled()
            if (!isCloudEmp) {
                _currentRole.value = UserRole.OWNER
            } else {
                _currentRole.value = UserRole.CASHIER
            }
            viewModelScope.launch(Dispatchers.IO) {
                repository.logAudit(
                    action = "PASSWORD_CHANGE",
                    entityType = "SECURITY",
                    entityId = if (isCloudEmp) _permissionSession.value.actorUid.ifBlank { "EMPLOYEE" } else "OWNER",
                    summary = if (isCloudEmp) "Employee app-lock password updated" else "Owner password updated",
                    actorRole = if (isCloudEmp) _permissionSession.value.roleName else UserRole.OWNER.name
                )
            }
        }
        return result
    }

    suspend fun setOwnerPin(pin: String): Result<Unit> {
        val isCloudEmp = _permissionSession.value.accountType == AccountType.EMPLOYEE &&
            _permissionSession.value.roleId != "local_cashier"
        val result = withContext(Dispatchers.Default) {
            runCatching { securityService.setOwnerPin(pin, keepEmployeeRole = isCloudEmp) }
        }
        if (result.isSuccess) {
            _isOwnerPasswordSet.value = true
            _ownerCredentialType.value = OwnerCredentialType.PIN
            _isAppLaunchLockEnabled.value = securityService.isAppLaunchLockEnabled()
            if (!isCloudEmp) {
                _currentRole.value = UserRole.OWNER
            } else {
                _currentRole.value = UserRole.CASHIER
            }
            viewModelScope.launch(Dispatchers.IO) {
                repository.logAudit(
                    action = "PIN_CHANGE",
                    entityType = "SECURITY",
                    entityId = if (isCloudEmp) _permissionSession.value.actorUid.ifBlank { "EMPLOYEE" } else "OWNER",
                    summary = if (isCloudEmp) "Employee app-lock PIN updated" else "Owner PIN updated",
                    actorRole = if (isCloudEmp) _permissionSession.value.roleName else UserRole.OWNER.name
                )
            }
        }
        return result
    }

    fun setAppLaunchLockEnabled(enabled: Boolean) {
        val isCloudEmp = _permissionSession.value.accountType == AccountType.EMPLOYEE &&
            _permissionSession.value.roleId != "local_cashier"
        securityService.setAppLaunchLockEnabled(enabled)
        _isAppLaunchLockEnabled.value = securityService.isAppLaunchLockEnabled()
        viewModelScope.launch {
            repository.logAudit(
                action = "APP_LOCK_SETTING",
                entityType = "SECURITY",
                entityId = if (isCloudEmp) _permissionSession.value.actorUid.ifBlank { "EMPLOYEE" } else "OWNER",
                summary = "App launch lock set to ${_isAppLaunchLockEnabled.value}",
                actorRole = if (isCloudEmp) _permissionSession.value.roleName else _currentRole.value.name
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
                    _translationState.value = TranslationUiState.Success(
                        TranslatedProductNames(
                            english = translated.english.trim().ifBlank { clean },
                            amharic = translated.amharic.trim().ifBlank { clean },
                            afaanOromo = translated.afaanOromo.trim().ifBlank { clean },
                            fromOfflineGlossary = translated.fromOfflineGlossary
                        )
                    )
                }
                .onFailure {
                    _translationState.value = TranslationUiState.Success(
                        TranslatedProductNames(
                            english = clean,
                            amharic = clean,
                            afaanOromo = clean,
                            fromOfflineGlossary = true
                        )
                    )
                }
        }
    }

    private fun canAllowNegativeStock(): Boolean =
        _currentRole.value == UserRole.OWNER && _shopSettings.value.allowNegativeStock

    fun canUseFlexibleSelling(): Boolean =
        _currentRole.value == UserRole.OWNER ||
            !_isOwnerPasswordSet.value ||
            _shopSettings.value.allowCashierFlexibleSelling

    private fun reservedMilliForProduct(
        lines: List<CartLine>,
        productId: Long,
        excludeLineId: String? = null
    ): Long = lines
        .filter { it.product.id == productId && it.isQuantityKnown && it.lineId != excludeLineId }
        .sumOf { it.effectiveQuantityMilli }

    fun addToCart(product: ProductEntity) {
        val profile = activeCategoryProfile.value
        if (profile.rules.blockExpiredSale &&
            CategoryProfileRegistry.expiryStatus(
                expiryDateMs = product.expiryDateMs,
                warnBeforeDays = profile.rules.warnsBeforeExpiryDays
            ) == ExpiryStatus.EXPIRED
        ) {
            _statusMessage.value = "${profile.terms.expiredLabel.resolve(language.value)}: ${product.displayName(language.value.code)} cannot be sold."
            return
        }
        val allowNegative = canAllowNegativeStock()
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id && !it.isFlexible }
        val otherReserved = reservedMilliForProduct(
            lines = current,
            productId = product.id,
            excludeLineId = if (idx >= 0) current[idx].lineId else null
        )
        if (idx >= 0) {
            val existing = current[idx]
            val nextMilli = existing.effectiveQuantityMilli + 1000L
            if (otherReserved + nextMilli <= product.stockQtyMilli || allowNegative) {
                current[idx] = existing.copy(
                    quantity = existing.quantity + 1,
                    quantityMilli = null
                )
            } else {
                _statusMessage.value = "${s().msgInsufficientStock}: ${UnitConversionCalculator.formatScaledMilli(product.stockQtyMilli)} (${product.name})"
            }
        } else {
            if (otherReserved + 1000L <= product.stockQtyMilli || allowNegative) {
                current += CartLine(
                    product = product,
                    quantity = 1,
                    lineId = "${product.id}_normal",
                    quantityMilli = null
                )
            } else {
                _statusMessage.value = "${product.name} ${s().msgOutOfStock}"
            }
        }
        _cart.value = current
    }

    fun addFlexibleLineToCart(product: ProductEntity) {
        if (!canUseFlexibleSelling()) {
            _statusMessage.value = s().msgOwnerPermRequiredFlex
            return
        }
        val profile = activeCategoryProfile.value
        if (profile.rules.blockExpiredSale &&
            CategoryProfileRegistry.expiryStatus(
                expiryDateMs = product.expiryDateMs,
                warnBeforeDays = profile.rules.warnsBeforeExpiryDays
            ) == ExpiryStatus.EXPIRED
        ) {
            _statusMessage.value = "${profile.terms.expiredLabel.resolve(language.value)}: ${product.displayName(language.value.code)} cannot be sold."
            return
        }
        val current = _cart.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.product.id == product.id }
        if (existingIdx >= 0) {
            toggleLineFlexibleMode(current[existingIdx].lineId, true)
            return
        }
        if (product.stockQtyMilli < 1000L && !canAllowNegativeStock()) {
            _statusMessage.value = "${product.name} ${s().msgOutOfStock}"
            return
        }
        current += CartLine(
            product = product,
            quantity = 1,
            lineId = "${product.id}_flex_${UUID.randomUUID().toString().take(6)}",
            quantityMilli = 1000L,
            isFlexible = true,
            customPriceCents = product.sellPriceCents.takeIf { it > 0L },
            isQuantityKnown = true,
            portionLabel = ""
        )
        _cart.value = current
    }

    fun toggleLineFlexibleMode(lineId: String, flexible: Boolean) {
        if (flexible && !canUseFlexibleSelling()) {
            _statusMessage.value = s().msgOwnerPermRequiredFlex
            return
        }
        val allowNegative = canAllowNegativeStock()
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.lineId == lineId }
        if (idx < 0) return
        val line = current[idx]
        if (flexible) {
            val initialMilli = line.effectiveQuantityMilli.takeIf { it > 0L } ?: 1000L
            current[idx] = line.copy(
                isFlexible = true,
                customPriceCents = (line.customPriceCents ?: line.lineTotalCents).takeIf { it > 0L },
                quantityMilli = initialMilli,
                isQuantityKnown = true,
                portionLabel = ""
            )
        } else {
            val existingNormalIdx = current.indexOfFirst {
                it.product.id == line.product.id && !it.isFlexible && it.lineId != lineId
            }
            val resetQty = (line.effectiveQuantityMilli / 1000L).toInt().coerceAtLeast(1)
            val resetMilli = resetQty.toLong() * 1000L
            if (existingNormalIdx >= 0) {
                val targetNormal = current[existingNormalIdx]
                val combinedMilli = targetNormal.effectiveQuantityMilli + resetMilli
                val otherReserved = reservedMilliForProduct(current, line.product.id, targetNormal.lineId) -
                    (if (line.isQuantityKnown) line.effectiveQuantityMilli else 0L)
                if (otherReserved + combinedMilli <= line.product.stockQtyMilli || allowNegative) {
                    current[existingNormalIdx] = targetNormal.copy(
                        quantity = UnitConversionCalculator.toCompatInt(combinedMilli),
                        quantityMilli = null
                    )
                    current.removeAt(idx)
                } else {
                    current.removeAt(idx)
                }
            } else {
                val otherReserved = reservedMilliForProduct(current, line.product.id, lineId)
                val maxAllowedWhole = ((line.product.stockQtyMilli - otherReserved).coerceAtLeast(0L) / 1000L).toInt()
                val safeQty = if (allowNegative) resetQty else resetQty.coerceAtMost(maxAllowedWhole.coerceAtLeast(1))
                current[idx] = line.copy(
                    lineId = "${line.product.id}_normal",
                    quantity = safeQty,
                    quantityMilli = null,
                    isFlexible = false,
                    customPriceCents = null,
                    isQuantityKnown = true,
                    portionLabel = ""
                )
            }
        }
        _cart.value = current
    }

    fun updateFlexibleLine(
        lineId: String,
        customPriceCents: Long?,
        quantityMilli: Long?,
        isQuantityKnown: Boolean,
        portionLabel: String
    ) {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.lineId == lineId }
        if (idx < 0) return
        val line = current[idx]
        val resolvedMilli = (quantityMilli ?: line.effectiveQuantityMilli).coerceAtLeast(1000L)
        current[idx] = line.copy(
            isFlexible = true,
            customPriceCents = customPriceCents,
            quantityMilli = resolvedMilli,
            quantity = UnitConversionCalculator.toCompatInt(resolvedMilli),
            isQuantityKnown = true,
            portionLabel = ""
        )
        _cart.value = current
    }

    fun removeCartLine(lineId: String) {
        _cart.value = _cart.value.filterNot { it.lineId == lineId }
    }

    fun updateCartQty(productId: Long, nextQty: Int) {
        val allowNegative = canAllowNegativeStock()
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == productId }
        if (idx < 0) return
        val line = current[idx]
        if (nextQty <= 0) {
            current.removeAt(idx)
        } else {
            val nextMilli = nextQty.toLong() * 1000L
            val otherReserved = reservedMilliForProduct(current, productId, line.lineId)
            if (otherReserved + nextMilli <= line.product.stockQtyMilli || allowNegative) {
                current[idx] = line.copy(
                    quantity = nextQty,
                    quantityMilli = if (line.isFlexible) nextMilli else null
                )
            } else {
                _statusMessage.value = "${s().msgInsufficientStock}: ${UnitConversionCalculator.formatScaledMilli(line.product.stockQtyMilli)}"
            }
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
                _statusMessage.value = "${s().msgNoProductMatchesCode}: $code"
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
        if (lines.isEmpty() || _isCheckingOut.value) return
        if (!requirePermissionOrToast(AppPermission.SALES_CREATE)) return
        if (discountCents > 0L && !requirePermissionOrToast(AppPermission.SALES_APPLY_DISCOUNT)) return
        val profile = activeCategoryProfile.value
        if (profile.rules.blockExpiredSale) {
            val expiredItem = lines.firstOrNull { line ->
                CategoryProfileRegistry.expiryStatus(
                    expiryDateMs = line.product.expiryDateMs,
                    warnBeforeDays = profile.rules.warnsBeforeExpiryDays
                ) == ExpiryStatus.EXPIRED
            }
            if (expiredItem != null) {
                _statusMessage.value = "Remove expired ${profile.terms.itemSingular.resolve(language.value).lowercase()} (${expiredItem.product.displayName(language.value.code)}) before checkout."
                return
            }
        }
        val settings = _shopSettings.value
        val actor = _permissionSession.value
        val cashier = if (actor.accountType == AccountType.EMPLOYEE && actor.roleId != "local_cashier") {
            actor.actorName.ifBlank { actor.actorEmail.ifBlank { actor.roleName } }
        } else if (_currentRole.value == UserRole.OWNER) {
            settings.ownerName.ifBlank { "Owner" }
        } else {
            _activeCashierName.value.ifBlank { "Cashier" }
        }
        val allowFlex = canUseFlexibleSelling()
        _isCheckingOut.value = true
        viewModelScope.launch {
            try {
                runCatching {
                    repository.completeSale(
                        items = lines.map {
                            CartRequestItem(
                                productId = it.product.id,
                                quantity = it.quantity,
                                quantityMilli = it.effectiveQuantityMilli,
                                isFlexibleSale = it.isFlexible,
                                customTotalPriceCents = it.customPriceCents,
                                isQuantityKnown = true,
                                portionLabel = ""
                            )
                        },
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
                        allowNegativeStock = canAllowNegativeStock(),
                        costingMethod = settings.costingMethod,
                        allowFlexibleOverride = allowFlex,
                        actorUid = actor.actorUid,
                        branchId = effectiveBranchKey(_activeBranchKey.value.ifBlank { actor.branchId }, branches.value),
                        departmentId = actor.departmentId,
                        businessId = activeWorkspaceBusinessId().ifBlank { "default_business" },
                        isMainBranch = isMainActiveBranch(effectiveBranchKey(_activeBranchKey.value.ifBlank { actor.branchId }, branches.value), branches.value),
                        multiBranchEnabled = effectiveMultiBranch()
                    )
                }.onSuccess { receipt ->
                    _lastReceipt.value = receipt
                    _cart.value = emptyList()
                    _activeIdempotencyKey.value = UUID.randomUUID().toString()
                    refreshOrganizationSummary(receipt.sale.businessId.ifBlank { activeWorkspaceBusinessId() })
                    refreshReports()
                    notifyDriveBackupDirty()
                    if (actor.businessId.isNotBlank() && _firebaseUser.value != null) {
                        val saleJson = org.json.JSONObject().apply {
                            put("receiptNumber", receipt.sale.receiptNumber)
                            put("status", receipt.sale.status)
                            put("totalCents", receipt.sale.totalCents)
                            put("subtotalCents", receipt.sale.subtotalCents)
                            put("discountCents", receipt.sale.discountCents)
                            put("taxCents", receipt.sale.taxCents)
                            put("paymentMethod", receipt.sale.paymentMethod)
                            put("cashierName", receipt.sale.cashierName)
                            put("branchId", receipt.sale.branchId)
                            put("departmentId", receipt.sale.departmentId)
                            put("saleCreatedAtMs", receipt.sale.createdAt)
                        }.toString()
                        launch(Dispatchers.IO) {
                            enqueueSyncAndSchedule(
                                businessId = actor.businessId,
                                entityType = SyncEntityType.SALE,
                                entityId = receipt.sale.receiptNumber.ifBlank { receipt.sale.id.toString() },
                                operationType = SyncOperationType.CREATE,
                                payloadJson = saleJson,
                                operationId = "sale_create_${receipt.sale.idempotencyKey}"
                            )
                            employeeCloudSync.syncSale(actor.businessId, actor, receipt.sale)
                        }
                    }
                    onCompleted(receipt)
                }.onFailure { err ->
                    _statusMessage.value = err.message ?: s().msgCheckoutFailed
                }
            } finally {
                _isCheckingOut.value = false
            }
        }
    }

    fun openReceipt(saleId: Long) {
        viewModelScope.launch {
            _lastReceipt.value = repository.getSaleReceipt(saleId)
        }
    }

    fun refundSale(saleId: Long, reason: String) {
        if (!requirePermissionOrToast(AppPermission.SALES_PROCESS_RETURN)) return
        viewModelScope.launch {
            runCatching {
                val actor = _permissionSession.value
                repository.refundSale(saleId, reason, "${actor.actorName} (${actor.roleName})")
            }.onSuccess {
                val actor = _permissionSession.value
                if (actor.businessId.isNotBlank() && _firebaseUser.value != null) {
                    val auditJson = org.json.JSONObject().apply {
                        put("action", "SALE_REFUNDED")
                        put("summary", "Refunded sale #$saleId: $reason")
                        put("actorRole", actor.roleName)
                        put("branchId", actor.branchId)
                        put("departmentId", actor.departmentId)
                    }.toString()
                    launch(Dispatchers.IO) {
                        enqueueSyncAndSchedule(
                            businessId = actor.businessId,
                            entityType = SyncEntityType.AUDIT_LOG,
                            entityId = "refund_${saleId}_${System.currentTimeMillis()}",
                            operationType = SyncOperationType.CREATE,
                            payloadJson = auditJson
                        )
                        employeeCloudSync.syncAuditLog(actor.businessId, actor, "SALE_REFUNDED", "Refunded sale #$saleId: $reason")
                    }
                }
                refreshOrganizationSummary(activeWorkspaceBusinessId().ifBlank { "default_business" })
                refreshReports()
                notifyDriveBackupDirty()
                _statusMessage.value = s().msgSaleRefunded
            }.onFailure {
                _statusMessage.value = it.message ?: s().msgRefundFailed
            }
        }
    }

    fun dismissReceipt() {
        _lastReceipt.value = null
    }

    fun saveProduct(product: ProductEntity) {
        val requiredPerm = if (product.id == 0L) AppPermission.PRODUCTS_CREATE else AppPermission.PRODUCTS_EDIT
        if (!requirePermissionOrToast(requiredPerm)) return
        val activeLang = language.value
        val glossary = translationService.matchLocalGlossary(product.name)
        val trimmedName = product.name.trim()
        val activeBiz = activeWorkspaceBusinessId().ifBlank { "default_business" }
        val prepared = product.copy(
            businessId = product.businessId.ifBlank { activeBiz },
            name = trimmedName,
            nameEn = product.nameEn.trim().ifBlank {
                glossary?.english ?: trimmedName
            },
            nameAm = product.nameAm.trim().ifBlank {
                glossary?.amharic ?: trimmedName
            },
            nameOm = product.nameOm.trim().ifBlank {
                glossary?.afaanOromo ?: trimmedName
            }
        )
        val rawNeedsAi = product.nameEn.isBlank() || product.nameAm.isBlank() || product.nameOm.isBlank()
        val effectiveStockMilli = if (prepared.stockQtyMilli == 0L && prepared.stockQty != 0) {
            prepared.stockQty.toLong() * 1000L
        } else {
            prepared.stockQtyMilli
        }
        viewModelScope.launch {
            runCatching { repository.upsertProduct(prepared, _currentRole.value.name) }
                .onSuccess { savedId ->
                    val branchKey = effectiveBranchKey(_activeBranchKey.value, branches.value)
                    if (effectiveMultiBranch() && branchKey.isNotBlank() && activeBiz.isNotBlank()) {
                        organizationRepository.setBranchStock(
                            businessId = activeBiz,
                            branchKey = branchKey,
                            productId = savedId,
                            productName = trimmedName,
                            qtyMilli = effectiveStockMilli,
                            lowStockThresholdMilli = prepared.lowStockThreshold.toLong() * 1000L,
                            actorRole = _currentRole.value.name
                        )
                        refreshOrganizationSummary(activeBiz)
                    }
                    refreshReports()
                    notifyDriveBackupDirty()
                    _statusMessage.value = "${s().msgSavedProduct}: ${prepared.displayName(activeLang.code)}"
                    if (_firebaseUser.value != null) {
                        val biz = currentBusinessId()
                        if (biz.isNotBlank()) {
                            launch(Dispatchers.IO) {
                                db.productDao().getById(savedId)?.let { employeeCloudSync.syncProduct(biz, it) }
                            }
                        }
                    }
                    if (rawNeedsAi && glossary == null) {
                        launch {
                            translationService.translateProductName(trimmedName)
                                .onSuccess { t ->
                                    repository.updateProductTranslations(
                                        productId = savedId,
                                        nameEn = product.nameEn.trim().ifBlank { t.english.trim().ifBlank { trimmedName } },
                                        nameAm = product.nameAm.trim().ifBlank { t.amharic.trim().ifBlank { trimmedName } },
                                        nameOm = product.nameOm.trim().ifBlank { t.afaanOromo.trim().ifBlank { trimmedName } }
                                    )
                                }
                                .onFailure {
                                    repository.updateProductTranslations(
                                        productId = savedId,
                                        nameEn = product.nameEn.trim().ifBlank { trimmedName },
                                        nameAm = product.nameAm.trim().ifBlank { trimmedName },
                                        nameOm = product.nameOm.trim().ifBlank { trimmedName }
                                    )
                                }
                        }
                    }
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun toggleProductActive(product: ProductEntity) {
        if (!requirePermissionOrToast(AppPermission.PRODUCTS_EDIT)) return
        viewModelScope.launch {
            repository.setProductActive(product.id, !product.isActive, _currentRole.value.name)
            if (_firebaseUser.value != null) {
                val biz = currentBusinessId()
                if (biz.isNotBlank()) {
                    launch(Dispatchers.IO) {
                        db.productDao().getById(product.id)?.let { employeeCloudSync.syncProduct(biz, it) }
                    }
                }
            }
            refreshReports()
            notifyDriveBackupDirty()
        }
    }

    fun deleteProduct(product: ProductEntity) {
        if (_currentRole.value != UserRole.OWNER && !requirePermissionOrToast(AppPermission.PRODUCTS_EDIT)) return
        viewModelScope.launch {
            runCatching { repository.deleteProduct(product.id, _currentRole.value.name) }
                .onSuccess { deleted ->
                    if (deleted) {
                        if (_firebaseUser.value != null) {
                            val biz = currentBusinessId()
                            if (biz.isNotBlank()) {
                                launch(Dispatchers.IO) { employeeCloudSync.deleteRemoteProduct(biz, product) }
                            }
                        }
                        refreshReports()
                        notifyDriveBackupDirty()
                        _statusMessage.value = "Deleted item: ${product.displayName(language.value.code)}"
                    }
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to delete item." }
        }
    }

    fun saveCategory(name: String, colorHex: String = "#115E59") {
        if (name.isBlank()) return
        if (!requirePermissionOrToast(AppPermission.PRODUCTS_CREATE)) return
        viewModelScope.launch {
            val cat = CategoryEntity(name = name.trim(), colorHex = colorHex)
            repository.upsertCategory(cat)
            if (_firebaseUser.value != null) {
                val biz = currentBusinessId()
                if (biz.isNotBlank()) {
                    launch(Dispatchers.IO) { employeeCloudSync.syncCategory(biz, cat) }
                }
            }
            notifyDriveBackupDirty()
        }
    }

    fun adjustStock(productId: Long, delta: Int, note: String, reasonLabel: String) {
        adjustStockMilli(productId, delta.toLong() * 1000L, note, reasonLabel)
    }

    fun adjustStockMilli(productId: Long, deltaMilli: Long, note: String, reasonLabel: String) {
        if (!requirePermissionOrToast(AppPermission.INVENTORY_ADJUST)) return
        val activeBiz = activeWorkspaceBusinessId().ifBlank { "default_business" }
        val branchKey = effectiveBranchKey(_activeBranchKey.value, branches.value)
        val isMain = isMainActiveBranch(branchKey, branches.value)
        val multiBranch = effectiveMultiBranch()
        viewModelScope.launch {
            runCatching {
                repository.adjustStockMilli(
                    productId = productId,
                    deltaQtyMilli = deltaMilli,
                    actorRole = _currentRole.value.name,
                    note = note,
                    reasonLabel = reasonLabel,
                    allowNegativeStock = canAllowNegativeStock(),
                    businessId = activeBiz,
                    branchId = branchKey,
                    isMainBranch = isMain,
                    multiBranchEnabled = multiBranch
                )
            }.onSuccess {
                val updatedProduct = withContext(Dispatchers.IO) { db.productDao().getById(productId) }
                if (multiBranch && branchKey.isNotBlank()) {
                    refreshOrganizationSummary(activeBiz)
                }
                if (_firebaseUser.value != null) {
                    val biz = currentBusinessId()
                    if (biz.isNotBlank() && updatedProduct != null) {
                        launch(Dispatchers.IO) {
                            employeeCloudSync.syncProduct(biz, updatedProduct)
                        }
                    }
                }
                refreshReports()
                notifyDriveBackupDirty()
                _statusMessage.value = s().msgStockUpdated
            }.onFailure {
                _statusMessage.value = it.message ?: s().msgStockAdjustFailed
            }
        }
    }

    fun reconcileFlexibleSaleItem(saleItemId: Long, actualQtyMilli: Long, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.reconcileFlexibleSaleItem(
                    saleItemId = saleItemId,
                    actualQtyMilli = actualQtyMilli,
                    actorRole = _currentRole.value.name,
                    allowNegativeStock = canAllowNegativeStock(),
                    costingMethod = _shopSettings.value.costingMethod
                )
            }.onSuccess {
                refreshReports()
                notifyDriveBackupDirty()
                _statusMessage.value = s().msgStockReconciled
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.message ?: s().msgReconcileFailed
            }
        }
    }

    fun saveSupplier(supplier: SupplierEntity) {
        val activeBiz = accountingBusinessId()
        val scoped = supplier.copy(businessId = supplier.businessId.ifBlank { activeBiz })
        viewModelScope.launch {
            runCatching { repository.upsertSupplier(scoped) }
                .onSuccess {
                    notifyDriveBackupDirty()
                    _statusMessage.value = s().msgSupplierSaved
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun createPurchaseOrder(supplierId: Long, items: List<PurchaseOrderDraftItem>, note: String) {
        viewModelScope.launch {
            runCatching { repository.createPurchaseOrder(supplierId, items, note) }
                .onSuccess {
                    notifyDriveBackupDirty()
                    _statusMessage.value = s().msgPoCreated
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun receivePurchaseOrder(purchaseId: Long, paidNowCents: Long, method: String) {
        viewModelScope.launch {
            runCatching {
                repository.receivePurchaseOrder(
                    purchaseId = purchaseId,
                    paidNowCents = paidNowCents,
                    paymentMethod = method,
                    actorRole = _currentRole.value.name,
                    costingMethod = _shopSettings.value.costingMethod
                )
            }.onSuccess {
                refreshReports()
                notifyDriveBackupDirty()
                _statusMessage.value = s().msgStockReceived
            }.onFailure { _statusMessage.value = it.message }
        }
    }

    fun paySupplier(supplierId: Long, amountCents: Long, method: String, note: String) {
        viewModelScope.launch {
            runCatching { repository.recordSupplierPayment(supplierId, amountCents, method, note) }
                .onSuccess {
                    refreshReports()
                    notifyDriveBackupDirty()
                    _statusMessage.value = s().msgSupplierPaymentRecorded
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun saveCustomer(customer: CustomerEntity) {
        val activeBiz = accountingBusinessId()
        val scoped = customer.copy(businessId = customer.businessId.ifBlank { activeBiz })
        viewModelScope.launch {
            runCatching { repository.upsertCustomer(scoped) }
                .onSuccess {
                    if (_firebaseUser.value != null) {
                        val biz = currentBusinessId()
                        if (biz.isNotBlank()) {
                            launch(Dispatchers.IO) { employeeCloudSync.syncCustomer(biz, scoped) }
                        }
                    }
                    notifyDriveBackupDirty()
                    _statusMessage.value = s().msgCustomerSaved
                }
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
                    notifyDriveBackupDirty()
                    _statusMessage.value = s().msgRepaymentRecorded
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun addExpense(category: String, description: String, amountCents: Long, method: String, incurredAt: Long, notes: String) {
        if (!requirePermissionOrToast(AppPermission.FINANCIAL_RECORD_EXPENSES)) return
        val activeBiz = accountingBusinessId()
        val activeBranch = effectiveBranchKey(_activeBranchKey.value, branches.value)
        viewModelScope.launch {
            val expense = ExpenseEntity(
                category = category.trim(),
                description = description.trim(),
                amountCents = amountCents,
                paymentMethod = method,
                notes = notes.trim(),
                businessId = activeBiz,
                branchId = activeBranch,
                incurredAt = incurredAt
            )
            runCatching {
                repository.addExpense(expense)
            }.onSuccess {
                if (_firebaseUser.value != null) {
                    val biz = currentBusinessId()
                    if (biz.isNotBlank()) {
                        launch(Dispatchers.IO) { employeeCloudSync.syncExpense(biz, expense) }
                    }
                }
                refreshReports()
                notifyDriveBackupDirty()
                _statusMessage.value = s().msgExpenseRecorded
            }.onFailure { _statusMessage.value = it.message }
        }
    }

    fun loadSampleShopData() {
        // Sample catalog loading is disabled.
    }

    fun setReportCalendarMode(mode: ReportCalendarMode) {
        if (_reportCalendarMode.value != mode) {
            _reportCalendarMode.value = mode
            refreshReports(lastCustomStartMs, lastCustomEndMs)
        }
    }

    fun selectReportPeriod(period: ReportPeriod, customStartMs: Long? = null, customEndMs: Long? = null) {
        _reportPeriod.value = period
        if (period == ReportPeriod.CUSTOM) {
            if (customStartMs != null) lastCustomStartMs = customStartMs
            if (customEndMs != null) lastCustomEndMs = customEndMs
        }
        refreshReports(customStartMs ?: lastCustomStartMs, customEndMs ?: lastCustomEndMs)
    }

    fun refreshReports(customStartMs: Long? = null, customEndMs: Long? = null) {
        refreshReportsJob?.cancel()
        val bizId = _activeBusinessId.value.ifBlank { businesses.value.firstOrNull { it.isDefault }?.businessId.orEmpty() }
        val isDefaultBiz = isDefaultActiveBusiness(bizId, businesses.value)
        val branchList = branches.value
        val branchId = effectiveBranchKey(_activeBranchKey.value, branchList)
        val isMainBranch = isMainActiveBranch(branchId, branchList)
        val multiBranch = effectiveMultiBranch()
        refreshReportsJob = viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val startOfToday = startOfDayMillis(now)
            val today = repository.computeReportSnapshot(
                startMs = startOfToday,
                endMs = now,
                businessId = bizId,
                isDefaultBusiness = isDefaultBiz,
                branchId = branchId,
                isMainBranch = isMainBranch,
                multiBranchEnabled = multiBranch
            )

            val period = _reportPeriod.value
            val effectiveCustomStart = customStartMs ?: lastCustomStartMs
            val effectiveCustomEnd = customEndMs ?: lastCustomEndMs
            val periodSnap = if (period == ReportPeriod.TODAY && customStartMs == null && customEndMs == null) {
                today
            } else {
                val (start, end) = resolvePeriodBounds(
                    period = period,
                    calendarMode = _reportCalendarMode.value,
                    now = now,
                    customStartMs = effectiveCustomStart,
                    customEndMs = effectiveCustomEnd
                )
                repository.computeReportSnapshot(
                    startMs = start,
                    endMs = end,
                    businessId = bizId,
                    isDefaultBusiness = isDefaultBiz,
                    branchId = branchId,
                    isMainBranch = isMainBranch,
                    multiBranchEnabled = multiBranch
                )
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
                val settings = _shopSettings.value
                val payload = repository.exportBackupSnapshot(settings.shopName, settings)
                withContext(Dispatchers.IO) {
                    backupService.saveEncryptedBackupToAppStorage(passphrase, payload)
                }
            }.onSuccess { file ->
                refreshBackupsList()
                _statusMessage.value = "${s().msgBackupCreated}: ${file.name}"
                onCreated(file)
            }.onFailure {
                _statusMessage.value = it.message ?: s().msgBackupFailed
            }
        }
    }

    fun exportEncryptedBackupToUri(passphrase: String, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val settings = _shopSettings.value
                val payload = repository.exportBackupSnapshot(settings.shopName, settings)
                withContext(Dispatchers.IO) {
                    val encrypted = backupService.encryptBackup(passphrase, payload)
                    backupService.writeTextToUri(uri, encrypted)
                }
            }.onSuccess {
                _statusMessage.value = s().msgBackupExported
            }.onFailure {
                _statusMessage.value = it.message ?: s().msgExportFailed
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
                _statusMessage.value = "${s().msgDecryptFailed}: ${it.message ?: s().msgDecryptFailed}"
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
                _statusMessage.value = "${s().msgDecryptFailed}: ${it.message ?: s().msgDecryptFailed}"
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
                val verification = repository.restoreBackupSnapshotTransactional(inspection.payload, _currentRole.value.name)
                inspection.payload.shopSettings?.let { restoredSettings ->
                    val signedEmail = _firebaseUser.value?.email.orEmpty()
                    val merged = restoredSettings.copy(
                        onboardingCompleted = true,
                        ownerEmail = signedEmail.ifBlank { restoredSettings.ownerEmail }
                    )
                    withContext(Dispatchers.IO) {
                        securityService.saveShopSettings(merged)
                    }
                    _shopSettings.value = merged
                    val user = _firebaseUser.value
                    if (user != null) {
                        lastSyncWasPermissionDenied = false
                        setPendingCloudSyncState(pending = true, error = null)
                        performCloudProfileSync(
                            user = user,
                            settings = merged,
                            bootstrapState = _accountBootstrapState.value,
                            showSuccessToast = false
                        )
                    }
                }
                verification
            }.onSuccess { verification ->
                _pendingRestoreInspection.value = null
                _freshInstallDrivePromptBackup.value = null
                refreshReports()
                _statusMessage.value = if (verification.verified) {
                    "${s().msgRestoreVerified}: ${verification.actualTotalRecords}/${verification.expectedTotalRecords}"
                } else {
                    "${s().msgRestoreMismatch} (${verification.actualTotalRecords}/${verification.expectedTotalRecords})"
                }
            }.onFailure {
                _statusMessage.value = "${s().msgRestoreFailed}: ${it.message}"
            }
        }
    }

    // --- Google Drive Auto-Backup ($0 Server Cost) ---

    private fun notifyDriveBackupDirty(immediate: Boolean = false) {
        val status = securityService.getDriveBackupStatus()
        if (!status.enabled) return
        val app = getApplication<Application>()
        runCatching {
            GoogleDriveBackupScheduler.ensureDailyBackupScheduled(app)
            GoogleDriveBackupScheduler.scheduleDebouncedBackup(app, immediate = immediate)
        }
    }

    private fun authorizeDriveAndRun(
        allowUiConsent: Boolean = true,
        onAuthorized: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isDriveBusy.value = true
            when (val auth = GoogleDriveAuthHelper.requestDriveAccessToken(getApplication())) {
                is DriveAuthOutcome.Authorized -> {
                    cachedDriveAccessToken = auth.accessToken
                    _isDriveBusy.value = false
                    onAuthorized(auth.accessToken)
                }
                is DriveAuthOutcome.NeedsUserConsent -> {
                    _isDriveBusy.value = false
                    if (allowUiConsent) {
                        pendingDriveConsentCallback = onAuthorized
                        _pendingDriveConsentIntent.value = auth.intentSender
                    } else {
                        securityService.updateDriveBackupStatus(DriveBackupSyncStatus.NEEDS_PERMISSION)
                        _driveBackupStatus.value = securityService.getDriveBackupStatus()
                    }
                }
                is DriveAuthOutcome.Error -> {
                    _isDriveBusy.value = false
                    _statusMessage.value = auth.message
                }
            }
        }
    }

    fun handleDriveConsentActivityResult(resultCode: Int, data: Intent?) {
        _pendingDriveConsentIntent.value = null
        val callback = pendingDriveConsentCallback
        pendingDriveConsentCallback = null
        if (resultCode != Activity.RESULT_OK) {
            return
        }
        GoogleDriveAuthHelper.extractAccessTokenFromIntent(getApplication(), data)
            .onSuccess { token ->
                cachedDriveAccessToken = token
                if (securityService.getDriveBackupStatus().enabled) {
                    securityService.updateDriveBackupStatus(DriveBackupSyncStatus.IDLE, errorMessage = "")
                    _driveBackupStatus.value = securityService.getDriveBackupStatus()
                }
                callback?.invoke(token)
            }
            .onFailure { err ->
                _statusMessage.value = err.message ?: s().msgBackupFailed
            }
    }

    fun requestEnableDriveAutoBackup() {
        authorizeDriveAndRun(allowUiConsent = true) {
            _showDriveSetupPasswordDialog.value = true
        }
    }

    fun dismissDriveSetupPasswordDialog() {
        _showDriveSetupPasswordDialog.value = false
    }

    fun confirmEnableDriveAutoBackup(passphrase: String) {
        val email = _firebaseUser.value?.email.orEmpty().ifBlank { _shopSettings.value.ownerEmail }
        viewModelScope.launch {
            runCatching {
                securityService.enableDriveAutoBackup(passphrase, email)
            }.onSuccess {
                _showDriveSetupPasswordDialog.value = false
                _driveBackupStatus.value = securityService.getDriveBackupStatus()
                runCatching { GoogleDriveBackupScheduler.ensureDailyBackupScheduled(getApplication()) }
                backUpToGoogleDriveNow()
            }.onFailure { err ->
                _statusMessage.value = err.message ?: s().msgBackupFailed
            }
        }
    }

    fun backUpToGoogleDriveNow() {
        val existingToken = cachedDriveAccessToken
        if (!existingToken.isNullOrBlank()) {
            executeForegroundDriveUpload(existingToken, allowRetryAuth = true)
        } else {
            authorizeDriveAndRun(allowUiConsent = true) { token ->
                executeForegroundDriveUpload(token, allowRetryAuth = false)
            }
        }
    }

    private fun executeForegroundDriveUpload(token: String, allowRetryAuth: Boolean) {
        viewModelScope.launch {
            _isDriveBusy.value = true
            _driveBackupStatus.value = securityService.getDriveBackupStatus()
                .copy(syncStatus = DriveBackupSyncStatus.BACKING_UP)
            val result = GoogleDriveBackupSyncRunner.executeUpload(
                context = getApplication(),
                repository = repository,
                securityService = securityService,
                backupService = backupService,
                driveClient = driveBackupClient,
                preAuthorizedToken = token
            )
            _isDriveBusy.value = false
            _driveBackupStatus.value = securityService.getDriveBackupStatus()
            when (result) {
                is DriveSyncExecutionResult.Uploaded -> {
                    _statusMessage.value = s().driveBackupSuccessMsg
                }
                DriveSyncExecutionResult.SkippedDisabledOrEmpty -> Unit
                is DriveSyncExecutionResult.NeedsPermission -> {
                    cachedDriveAccessToken = null
                    if (allowRetryAuth) {
                        authorizeDriveAndRun(allowUiConsent = true) { freshToken ->
                            executeForegroundDriveUpload(freshToken, allowRetryAuth = false)
                        }
                    }
                }
                is DriveSyncExecutionResult.RetryableFailure -> {
                    _statusMessage.value = result.reason
                }
                is DriveSyncExecutionResult.PermanentFailure -> {
                    _statusMessage.value = result.reason
                }
            }
        }
    }

    fun disableDriveAutoBackup() {
        securityService.disableDriveAutoBackup()
        _driveBackupStatus.value = securityService.getDriveBackupStatus()
        runCatching { GoogleDriveBackupScheduler.cancelAll(getApplication()) }
        _statusMessage.value = s().driveBackupDisabledMsg
    }

    fun openDriveRestoreFlow() {
        _driveRestoreError.value = null
        _showDriveRestoreDialog.value = true
        val existing = _freshInstallDrivePromptBackup.value
        _freshInstallDrivePromptBackup.value = null
        if (existing != null && _driveBackupsList.value.isEmpty()) {
            _driveBackupsList.value = listOf(existing)
        }
        authorizeDriveAndRun(allowUiConsent = true) { token ->
            loadDriveBackupsList(token, allowRetryAuth = true)
        }
    }

    fun dismissDriveRestoreDialog() {
        _showDriveRestoreDialog.value = false
        _driveRestoreError.value = null
    }

    private fun loadDriveBackupsList(token: String, allowRetryAuth: Boolean) {
        viewModelScope.launch {
            _isDriveBusy.value = true
            _driveRestoreError.value = null
            runCatching {
                driveBackupClient.listBackups(token)
            }.onSuccess { files ->
                _isDriveBusy.value = false
                _driveBackupsList.value = files
            }.onFailure { err ->
                _isDriveBusy.value = false
                if (err is DriveAuthException && allowRetryAuth) {
                    cachedDriveAccessToken = null
                    authorizeDriveAndRun(allowUiConsent = true) { fresh ->
                        loadDriveBackupsList(fresh, allowRetryAuth = false)
                    }
                } else {
                    _driveRestoreError.value = err.message ?: s().driveDownloadFailedMsg
                }
            }
        }
    }

    fun unlockAndInspectDriveBackup(meta: DriveBackupFileMeta, passphrase: String) {
        _driveRestoreError.value = null
        val token = cachedDriveAccessToken
        if (token.isNullOrBlank()) {
            authorizeDriveAndRun(allowUiConsent = true) { fresh ->
                downloadAndInspectDriveBackup(fresh, meta, passphrase)
            }
        } else {
            downloadAndInspectDriveBackup(token, meta, passphrase)
        }
    }

    private fun downloadAndInspectDriveBackup(
        token: String,
        meta: DriveBackupFileMeta,
        passphrase: String
    ) {
        viewModelScope.launch {
            _isDriveBusy.value = true
            _driveRestoreError.value = null
            runCatching {
                val raw = driveBackupClient.downloadBackup(token, meta.id)
                withContext(Dispatchers.IO) {
                    backupService.decryptAndInspectBackup(passphrase, raw)
                }
            }.onSuccess { inspection ->
                _isDriveBusy.value = false
                _showDriveRestoreDialog.value = false
                _pendingRestoreInspection.value = inspection
            }.onFailure { err ->
                _isDriveBusy.value = false
                if (err is DriveAuthException) {
                    cachedDriveAccessToken = null
                }
                _driveRestoreError.value = "${s().msgDecryptFailed}: ${err.localizedMessage ?: s().driveDownloadFailedMsg}"
            }
        }
    }

    fun dismissFreshInstallDrivePrompt() {
        _freshInstallDrivePromptBackup.value = null
    }

    private fun maybeCheckDriveBackupForFreshInstall() {
        if (hasCheckedFreshInstallDrive) return
        hasCheckedFreshInstallDrive = true
        viewModelScope.launch {
            val hasData = withContext(Dispatchers.IO) { repository.hasAnyBusinessData() }
            if (hasData) return@launch
            when (val auth = GoogleDriveAuthHelper.requestDriveAccessToken(getApplication())) {
                is DriveAuthOutcome.Authorized -> {
                    cachedDriveAccessToken = auth.accessToken
                    runCatching { driveBackupClient.listBackups(auth.accessToken) }
                        .onSuccess { files ->
                            _driveBackupsList.value = files
                            files.firstOrNull()?.let { latest ->
                                _freshInstallDrivePromptBackup.value = latest
                            }
                        }
                }
                else -> Unit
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
                _statusMessage.value = it.message ?: s().msgExportFailed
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
                _statusMessage.value = it.message ?: s().msgPrintFailed
            }
        }
    }

    fun shareReportCsv(snapshot: ReportSnapshot, title: String) {
        val settings = _shopSettings.value
        val useEth = _reportCalendarMode.value == ReportCalendarMode.ETHIOPIAN
        val lang = language.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    exporter.generateReportCsv(
                        settings = settings,
                        snapshot = snapshot,
                        useEthiopianCalendar = useEth,
                        language = lang
                    )
                }
            }.onSuccess { csv ->
                exporter.shareFile(csv, "text/csv", title)
            }.onFailure {
                _statusMessage.value = it.message ?: s().msgExportFailed
            }
        }
    }

    fun shareReportPdf(snapshot: ReportSnapshot, title: String) {
        val settings = _shopSettings.value
        val useEth = _reportCalendarMode.value == ReportCalendarMode.ETHIOPIAN
        val lang = language.value
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    exporter.generateReportPdf(
                        settings = settings,
                        snapshot = snapshot,
                        useEthiopianCalendar = useEth,
                        language = lang
                    )
                }
            }.onSuccess { pdf ->
                exporter.shareFile(pdf, "application/pdf", title)
            }.onFailure {
                _statusMessage.value = it.message ?: s().msgExportFailed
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
                _statusMessage.value = it.message ?: s().msgExportFailed
            }
        }
    }

    fun verifyOfflineLicenseToken(token: String) {
        val res = licenseService.importAndVerifyToken(token)
        _licenseState.value = res
        _statusMessage.value = res.message
    }

    fun activateLicenseOnline(serverUrl: String, activationKey: String) {
        _statusMessage.value = "Use More → Subscription & Gifts to submit a manual payment reference."
    }

    fun renewLicenseOnline(serverUrl: String, activationKey: String) {
        _statusMessage.value = "Use More → Subscription & Gifts to renew your subscription."
    }

    fun clearLicense() {
        licenseService.clearLicense()
        _licenseState.value = licenseService.getCurrentState()
    }

    fun copySupportDeviceId() {
        val devId = licenseService.getDeviceId()
        supportSyncService.copyToClipboard("Device ID", devId)
        _statusMessage.value = "${s().msgCopiedDeviceId}: $devId"
    }

    fun submitSupportTicket(
        portalUrl: String,
        category: String,
        subject: String,
        message: String
    ) {
        submitSupportTicket(
            portalUrl = portalUrl,
            category = category,
            subject = subject,
            message = message,
            priority = "MEDIUM",
            attachmentBase64 = "",
            attachmentName = ""
        )
    }

    fun submitSupportTicket(
        portalUrl: String,
        category: String,
        subject: String,
        message: String,
        priority: String,
        attachmentBase64: String,
        attachmentName: String
    ) {
        val cleanPortal = portalUrl.trim()
        if (cleanPortal.isNotBlank()) {
            licenseService.setServerUrl(cleanPortal)
            _licenseState.value = licenseService.getCurrentState()
        }
        val settings = _shopSettings.value
        val deviceId = licenseService.getDeviceId()
        val code = "SUP-${(System.currentTimeMillis() / 1000L) % 1000000L}"
        val user = _firebaseUser.value
        val draft = SupportTicketEntity(
            ticketCode = code,
            deviceId = deviceId,
            shopName = settings.shopName,
            category = category,
            subject = subject.trim(),
            message = message.trim(),
            status = if (user != null) "SUBMITTED" else "OPEN_OFFLINE",
            portalUrl = cleanPortal,
            priority = priority.ifBlank { "MEDIUM" },
            attachmentBase64 = attachmentBase64,
            attachmentName = attachmentName,
            userId = user?.uid.orEmpty()
        )
        viewModelScope.launch {
            runCatching {
                val id = repository.upsertSupportTicket(draft)
                draft.copy(id = id)
            }.onSuccess { saved ->
                if (user != null) {
                    firestoreRepo.submitComplaintToCloud(
                        uid = user.uid,
                        userEmail = user.email.orEmpty(),
                        ticket = saved
                    ).onSuccess { docId ->
                        repository.upsertSupportTicket(saved.copy(remoteDocId = docId))
                        _statusMessage.value = "${s().msgSupportSubmitted} ($code)"
                    }.onFailure { err ->
                        _statusMessage.value = "${s().msgSavedOfflinePending} ($code): ${err.message}"
                    }
                } else if (cleanPortal.isBlank()) {
                    _statusMessage.value = "${s().msgShareViaAppHint} ($code)"
                } else {
                    supportSyncService.submitTicketOnline(
                        portalUrl = cleanPortal,
                        ticket = saved,
                        ownerName = settings.ownerName,
                        phone = settings.phone
                    ).onSuccess { synced ->
                        repository.upsertSupportTicket(synced)
                        _statusMessage.value = "${s().msgSupportSubmitted} ($code)"
                    }.onFailure { err ->
                        _statusMessage.value = "${s().msgSavedOfflinePending} ($code): ${err.message}"
                    }
                }
            }.onFailure { err ->
                _statusMessage.value = err.message ?: s().msgSupportSaveFailed
            }
        }
    }

    suspend fun compressScreenshotUri(uri: Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
        val resolver = getApplication<Application>().contentResolver
        val fileName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }?.takeIf { it.isNotBlank() } ?: "screenshot.jpg"

        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
        val maxDim = 1024
        val scale = minOf(1f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1))
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, targetW, targetH, true) else bitmap

        val out = ByteArrayOutputStream()
        var quality = 75
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        while (out.size() > 240_000 && quality > 30) {
            out.reset()
            quality -= 15
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        b64 to fileName
    }

    fun observeTicketMessages(ticket: SupportTicketEntity) {
        val user = _firebaseUser.value ?: return
        val docId = ticket.remoteDocId.ifBlank { ticket.ticketCode }
        if (docId.isBlank()) return
        val isAdmin = _accountBootstrapState.value?.isAdmin == true
        messageObserverJob?.cancel()
        messageObserverJob = viewModelScope.launch {
            firestoreRepo.observeComplaintMessages(docId, user.uid, isAdmin).collect { msgs ->
                repository.syncRemoteMessagesForTicket(docId, msgs)
            }
        }
    }

    fun sendComplaintReply(ticket: SupportTicketEntity, body: String) {
        val clean = body.trim()
        if (clean.isBlank()) return
        val docId = ticket.remoteDocId.ifBlank { ticket.ticketCode }
        val user = _firebaseUser.value
        val isAdmin = _accountBootstrapState.value?.isAdmin == true
        val senderRole = if (isAdmin) "ADMIN" else "USER"
        val senderName = if (isAdmin) {
            user?.email ?: "Admin"
        } else {
            _shopSettings.value.ownerName.ifBlank { _shopSettings.value.shopName }
        }
        viewModelScope.launch {
            repository.addComplaintMessage(
                ComplaintMessageEntity(
                    ticketCode = docId,
                    senderRole = senderRole,
                    senderName = senderName,
                    body = clean
                )
            )
            if (user != null) {
                firestoreRepo.sendComplaintMessage(
                    ticketDocId = docId,
                    ticketOwnerUid = ticket.userId.ifBlank { user.uid },
                    senderUid = user.uid,
                    senderName = senderName,
                    senderRole = senderRole,
                    body = clean
                ).onFailure { err ->
                    _statusMessage.value = err.message ?: s().msgReplySyncFailed
                }
            }
        }
    }

    fun markTicketAsRead(ticket: SupportTicketEntity) {
        viewModelScope.launch {
            repository.markTicketRead(ticket.ticketCode)
            val docId = ticket.remoteDocId.ifBlank { ticket.ticketCode }
            if (_firebaseUser.value != null && docId.isNotBlank()) {
                firestoreRepo.markAdminReplyRead(docId)
            }
        }
    }

    // --- Google Sign-In, Onboarding & Cloud Sync ---

    fun attemptSilentSignIn(context: Context) {
        if (!GoogleAuthHelper.isFirebaseReady(context)) {
            refreshBiometricState(offerEnrollmentAfterLogin = false)
            return
        }
        viewModelScope.launch {
            val outcome = GoogleAuthHelper.attemptAutoSignIn(context)
            if (outcome is GoogleSignInOutcome.Success) {
                lastSignInWasInteractive = false
                onFirebaseAuthenticated(outcome.user)
            } else {
                refreshBiometricState(offerEnrollmentAfterLogin = false)
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_isSigningIn.value) return
        viewModelScope.launch {
            _isSigningIn.value = true
            _signInError.value = null
            when (val outcome = GoogleAuthHelper.signInInteractive(activityContext)) {
                is GoogleSignInOutcome.Success -> {
                    lastSignInWasInteractive = true
                    _isAppUnlockedForSession.value = true
                    onFirebaseAuthenticated(outcome.user)
                }
                GoogleSignInOutcome.Cancelled -> Unit
                is GoogleSignInOutcome.Error -> _signInError.value = outcome.message
            }
            _isSigningIn.value = false
        }
    }

    private suspend fun wipeLocalAccountData(newOwnerEmail: String = "") {
        val freshSettings = ShopSettings(
            ownerEmail = newOwnerEmail,
            onboardingCompleted = false
        )
        withContext(Dispatchers.IO) {
            runCatching { db.clearAllTables() }
            securityService.clearAccountScopedState(clearOwnerLock = true)
            if (newOwnerEmail.isNotBlank()) {
                securityService.saveShopSettings(freshSettings)
            }
        }
        _shopSettings.value = freshSettings
        _activeBusinessId.value = ""
        _activeBranchKey.value = ""
        _businessSwitchNotice.value = null
        _pendingNewBusinessScope.value = null
        _stockTransfers.value = emptyList()
        _organizationSummary.value = null
        _journalEntries.value = emptyList()
        _accountingPeriods.value = emptyList()
        _trialBalance.value = null
        _balanceSheet.value = null
        _cashFlowReport.value = null
        _posReconciliation.value = null
        _userSubscription.value = null
        _scopedSubscriptions.value = emptyMap()
        _paymentSubmissions.value = emptyList()
        _giftRecords.value = emptyList()
        _subscriptionNotifications.value = emptyList()
        _subscriptionLoadError.value = null
        _cashDrawerTotals.value = CashDrawerTotalsRow(0L, 0L)
        _selectedEmployeeActivity.value = null
        _cart.value = emptyList()
        _lastReceipt.value = null
        _selectedStatement.value = null
        _todaySnapshot.value = null
        _reportSnapshot.value = null
        _pendingProfileCloudSync.value = false
        _cloudSyncError.value = null
        _freshInstallDrivePromptBackup.value = null
        _driveBackupsList.value = emptyList()
        _showDriveSetupPasswordDialog.value = false
        _showDriveRestoreDialog.value = false
        _driveBackupStatus.value = securityService.getDriveBackupStatus()
        _currentRole.value = UserRole.OWNER
        _activeCashierName.value = "Cashier"
        _isOwnerPasswordSet.value = false
        _isAppLaunchLockEnabled.value = false
        _adminUsers.value = emptyList()
        _adminComplaints.value = emptyList()
        refreshReports()
    }

    fun signOut(context: Context) {
        val leavingSession = _permissionSession.value
        val wasCloudEmployee = leavingSession.accountType == AccountType.EMPLOYEE && leavingSession.roleId != "local_cashier"
        val leavingWorkspace = _activeBusinessId.value
        viewModelScope.launch {
            if (wasCloudEmployee && leavingSession.businessId.isNotBlank() && leavingSession.actorUid.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    employeeCloudSync.updateEmployeePresence(
                        shopOwnerUid = leavingSession.businessId,
                        employeeUid = leavingSession.actorUid,
                        email = leavingSession.actorEmail,
                        fullName = leavingSession.actorName,
                        roleName = leavingSession.roleName,
                        workspaceBusinessId = leavingWorkspace,
                        isOnWork = false,
                        workStartedAtMs = 0L,
                        endedBy = "sign_out"
                    )
                }
            }
            cancelCloudListeners()
            GoogleAuthHelper.signOut(context) {
                firestoreRepo.removeAllListeners()
            }
            runCatching { GoogleDriveBackupScheduler.cancelAll(context) }
            cachedDriveAccessToken = null
            hasCheckedFreshInstallDrive = false
            lastSyncWasPermissionDenied = false
            lastSignInWasInteractive = false
            biometricManager.configStore.setLastBoundUid(null)
            _showBiometricEnrollPrompt.value = false
            _biometricStatusMessage.value = null
            _employeePresenceMap.value = emptyMap()
            _isEmployeeOnWork.value = false
            _employeeWorkStartedAtMs.value = 0L
            _firebaseUser.value = null
            _accountBootstrapState.value = null
            _signInError.value = null
            wipeLocalAccountData(newOwnerEmail = "")
            securityService.setLastSignedInUid("")
            _permissionSession.value = PermissionSession.owner(
                name = "Owner",
                email = ""
            )
            refreshBiometricState(offerEnrollmentAfterLogin = false, keyInvalidatedNotice = null)
        }
    }

    private fun setPendingCloudSyncState(pending: Boolean, error: String?) {
        securityService.setPendingProfileCloudSync(pending)
        _pendingProfileCloudSync.value = pending
        _cloudSyncError.value = error
    }

    fun retryPendingProfileCloudSync(isAutoRetry: Boolean = false) {
        val user = _firebaseUser.value ?: return
        if (isAutoRetry) {
            if (!securityService.isPendingProfileCloudSync() ||
                lastSyncWasPermissionDenied ||
                _accountBootstrapState.value?.isRestricted == true
            ) {
                return
            }
        } else {
            lastSyncWasPermissionDenied = false
        }
        viewModelScope.launch(Dispatchers.IO) {
            val saved = securityService.getShopSettings()
            performCloudProfileSync(
                user = user,
                settings = saved,
                bootstrapState = _accountBootstrapState.value,
                showSuccessToast = true,
                isAutoRetry = isAutoRetry
            )
        }
    }

    fun completeShopOnboarding(
        shopName: String,
        ownerName: String,
        shopType: String,
        city: String,
        phone: String,
        referredAgent: CloudAgent? = null,
        manualAgentCode: String = "",
        hasMultipleBusinesses: Boolean = false,
        selectedBusinessTypes: List<String> = emptyList(),
        hasMultipleBranches: Boolean = false,
        branchCount: Int = 1
    ) {
        val user = _firebaseUser.value
        val current = _shopSettings.value
        val trimmedCode = manualAgentCode.trim()
        val matchedByCode = if (referredAgent == null && trimmedCode.isNotBlank()) {
            _activeAgents.value.firstOrNull {
                it.agentCode.equals(trimmedCode, ignoreCase = true) ||
                    it.name.equals(trimmedCode, ignoreCase = true)
            }
        } else null
        val resolvedAgent = referredAgent ?: matchedByCode
        val agentId = resolvedAgent?.id.orEmpty()
        val agentCode = resolvedAgent?.agentCode?.ifBlank { trimmedCode.uppercase() } ?: trimmedCode.uppercase()
        val agentName = resolvedAgent?.name.orEmpty().ifBlank { if (trimmedCode.isNotBlank()) trimmedCode else "" }
        val cleanType = shopType.trim().ifBlank { "General Store" }
        val cleanExtraTypes = if (hasMultipleBusinesses) {
            selectedBusinessTypes
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.equals(cleanType, ignoreCase = true) }
                .distinct()
        } else emptyList()
        val cleanBranchCount = if (hasMultipleBranches) branchCount.coerceIn(2, 20) else 1

        val updated = current.copy(
            shopName = shopName.trim().ifBlank { "Fen Shop" },
            ownerName = ownerName.trim(),
            ownerEmail = user?.email.orEmpty().ifBlank { current.ownerEmail },
            shopType = cleanType,
            city = city.trim(),
            phone = phone.trim(),
            onboardingCompleted = true,
            referredByAgentId = if (current.onboardingCompleted) current.referredByAgentId else agentId,
            referredByAgentCode = if (current.onboardingCompleted) current.referredByAgentCode else agentCode,
            referredByAgentName = if (current.onboardingCompleted) current.referredByAgentName else agentName,
            hasMultipleBusinesses = hasMultipleBusinesses,
            selectedBusinessTypes = cleanExtraTypes,
            hasMultipleBranches = hasMultipleBranches,
            branchCount = cleanBranchCount
        )
        viewModelScope.launch(Dispatchers.IO) {
            lastSyncWasPermissionDenied = false
            securityService.saveShopSettings(updated)
            setPendingCloudSyncState(pending = true, error = null)
            val saved = securityService.getShopSettings()
            withContext(Dispatchers.Main) {
                _shopSettings.value = saved
            }
            seedBusinessStructureIfNeeded(saved)
            if (user != null) {
                performCloudProfileSync(
                    user = user,
                    settings = saved,
                    bootstrapState = _accountBootstrapState.value,
                    showSuccessToast = true,
                    completionMessage = s().msgShopSetupCompleted
                )
            }
        }
    }

    private suspend fun seedBusinessStructureIfNeeded(settings: ShopSettings) {
        val ownerUid = _firebaseUser.value?.uid.orEmpty()
        if (settings.hasMultipleBusinesses) {
            val bid = _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }
            runCatching {
                organizationRepository.ensureDefaultBusiness(
                    businessId = bid,
                    name = settings.shopName,
                    shopType = settings.shopType,
                    currency = settings.currency,
                    ownerUid = ownerUid
                )
                val existingTypes = db.organizationDao().getAllBusinesses()
                    .map { it.shopType.trim().lowercase() }
                    .toMutableSet()
                settings.selectedBusinessTypes.forEach { extraType ->
                    val clean = extraType.trim()
                    val key = clean.lowercase()
                    if (clean.length >= 2 && key !in existingTypes) {
                        organizationRepository.createBusiness(
                            name = clean,
                            shopType = clean,
                            currency = settings.currency,
                            ownerUid = ownerUid,
                            actorRole = currentActorRoleName()
                        )
                        existingTypes.add(key)
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "seedBusinessStructureIfNeeded (businesses) skipped: ${err.message}")
            }
        }
        if (settings.hasMultipleBranches && settings.branchCount >= 2) {
            runCatching {
                val existing = db.accessControlDao().getAllBranches()
                val actor = _permissionSession.value
                if (existing.size < settings.branchCount) {
                    val startIdx = existing.size + 1
                    for (i in startIdx..settings.branchCount) {
                        val name = if (i == 1) "Main Branch" else "Branch $i"
                        accessControlRepository.saveBranch(
                            actor = actor,
                            branch = BranchEntity(
                                branchKey = "",
                                name = name,
                                city = settings.city,
                                phone = if (i == 1) settings.phone else ""
                            )
                        )
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "seedBusinessStructureIfNeeded (branches) skipped: ${err.message}")
            }
        }
    }

    private suspend fun performCloudProfileSync(
        user: FirebaseUser,
        settings: ShopSettings,
        bootstrapState: AccountBootstrapState? = null,
        showSuccessToast: Boolean = false,
        completionMessage: String? = null,
        isAutoRetry: Boolean = false
    ) {
        profileSyncMutex.withLock {
            if (isAutoRetry) {
                if (!securityService.isPendingProfileCloudSync() ||
                    lastSyncWasPermissionDenied ||
                    _accountBootstrapState.value?.isRestricted == true ||
                    _firebaseUser.value?.uid != user.uid
                ) {
                    return
                }
            }
            if (settings.onboardingCompleted) {
                val result = withContext(Dispatchers.IO) {
                    firestoreRepo.saveOnboardingAndShopProfile(user.uid, user.email.orEmpty(), settings)
                }
                result.onSuccess {
                    lastSyncWasPermissionDenied = false
                    setPendingCloudSyncState(pending = false, error = null)
                    withContext(Dispatchers.Main) {
                        val currentBoot = _accountBootstrapState.value ?: bootstrapState
                        _accountBootstrapState.value = (currentBoot ?: AccountBootstrapState(
                            uid = user.uid,
                            email = user.email.orEmpty(),
                            account = null,
                            shopProfile = null,
                            isAdmin = user.email.equals(GoogleAuthHelper.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified,
                            accountStatus = "ACTIVE",
                            isDeactivated = false,
                            isSuspended = false,
                            onboardingCompleted = true
                        )).copy(onboardingCompleted = true)
                        if (showSuccessToast) {
                            _statusMessage.value = completionMessage ?: s().cloudSyncSuccessMsg
                        }
                    }
                }.onFailure { err ->
                    val permDenied = FirestoreSyncRepository.isPermissionDenied(err)
                    lastSyncWasPermissionDenied = permDenied
                    Log.e(TAG, "Profile cloud sync failed for ${user.uid} (permDenied=$permDenied)", err)
                    val msg = err.message ?: s().msgSavedOfflinePending
                    setPendingCloudSyncState(pending = true, error = msg)
                    withContext(Dispatchers.Main) {
                        _statusMessage.value = msg
                    }
                }
            } else {
                val result = withContext(Dispatchers.IO) {
                    firestoreRepo.registerSignedInUserIfNeeded(user.uid, user.email.orEmpty())
                }
                result.onSuccess { created ->
                    lastSyncWasPermissionDenied = false
                    setPendingCloudSyncState(pending = false, error = null)
                    if (created) {
                        Log.i(TAG, "Registered initial cloud user document for ${user.uid}")
                    }
                }.onFailure { err ->
                    val permDenied = FirestoreSyncRepository.isPermissionDenied(err)
                    lastSyncWasPermissionDenied = permDenied
                    Log.e(TAG, "Initial user registration failed for ${user.uid} (permDenied=$permDenied)", err)
                    val msg = err.message ?: s().msgSavedOfflinePending
                    setPendingCloudSyncState(pending = true, error = msg)
                    withContext(Dispatchers.Main) {
                        _statusMessage.value = msg
                    }
                }
            }
        }
    }

    private fun onFirebaseAuthenticated(user: FirebaseUser) {
        _firebaseUser.value = user
        lastSyncWasPermissionDenied = false
        cancelCloudListeners()
        viewModelScope.launch {
            val lastUid = securityService.getLastSignedInUid()
            val prevOwnerEmail = securityService.getShopSettings().ownerEmail
            val prevEmpUid = securityService.getCachedEmployeeSession()?.actorUid.orEmpty()
            val isDifferentAccount = (lastUid.isNotBlank() && lastUid != user.uid) ||
                (lastUid.isBlank() && prevEmpUid.isNotBlank() && prevEmpUid != user.uid) ||
                (lastUid.isBlank() && prevEmpUid.isBlank() && prevOwnerEmail.isNotBlank() &&
                    !prevOwnerEmail.equals(user.email.orEmpty(), ignoreCase = true))
            if (isDifferentAccount) {
                wipeLocalAccountData(newOwnerEmail = "")
            } else {
                securityService.getCachedEmployeeSession(user.uid)?.let { cachedEmp ->
                    _permissionSession.value = cachedEmp
                    _currentRole.value = UserRole.CASHIER
                }
            }
            securityService.setLastSignedInUid(user.uid)
            refreshBiometricState(offerEnrollmentAfterLogin = false)
            val employeeMembership = withContext(Dispatchers.IO) {
                employeeCloudSync.resolveOrAcceptEmployeeMembership(
                    uid = user.uid,
                    email = user.email.orEmpty(),
                    emailVerified = user.isEmailVerified
                )
            }
            if (employeeMembership != null) {
                val empStatus = EmployeeAccountStatus.fromRaw(employeeMembership.status)
                val session = PermissionSession.employee(
                    businessId = employeeMembership.businessId,
                    uid = user.uid,
                    name = employeeMembership.fullName.ifBlank { user.displayName.orEmpty().ifBlank { user.email.orEmpty() } },
                    email = user.email.orEmpty(),
                    roleId = employeeMembership.roleId,
                    roleName = employeeMembership.roleName.ifBlank { "Employee" },
                    status = empStatus,
                    permissions = employeeMembership.permissions,
                    branchId = employeeMembership.branchId,
                    branchName = employeeMembership.branchName,
                    departmentId = employeeMembership.departmentId,
                    departmentName = employeeMembership.departmentName
                )
                _permissionSession.value = session
                securityService.saveCachedEmployeeSession(session)
                _currentRole.value = UserRole.CASHIER
                val assignedWorkspaceId = employeeMembership.workspaceBusinessId.ifBlank { employeeMembership.businessId }
                if (assignedWorkspaceId.isNotBlank()) {
                    _activeBusinessId.value = assignedWorkspaceId
                }
                val sp = employeeMembership.shopProfile
                val resolvedEmpShopName = employeeMembership.workspaceBusinessName
                    .ifBlank { sp?.shopName.orEmpty() }
                    .ifBlank { _shopSettings.value.shopName }
                if (sp != null || employeeMembership.workspaceBusinessName.isNotBlank() || assignedWorkspaceId.isNotBlank()) {
                    val mergedEmpSettings = _shopSettings.value.copy(
                        shopName = resolvedEmpShopName,
                        shopType = sp?.shopType?.ifBlank { _shopSettings.value.shopType } ?: _shopSettings.value.shopType,
                        currency = sp?.currency?.ifBlank { _shopSettings.value.currency } ?: _shopSettings.value.currency,
                        taxRateBps = sp?.taxRateBps ?: _shopSettings.value.taxRateBps,
                        costingMethod = sp?.costingMethod?.ifBlank { _shopSettings.value.costingMethod } ?: _shopSettings.value.costingMethod,
                        allowNegativeStock = sp?.allowNegativeStock ?: _shopSettings.value.allowNegativeStock,
                        activeBusinessId = assignedWorkspaceId.ifBlank { _shopSettings.value.activeBusinessId },
                        onboardingCompleted = true
                    )
                    _shopSettings.value = mergedEmpSettings
                }
                _accountBootstrapState.value = AccountBootstrapState(
                    uid = user.uid,
                    email = user.email.orEmpty(),
                    account = null,
                    shopProfile = sp,
                    isAdmin = false,
                    accountStatus = empStatus.name,
                    isDeactivated = empStatus == EmployeeAccountStatus.DEACTIVATED,
                    isSuspended = empStatus == EmployeeAccountStatus.SUSPENDED,
                    statusReason = if (empStatus != EmployeeAccountStatus.ACTIVE) {
                        "Your employee account is currently ${empStatus.name.lowercase()}. Please contact your business owner."
                    } else "",
                    onboardingCompleted = true
                )
                attachLiveRoleObserver(employeeMembership.businessId, employeeMembership.roleId)
                if (empStatus == EmployeeAccountStatus.ACTIVE) {
                    val startMs = System.currentTimeMillis()
                    _isEmployeeOnWork.value = true
                    _employeeWorkStartedAtMs.value = startMs
                    startTwoWayBusinessSync(employeeMembership.businessId, session, pushOwnerSnapshot = false)
                    viewModelScope.launch(Dispatchers.IO) {
                        employeeCloudSync.updateEmployeePresence(
                            shopOwnerUid = employeeMembership.businessId,
                            employeeUid = user.uid,
                            email = user.email.orEmpty(),
                            fullName = session.actorName,
                            roleName = session.roleName,
                            workspaceBusinessId = assignedWorkspaceId,
                            isOnWork = true,
                            workStartedAtMs = startMs
                        )
                    }
                } else {
                    _isEmployeeOnWork.value = false
                    _employeeWorkStartedAtMs.value = 0L
                }
                cloudSyncJobs += viewModelScope.launch {
                    employeeCloudSync.observeMembership(user.uid).collect { live ->
                        if (live != null) {
                            val liveStatus = EmployeeAccountStatus.fromRaw(live.status)
                            val prevRoleId = _permissionSession.value.roleId
                            val newRoleId = live.roleId.ifBlank { prevRoleId }
                            val updatedSession = _permissionSession.value.copy(
                                roleId = newRoleId,
                                roleName = live.roleName.ifBlank { _permissionSession.value.roleName },
                                status = liveStatus,
                                branchId = live.branchId,
                                branchName = live.branchName,
                                departmentId = live.departmentId,
                                departmentName = live.departmentName,
                                permissions = if (liveStatus == EmployeeAccountStatus.ACTIVE) _permissionSession.value.permissions else emptySet()
                            )
                            _permissionSession.value = updatedSession
                            securityService.saveCachedEmployeeSession(updatedSession)
                            _accountBootstrapState.value = _accountBootstrapState.value?.copy(
                                accountStatus = liveStatus.name,
                                isDeactivated = liveStatus == EmployeeAccountStatus.DEACTIVATED,
                                isSuspended = liveStatus == EmployeeAccountStatus.SUSPENDED,
                                statusReason = if (liveStatus != EmployeeAccountStatus.ACTIVE) {
                                    "Your employee account is currently ${liveStatus.name.lowercase()}. Please contact your business owner."
                                } else ""
                            )
                            if (liveStatus == EmployeeAccountStatus.ACTIVE && newRoleId != prevRoleId) {
                                attachLiveRoleObserver(live.businessId.ifBlank { employeeMembership.businessId }, newRoleId)
                            } else if (liveStatus != EmployeeAccountStatus.ACTIVE) {
                                cancelTwoWaySync()
                            }
                        }
                    }
                }
                val isInteractive = lastSignInWasInteractive
                lastSignInWasInteractive = false
                if (!isInteractive &&
                    !securityService.isAppLaunchLockEnabled() &&
                    initialBoundBioUid != user.uid &&
                    !biometricManager.configStore.getConfig(user.uid).enabled
                ) {
                    _isAppUnlockedForSession.value = true
                }
                refreshBiometricState(offerEnrollmentAfterLogin = isInteractive && empStatus == EmployeeAccountStatus.ACTIVE)
                return@launch
            }

            firestoreRepo.fetchActiveAgents()
                .onSuccess { _activeAgents.value = it }
                .onFailure { err -> Log.w(TAG, "Failed to fetch active agents", err) }
            firestoreRepo.fetchAccountBootstrapState(
                uid = user.uid,
                email = user.email.orEmpty(),
                emailVerified = user.isEmailVerified
            ).onSuccess { state ->
                _accountBootstrapState.value = state
                val current = securityService.getShopSettings()
                val sameOwner = current.ownerEmail.isNotBlank() &&
                    current.ownerEmail.equals(user.email.orEmpty(), ignoreCase = true)
                val accountWasDeletedByAdmin = state.account == null &&
                    state.shopProfile == null &&
                    !securityService.isPendingProfileCloudSync() &&
                    sameOwner &&
                    current.onboardingCompleted
                if (accountWasDeletedByAdmin) {
                    wipeLocalAccountData(newOwnerEmail = user.email.orEmpty())
                    securityService.setLastSignedInUid(user.uid)
                    _permissionSession.value = PermissionSession.owner(
                        businessId = user.uid,
                        uid = user.uid,
                        name = user.displayName.orEmpty().ifBlank { "Owner" },
                        email = user.email.orEmpty()
                    )
                    _statusMessage.value = "Your previous account was deleted. Set up a fresh new shop to continue."
                    refreshBiometricState(offerEnrollmentAfterLogin = false)
                    return@launch
                }
                val base = if (sameOwner || current.ownerEmail.isBlank()) current else ShopSettings(
                    currency = current.currency,
                    taxRateBps = current.taxRateBps,
                    taxInclusive = current.taxInclusive,
                    allowNegativeStock = current.allowNegativeStock,
                    allowCashierFlexibleSelling = current.allowCashierFlexibleSelling,
                    costingMethod = current.costingMethod
                )
                val merged = base.copy(
                    shopName = state.shopProfile?.shopName?.ifBlank { null } ?: state.account?.shopName?.ifBlank { null } ?: base.shopName,
                    ownerName = state.shopProfile?.ownerName?.ifBlank { null } ?: state.account?.ownerName?.ifBlank { null } ?: base.ownerName,
                    ownerEmail = user.email.orEmpty().ifBlank { base.ownerEmail },
                    shopType = state.shopProfile?.shopType?.ifBlank { null } ?: state.account?.shopType?.ifBlank { null } ?: base.shopType,
                    city = state.shopProfile?.city?.ifBlank { null } ?: state.account?.city?.ifBlank { null } ?: base.city,
                    phone = state.shopProfile?.phone?.ifBlank { null } ?: state.account?.phone?.ifBlank { null } ?: base.phone,
                    currency = state.shopProfile?.currency?.ifBlank { null } ?: base.currency,
                    taxRateBps = state.shopProfile?.taxRateBps ?: base.taxRateBps,
                    costingMethod = state.shopProfile?.costingMethod?.ifBlank { null } ?: base.costingMethod,
                    allowNegativeStock = state.shopProfile?.allowNegativeStock ?: base.allowNegativeStock,
                    onboardingCompleted = state.onboardingCompleted || (sameOwner && current.onboardingCompleted),
                    referredByAgentId = state.account?.referredByAgentId?.ifBlank { null }
                        ?: state.shopProfile?.referredByAgentId?.ifBlank { null } ?: base.referredByAgentId,
                    referredByAgentCode = state.account?.referredByAgentCode?.ifBlank { null }
                        ?: state.shopProfile?.referredByAgentCode?.ifBlank { null } ?: base.referredByAgentCode,
                    referredByAgentName = state.account?.referredByAgentName?.ifBlank { null }
                        ?: state.shopProfile?.referredByAgentName?.ifBlank { null } ?: base.referredByAgentName,
                    hasMultipleBusinesses = state.shopProfile?.hasMultipleBusinesses ?: base.hasMultipleBusinesses,
                    selectedBusinessTypes = state.shopProfile?.selectedBusinessTypes?.takeIf { it.isNotEmpty() } ?: base.selectedBusinessTypes,
                    hasMultipleBranches = state.shopProfile?.hasMultipleBranches ?: base.hasMultipleBranches,
                    branchCount = (state.shopProfile?.branchCount ?: base.branchCount).coerceAtLeast(1)
                )
                withContext(Dispatchers.IO) { securityService.saveShopSettings(merged) }
                _shopSettings.value = merged
                securityService.clearCachedEmployeeSession()
                _permissionSession.value = PermissionSession.owner(
                    businessId = user.uid,
                    uid = user.uid,
                    name = merged.ownerName.ifBlank { user.displayName.orEmpty().ifBlank { "Owner" } },
                    email = user.email.orEmpty()
                )
                viewModelScope.launch(Dispatchers.IO) {
                    accessControlRepository.ensureTemplateRolesSeeded(user.uid)
                    db.accessControlDao().getAllRoles().forEach { role ->
                        employeeCloudSync.syncRole(user.uid, role)
                    }
                }
                if (state.isAdmin) {
                    withContext(Dispatchers.IO) { firestoreRepo.seedCloudCatalogsIfEmpty(user.email.orEmpty()) }
                }
                if (state.account == null || (state.shopProfile == null && merged.onboardingCompleted) || securityService.isPendingProfileCloudSync()) {
                    performCloudProfileSync(user = user, settings = merged, bootstrapState = state)
                } else {
                    setPendingCloudSyncState(pending = false, error = null)
                }
                val isInteractive = lastSignInWasInteractive
                lastSignInWasInteractive = false
                if (!isInteractive &&
                    !securityService.isAppLaunchLockEnabled() &&
                    initialBoundBioUid != user.uid &&
                    !biometricManager.configStore.getConfig(user.uid).enabled
                ) {
                    _isAppUnlockedForSession.value = true
                }
                refreshBiometricState(offerEnrollmentAfterLogin = isInteractive && !state.isRestricted)
                startCloudListeners(user.uid, isAdmin = state.isAdmin)
                startTwoWayBusinessSync(user.uid, _permissionSession.value, pushOwnerSnapshot = true)
                maybeCheckDriveBackupForFreshInstall()
            }.onFailure { err ->
                Log.w(TAG, "Account bootstrap fetch failed for ${user.uid}", err)
                _signInError.value = err.message
                val current = securityService.getShopSettings()
                val sameOwner = current.ownerEmail.isNotBlank() &&
                    current.ownerEmail.equals(user.email.orEmpty(), ignoreCase = true)
                val effectiveSettings = if (sameOwner || current.ownerEmail.isBlank()) {
                    current
                } else {
                    current.copy(onboardingCompleted = false)
                }
                setPendingCloudSyncState(pending = true, error = err.message ?: s().msgSavedOfflinePending)
                performCloudProfileSync(user = user, settings = effectiveSettings, bootstrapState = null)
                val isBootstrapAdmin = user.email.equals(GoogleAuthHelper.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
                val isInteractive = lastSignInWasInteractive
                lastSignInWasInteractive = false
                refreshBiometricState(offerEnrollmentAfterLogin = isInteractive)
                startCloudListeners(user.uid, isAdmin = isBootstrapAdmin)
                maybeCheckDriveBackupForFreshInstall()
            }
        }
    }

    private fun startCloudListeners(uid: String, isAdmin: Boolean = false) {
        cloudSyncJobs += viewModelScope.launch {
            firestoreRepo.observeAccountStatus(uid).collect { updatedAcc ->
                if (updatedAcc != null) {
                    val currentBoot = _accountBootstrapState.value
                    val adminFlag = currentBoot?.isAdmin == true
                    val rawStatus = updatedAcc.status.uppercase().takeIf { it in setOf("ACTIVE", "INACTIVE", "SUSPENDED") } ?: "ACTIVE"
                    val effectiveStatus = if (adminFlag) "ACTIVE" else rawStatus
                    _accountBootstrapState.value = (currentBoot ?: AccountBootstrapState(
                        uid = uid,
                        email = updatedAcc.email,
                        account = updatedAcc,
                        shopProfile = null,
                        isAdmin = false
                    )).copy(
                        account = updatedAcc,
                        accountStatus = effectiveStatus,
                        isDeactivated = effectiveStatus == "INACTIVE",
                        isSuspended = effectiveStatus == "SUSPENDED",
                        statusReason = updatedAcc.statusReason
                    )
                }
            }
        }
        cloudSyncJobs += viewModelScope.launch {
            firestoreRepo.observeShopTypes().collect { types ->
                repository.syncShopTypesFromCloud(types)
            }
        }
        cloudSyncJobs += viewModelScope.launch {
            firestoreRepo.observeMeasurementUnits().collect { units ->
                repository.syncMeasurementUnitsFromCloud(units)
            }
        }
        cloudSyncJobs += viewModelScope.launch {
            firestoreRepo.observeContactConfig().collect { cfg ->
                contactConfigStore.saveCached(cfg)
                _contactConfig.value = cfg
            }
        }
        cloudSyncJobs += viewModelScope.launch {
            firestoreRepo.observeUserComplaints(uid).collect { tickets ->
                tickets.forEach { dto ->
                    val code = dto.ticketCode.ifBlank { dto.id }
                    repository.upsertSupportTicket(
                        SupportTicketEntity(
                            ticketCode = code,
                            deviceId = dto.deviceId,
                            shopName = dto.shopName,
                            category = dto.category,
                            subject = dto.subject,
                            message = dto.description,
                            status = dto.status,
                            developerSolution = dto.adminResponse,
                            priority = dto.priority,
                            attachmentBase64 = dto.attachmentBase64,
                            attachmentName = dto.attachmentName,
                            remoteDocId = dto.id,
                            userId = dto.userId,
                            hasUnreadAdminReply = dto.hasUnreadAdminReply,
                            resolvedAt = dto.resolvedAt?.toDate()?.time,
                            createdAt = dto.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            updatedAt = dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    )
                }
            }
        }
        if (isAdmin) {
            cloudSyncJobs += viewModelScope.launch {
                firestoreRepo.observeAllUsersForAdmin().collect { users ->
                    _adminUsers.value = users
                }
            }
            cloudSyncJobs += viewModelScope.launch {
                firestoreRepo.observeAllComplaintsForAdmin().collect { complaints ->
                    _adminComplaints.value = complaints
                }
            }
        }
    }

    private fun attachLiveRoleObserver(businessId: String, roleId: String) {
        liveRoleObserverJob?.cancel()
        if (businessId.isBlank() || roleId.isBlank()) return
        liveRoleObserverJob = viewModelScope.launch {
            employeeCloudSync.observeRole(businessId, roleId).collect { roleSnap ->
                if (roleSnap != null) {
                    val cur = _permissionSession.value
                    val updated = cur.copy(
                        roleName = roleSnap.name.ifBlank { cur.roleName },
                        permissions = if (cur.isActive) roleSnap.permissions else emptySet()
                    )
                    val permsChanged = updated.permissions != cur.permissions
                    _permissionSession.value = updated
                    if (updated.accountType == AccountType.EMPLOYEE && updated.roleId != "local_cashier") {
                        securityService.saveCachedEmployeeSession(updated)
                    }
                    if (permsChanged && updated.isActive) {
                        startTwoWayBusinessSync(businessId, updated, pushOwnerSnapshot = false)
                    }
                }
            }
        }
    }

    private fun startTwoWayBusinessSync(
        businessId: String,
        session: PermissionSession,
        pushOwnerSnapshot: Boolean
    ) {
        cancelTwoWaySync()
        if (businessId.isBlank() || !session.isActive) return
        if (pushOwnerSnapshot && session.isOwner) {
            twoWaySyncJobs += viewModelScope.launch(Dispatchers.IO) {
                employeeCloudSync.pushOwnerCatalogSnapshot(businessId, session, db)
            }
        }
        if (session.isOwner || session.has(AppPermission.EMPLOYEES_VIEW)) {
            twoWaySyncJobs += viewModelScope.launch(Dispatchers.IO) {
                employeeCloudSync.observeRemoteRoles(businessId).collect { roles ->
                    employeeCloudSync.applyRemoteRoles(db, roles)
                }
            }
            twoWaySyncJobs += viewModelScope.launch(Dispatchers.IO) {
                employeeCloudSync.observeRemoteEmployees(businessId).collect { emps ->
                    employeeCloudSync.applyRemoteEmployees(db, emps)
                }
            }
            twoWaySyncJobs += viewModelScope.launch(Dispatchers.IO) {
                employeeCloudSync.observeEmployeePresence(businessId).collect { map ->
                    _employeePresenceMap.value = map
                }
            }
        }
        twoWaySyncJobs += viewModelScope.launch(Dispatchers.IO) {
            employeeCloudSync.observeRemoteCategories(businessId).collect { items ->
                employeeCloudSync.applyRemoteCategories(db, items)
            }
        }
        if (session.hasAny(AppPermission.PRODUCTS_VIEW, AppPermission.INVENTORY_VIEW)) {
            twoWaySyncJobs += viewModelScope.launch(Dispatchers.IO) {
                employeeCloudSync.observeRemoteProducts(businessId).collect { items ->
                    if (employeeCloudSync.applyRemoteProducts(db, items)) {
                        refreshReports()
                    }
                }
            }
        }
        if (session.has(AppPermission.CUSTOMERS_VIEW)) {
            twoWaySyncJobs += viewModelScope.launch(Dispatchers.IO) {
                employeeCloudSync.observeRemoteCustomers(businessId).collect { items ->
                    employeeCloudSync.applyRemoteCustomers(db, items)
                }
            }
        }
        if (session.hasAny(AppPermission.SALES_VIEW_HISTORY, AppPermission.REPORTS_SALES)) {
            twoWaySyncJobs += viewModelScope.launch(Dispatchers.IO) {
                employeeCloudSync.observeRemoteSales(businessId).collect { items ->
                    if (employeeCloudSync.applyRemoteSales(db, items)) {
                        refreshReports()
                    }
                }
            }
        }
        if (session.hasAny(AppPermission.FINANCIAL_VIEW_EXPENSES, AppPermission.REPORTS_FINANCIAL)) {
            twoWaySyncJobs += viewModelScope.launch(Dispatchers.IO) {
                employeeCloudSync.observeRemoteExpenses(businessId).collect { items ->
                    if (employeeCloudSync.applyRemoteExpenses(db, items)) {
                        refreshReports()
                    }
                }
            }
        }
    }

    private fun cancelTwoWaySync() {
        twoWaySyncJobs.forEach { it.cancel() }
        twoWaySyncJobs.clear()
    }

    private fun cancelCloudListeners() {
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs.clear()
        liveRoleObserverJob?.cancel()
        liveRoleObserverJob = null
        cancelTwoWaySync()
        messageObserverJob?.cancel()
        messageObserverJob = null
        firestoreRepo.removeAllListeners()
    }

    // --- Admin Console ---

    fun loadAdminConsoleData() {
        viewModelScope.launch {
            _adminLoading.value = true
            firestoreRepo.fetchAllUsersForAdmin()
                .onSuccess { _adminUsers.value = it }
                .onFailure { _statusMessage.value = it.message }
            firestoreRepo.fetchAllAgentsForAdmin()
                .onSuccess {
                    _adminAgents.value = it
                    _activeAgents.value = it.filter { ag -> ag.active }
                }
                .onFailure { _statusMessage.value = it.message }
            firestoreRepo.fetchAllComplaintsForAdmin()
                .onSuccess { _adminComplaints.value = it }
                .onFailure { _statusMessage.value = it.message }
            _adminLoading.value = false
        }
    }

    fun changeUserStatusAdmin(uid: String, newStatus: String, reason: String = "") {
        val adminEmail = _firebaseUser.value?.email.orEmpty()
        viewModelScope.launch {
            firestoreRepo.setUserStatusForAdmin(uid, newStatus, reason, adminEmail)
                .onSuccess {
                    _statusMessage.value = s().msgUserStatusUpdated
                    loadAdminConsoleData()
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun saveAgentAdmin(agent: CloudAgent) {
        val adminEmail = _firebaseUser.value?.email.orEmpty()
        viewModelScope.launch {
            firestoreRepo.upsertAgentForAdmin(agent, adminEmail)
                .onSuccess {
                    _statusMessage.value = s().agentSavedMsg
                    loadAdminConsoleData()
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun updateComplaintAdmin(ticketDocId: String, status: String, priority: String, adminResponse: String) {
        val adminEmail = _firebaseUser.value?.email.orEmpty()
        viewModelScope.launch {
            firestoreRepo.updateComplaintForAdmin(ticketDocId, status, priority, adminResponse, adminEmail)
                .onSuccess {
                    _statusMessage.value = s().msgTicketUpdated
                    loadAdminConsoleData()
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun saveMeasurementUnitAdmin(unit: MeasurementUnitEntity) {
        val adminEmail = _firebaseUser.value?.email.orEmpty()
        viewModelScope.launch {
            firestoreRepo.upsertMeasurementUnitForAdmin(unit, adminEmail)
                .onSuccess {
                    repository.syncMeasurementUnitsFromCloud(listOf(unit))
                    _statusMessage.value = "${s().msgUnitSaved}: ${unit.unitId}"
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun saveShopTypeAdmin(typeId: String, name: String, active: Boolean, sortOrder: Int) {
        val adminEmail = _firebaseUser.value?.email.orEmpty()
        viewModelScope.launch {
            firestoreRepo.upsertShopTypeForAdmin(typeId, name, active, sortOrder, adminEmail)
                .onSuccess {
                    repository.syncShopTypesFromCloud(listOf(ShopTypeEntity(typeId, name, active, sortOrder)))
                    _statusMessage.value = "${s().msgShopCategorySaved}: $name"
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun saveContactConfigAdmin(config: ContactConfig) {
        val adminEmail = _firebaseUser.value?.email.orEmpty()
        viewModelScope.launch {
            firestoreRepo.saveContactConfigForAdmin(config, adminEmail)
                .onSuccess {
                    contactConfigStore.saveCached(config)
                    _contactConfig.value = config
                    _statusMessage.value = s().msgContactConfigPublished
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun syncSupportTickets(portalUrl: String) {
        val cleanPortal = portalUrl.trim()
        if (cleanPortal.isBlank()) {
            _statusMessage.value = s().msgEnterPortalUrlFirst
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
                    _statusMessage.value = "${s().msgSyncedUpdatesPrefix}: ${updates.size}"
                }
                .onFailure { err ->
                    _statusMessage.value = err.message ?: s().msgPortalUnreachable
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
            _statusMessage.value = s().msgDevSolutionSaved
        }
    }

    fun deleteSupportTicket(id: Long) {
        viewModelScope.launch {
            repository.deleteSupportTicket(id)
        }
    }

    // --- Universal Category Module Operations ---
    private fun currentActorRoleName(): String = _currentRole.value.name

    fun saveBatch(batch: ProductBatchEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.saveBatch(batch, currentActorRoleName())
        }
    }

    fun deleteBatch(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.deleteBatch(id, currentActorRoleName())
        }
    }

    fun saveVariant(variant: ProductVariantEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.saveVariant(variant, currentActorRoleName())
        }
    }

    fun deleteVariant(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.deleteVariant(id, currentActorRoleName())
        }
    }

    fun saveSerialUnit(unit: SerialUnitEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.saveSerialUnit(unit, currentActorRoleName())
        }
    }

    fun deleteSerialUnit(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.deleteSerialUnit(id, currentActorRoleName())
        }
    }

    fun saveRepairOrder(order: RepairOrderEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.saveRepairOrder(order, currentActorRoleName())
        }
    }

    fun deleteRepairOrder(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.deleteRepairOrder(id, currentActorRoleName())
        }
    }

    fun savePatient(patient: PatientProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.savePatient(patient, currentActorRoleName())
        }
    }

    fun deletePatient(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.deletePatient(id, currentActorRoleName())
        }
    }

    fun savePrescription(rx: PrescriptionRecordEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.savePrescription(rx, currentActorRoleName())
        }
    }

    fun transitionPrescriptionStatus(rx: PrescriptionRecordEntity, nextStatus: String, notes: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            val requiresAuth = activeCategoryProfile.value.rules.requiresProfessionalAuthForRx
            val reviewer = _shopSettings.value.ownerName.ifBlank { currentActorRoleName() }
            val result = moduleRepository.transitionPrescriptionStatus(
                rx = rx,
                nextStatus = nextStatus,
                actorRole = currentActorRoleName(),
                reviewerName = reviewer,
                reviewNotes = notes,
                requiresProfessionalAuth = requiresAuth
            )
            withContext(Dispatchers.Main) {
                result.onSuccess {
                    _statusMessage.value = "Rx ${rx.rxNumber} updated to $nextStatus"
                }.onFailure { err ->
                    _statusMessage.value = err.message ?: "Unable to update prescription"
                }
            }
        }
    }

    fun saveTable(table: RestaurantTableEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.saveTable(table, currentActorRoleName())
        }
    }

    fun deleteTable(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.deleteTable(id, currentActorRoleName())
        }
    }

    fun saveKitchenOrder(order: KitchenOrderEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.createOrUpdateKitchenOrder(order, currentActorRoleName())
        }
    }

    fun advanceKitchenOrderStatus(order: KitchenOrderEntity, nextStatus: String) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.advanceKitchenOrderStatus(order, nextStatus, currentActorRoleName())
        }
    }

    fun saveRecipe(recipe: RecipeIngredientEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.saveRecipe(recipe, currentActorRoleName())
        }
    }

    fun deleteRecipe(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.deleteRecipe(id, currentActorRoleName())
        }
    }

    fun consumeIngredientsForDish(menuProductId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.consumeIngredientsForDish(menuProductId, 1000L, currentActorRoleName())
            withContext(Dispatchers.Main) {
                _statusMessage.value = "Ingredients deducted for 1 serving"
            }
        }
    }

    fun recordFoodWaste(log: FoodWasteLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.recordFoodWaste(log, currentActorRoleName())
            withContext(Dispatchers.Main) {
                _statusMessage.value = "Waste logged"
            }
        }
    }

    fun deleteFoodWaste(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.deleteFoodWaste(id, currentActorRoleName())
        }
    }

    fun saveShift(shift: CashierShiftEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.saveShift(shift, currentActorRoleName())
        }
    }

    fun savePromotion(promo: PromotionRuleEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.savePromotion(promo, currentActorRoleName())
        }
    }

    fun deletePromotion(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleRepository.deletePromotion(id, currentActorRoleName())
        }
    }

    fun toggleBusinessModule(moduleId: BusinessModuleId, enabled: Boolean) {
        val current = _shopSettings.value
        val enabledSet = current.enabledModulesOverride.toMutableSet()
        val disabledSet = current.disabledModulesOverride.toMutableSet()
        if (enabled) {
            enabledSet.add(moduleId.key)
            disabledSet.remove(moduleId.key)
        } else {
            enabledSet.remove(moduleId.key)
            disabledSet.add(moduleId.key)
        }
        saveShopSettings(
            current.copy(
                enabledModulesOverride = enabledSet.toList().sorted(),
                disabledModulesOverride = disabledSet.toList().sorted()
            )
        )
    }

    fun saveModuleConfig(
        serviceChargeBps: Int,
        terminalLabel: String,
        regulatoryNotes: String,
        customAttributes: List<String>
    ) {
        if (!requirePermissionOrToast(AppPermission.SETTINGS_BUSINESS)) return
        val current = _shopSettings.value
        saveShopSettings(
            current.copy(
                serviceChargeBps = serviceChargeBps,
                activeTerminalLabel = terminalLabel,
                regulatoryNotes = regulatoryNotes,
                customAttributesConfig = customAttributes
            )
        )
    }

    // --- Owner-Controlled Employee & Custom Role Management ---

    private fun requirePermissionOrToast(permission: AppPermission): Boolean {
        val session = _permissionSession.value
        return try {
            session.require(permission)
            true
        } catch (denied: AuthorizationDeniedException) {
            _statusMessage.value = denied.message
            false
        }
    }

    private fun currentBusinessId(): String =
        _permissionSession.value.businessId.ifBlank { _firebaseUser.value?.uid.orEmpty() }

    fun saveRole(role: CustomRoleEntity) {
        val actor = _permissionSession.value
        viewModelScope.launch {
            accessControlRepository.saveRole(actor, role)
                .onSuccess { saved ->
                    val bid = currentBusinessId()
                    if (bid.isNotBlank() && _firebaseUser.value != null && actor.isOwner) {
                        val roleJson = org.json.JSONObject().apply {
                            put("roleKey", saved.roleKey)
                            put("name", saved.name)
                            put("description", saved.description)
                            put("permissionsCsv", saved.permissionsCsv)
                            put("isTemplate", saved.isTemplate)
                        }.toString()
                        launch(Dispatchers.IO) {
                            enqueueSyncAndSchedule(bid, SyncEntityType.ROLE, saved.roleKey, SyncOperationType.UPDATE, roleJson)
                            employeeCloudSync.syncRole(bid, saved)
                        }
                    }
                    _statusMessage.value = "Saved role '${saved.name}'."
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to save role." }
        }
    }

    fun duplicateRole(source: CustomRoleEntity) {
        val actor = _permissionSession.value
        viewModelScope.launch {
            accessControlRepository.duplicateRole(actor, source)
                .onSuccess { copy ->
                    val bid = currentBusinessId()
                    if (bid.isNotBlank() && _firebaseUser.value != null && actor.isOwner) {
                        launch(Dispatchers.IO) { employeeCloudSync.syncRole(bid, copy) }
                    }
                    _statusMessage.value = "Duplicated role as '${copy.name}'."
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to duplicate role." }
        }
    }

    fun deleteRole(role: CustomRoleEntity) {
        val actor = _permissionSession.value
        viewModelScope.launch {
            accessControlRepository.deleteRole(actor, role)
                .onSuccess {
                    val bid = currentBusinessId()
                    if (bid.isNotBlank() && _firebaseUser.value != null && actor.isOwner) {
                        launch(Dispatchers.IO) { employeeCloudSync.deleteRemoteRole(bid, role.roleKey) }
                    }
                    _statusMessage.value = "Deleted role '${role.name}'."
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to delete role." }
        }
    }

    private fun activeWorkspaceBusinessId(): String {
        val bizList = businesses.value
        return _activeBusinessId.value.ifBlank {
            bizList.firstOrNull { it.isDefault }?.businessId
                ?: bizList.firstOrNull()?.businessId
                ?: currentBusinessId()
        }
    }

    private fun workspaceBusinessName(bizId: String): String {
        val bizList = businesses.value
        val match = bizList.firstOrNull { it.businessId == bizId }
        if (match != null && match.name.isNotBlank()) return match.name
        val defaultBiz = bizList.firstOrNull { it.isDefault } ?: bizList.firstOrNull()
        if (bizId.isBlank() || bizId == defaultBiz?.businessId || bizId == currentBusinessId()) {
            return defaultBiz?.name?.ifBlank { _shopSettings.value.shopName } ?: _shopSettings.value.shopName.ifBlank { "Main Business" }
        }
        return "another business account"
    }

    fun saveEmployee(employee: ShopUserEntity) {
        val actor = _permissionSession.value
        val activeBizId = activeWorkspaceBusinessId()
        val defaultBizId = businesses.value.firstOrNull { it.isDefault }?.businessId
            ?: businesses.value.firstOrNull()?.businessId
            ?: currentBusinessId()
        val scopedEmployee = if (employee.id == 0L) {
            employee.copy(businessId = activeBizId)
        } else {
            employee
        }
        viewModelScope.launch {
            accessControlRepository.saveEmployee(
                actor = actor,
                employee = scopedEmployee,
                activeBusinessId = activeBizId,
                defaultBusinessId = defaultBizId,
                businessNameLookup = { workspaceBusinessName(it) }
            )
                .onSuccess { saved ->
                    val bid = currentBusinessId()
                    if (bid.isNotBlank() && _firebaseUser.value != null && saved.email.isNotBlank()) {
                        val roleObj = customRoles.value.firstOrNull { it.roleKey == saved.roleId }
                        val roleName = roleObj?.name ?: saved.role
                        val branchName = branches.value.firstOrNull { it.branchKey == saved.branchId }?.name.orEmpty()
                        val deptName = departments.value.firstOrNull { it.departmentKey == saved.departmentId }?.name.orEmpty()
                        val wsBizId = saved.businessId.ifBlank { activeBizId }
                        val wsBizName = workspaceBusinessName(wsBizId)
                        val inviteResult = withContext(Dispatchers.IO) {
                            if (roleObj != null) employeeCloudSync.syncRole(bid, roleObj)
                            employeeCloudSync.createOrUpdateEmployeeInvite(
                                businessId = bid,
                                employee = saved,
                                roleName = roleName,
                                branchName = branchName,
                                departmentName = deptName,
                                workspaceBusinessId = wsBizId,
                                workspaceBusinessName = wsBizName
                            )
                        }
                        if (inviteResult.isSuccess) {
                            _statusMessage.value = "Saved '${saved.name}' under $wsBizName. They can sign in with ${saved.email} to enter directly (no setup or payment needed)."
                        } else {
                            _statusMessage.value = "Saved locally under $wsBizName. Connect online to send ${saved.email}'s sign-in access."
                        }
                    } else {
                        _statusMessage.value = "Saved employee '${saved.name}'."
                    }
                    notifyDriveBackupDirty()
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to save employee." }
        }
    }

    fun changeEmployeeRole(employee: ShopUserEntity, newRole: CustomRoleEntity) {
        val actor = _permissionSession.value
        val activeBizId = activeWorkspaceBusinessId()
        viewModelScope.launch {
            accessControlRepository.changeEmployeeRole(actor, employee, newRole)
                .onSuccess { updated ->
                    val bid = currentBusinessId()
                    if (bid.isNotBlank() && _firebaseUser.value != null && updated.email.isNotBlank()) {
                        val branchName = branches.value.firstOrNull { it.branchKey == updated.branchId }?.name.orEmpty()
                        val deptName = departments.value.firstOrNull { it.departmentKey == updated.departmentId }?.name.orEmpty()
                        val wsBizId = updated.businessId.ifBlank { activeBizId }
                        val wsBizName = workspaceBusinessName(wsBizId)
                        launch(Dispatchers.IO) {
                            employeeCloudSync.createOrUpdateEmployeeInvite(
                                businessId = bid,
                                employee = updated,
                                roleName = newRole.name,
                                branchName = branchName,
                                departmentName = deptName,
                                workspaceBusinessId = wsBizId,
                                workspaceBusinessName = wsBizName
                            )
                        }
                    }
                    _statusMessage.value = "Updated ${updated.name}'s role to ${newRole.name}."
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to change role." }
        }
    }

    fun changeEmployeeStatus(employee: ShopUserEntity, newStatus: EmployeeAccountStatus) {
        val actor = _permissionSession.value
        val activeBizId = activeWorkspaceBusinessId()
        viewModelScope.launch {
            accessControlRepository.changeEmployeeStatus(actor, employee, newStatus)
                .onSuccess { updated ->
                    val bid = currentBusinessId()
                    if (bid.isNotBlank() && _firebaseUser.value != null && updated.email.isNotBlank()) {
                        val roleName = customRoles.value.firstOrNull { it.roleKey == updated.roleId }?.name ?: updated.role
                        val branchName = branches.value.firstOrNull { it.branchKey == updated.branchId }?.name.orEmpty()
                        val deptName = departments.value.firstOrNull { it.departmentKey == updated.departmentId }?.name.orEmpty()
                        val wsBizId = updated.businessId.ifBlank { activeBizId }
                        val wsBizName = workspaceBusinessName(wsBizId)
                        launch(Dispatchers.IO) {
                            employeeCloudSync.createOrUpdateEmployeeInvite(
                                businessId = bid,
                                employee = updated,
                                roleName = roleName,
                                branchName = branchName,
                                departmentName = deptName,
                                workspaceBusinessId = wsBizId,
                                workspaceBusinessName = wsBizName
                            )
                        }
                    }
                    _statusMessage.value = "Set ${updated.name} status to ${newStatus.name.lowercase().replaceFirstChar { it.uppercase() }}."
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to update status." }
        }
    }

    fun loadEmployeeActivity(employee: ShopUserEntity) {
        val isDef = isDefaultActiveBusiness(employee.businessId.ifBlank { activeWorkspaceBusinessId() }, businesses.value)
        viewModelScope.launch(Dispatchers.IO) {
            val snap = accessControlRepository.getEmployeeActivity(employee, isDefaultBusiness = isDef)
            _selectedEmployeeActivity.value = snap
        }
    }

    fun clearEmployeeActivity() {
        _selectedEmployeeActivity.value = null
    }

    fun toggleEmployeeWorkStatus(onWork: Boolean) {
        val session = _permissionSession.value
        if (session.accountType != AccountType.EMPLOYEE || session.roleId == "local_cashier" || !session.isActive) return
        val started = if (onWork) System.currentTimeMillis() else 0L
        _isEmployeeOnWork.value = onWork
        _employeeWorkStartedAtMs.value = started
        syncMyEmployeePresence(onWork)
        _statusMessage.value = if (onWork) "Shift started — marked On Work." else "Shift ended — marked Off Work."
    }

    private fun syncMyEmployeePresence(onWork: Boolean) {
        val session = _permissionSession.value
        if (session.accountType != AccountType.EMPLOYEE || session.roleId == "local_cashier") return
        if (session.businessId.isBlank() || session.actorUid.isBlank()) return
        val started = if (onWork) _employeeWorkStartedAtMs.value.takeIf { it > 0L } ?: System.currentTimeMillis() else 0L
        _employeeWorkStartedAtMs.value = started
        val wsBizId = _activeBusinessId.value.ifBlank { session.businessId }
        viewModelScope.launch(Dispatchers.IO) {
            employeeCloudSync.updateEmployeePresence(
                shopOwnerUid = session.businessId,
                employeeUid = session.actorUid,
                email = session.actorEmail,
                fullName = session.actorName,
                roleName = session.roleName,
                workspaceBusinessId = wsBizId,
                isOnWork = onWork,
                workStartedAtMs = started
            )
        }
    }

    fun ownerEndEmployeeShift(employee: ShopUserEntity) {
        val actor = _permissionSession.value
        if (!actor.isOwner) return
        val shopOwnerUid = currentBusinessId()
        val presence = _employeePresenceMap.value[employee.firebaseUid]
            ?: _employeePresenceMap.value[employee.email.trim().lowercase()]
        val empUid = presence?.uid?.ifBlank { employee.firebaseUid } ?: employee.firebaseUid
        if (shopOwnerUid.isBlank() || empUid.isBlank()) {
            _statusMessage.value = "${employee.name} has not signed in yet."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val res = employeeCloudSync.updateEmployeePresence(
                shopOwnerUid = shopOwnerUid,
                employeeUid = empUid,
                email = employee.email,
                fullName = employee.name,
                roleName = employee.role,
                workspaceBusinessId = employee.businessId.ifBlank { activeWorkspaceBusinessId() },
                isOnWork = false,
                workStartedAtMs = 0L,
                endedBy = "owner"
            )
            withContext(Dispatchers.Main) {
                _statusMessage.value = if (res.isSuccess) {
                    "Ended shift for ${employee.name}."
                } else {
                    res.exceptionOrNull()?.message ?: "Unable to end shift."
                }
            }
        }
    }

    fun deleteEmployee(employee: ShopUserEntity) {
        val actor = _permissionSession.value
        viewModelScope.launch {
            accessControlRepository.deleteEmployee(actor, employee)
                .onSuccess {
                    val bid = currentBusinessId()
                    if (bid.isNotBlank() && _firebaseUser.value != null && actor.isOwner) {
                        val presence = _employeePresenceMap.value[employee.firebaseUid]
                            ?: _employeePresenceMap.value[employee.email.trim().lowercase()]
                        val empToDelete = if (employee.firebaseUid.isBlank() && presence != null) {
                            employee.copy(firebaseUid = presence.uid)
                        } else employee
                        launch(Dispatchers.IO) {
                            employeeCloudSync.deleteRemoteEmployee(bid, empToDelete)
                        }
                    }
                    _statusMessage.value = "Removed employee '${employee.name}'."
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to remove employee." }
        }
    }

    fun saveBranch(branch: BranchEntity) {
        val actor = _permissionSession.value
        viewModelScope.launch {
            accessControlRepository.saveBranch(actor, branch)
                .onSuccess { saved ->
                    val bid = currentBusinessId()
                    if (bid.isNotBlank() && _firebaseUser.value != null && actor.isOwner) {
                        val branchJson = org.json.JSONObject().apply {
                            put("branchKey", saved.branchKey)
                            put("name", saved.name)
                            put("city", saved.city)
                            put("phone", saved.phone)
                            put("isActive", saved.isActive)
                        }.toString()
                        launch(Dispatchers.IO) {
                            enqueueSyncAndSchedule(bid, SyncEntityType.BRANCH, saved.branchKey, SyncOperationType.UPDATE, branchJson)
                            employeeCloudSync.syncBranch(bid, saved)
                        }
                    }
                    _statusMessage.value = "Saved branch '${saved.name}'."
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to save branch." }
        }
    }

    fun deleteBranch(branch: BranchEntity) {
        val actor = _permissionSession.value
        viewModelScope.launch {
            accessControlRepository.deleteBranch(actor, branch)
                .onSuccess { _statusMessage.value = "Deleted branch '${branch.name}'." }
                .onFailure { _statusMessage.value = it.message ?: "Unable to delete branch." }
        }
    }

    fun saveDepartment(dept: DepartmentEntity) {
        val actor = _permissionSession.value
        viewModelScope.launch {
            accessControlRepository.saveDepartment(actor, dept)
                .onSuccess { saved ->
                    val bid = currentBusinessId()
                    if (bid.isNotBlank() && _firebaseUser.value != null && actor.isOwner) {
                        val deptJson = org.json.JSONObject().apply {
                            put("departmentKey", saved.departmentKey)
                            put("name", saved.name)
                            put("branchKey", saved.branchKey)
                            put("isActive", saved.isActive)
                        }.toString()
                        launch(Dispatchers.IO) {
                            enqueueSyncAndSchedule(bid, SyncEntityType.DEPARTMENT, saved.departmentKey, SyncOperationType.UPDATE, deptJson)
                            employeeCloudSync.syncDepartment(bid, saved)
                        }
                    }
                    _statusMessage.value = "Saved department '${saved.name}'."
                }
                .onFailure { _statusMessage.value = it.message ?: "Unable to save department." }
        }
    }

    fun deleteDepartment(dept: DepartmentEntity) {
        val actor = _permissionSession.value
        viewModelScope.launch {
            accessControlRepository.deleteDepartment(actor, dept)
                .onSuccess { _statusMessage.value = "Deleted department '${dept.name}'." }
                .onFailure { _statusMessage.value = it.message ?: "Unable to delete department." }
        }
    }

    companion object {
        private const val TAG = "MiniShopViewModel"

        fun startOfDayMillis(now: Long): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        fun resolvePeriodBounds(
            period: ReportPeriod,
            calendarMode: ReportCalendarMode,
            now: Long,
            customStartMs: Long? = null,
            customEndMs: Long? = null
        ): Pair<Long, Long> {
            val startOfToday = startOfDayMillis(now)
            return when (period) {
                ReportPeriod.TODAY -> startOfToday to now
                ReportPeriod.YESTERDAY -> {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = startOfToday
                        add(Calendar.DAY_OF_YEAR, -1)
                    }
                    val yStart = cal.timeInMillis
                    val yEnd = (startOfToday - 1L).coerceAtLeast(yStart)
                    yStart to yEnd
                }
                ReportPeriod.WEEK -> startOfDayMillis(now - 6L * 86_400_000L) to now
                ReportPeriod.MONTH -> {
                    val start = if (calendarMode == ReportCalendarMode.ETHIOPIAN) {
                        val ethToday = EthiopianCalendar.epochMillisToEthiopian(now)
                        EthiopianCalendar.ethiopianToStartOfDayMillis(
                            EthiopianDate(ethToday.year, ethToday.month, 1)
                        )
                    } else {
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = startOfToday
                            set(Calendar.DAY_OF_MONTH, 1)
                        }
                        cal.timeInMillis
                    }
                    start to now
                }
                ReportPeriod.YEAR -> {
                    val start = if (calendarMode == ReportCalendarMode.ETHIOPIAN) {
                        val ethToday = EthiopianCalendar.epochMillisToEthiopian(now)
                        EthiopianCalendar.ethiopianToStartOfDayMillis(
                            EthiopianDate(ethToday.year, 1, 1)
                        )
                    } else {
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = startOfToday
                            set(Calendar.MONTH, Calendar.JANUARY)
                            set(Calendar.DAY_OF_MONTH, 1)
                        }
                        cal.timeInMillis
                    }
                    start to now
                }
                ReportPeriod.CUSTOM -> {
                    val start = customStartMs ?: startOfToday
                    val end = (customEndMs ?: now).coerceAtLeast(start)
                    start to end
                }
            }
        }
    }

    // --- Durable Offline Sync Queue Actions ---

    private suspend fun enqueueSyncAndSchedule(
        businessId: String,
        entityType: String,
        entityId: String,
        operationType: String,
        payloadJson: String,
        entityVersion: Long = 1L,
        operationId: String = UUID.randomUUID().toString()
    ) {
        runCatching {
            syncQueueRepository.enqueueOperation(
                businessId = businessId,
                entityType = entityType,
                entityId = entityId,
                operationType = operationType,
                payloadJson = payloadJson,
                entityVersion = entityVersion,
                operationId = operationId
            )
            val app = getApplication<Application>()
            SyncWorkScheduler.ensurePeriodicSyncScheduled(app)
            SyncWorkScheduler.scheduleNow(app)
        }.onFailure {
            Log.w("MiniShopSyncQueue", "Failed to enqueue $entityType/$entityId: ${it.message}")
        }
    }

    fun syncQueueNow() {
        val uid = _firebaseUser.value?.uid.orEmpty()
        if (uid.isBlank()) {
            _statusMessage.value = "Sign in with Google to sync cloud records."
            return
        }
        if (_isSyncingQueue.value) return
        viewModelScope.launch {
            _isSyncingQueue.value = true
            try {
                val transport = FirestoreSyncTransport(getApplication()) { uid }
                val report = withContext(Dispatchers.IO) {
                    syncQueueRepository.processPendingOperations(transport)
                }
                _statusMessage.value = when {
                    report.processed == 0 -> "No pending records to sync."
                    report.conflicts > 0 -> "Synced ${report.synced}, ${report.conflicts} conflict(s) need review."
                    report.failedPermanent > 0 || report.needsAuth > 0 ->
                        "Synced ${report.synced}, ${report.failedPermanent + report.needsAuth} failed."
                    else -> "Synced ${report.synced + report.skippedDuplicate} record(s)."
                }
            } catch (t: Throwable) {
                _statusMessage.value = "Sync failed: ${t.message ?: "Unknown error"}"
            } finally {
                _isSyncingQueue.value = false
            }
        }
    }

    fun retrySyncOperation(operationId: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { syncQueueRepository.retryOperation(operationId) }
            syncQueueNow()
        }
    }

    fun retryAllFailedSync() {
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { syncQueueRepository.retryAllFailed() }
            if (count > 0) syncQueueNow() else _statusMessage.value = "No failed records to retry."
        }
    }

    fun resolveSyncConflictKeepLocal(operationId: Long) {
        val uid = _firebaseUser.value?.uid.orEmpty()
        if (uid.isBlank()) {
            _statusMessage.value = "Sign in required to resolve conflicts."
            return
        }
        viewModelScope.launch {
            val transport = FirestoreSyncTransport(getApplication()) { uid }
            withContext(Dispatchers.IO) {
                syncQueueRepository.resolveConflictKeepLocal(operationId, transport)
            }.onSuccess {
                _statusMessage.value = "Conflict resolved by keeping local version."
            }.onFailure {
                _statusMessage.value = "Failed to resolve conflict: ${it.message}"
            }
        }
    }

    fun resolveSyncConflictAcceptServer(operationId: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                syncQueueRepository.resolveConflictAcceptServer(operationId) { entityType, entityId, serverJson ->
                    repository.logAudit(
                        action = "SYNC_CONFLICT_ACCEPT_SERVER",
                        entityType = entityType,
                        entityId = entityId,
                        summary = "Accepted cloud version (${serverJson.take(120)})",
                        actorRole = currentActorRoleName()
                    )
                }
            }.onSuccess {
                _statusMessage.value = "Conflict resolved by accepting cloud version."
            }.onFailure {
                _statusMessage.value = "Failed to accept cloud version: ${it.message}"
            }
        }
    }

    fun clearSyncedQueueHistory() {
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) { syncQueueRepository.clearSyncedHistory() }
            _statusMessage.value = "Cleared $removed synced history item(s)."
        }
    }

    // --- Organization: Multi-Business, Branch Inventory & Transfers ---

    fun ensureAndRefreshOrganization() {
        viewModelScope.launch {
            val settings = _shopSettings.value
            val ownerUid = _firebaseUser.value?.uid.orEmpty()
            val bid = _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }
            val biz = withContext(Dispatchers.IO) {
                organizationRepository.ensureDefaultBusiness(
                    businessId = bid,
                    name = settings.shopName,
                    shopType = settings.shopType,
                    currency = settings.currency,
                    ownerUid = ownerUid
                )
            }
            _activeBusinessId.value = biz.businessId
            refreshOrganizationSummary(biz.businessId)
        }
    }

    fun refreshOrganizationSummary(targetBusinessId: String = _activeBusinessId.value) {
        val bid = targetBusinessId.ifBlank { activeWorkspaceBusinessId().ifBlank { "default_business" } }
        viewModelScope.launch {
            val (trs, sum) = withContext(Dispatchers.IO) {
                val t = db.organizationDao().getAllTransfers().filter { it.businessId == bid }.sortedByDescending { it.updatedAt }
                val s = organizationRepository.computeConsolidatedSummary(bid)
                t to s
            }
            _stockTransfers.value = trs
            _organizationSummary.value = sum
        }
    }

    fun switchActiveBusiness(businessId: String) {
        _activeBusinessId.value = businessId
        _cart.value = emptyList()
        _selectedEmployeeActivity.value = null
        val updatedSettings = _shopSettings.value.copy(activeBusinessId = businessId)
        securityService.saveShopSettings(updatedSettings)
        _shopSettings.value = updatedSettings
        refreshOrganizationSummary(businessId)
        refreshReports()
        val biz = businesses.value.firstOrNull { it.businessId == businessId }
        val bizName = biz?.name ?: "business"
        val bizType = biz?.shopType?.ifBlank { "Workspace" } ?: "Workspace"
        switchNoticeJob?.cancel()
        _businessSwitchNotice.value = BusinessSwitchNotice(
            businessId = businessId,
            name = bizName,
            shopType = bizType
        )
        switchNoticeJob = viewModelScope.launch {
            delay(2800L)
            _businessSwitchNotice.value = null
        }
    }

    fun switchActiveBranch(branchKey: String) {
        _activeBranchKey.value = branchKey
        _cart.value = emptyList()
        val updatedSettings = _shopSettings.value.copy(activeBranchKey = branchKey)
        securityService.saveShopSettings(updatedSettings)
        _shopSettings.value = updatedSettings
        refreshOrganizationSummary(_activeBusinessId.value)
        refreshReports()
        val brName = branches.value.firstOrNull { it.branchKey == branchKey }?.name ?: "branch"
        _statusMessage.value = "Switched to $brName."
    }

    fun requestBranchBorrow(
        fromBranch: BranchEntity,
        toBranch: BranchEntity,
        items: List<TransferDraftLine>,
        notes: String
    ) {
        val bid = _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                organizationRepository.createBorrowRequest(
                    businessId = bid,
                    fromBranchKey = fromBranch.branchKey,
                    fromBranchName = fromBranch.name,
                    toBranchKey = toBranch.branchKey,
                    toBranchName = toBranch.name,
                    items = items,
                    notes = notes,
                    requestedBy = currentActorRoleName()
                )
            }.onSuccess { tr ->
                refreshOrganizationSummary(bid)
                _statusMessage.value = "Borrow request ${tr.transferCode} sent for owner approval."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to submit borrow request."
            }
        }
    }

    fun approveBranchBorrow(transferId: Long) {
        if (_currentRole.value != UserRole.OWNER) {
            _statusMessage.value = "Only the owner can approve stock borrowing."
            return
        }
        val bid = _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                organizationRepository.approveBorrowRequest(transferId, currentActorRoleName())
            }.onSuccess { tr ->
                refreshOrganizationSummary(bid)
                refreshReports()
                _statusMessage.value = "Approved ${tr.transferCode}. Stock transferred to ${tr.toBranchName}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to approve borrow request."
            }
        }
    }

    fun availablePaidBusinessScopes(): List<BillingScope> {
        val existingKeys = businesses.value.mapIndexed { idx, biz ->
            BillingScope.makeKey(biz.businessId, "", idx == 0 || biz.isDefault)
        }.toSet()
        return _scopedSubscriptions.value.entries
            .filter { (key, sub) ->
                key.startsWith("biz_") &&
                    !key.contains("__br_") &&
                    key !in existingKeys &&
                    sub.isActiveNow()
            }
            .map { (key, sub) ->
                BillingScope(
                    scopeKey = key,
                    businessId = key.removePrefix("biz_"),
                    branchId = "",
                    label = sub.scopeLabel.ifBlank { "Paid Business Account" },
                    isPrimary = false
                )
            }
    }

    fun pendingNewBusinessPayments(): List<PaymentSubmissionRecord> {
        val existingKeys = businesses.value.mapIndexed { idx, biz ->
            BillingScope.makeKey(biz.businessId, "", idx == 0 || biz.isDefault)
        }.toSet()
        val activePaidKeys = _scopedSubscriptions.value.filterValues { it.isActiveNow() }.keys
        return _paymentSubmissions.value.filter { sub ->
            sub.status.equals("PENDING", ignoreCase = true) &&
                sub.scopeKey.startsWith("biz_") &&
                !sub.scopeKey.contains("__br_") &&
                sub.scopeKey !in existingKeys &&
                sub.scopeKey !in activePaidKeys
        }
    }

    fun requestNewBusinessSubscription(desiredName: String = ""): BillingScope {
        val newBizId = "slot_${UUID.randomUUID().toString().take(8)}"
        val scopeKey = BillingScope.makeKey(newBizId, "", false)
        val cleanLabel = desiredName.trim().ifBlank { "New Business #${businesses.value.size + 1}" }
        val scope = BillingScope(
            scopeKey = scopeKey,
            businessId = newBizId,
            branchId = "",
            label = cleanLabel,
            isPrimary = false
        )
        _pendingNewBusinessScope.value = scope
        startSubscriptionListeners()
        return scope
    }

    fun clearPendingNewBusinessScope() {
        _pendingNewBusinessScope.value = null
    }

    fun createBusiness(
        name: String,
        shopType: String,
        currency: String,
        paidSlotScopeKey: String? = null,
        onRequireSubscription: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val isAdditional = businesses.value.isNotEmpty()
            val paidSlot = if (isAdditional) {
                val slots = availablePaidBusinessScopes()
                slots.firstOrNull { it.scopeKey == paidSlotScopeKey } ?: slots.firstOrNull()
            } else {
                null
            }
            if (isAdditional && paidSlot == null) {
                _statusMessage.value = "Subscription & admin approval required before adding another business account."
                requestNewBusinessSubscription(name)
                onRequireSubscription()
                return@launch
            }
            val ownerUid = _firebaseUser.value?.uid.orEmpty()
            withContext(Dispatchers.IO) {
                organizationRepository.createBusiness(
                    name = name,
                    shopType = shopType,
                    currency = currency,
                    ownerUid = ownerUid,
                    actorRole = currentActorRoleName(),
                    forcedBusinessId = paidSlot?.businessId
                )
            }.onSuccess { created ->
                if (_pendingNewBusinessScope.value?.scopeKey == paidSlot?.scopeKey) {
                    _pendingNewBusinessScope.value = null
                }
                switchActiveBusiness(created.businessId)
                _statusMessage.value = "Created & switched to '${created.name}'."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to create business."
            }
        }
    }

    fun setBranchStock(branchKey: String, product: ProductEntity, qtyMilli: Long) {
        val bid = _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                organizationRepository.setBranchStock(
                    businessId = bid,
                    branchKey = branchKey,
                    productId = product.id,
                    productName = product.name,
                    qtyMilli = qtyMilli,
                    lowStockThresholdMilli = product.lowStockThreshold.toLong() * 1000L,
                    actorRole = currentActorRoleName()
                )
            }.onSuccess {
                refreshOrganizationSummary(bid)
                _statusMessage.value = "Updated branch stock for ${product.name}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to update branch stock."
            }
        }
    }

    fun createStockTransfer(
        fromBranch: BranchEntity,
        toBranch: BranchEntity,
        items: List<TransferDraftLine>,
        notes: String
    ) {
        val bid = _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                organizationRepository.createTransferDraft(
                    businessId = bid,
                    fromBranchKey = fromBranch.branchKey,
                    fromBranchName = fromBranch.name,
                    toBranchKey = toBranch.branchKey,
                    toBranchName = toBranch.name,
                    items = items,
                    notes = notes,
                    createdBy = currentActorRoleName()
                )
            }.onSuccess { tr ->
                refreshOrganizationSummary(bid)
                _statusMessage.value = "Created draft transfer ${tr.transferCode}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to create transfer."
            }
        }
    }

    fun dispatchStockTransfer(transferId: Long) {
        val bid = _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                organizationRepository.dispatchTransfer(transferId, currentActorRoleName())
            }.onSuccess { tr ->
                refreshOrganizationSummary(bid)
                _statusMessage.value = "Dispatched transfer ${tr.transferCode}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to dispatch transfer."
            }
        }
    }

    fun receiveStockTransfer(transferId: Long, receiveDeltaByItemId: Map<Long, Long>) {
        val bid = _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                organizationRepository.receiveTransfer(transferId, receiveDeltaByItemId, currentActorRoleName())
            }.onSuccess { tr ->
                refreshOrganizationSummary(bid)
                _statusMessage.value = "Transfer ${tr.transferCode} updated: ${tr.status}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to receive transfer."
            }
        }
    }

    fun rejectStockTransfer(transferId: Long, reason: String) {
        val bid = _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                organizationRepository.rejectTransfer(transferId, reason, currentActorRoleName())
            }.onSuccess { tr ->
                refreshOrganizationSummary(bid)
                _statusMessage.value = "Rejected transfer ${tr.transferCode}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to reject transfer."
            }
        }
    }

    // ─── Phase 3: Double-Entry Accounting & POS Reconciliation ───

    private fun accountingBusinessId(): String =
        _activeBusinessId.value.ifBlank { currentBusinessId().ifBlank { "default_business" } }

    fun ensureAndRefreshAccounting() {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            val (entries, periods, tb, bs, cf, rec) = withContext(Dispatchers.IO) {
                accountingRepository.ensureDefaultAccountsSeeded()
                val rec = accountingRepository.reconcileWithPos(bid, isDefaultBusiness = true)
                val tb = accountingRepository.computeTrialBalance(bid)
                val bs = accountingRepository.computeBalanceSheet(bid)
                val cf = accountingRepository.computeCashFlow(bid)
                val entries = db.accountingDao().getRecentEntries(bid, limit = 150)
                val periods = db.accountingDao().getPeriodsForBusiness(bid)
                AccountingSnapshot(entries, periods, tb, bs, cf, rec)
            }
            _journalEntries.value = entries
            _accountingPeriods.value = periods
            _trialBalance.value = tb
            _balanceSheet.value = bs
            _cashFlowReport.value = cf
            _posReconciliation.value = rec
        }
    }

    fun syncAccountingFromPos() {
        if (_isSyncingAccounting.value) return
        _isSyncingAccounting.value = true
        val bid = accountingBusinessId()
        viewModelScope.launch {
            try {
                val rec = withContext(Dispatchers.IO) {
                    accountingRepository.reconcileWithPos(bid, isDefaultBusiness = true)
                }
                ensureAndRefreshAccounting()
                _statusMessage.value = if (rec.entriesSyncedCount > 0) {
                    "Synced ${rec.entriesSyncedCount} POS entries to ledger."
                } else {
                    if (rec.isReconciled) "Ledger is up to date and 100% reconciled." else "Sync complete; check variance details."
                }
            } finally {
                _isSyncingAccounting.value = false
            }
        }
    }

    fun postManualJournalEntry(description: String, lines: List<JournalLineInput>) {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                accountingRepository.postJournalEntry(
                    businessId = bid,
                    entryDateMs = System.currentTimeMillis(),
                    description = description,
                    lines = lines,
                    actorRole = currentActorRoleName()
                )
            }.onSuccess { entry ->
                ensureAndRefreshAccounting()
                _statusMessage.value = "Posted journal entry ${entry.entryNumber}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to post journal entry."
            }
        }
    }

    fun reverseJournalEntry(entryId: Long, reason: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                accountingRepository.reverseEntry(entryId, reason, currentActorRoleName())
            }.onSuccess { rev ->
                ensureAndRefreshAccounting()
                _statusMessage.value = "Created reversal ${rev.entryNumber}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to reverse entry."
            }
        }
    }

    fun closeAccountingPeriod(periodKey: String, notes: String) {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                accountingRepository.closePeriod(bid, periodKey, notes, currentActorRoleName())
            }.onSuccess {
                ensureAndRefreshAccounting()
                _statusMessage.value = "Closed accounting period $periodKey."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to close period."
            }
        }
    }

    fun reopenAccountingPeriod(periodKey: String, reason: String) {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                accountingRepository.reopenPeriod(bid, periodKey, reason, currentActorRoleName())
            }.onSuccess {
                ensureAndRefreshAccounting()
                _statusMessage.value = "Reopened accounting period $periodKey."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to reopen period."
            }
        }
    }

    private data class AccountingSnapshot(
        val entries: List<JournalEntryEntity>,
        val periods: List<AccountingPeriodEntity>,
        val trialBalance: TrialBalanceReport,
        val balanceSheet: BalanceSheetReport,
        val cashFlow: CashFlowReport,
        val reconciliation: PosReconciliationReport
    )

    // ─── Phase 4: Manual Subscriptions & Gifts ───

    fun billingScopes(): List<BillingScope> {
        val bizList = businesses.value
        val branchList = branches.value.filter { it.isActive }
        val defaultBiz = bizList.firstOrNull { it.isDefault } ?: bizList.firstOrNull()
        val defaultBizId = defaultBiz?.businessId ?: currentBusinessId().ifBlank { "default" }
        val defaultBizName = defaultBiz?.name ?: _shopSettings.value.shopName.ifBlank { "Main Business" }
        val scopes = mutableListOf<BillingScope>()

        if (bizList.size <= 1 && branchList.size <= 1) {
            scopes += BillingScope(
                scopeKey = BillingScope.PRIMARY_SCOPE_KEY,
                businessId = defaultBizId,
                branchId = branchList.firstOrNull()?.branchKey.orEmpty(),
                label = defaultBizName,
                isPrimary = true
            )
            return scopes
        }

        val orderedBusinesses = if (bizList.isEmpty()) {
            listOf(BusinessEntity(businessId = defaultBizId, name = defaultBizName, isDefault = true))
        } else bizList

        orderedBusinesses.forEachIndexed { bIdx, biz ->
            val isPrimaryBiz = bIdx == 0
            if (isPrimaryBiz && branchList.size > 1) {
                branchList.forEachIndexed { brIdx, br ->
                    val isPrimary = brIdx == 0
                    scopes += BillingScope(
                        scopeKey = BillingScope.makeKey(biz.businessId, br.branchKey, isPrimary),
                        businessId = biz.businessId,
                        branchId = br.branchKey,
                        label = "${biz.name} • ${br.name}",
                        isPrimary = isPrimary
                    )
                }
            } else {
                val isPrimary = isPrimaryBiz
                scopes += BillingScope(
                    scopeKey = BillingScope.makeKey(biz.businessId, if (isPrimary) branchList.firstOrNull()?.branchKey.orEmpty() else "", isPrimary),
                    businessId = biz.businessId,
                    branchId = if (isPrimary) branchList.firstOrNull()?.branchKey.orEmpty() else "",
                    label = biz.name,
                    isPrimary = isPrimary
                )
            }
        }
        val pendingScope = _pendingNewBusinessScope.value
        if (pendingScope != null && scopes.none { it.scopeKey == pendingScope.scopeKey }) {
            scopes += pendingScope
        }
        return scopes
    }

    fun activeBillingScope(): BillingScope {
        val all = billingScopes()
        val curBiz = _activeBusinessId.value
        val curBr = _activeBranchKey.value
        return all.firstOrNull { it.businessId == curBiz && (curBr.isBlank() || it.branchId == curBr) }
            ?: all.firstOrNull { it.businessId == curBiz }
            ?: all.firstOrNull()
            ?: BillingScope(scopeKey = BillingScope.PRIMARY_SCOPE_KEY, businessId = currentBusinessId(), label = _shopSettings.value.shopName.ifBlank { "Main Business" }, isPrimary = true)
    }

    fun unpaidActiveScopeLabel(): String? {
        if (!_permissionSession.value.isOwner) return null
        val all = billingScopes()
        if (all.size <= 1) return null
        val active = activeBillingScope()
        if (active.isPrimary) return null
        val scoped = _scopedSubscriptions.value[active.scopeKey]
        return if (scoped?.isActiveNow() == true) null else active.label
    }

    fun startSubscriptionListeners() {
        val uid = _firebaseUser.value?.uid.orEmpty()
        if (uid.isBlank()) return
        if (_permissionSession.value.accountType == AccountType.EMPLOYEE && _permissionSession.value.roleId != "local_cashier") {
            return
        }
        // Instant cached read before remote snapshots arrive
        subscriptionRepository.getCachedSubscription(uid)?.let { _userSubscription.value = it }
        _subscriptionLoadError.value = null
        subscriptionListenerJob?.cancel()
        subscriptionListenerJob = viewModelScope.launch {
            launch {
                subscriptionRepository.observeActivePlans(
                    onError = { _subscriptionLoadError.value = it }
                ).collect {
                    _subscriptionPlans.value = it
                    if (it.isNotEmpty()) _subscriptionLoadError.value = null
                }
            }
            launch {
                subscriptionRepository.observeActivePaymentMethods(
                    onError = { _subscriptionLoadError.value = it }
                ).collect { _subscriptionMethods.value = it }
            }
            launch {
                subscriptionRepository.observeMySubscription(uid).collect { sub ->
                    _userSubscription.value = sub
                    if (sub != null && sub.isRenewalDueSoon()) {
                        launch {
                            subscriptionRepository.maybeNotifyAdminOfRenewal(
                                sub = sub,
                                shopName = _shopSettings.value.shopName
                            )
                        }
                    }
                }
            }
            launch {
                subscriptionRepository.observeMyScopedSubscriptions(uid).collect { map ->
                    _scopedSubscriptions.value = map
                }
            }
            launch {
                subscriptionRepository.observeMySubmissions(
                    userId = uid,
                    onError = { _subscriptionLoadError.value = it }
                ).collect { _paymentSubmissions.value = it }
            }
            launch {
                subscriptionRepository.observeMyGifts(uid).collect { _giftRecords.value = it }
            }
            launch {
                subscriptionRepository.observeMyNotifications(uid).collect { _subscriptionNotifications.value = it }
            }
        }
    }

    fun markSubscriptionNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        _subscriptionNotifications.value = _subscriptionNotifications.value.map {
            if (it.id == notificationId) it.copy(read = true) else it
        }
        viewModelScope.launch {
            subscriptionRepository.markNotificationRead(notificationId)
        }
    }

    fun submitSubscriptionPayment(
        plan: SubscriptionPlan,
        method: PaymentMethodInfo,
        payerPhone: String,
        payerAccountName: String,
        transactionReference: String,
        notes: String,
        onResult: (Boolean) -> Unit = {},
        scope: BillingScope? = null
    ) {
        if (_isSubmittingSubscription.value) return
        val targetScope = scope ?: activeBillingScope()
        _isSubmittingSubscription.value = true
        viewModelScope.launch {
            var succeeded = false
            try {
                val res = subscriptionRepository.submitPaymentRequest(
                    businessId = targetScope.businessId.ifBlank { accountingBusinessId() },
                    shopName = _shopSettings.value.shopName,
                    plan = plan,
                    method = method,
                    payerPhone = payerPhone,
                    payerAccountName = payerAccountName,
                    transactionReference = transactionReference,
                    notes = notes,
                    branchId = targetScope.branchId,
                    scopeKey = targetScope.scopeKey,
                    scopeLabel = targetScope.label
                )
                res.onSuccess {
                    succeeded = true
                    _statusMessage.value = "Payment submitted for ${targetScope.label}! Admin will verify it shortly."
                }.onFailure {
                    _statusMessage.value = it.message ?: "Unable to submit payment."
                }
            } finally {
                _isSubmittingSubscription.value = false
                onResult(succeeded)
            }
        }
    }

    fun submitSupportGift(
        senderName: String,
        method: PaymentMethodInfo,
        amountEtb: Double,
        transactionReference: String,
        message: String
    ) {
        if (_isSubmittingSubscription.value) return
        _isSubmittingSubscription.value = true
        viewModelScope.launch {
            try {
                val res = subscriptionRepository.submitGift(
                    senderName = senderName,
                    method = method,
                    amountEtb = amountEtb,
                    transactionReference = transactionReference,
                    message = message
                )
                res.onSuccess {
                    _statusMessage.value = "Thank you! Your gift reference was recorded."
                }.onFailure {
                    _statusMessage.value = it.message ?: "Unable to submit gift."
                }
            } finally {
                _isSubmittingSubscription.value = false
            }
        }
    }

    fun postStatusMessage(msg: String) {
        _statusMessage.value = msg
    }

    // ─── Phase 6: Daily Operations ───

    fun refreshCashDrawerTotals() {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            _cashDrawerTotals.value = withContext(Dispatchers.IO) {
                operationsRepository.getCashDrawerTotals(bid)
            }
        }
    }

    fun recordStockCount(productId: Long, countedQtyMilli: Long, notes: String) {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                operationsRepository.recordAndFinalizeStockCount(
                    businessId = bid,
                    lines = listOf(StockCountDraftLine(productId, countedQtyMilli)),
                    notes = notes,
                    finalizeNow = true,
                    actorRole = currentActorRoleName()
                )
            }.onSuccess {
                _statusMessage.value = "Stock count ${it.countCode} finalized."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to finalize stock count."
            }
        }
    }

    fun recordStockWriteOff(productId: Long, qtyMilli: Long, reason: String, notes: String) {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                operationsRepository.recordWriteOff(bid, productId, qtyMilli, reason, notes, currentActorRoleName())
            }.onSuccess {
                _statusMessage.value = "Recorded write-off for ${it.productNameSnapshot}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to record write-off."
            }
        }
    }

    fun recordPurchaseReturn(productId: Long, qtyMilli: Long, creditCents: Long, reason: String) {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                operationsRepository.recordPurchaseReturn(bid, null, null, productId, qtyMilli, creditCents, reason, currentActorRoleName())
            }.onSuccess {
                _statusMessage.value = "Recorded purchase return for ${it.productNameSnapshot}."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to record purchase return."
            }
        }
    }

    fun recordCashDrawerMovement(type: String, amountCents: Long, reason: String) {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                operationsRepository.recordCashDrawerMovement(bid, type, amountCents, reason, null, currentActorRoleName())
            }.onSuccess {
                refreshCashDrawerTotals()
                _statusMessage.value = "Recorded $type drawer movement."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to record cash movement."
            }
        }
    }

    fun createRecurringExpense(category: String, description: String, amountCents: Long, frequency: String) {
        val bid = accountingBusinessId()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                operationsRepository.createRecurringExpense(bid, category, description, amountCents, "CASH", frequency)
            }.onSuccess {
                _statusMessage.value = "Created recurring expense '${it.description}'."
            }.onFailure {
                _statusMessage.value = it.message ?: "Unable to create recurring expense."
            }
        }
    }

    fun toggleRecurringExpense(id: Long, active: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { operationsRepository.setRecurringExpenseActive(id, active) }
        }
    }

    fun runDueRecurringExpenses() {
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { operationsRepository.runDueRecurringExpenses() }
            _statusMessage.value = if (count > 0) "Generated $count due expense(s)." else "No recurring expenses are due right now."
        }
    }
}

