package com.example.core.i18n

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.localeDataStore by preferencesDataStore(name = "minishop_locale")

enum class AppLanguage(val code: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    AMHARIC("am", "አማርኛ"),
    AFAAN_OROMO("om", "Afaan Oromoo")
}

enum class AppThemeMode(val code: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark")
}

class LocalePreferences(private val context: Context) {
    private val keyLang = stringPreferencesKey("selected_language")
    private val keyTheme = stringPreferencesKey("selected_theme_mode")

    val languageFlow: Flow<AppLanguage> = context.localeDataStore.data.map { prefs ->
        val code = prefs[keyLang] ?: AppLanguage.ENGLISH.code
        AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.ENGLISH
    }

    val themeModeFlow: Flow<AppThemeMode> = context.localeDataStore.data.map { prefs ->
        val code = prefs[keyTheme] ?: AppThemeMode.LIGHT.code
        AppThemeMode.entries.firstOrNull { it.code == code } ?: AppThemeMode.LIGHT
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.localeDataStore.edit { prefs ->
            prefs[keyLang] = language.code
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.localeDataStore.edit { prefs ->
            prefs[keyTheme] = mode.code
        }
    }
}

interface AppStrings {
    val appName: String
    val navDashboard: String
    val navPos: String
    val navInventory: String
    val navMore: String
    val roleOwner: String
    val roleCashier: String
    val unlockOwnerTitle: String
    val unlockOwnerSubtitle: String
    val enterOwnerPassword: String
    val enterOwnerPin: String
    val unlock: String
    val cancel: String
    val save: String
    val delete: String
    val confirm: String
    val close: String
    val searchHint: String
    val scanBarcode: String
    val manualBarcodeHint: String
    val apply: String
    val todaySales: String
    val todayProfit: String
    val activeProducts: String
    val lowStockAlert: String
    val quickActions: String
    val newSale: String
    val addProduct: String
    val suppliersAndPo: String
    val customersAndCredit: String
    val expenses: String
    val reports: String
    val backupAndSecurity: String
    val calculatorTitle: String
    val loadSampleData: String
    val emptyShopTitle: String
    val emptyShopSubtitle: String
    val posTitle: String
    val cartTitle: String
    val emptyCart: String
    val subtotal: String
    val discount: String
    val taxLabel: String
    val total: String
    val paymentMethod: String
    val methodCash: String
    val methodTelebirr: String
    val methodBank: String
    val methodCard: String
    val methodCredit: String
    val methodMixed: String
    val selectCustomer: String
    val paidAmount: String
    val saleNotes: String
    val dueDateLabel: String
    val completeSale: String
    val receiptTitle: String
    val reprintReceipt: String
    val refundSale: String
    val refundReasonHint: String
    val printReceipt: String
    val sharePdf: String
    val salesHistoryTitle: String
    val productsTitle: String
    val inventoryTitle: String
    val productName: String
    val autoTranslate: String
    val translatingLabel: String
    val sku: String
    val barcode: String
    val category: String
    val costPrice: String
    val sellPrice: String
    val stockQty: String
    val lowStockThreshold: String
    val expiryDateLabel: String
    val expiringSoonFilter: String
    val activeStatusLabel: String
    val unitLabel: String
    val customUnitOption: String
    val selectOrTypeUnitHint: String
    val autoTranslatedStatus: String
    val adjustStock: String
    val stockMovements: String
    val lowStockOnly: String
    val allItems: String
    val suppliersTitle: String
    val addSupplier: String
    val createPo: String
    val receiveOrder: String
    val paySupplier: String
    val balanceOwed: String
    val customersTitle: String
    val addCustomer: String
    val recordRepayment: String
    val customerStatement: String
    val creditBalance: String
    val expensesTitle: String
    val addExpense: String
    val amount: String
    val description: String
    val reportsTitle: String
    val periodToday: String
    val periodYesterday: String
    val periodWeek: String
    val periodMonth: String
    val periodYear: String
    val periodCustom: String
    val grossSales: String
    val netSales: String
    val cogs: String
    val grossProfit: String
    val netProfit: String
    val completedSales: String
    val inventoryCostValue: String
    val inventoryRetailValue: String
    val purchasesSummaryTitle: String
    val paymentBreakdownTitle: String
    val receivables: String
    val payables: String
    val productProfitTitle: String
    val expenseBreakdownTitle: String
    val exportCsv: String
    val exportPdf: String
    val shopSetupTitle: String
    val ownerNameLabel: String
    val phoneLabel: String
    val addressLabel: String
    val currencyLabel: String
    val taxPercentLabel: String
    val receiptFooterLabel: String
    val allowNegativeStockLabel: String
    val usersTitle: String
    val auditLogsTitle: String
    val securityTitle: String
    val setOwnerPassword: String
    val setOwnerPin: String
    val pinModeLabel: String
    val passwordModeLabel: String
    val appLaunchLockLabel: String
    val pinStrengthHint: String
    val switchRole: String
    val passwordStrengthHint: String
    val themeTitle: String
    val themeLight: String
    val themeDark: String
    val themeSystem: String
    val devGateTitle: String
    val devGateSubtitle: String
    val devGateInputLabel: String
    val devGateActivateButton: String
    val backupTitle: String
    val createBackup: String
    val exportBackupFile: String
    val shareBackup: String
    val restoreBackup: String
    val pickBackupFile: String
    val backupPassphrase: String
    val restoreWarningTitle: String
    val restoreWarningBody: String
    val restoreConfirmCheck: String
    val restoreAction: String
    val licenseTitle: String
    val deviceIdLabel: String
    val serverUrlLabel: String
    val activationKeyLabel: String
    val signedTokenLabel: String
    val verifyOfflineToken: String
    val activateOnline: String
    val renewLicense: String
    val languageTitle: String
    val ownerRestrictedNotice: String
    val lockedOutPrefix: String
    val wrongPasswordPrefix: String
    val cameraPermissionRequired: String
    val developerSupportTitle: String
    val supportPortalUrlLabel: String
    val supportSubjectLabel: String
    val supportMessageLabel: String
    val submitSupportRequest: String
    val syncSupportReplies: String
    val shareDiagnostics: String
    val developerSolutionLabel: String
    val copyDeviceId: String
    val contactUsTitle: String
    val contactUsSubtitle: String
    val noContactLinksMessage: String
    val sellingUnitLabel: String
    val purchaseUnitLabel: String
    val piecesPerPackageLabel: String
    val packageCostLabel: String
    val totalSellingUnitsLabel: String
    val costPerSellingUnitLabel: String
    val profitPerSellingUnitLabel: String
    val expectedTotalProfitLabel: String
    val realizedProfitTitle: String
    val expectedProfitTitle: String
    val newAdminReplyBadge: String
    val adminConsoleTitle: String
    val signOutLabel: String
    val shopNameLabel: String
    val shopTypeLabel: String
    val cityLabel: String
    val costingMethodLabel: String
    val signInTitle: String
    val signInSubtitle: String
    val signingInLabel: String
    val continueWithGoogle: String
    val onboardingTitle: String
    val onboardingSubtitle: String
    val completeSetupButton: String
    val accountSuspendedTitle: String
    val accountSuspendedSubtitle: String
    val accountDeactivatedTitle: String
    val accountDeactivatedSubtitle: String
    val statusReasonPrefix: String
    val priorityLabel: String
    val attachScreenshotLabel: String
    val replyHint: String
    val sendReplyLabel: String
    val unitsAndPricingTitle: String
    val totalPurchasePriceLabel: String
    val purchaseQuantityLabel: String
    val costPerPurchaseUnitLabel: String
    val sameUnitDirectHint: String
    val configuredUnitsSummaryLabel: String
    val flexibleSaleLabel: String
    val normalSaleLabel: String
    val resetToNormalLabel: String
    val customSellingPriceLabel: String
    val customPriceRequiredError: String
    val quantityDisplayLabel: String
    val knownQtyLabel: String
    val unknownQtyLabel: String
    val dispensedQtyLabel: String
    val portionLabelHint: String
    val unknownQtyWarningLabel: String
    val priceUnchangedNote: String
    val allowCashierFlexibleSellingLabel: String
    val pendingReconciliationTitle: String
    val reconcileActionLabel: String
    val reconcileDialogTitle: String
    val normalSalesRevenueLabel: String
    val flexibleSalesRevenueLabel: String
    val unresolvedProfitWarning: String
    val unresolvedSaleBadge: String
    val portionPresetTitle: String
    val portionPresetNameLabel: String
    val portionPresetQtyLabel: String
    val addAnotherFlexibleLine: String
    // Agent referral & Admin user lifecycle
    val agentReferralQuestion: String
    val agentReferralHint: String
    val noAgentOption: String
    val agentCodeLabel: String
    val agentNameLabel: String
    val referringAgentLabel: String
    val agentsTabLabel: String
    val addAgentButton: String
    val allAgentsFilter: String
    val agentSavedMsg: String
    val statusActiveLabel: String
    val statusInactiveLabel: String
    val statusSuspendedLabel: String
    val actionActivate: String
    val actionDeactivate: String
    val actionSuspend: String
    val actionReactivate: String
    val confirmStatusChangeTitle: String
    val statusChangeReasonLabel: String
    val adminProtectedBadge: String
    // Calendar & Advanced Reports
    val calendarModeLabel: String
    val calendarGregorian: String
    val calendarEthiopian: String
    val selectDateRangeTitle: String
    val startDateLabel: String
    val endDateLabel: String
    val invalidDateRangeError: String
    val inventoryMovementsSummaryTitle: String
    val yearLabel: String
    val monthLabel: String
    val dayLabel: String
    val ordersCountLabel: String
    val refundedCountLabel: String
    val activePeriodLabel: String
    // Common UI & Status Messages
    val ownerLockedDesc: String
    val activeCashierPrefix: String
    val noStaffProfiles: String
    val staffDisabledLabel: String
    val selectedLabel: String
    val useLabel: String
    val addButton: String
    val nameLabel: String
    val emailLabel: String
    val fifoLabel: String
    val weightedAvgLabel: String
    val taxInclusiveLabel: String
    val receiptHeaderLabel: String
    val noAuditLogs: String
    val invoicesTitle: String
    val noInvoicesYet: String
    val repaymentsTitle: String
    val noRepaymentsYet: String
    val addLineItemLabel: String
    val supplierPaymentLabel: String
    val expenseDatePrefix: String
    val expenseRent: String
    val expenseUtilities: String
    val expenseTransport: String
    val expenseWages: String
    val expenseSupplies: String
    val expenseOther: String
    val googleAccountLabel: String
    val ownerPinSavedMsg: String
    val ownerPasswordSavedMsg: String
    val statusPrefix: String
    val portalUrlLabel: String
    val hidePortalUrlLabel: String
    val threadLabel: String
    val noRepliesYet: String
    val removeLabel: String
    val officialEmailLabel: String
    val supportPhoneLabel: String
    val officialWebsiteLabel: String
    val noAppForLinkMsg: String
    val openPrefix: String
    val showPasswordDesc: String
    val hidePasswordDesc: String
    val backspaceDesc: String
    val decreaseDesc: String
    val increaseDesc: String
    val balancePrefix: String
    val cannotDropBelowZeroMsg: String
    val englishLabel: String
    val amharicLabel: String
    val afaanOromoLabel: String
    val placeholderCustomUnit: String
    val placeholderQtySample: String
    val placeholderPortionSample: String
    val searchUsersPlaceholder: String
    val unnamedShopLabel: String
    val adminResponseLabel: String
    val updateTicketLabel: String
    val addOrUpdateUnitLabel: String
    val unitIdLabel: String
    val symbolLabel: String
    val saveUnitLabel: String
    val newShopCategoryLabel: String
    val addCategoryLabel: String
    val publishContactConfigLabel: String
    val refreshLabel: String
    val usersTabLabel: String
    val complaintsTabLabel: String
    val unitsTabLabel: String
    val shopTypesTabLabel: String
    val contactTabLabel: String
    val reasonCountCorrection: String
    val reasonDamaged: String
    val reasonExpired: String
    val reasonRestock: String
    val reasonOther: String
    // ViewModel Feedback Messages
    val msgSavedUser: String
    val msgShopSettingsSaved: String
    val msgOwnerPermRequiredFlex: String
    val msgOutOfStock: String
    val msgInsufficientStock: String
    val msgNoProductMatchesCode: String
    val msgCheckoutFailed: String
    val msgSaleRefunded: String
    val msgRefundFailed: String
    val msgSavedProduct: String
    val msgStockUpdated: String
    val msgStockAdjustFailed: String
    val msgStockReconciled: String
    val msgReconcileFailed: String
    val msgSupplierSaved: String
    val msgPoCreated: String
    val msgStockReceived: String
    val msgSupplierPaymentRecorded: String
    val msgCustomerSaved: String
    val msgRepaymentRecorded: String
    val msgExpenseRecorded: String
    val msgSampleCatalogLoaded: String
    val msgBackupCreated: String
    val msgBackupExported: String
    val msgBackupFailed: String
    val msgExportFailed: String
    val msgPrintFailed: String
    val msgDecryptFailed: String
    val msgRestoreVerified: String
    val msgRestoreMismatch: String
    val msgRestoreFailed: String
    val msgCopiedDeviceId: String
    val msgSupportSubmitted: String
    val msgSavedOfflinePending: String
    val msgShareViaAppHint: String
    val msgSupportSaveFailed: String
    val msgReplySyncFailed: String
    val msgShopSetupCompleted: String
    val msgUserStatusUpdated: String
    val msgTicketUpdated: String
    val msgUnitSaved: String
    val msgShopCategorySaved: String
    val msgContactConfigPublished: String
    val msgEnterPortalUrlFirst: String
    val msgSyncedUpdatesPrefix: String
    val msgPortalUnreachable: String
    val msgDevSolutionSaved: String
    val stockInLabel: String
    val stockOutLabel: String
    val referralsCountLabel: String
    val planLabel: String
    val expiresLabel: String
    val daysShort: String
    val archiveLabel: String
    val adminRoleLabel: String
    val userRoleLabel: String
    val priorityLow: String
    val priorityMedium: String
    val priorityHigh: String
    val priorityUrgent: String
    val catComplaint: String
    val catBug: String
    val catCalcError: String
    val catAssistance: String
    val catFeatureRequest: String
    val catLicense: String
    val catBackup: String
    val catOther: String
    val ticketStatusSubmitted: String
    val ticketStatusUnderReview: String
    val ticketStatusAwaitingReply: String
    val ticketStatusResolved: String
    val ticketStatusClosed: String
    val poStatusOrdered: String
    val poStatusReceived: String
    val saleStatusCompleted: String
    val saleStatusRefunded: String
    val telegramUrlLabel: String
    val facebookUrlLabel: String
    val tiktokUrlLabel: String
    val xTwitterUrlLabel: String
    val instagramUrlLabel: String
    val youtubeUrlLabel: String
    val informalPortionLabel: String
    val msgAutoTranslationUnavailable: String
    val msgActivationRequestFailed: String
    val msgRenewalRequestFailed: String
    val reasonSale: String
    // Google Drive Auto-Backup
    val driveBackupTitle: String
    val driveBackupFreeTag: String
    val driveProtectedTitle: String
    val driveNotConnectedTitle: String
    val driveNeedsPermissionTitle: String
    val driveBackingUpLabel: String
    val driveWaitingNetworkLabel: String
    val driveBackupBenefitDesc: String
    val driveLastSavedPrefix: String
    val driveRecordsWord: String
    val driveTurnOnButton: String
    val driveBackUpNowButton: String
    val driveTurnOffButton: String
    val driveReconnectButton: String
    val driveRestoreFromCloudButton: String
    val driveSetPasswordTitle: String
    val driveSetPasswordHint: String
    val driveConfirmPasswordLabel: String
    val drivePasswordsMismatchError: String
    val drivePasswordMinLengthError: String
    val driveSaveAndBackUpButton: String
    val driveCheckingBackupsLabel: String
    val driveNoBackupsFoundLabel: String
    val driveFoundBackupTitle: String
    val driveFoundBackupSubtitle: String
    val driveUnlockAndRestoreButton: String
    val driveEnterBackupPasswordHint: String
    val driveRestoreExistingShopButton: String
    val driveDashboardProtectTitle: String
    val driveDashboardProtectSubtitle: String
    val driveBackupSuccessMsg: String
    val driveBackupDisabledMsg: String
    val driveDownloadFailedMsg: String
    val manualBackupSectionTitle: String
    val cloudSyncPendingLabel: String
    val cloudSyncRetryButton: String
    val cloudSyncSuccessMsg: String
}

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.AMHARIC -> AmharicStrings
    AppLanguage.AFAAN_OROMO -> AfaanOromoStrings
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { EnglishStrings }

private object EnglishStrings : AppStrings {
    override val appName = "Fen Shop"
    override val navDashboard = "Home"
    override val navPos = "POS"
    override val navInventory = "Stock"
    override val navMore = "Manage"
    override val roleOwner = "Owner"
    override val roleCashier = "Cashier"
    override val unlockOwnerTitle = "Owner Access Required"
    override val unlockOwnerSubtitle = "Enter the owner PIN or password to unlock protected routes."
    override val enterOwnerPassword = "Owner password"
    override val enterOwnerPin = "Owner PIN (4–8 digits)"
    override val unlock = "Unlock"
    override val cancel = "Cancel"
    override val save = "Save"
    override val delete = "Delete"
    override val confirm = "Confirm"
    override val close = "Close"
    override val searchHint = "Search name, SKU, or barcode..."
    override val scanBarcode = "Scan Barcode"
    override val manualBarcodeHint = "Enter barcode or SKU"
    override val apply = "Apply"
    override val todaySales = "Today's Sales"
    override val todayProfit = "Today's Profit"
    override val activeProducts = "Active Items"
    override val lowStockAlert = "Low Stock"
    override val quickActions = "Quick Actions"
    override val newSale = "New Sale"
    override val addProduct = "Add Product"
    override val suppliersAndPo = "Suppliers & Orders"
    override val customersAndCredit = "Customers & Credit"
    override val expenses = "Expenses"
    override val reports = "Reports & Exports"
    override val backupAndSecurity = "Shop Setup, Security & Backup"
    override val calculatorTitle = "Calculator"
    override val loadSampleData = "Load Sample Catalog"
    override val emptyShopTitle = "Your shelf is ready"
    override val emptyShopSubtitle = "Add your first product or load a starter catalog to begin ringing up sales."
    override val posTitle = "Point of Sale"
    override val cartTitle = "Current Cart"
    override val emptyCart = "Tap products or scan a barcode to add items."
    override val subtotal = "Subtotal"
    override val discount = "Discount"
    override val taxLabel = "Tax"
    override val total = "Total"
    override val paymentMethod = "Payment Method"
    override val methodCash = "Cash"
    override val methodTelebirr = "Telebirr"
    override val methodBank = "Bank"
    override val methodCard = "Card"
    override val methodCredit = "Credit"
    override val methodMixed = "Mixed"
    override val selectCustomer = "Select Customer"
    override val paidAmount = "Paid Amount"
    override val saleNotes = "Sale Notes"
    override val dueDateLabel = "Credit Due Date"
    override val completeSale = "Complete Sale"
    override val receiptTitle = "Sale Receipt"
    override val reprintReceipt = "Reprint"
    override val refundSale = "Refund / Return"
    override val refundReasonHint = "Return reason"
    override val printReceipt = "Print Receipt"
    override val sharePdf = "Share PDF"
    override val salesHistoryTitle = "Recent Sales & Returns"
    override val productsTitle = "Products & Stock"
    override val inventoryTitle = "Stock Ledger"
    override val productName = "Product Name"
    override val autoTranslate = "Auto-Translate"
    override val translatingLabel = "Translating..."
    override val sku = "SKU"
    override val barcode = "Barcode"
    override val category = "Category"
    override val costPrice = "Buying Price"
    override val sellPrice = "Selling Price"
    override val stockQty = "Stock Qty"
    override val lowStockThreshold = "Min Stock Alert"
    override val expiryDateLabel = "Expiry Date"
    override val expiringSoonFilter = "Expiring"
    override val activeStatusLabel = "Active"
    override val unitLabel = "Unit (pcs, kg, L)"
    override val customUnitOption = "Custom"
    override val selectOrTypeUnitHint = "Choose a unit or type manually"
    override val autoTranslatedStatus = "Auto-translated (EN • አማ • OM)"
    override val adjustStock = "Adjust Stock"
    override val stockMovements = "Stock Movements"
    override val lowStockOnly = "Low Stock"
    override val allItems = "All Items"
    override val suppliersTitle = "Suppliers & Purchases"
    override val addSupplier = "Add Supplier"
    override val createPo = "New Purchase Order"
    override val receiveOrder = "Receive Stock"
    override val paySupplier = "Pay Supplier"
    override val balanceOwed = "Balance Owed"
    override val customersTitle = "Customers & Credit"
    override val addCustomer = "Add Customer"
    override val recordRepayment = "Record Repayment"
    override val customerStatement = "Statement"
    override val creditBalance = "Credit Owed"
    override val expensesTitle = "Shop Expenses"
    override val addExpense = "Record Expense"
    override val amount = "Amount"
    override val description = "Description"
    override val reportsTitle = "Financial Reports"
    override val periodToday = "Today"
    override val periodYesterday = "Yesterday"
    override val periodWeek = "This Week"
    override val periodMonth = "This Month"
    override val periodYear = "This Year"
    override val periodCustom = "Custom Range"
    override val grossSales = "Gross Sales"
    override val netSales = "Net Sales"
    override val cogs = "Cost of Goods"
    override val grossProfit = "Gross Profit"
    override val netProfit = "Net Profit"
    override val completedSales = "Completed Sales"
    override val inventoryCostValue = "Inventory (Cost)"
    override val inventoryRetailValue = "Inventory (Retail)"
    override val purchasesSummaryTitle = "Purchase Orders Summary"
    override val paymentBreakdownTitle = "Payment Method Totals"
    override val receivables = "Customer Credit"
    override val payables = "Supplier Payables"
    override val productProfitTitle = "Product Profit Ranking"
    override val expenseBreakdownTitle = "Expenses by Category"
    override val exportCsv = "Export CSV"
    override val exportPdf = "Export PDF"
    override val shopSetupTitle = "Shop Profile, Tax & Receipt"
    override val ownerNameLabel = "Owner Name"
    override val phoneLabel = "Phone"
    override val addressLabel = "Address"
    override val currencyLabel = "Currency"
    override val taxPercentLabel = "Tax %"
    override val receiptFooterLabel = "Receipt Footer"
    override val allowNegativeStockLabel = "Allow Negative Stock (Owner Override)"
    override val usersTitle = "Staff & Cashiers"
    override val auditLogsTitle = "Security Audit Log"
    override val securityTitle = "Owner Privacy & Lock"
    override val setOwnerPassword = "Set / Update Owner Password"
    override val setOwnerPin = "Set / Update Owner PIN"
    override val pinModeLabel = "Numeric PIN"
    override val passwordModeLabel = "Password"
    override val appLaunchLockLabel = "Require Owner PIN/Password on App Open"
    override val pinStrengthHint = "4 to 8 numeric digits hashed with PBKDF2-HMAC-SHA-256."
    override val switchRole = "Active Role"
    override val passwordStrengthHint = "Min 8 chars with uppercase, lowercase, and a digit (PBKDF2-HMAC-SHA-256)."
    override val themeTitle = "Appearance"
    override val themeLight = "Light"
    override val themeDark = "Dark"
    override val themeSystem = "Auto"
    override val devGateTitle = "Device Activation Required"
    override val devGateSubtitle = "First-time setup or new device detected. Enter the developer activation password to bind and unlock this device."
    override val devGateInputLabel = "Developer Password"
    override val devGateActivateButton = "Activate Device"
    override val backupTitle = "Encrypted Backup (.msbak)"
    override val createBackup = "Create Encrypted Backup"
    override val exportBackupFile = "Save to Files"
    override val shareBackup = "Share .msbak"
    override val restoreBackup = "Restore from Backup"
    override val pickBackupFile = "Choose .msbak File"
    override val backupPassphrase = "Backup Encryption Passphrase"
    override val restoreWarningTitle = "Irreversible Data Replacement"
    override val restoreWarningBody = "Restoring will permanently erase and replace all current products, sales, payments, stock logs, suppliers, customers, expenses, and audit logs."
    override val restoreConfirmCheck = "I understand all existing shop data will be replaced"
    override val restoreAction = "Replace & Restore"
    override val licenseTitle = "License & Ed25519 Verification"
    override val deviceIdLabel = "Device ID"
    override val serverUrlLabel = "Licensing Server URL"
    override val activationKeyLabel = "Activation Key"
    override val signedTokenLabel = "Signed Ed25519 Token (payload.sig)"
    override val verifyOfflineToken = "Verify Signed Token"
    override val activateOnline = "Activate"
    override val renewLicense = "Renew"
    override val languageTitle = "App Language"
    override val ownerRestrictedNotice = "Cashier mode active — Owner PIN/password needed for reports, pricing, users, backups, and setup."
    override val lockedOutPrefix = "Locked out for"
    override val wrongPasswordPrefix = "Incorrect credential. Attempts left:"
    override val cameraPermissionRequired = "Camera permission is needed to scan barcodes. You can also enter barcodes manually below."
    override val developerSupportTitle = "Developer Support & Solutions"
    override val supportPortalUrlLabel = "Developer Portal URL (optional)"
    override val supportSubjectLabel = "Problem Subject"
    override val supportMessageLabel = "Describe the problem & steps"
    override val submitSupportRequest = "Send / Save Request"
    override val syncSupportReplies = "Check Replies"
    override val shareDiagnostics = "Share via App"
    override val developerSolutionLabel = "Developer Solution"
    override val copyDeviceId = "Copy ID"
    override val contactUsTitle = "Contact Us"
    override val contactUsSubtitle = "Reach our team or follow official Fen Shop channels."
    override val noContactLinksMessage = "No contact channels configured yet."
    override val sellingUnitLabel = "Selling Unit"
    override val purchaseUnitLabel = "Purchase Unit"
    override val piecesPerPackageLabel = "Units per Package"
    override val packageCostLabel = "Package Cost"
    override val totalSellingUnitsLabel = "Total Selling Units"
    override val costPerSellingUnitLabel = "Cost / Selling Unit"
    override val profitPerSellingUnitLabel = "Profit / Selling Unit"
    override val expectedTotalProfitLabel = "Expected Total Profit"
    override val realizedProfitTitle = "Realized Profit & Loss"
    override val expectedProfitTitle = "Inventory & Expected Profit"
    override val newAdminReplyBadge = "New"
    override val adminConsoleTitle = "Admin Console"
    override val signOutLabel = "Sign Out"
    override val shopNameLabel = "Shop Name"
    override val shopTypeLabel = "Shop Category"
    override val cityLabel = "City"
    override val costingMethodLabel = "Inventory Costing Method"
    override val signInTitle = "Sign in to Fen Shop"
    override val signInSubtitle = "Use your Google account to sync shop settings, units, and support."
    override val signingInLabel = "Signing in..."
    override val continueWithGoogle = "Continue with Google"
    override val onboardingTitle = "Set Up Your Shop"
    override val onboardingSubtitle = "Tell us about your business to personalize your POS and catalog."
    override val completeSetupButton = "Complete Setup"
    override val accountSuspendedTitle = "Account Suspended"
    override val accountSuspendedSubtitle = "Your Fen Shop account has been suspended by an administrator. Contact support for assistance."
    override val accountDeactivatedTitle = "Account Deactivated"
    override val accountDeactivatedSubtitle = "Your Fen Shop account is currently deactivated. Contact an administrator to reactivate your shop."
    override val statusReasonPrefix = "Reason"
    override val priorityLabel = "Priority"
    override val attachScreenshotLabel = "Attach Screenshot"
    override val replyHint = "Write a reply..."
    override val sendReplyLabel = "Send"
    override val unitsAndPricingTitle = "Units & Pricing"
    override val totalPurchasePriceLabel = "Total Purchase Price"
    override val purchaseQuantityLabel = "Purchase Quantity"
    override val costPerPurchaseUnitLabel = "Purchase Unit Cost"
    override val sameUnitDirectHint = "Purchase and selling units match — cost per unit is calculated directly."
    override val configuredUnitsSummaryLabel = "Configured Units"
    override val flexibleSaleLabel = "Flexible Selling"
    override val normalSaleLabel = "Normal"
    override val resetToNormalLabel = "Reset to Normal"
    override val customSellingPriceLabel = "Custom Selling Price"
    override val customPriceRequiredError = "Enter a valid price greater than 0"
    override val quantityDisplayLabel = "Quantity"
    override val knownQtyLabel = "Known Qty"
    override val unknownQtyLabel = "Qty Unknown"
    override val dispensedQtyLabel = "Dispensed Qty"
    override val portionLabelHint = "Portion label (e.g. paper, cup)"
    override val unknownQtyWarningLabel = "No stock deduction • Profit pending reconciliation"
    override val priceUnchangedNote = "Applies to this sale only • Product default price unchanged"
    override val allowCashierFlexibleSellingLabel = "Allow Cashiers Flexible Pricing"
    override val pendingReconciliationTitle = "Pending Stock Reconciliation"
    override val reconcileActionLabel = "Reconcile"
    override val reconcileDialogTitle = "Reconcile Dispensed Quantity"
    override val normalSalesRevenueLabel = "Normal Sales"
    override val flexibleSalesRevenueLabel = "Flexible Sales"
    override val unresolvedProfitWarning = "Profit excludes items with unknown dispensed quantity until reconciled."
    override val unresolvedSaleBadge = "Needs Reconciliation"
    override val portionPresetTitle = "Optional Portion Preset (e.g. paper, cup)"
    override val portionPresetNameLabel = "Portion Name"
    override val portionPresetQtyLabel = "Standard Qty per Portion"
    override val addAnotherFlexibleLine = "+ Flex"
    override val agentReferralQuestion = "Who referred you / Which agent registered you? (Optional)"
    override val agentReferralHint = "Select agent or enter agent code"
    override val noAgentOption = "No referring agent (Skip)"
    override val agentCodeLabel = "Agent Code"
    override val agentNameLabel = "Agent Name"
    override val referringAgentLabel = "Referring Agent"
    override val agentsTabLabel = "Agents"
    override val addAgentButton = "Save Agent"
    override val allAgentsFilter = "All Agents"
    override val agentSavedMsg = "Agent saved"
    override val statusActiveLabel = "Active"
    override val statusInactiveLabel = "Deactivated"
    override val statusSuspendedLabel = "Suspended"
    override val actionActivate = "Activate"
    override val actionDeactivate = "Deactivate"
    override val actionSuspend = "Suspend"
    override val actionReactivate = "Reactivate"
    override val confirmStatusChangeTitle = "Confirm Account Status Change"
    override val statusChangeReasonLabel = "Reason (optional)"
    override val adminProtectedBadge = "Protected Admin"
    override val calendarModeLabel = "Calendar"
    override val calendarGregorian = "Gregorian"
    override val calendarEthiopian = "Ethiopian"
    override val selectDateRangeTitle = "Select Reporting Period"
    override val startDateLabel = "Start Date"
    override val endDateLabel = "End Date"
    override val invalidDateRangeError = "Start date cannot be later than end date"
    override val inventoryMovementsSummaryTitle = "Inventory Movements"
    override val yearLabel = "Year"
    override val monthLabel = "Month"
    override val dayLabel = "Day"
    override val ordersCountLabel = "Orders"
    override val refundedCountLabel = "Refunded"
    override val activePeriodLabel = "Period"
    override val ownerLockedDesc = "Owner locked"
    override val activeCashierPrefix = "Active Cashier"
    override val noStaffProfiles = "No staff profiles yet."
    override val staffDisabledLabel = "Disabled"
    override val selectedLabel = "Selected"
    override val useLabel = "Use"
    override val addButton = "Add"
    override val nameLabel = "Name"
    override val emailLabel = "Email"
    override val fifoLabel = "FIFO"
    override val weightedAvgLabel = "Weighted Avg"
    override val taxInclusiveLabel = "Tax Inclusive Pricing"
    override val receiptHeaderLabel = "Receipt Header"
    override val noAuditLogs = "No sensitive events recorded yet."
    override val invoicesTitle = "Sales & Credit Invoices"
    override val noInvoicesYet = "No invoices yet."
    override val repaymentsTitle = "Repayments"
    override val noRepaymentsYet = "No repayments yet."
    override val addLineItemLabel = "+ Add Line Item"
    override val supplierPaymentLabel = "Supplier payment"
    override val expenseDatePrefix = "Date"
    override val expenseRent = "Rent"
    override val expenseUtilities = "Utilities"
    override val expenseTransport = "Transport"
    override val expenseWages = "Wages"
    override val expenseSupplies = "Supplies"
    override val expenseOther = "Other"
    override val googleAccountLabel = "Google Account"
    override val ownerPinSavedMsg = "Owner PIN saved cleanly (PBKDF2)."
    override val ownerPasswordSavedMsg = "Owner password saved cleanly (PBKDF2)."
    override val statusPrefix = "Status"
    override val portalUrlLabel = "Portal URL"
    override val hidePortalUrlLabel = "Hide Portal URL"
    override val threadLabel = "Thread"
    override val noRepliesYet = "No conversation replies yet."
    override val removeLabel = "Remove"
    override val officialEmailLabel = "Official Email"
    override val supportPhoneLabel = "Customer Support Phone"
    override val officialWebsiteLabel = "Official Website"
    override val noAppForLinkMsg = "No application available to open link"
    override val openPrefix = "Open"
    override val showPasswordDesc = "Show password"
    override val hidePasswordDesc = "Hide password"
    override val backspaceDesc = "Backspace"
    override val decreaseDesc = "Decrease"
    override val increaseDesc = "Increase"
    override val balancePrefix = "Bal"
    override val cannotDropBelowZeroMsg = "Cannot drop below 0"
    override val englishLabel = "English"
    override val amharicLabel = "Amharic"
    override val afaanOromoLabel = "Afaan Oromoo"
    override val placeholderCustomUnit = "e.g. crate"
    override val placeholderQtySample = "e.g. 100"
    override val placeholderPortionSample = "paper"
    override val searchUsersPlaceholder = "Search users, shops, city, or agent"
    override val unnamedShopLabel = "Unnamed Shop"
    override val adminResponseLabel = "Administrator response"
    override val updateTicketLabel = "Update Ticket"
    override val addOrUpdateUnitLabel = "Add / Update Measurement Unit"
    override val unitIdLabel = "Unit ID"
    override val symbolLabel = "Symbol"
    override val saveUnitLabel = "Save Unit"
    override val newShopCategoryLabel = "New Shop Category"
    override val addCategoryLabel = "Add Category"
    override val publishContactConfigLabel = "Publish Contact Config"
    override val refreshLabel = "Refresh"
    override val usersTabLabel = "Users"
    override val complaintsTabLabel = "Complaints"
    override val unitsTabLabel = "Units"
    override val shopTypesTabLabel = "Types"
    override val contactTabLabel = "Contact"
    override val reasonCountCorrection = "Count Correction"
    override val reasonDamaged = "Damaged"
    override val reasonExpired = "Expired"
    override val reasonRestock = "Restock"
    override val reasonOther = "Other"
    override val msgSavedUser = "Saved staff profile"
    override val msgShopSettingsSaved = "Shop settings saved"
    override val msgOwnerPermRequiredFlex = "Owner permission required for flexible pricing"
    override val msgOutOfStock = "is out of stock"
    override val msgInsufficientStock = "Insufficient stock available"
    override val msgNoProductMatchesCode = "No active product matches code"
    override val msgCheckoutFailed = "Checkout failed"
    override val msgSaleRefunded = "Sale refunded & stock restored"
    override val msgRefundFailed = "Refund failed"
    override val msgSavedProduct = "Saved product"
    override val msgStockUpdated = "Stock updated"
    override val msgStockAdjustFailed = "Stock adjustment failed"
    override val msgStockReconciled = "Stock & profit reconciled"
    override val msgReconcileFailed = "Reconciliation failed"
    override val msgSupplierSaved = "Supplier saved"
    override val msgPoCreated = "Purchase order created"
    override val msgStockReceived = "Stock received & inventory updated"
    override val msgSupplierPaymentRecorded = "Supplier payment recorded"
    override val msgCustomerSaved = "Customer saved"
    override val msgRepaymentRecorded = "Repayment recorded"
    override val msgExpenseRecorded = "Expense recorded"
    override val msgSampleCatalogLoaded = "Sample catalog loaded"
    override val msgBackupCreated = "Encrypted backup created"
    override val msgBackupExported = "Backup exported to selected file"
    override val msgBackupFailed = "Backup failed"
    override val msgExportFailed = "Export failed"
    override val msgPrintFailed = "Print failed"
    override val msgDecryptFailed = "Decrypt failed"
    override val msgRestoreVerified = "Verified restore complete"
    override val msgRestoreMismatch = "Restore verification mismatch"
    override val msgRestoreFailed = "Restore failed"
    override val msgCopiedDeviceId = "Copied Device ID"
    override val msgSupportSubmitted = "Support request submitted"
    override val msgSavedOfflinePending = "Saved offline; cloud sync pending"
    override val msgShareViaAppHint = "Saved offline. Tap Share via App to send to developer."
    override val msgSupportSaveFailed = "Failed to save support request"
    override val msgReplySyncFailed = "Failed to sync reply"
    override val msgShopSetupCompleted = "Shop setup completed"
    override val msgUserStatusUpdated = "Updated user account status"
    override val msgTicketUpdated = "Ticket updated"
    override val msgUnitSaved = "Saved measurement unit"
    override val msgShopCategorySaved = "Saved shop category"
    override val msgContactConfigPublished = "Contact config published"
    override val msgEnterPortalUrlFirst = "Enter Developer Portal URL first"
    override val msgSyncedUpdatesPrefix = "Synced support update(s)"
    override val msgPortalUnreachable = "Unable to reach developer portal"
    override val msgDevSolutionSaved = "Developer solution saved"
    override val stockInLabel = "Stock In"
    override val stockOutLabel = "Stock Out"
    override val referralsCountLabel = "Referrals"
    override val planLabel = "Plan"
    override val expiresLabel = "Expires"
    override val daysShort = "d"
    override val archiveLabel = "Archive"
    override val adminRoleLabel = "ADMIN"
    override val userRoleLabel = "USER"
    override val priorityLow = "Low"
    override val priorityMedium = "Medium"
    override val priorityHigh = "High"
    override val priorityUrgent = "Urgent"
    override val catComplaint = "Complaint"
    override val catBug = "Bug"
    override val catCalcError = "Calculation Error"
    override val catAssistance = "Assistance"
    override val catFeatureRequest = "Feature Request"
    override val catLicense = "License"
    override val catBackup = "Backup"
    override val catOther = "Other"
    override val ticketStatusSubmitted = "Submitted"
    override val ticketStatusUnderReview = "Under Review"
    override val ticketStatusAwaitingReply = "Awaiting Reply"
    override val ticketStatusResolved = "Resolved"
    override val ticketStatusClosed = "Closed"
    override val poStatusOrdered = "Ordered"
    override val poStatusReceived = "Received"
    override val saleStatusCompleted = "Completed"
    override val saleStatusRefunded = "Refunded"
    override val telegramUrlLabel = "Telegram URL"
    override val facebookUrlLabel = "Facebook URL"
    override val tiktokUrlLabel = "TikTok URL"
    override val xTwitterUrlLabel = "X (Twitter) URL"
    override val instagramUrlLabel = "Instagram URL"
    override val youtubeUrlLabel = "YouTube URL"
    override val informalPortionLabel = "informal portion"
    override val msgAutoTranslationUnavailable = "Auto-translation unavailable. Enter names manually or retry."
    override val msgActivationRequestFailed = "Activation request failed"
    override val msgRenewalRequestFailed = "Renewal request failed"
    override val reasonSale = "Sale"
    override val driveBackupTitle = "Google Drive Auto-Backup"
    override val driveBackupFreeTag = "Free • Private to Your Google Account"
    override val driveProtectedTitle = "Shop Protected"
    override val driveNotConnectedTitle = "Auto-Backup Off"
    override val driveNeedsPermissionTitle = "Permission Needed"
    override val driveBackingUpLabel = "Backing up now..."
    override val driveWaitingNetworkLabel = "Waiting for internet — will back up automatically"
    override val driveBackupBenefitDesc = "Automatically saves an encrypted copy of your sales, stock, and customers to your Google Drive. Even if you lose your phone, you can restore everything."
    override val driveLastSavedPrefix = "Last saved"
    override val driveRecordsWord = "records"
    override val driveTurnOnButton = "Turn On Auto-Backup"
    override val driveBackUpNowButton = "Back Up Now"
    override val driveTurnOffButton = "Turn Off"
    override val driveReconnectButton = "Reconnect Google Drive"
    override val driveRestoreFromCloudButton = "Restore from Google Drive"
    override val driveSetPasswordTitle = "Create a Backup Password"
    override val driveSetPasswordHint = "Use at least 6 characters. Remember this password — you will need it to restore your shop on a new phone."
    override val driveConfirmPasswordLabel = "Confirm Backup Password"
    override val drivePasswordsMismatchError = "Passwords do not match"
    override val drivePasswordMinLengthError = "Use at least 6 characters"
    override val driveSaveAndBackUpButton = "Save & Back Up Now"
    override val driveCheckingBackupsLabel = "Checking Google Drive..."
    override val driveNoBackupsFoundLabel = "No Fen Shop backups found in this Google Drive account yet."
    override val driveFoundBackupTitle = "Shop Backup Found!"
    override val driveFoundBackupSubtitle = "We found a saved backup in your Google Drive. Restore your products, sales, and credit records now?"
    override val driveUnlockAndRestoreButton = "Unlock & Restore"
    override val driveEnterBackupPasswordHint = "Enter the backup password you created earlier"
    override val driveRestoreExistingShopButton = "Already used Fen Shop? Restore from Google Drive"
    override val driveDashboardProtectTitle = "Protect your shop data for free"
    override val driveDashboardProtectSubtitle = "Turn on Google Drive Auto-Backup so you never lose sales or stock if your phone is lost."
    override val driveBackupSuccessMsg = "Google Drive backup saved"
    override val driveBackupDisabledMsg = "Google Drive auto-backup turned off"
    override val driveDownloadFailedMsg = "Could not download backup from Google Drive"
    override val manualBackupSectionTitle = "Manual File Backup (.msbak)"
    override val cloudSyncPendingLabel = "Cloud profile sync pending"
    override val cloudSyncRetryButton = "Retry Sync"
    override val cloudSyncSuccessMsg = "Shop profile synced to cloud"
}

private object AmharicStrings : AppStrings {
    override val appName = "ፌን ሱቅ"
    override val navDashboard = "መነሻ"
    override val navPos = "ሽያጭ"
    override val navInventory = "ክምችት"
    override val navMore = "አስተዳደር"
    override val roleOwner = "ባለቤት"
    override val roleCashier = "ገንዘብ ተቀባይ"
    override val unlockOwnerTitle = "የባለቤት ፈቃድ ያስፈልጋል"
    override val unlockOwnerSubtitle = "የተጠበቁ ገጾችን ለመክፈት የባለቤት PIN ወይም የይለፍ ቃል ያስገቡ።"
    override val enterOwnerPassword = "የባለቤት የይለፍ ቃል"
    override val enterOwnerPin = "የባለቤት PIN (4–8 አሃዞች)"
    override val unlock = "ክፈት"
    override val cancel = "ሰርዝ"
    override val save = "አስቀምጥ"
    override val delete = "አጥፋ"
    override val confirm = "አረጋግጥ"
    override val close = "ዝጋ"
    override val searchHint = "ስም፣ SKU ወይም ባርኮድ ይፈልጉ..."
    override val scanBarcode = "ባርኮድ ስካን"
    override val manualBarcodeHint = "ባርኮድ ወይም SKU ያስገቡ"
    override val apply = "ተግብር"
    override val todaySales = "የዛሬ ሽያጭ"
    override val todayProfit = "የዛሬ ትርፍ"
    override val activeProducts = "ንቁ እቃዎች"
    override val lowStockAlert = "አነስተኛ ክምችት"
    override val quickActions = "ፈጣን እርምጃዎች"
    override val newSale = "አዲስ ሽያጭ"
    override val addProduct = "እቃ ጨምር"
    override val suppliersAndPo = "አቅራቢዎች እና ግዢ"
    override val customersAndCredit = "ደንበኞች እና ብድር"
    override val expenses = "ወጪዎች"
    override val reports = "ሪፖርቶች እና ማውጫ"
    override val backupAndSecurity = "የሱቅ ቅንብር፣ ደህንነት እና ባክአፕ"
    override val calculatorTitle = "ካልኩሌተር"
    override val loadSampleData = "ናሙና እቃዎችን ጫን"
    override val emptyShopTitle = "መደርደሪያዎ ዝግጁ ነው"
    override val emptyShopSubtitle = "ሽያጭ ለመጀመር የመጀመሪያውን እቃ ያክሉ ወይም ናሙና ይጫኑ።"
    override val posTitle = "የሽያጭ መመዝገቢያ"
    override val cartTitle = "የአሁኑ ጋሪ"
    override val emptyCart = "ለመጨመር እቃ ይንኩ ወይም ባርኮድ ስካን ያድርጉ።"
    override val subtotal = "ንዑስ ድምር"
    override val discount = "ቅናሽ"
    override val taxLabel = "ግብር"
    override val total = "ጠቅላላ"
    override val paymentMethod = "የክፍያ ዘዴ"
    override val methodCash = "ጥሬ ገንዘብ"
    override val methodTelebirr = "ቴሌብር"
    override val methodBank = "ባንክ"
    override val methodCard = "ካርድ"
    override val methodCredit = "ብድር"
    override val methodMixed = "ድብልቅ"
    override val selectCustomer = "ደንበኛ ይምረጡ"
    override val paidAmount = "የተከፈለ መጠን"
    override val saleNotes = "ማስታወሻ"
    override val dueDateLabel = "የብድር መክፈያ ቀን"
    override val completeSale = "ሽያጩን ጨርስ"
    override val receiptTitle = "የሽያጭ ደረሰኝ"
    override val reprintReceipt = "እንደገና አትም"
    override val refundSale = "ተመላሽ አድርግ"
    override val refundReasonHint = "የተመላሽ ምክንያት"
    override val printReceipt = "ደረሰኝ አትም"
    override val sharePdf = "PDF አጋራ"
    override val salesHistoryTitle = "የቅርብ ሽያጮች እና ተመላሾች"
    override val productsTitle = "እቃዎች እና ክምችት"
    override val inventoryTitle = "የክምችት መዝገብ"
    override val productName = "የእቃ ስም"
    override val autoTranslate = "በAI ተርጉም"
    override val translatingLabel = "በመተርጎም ላይ..."
    override val sku = "SKU"
    override val barcode = "ባርኮድ"
    override val category = "ምድብ"
    override val costPrice = "የመግዣ ዋጋ"
    override val sellPrice = "የመሸጫ ዋጋ"
    override val stockQty = "የክምችት ብዛት"
    override val lowStockThreshold = "ዝቅተኛ ማንቂያ"
    override val expiryDateLabel = "የአገልግሎት ማብቂያ"
    override val expiringSoonFilter = "ጊዜው የሚያበቃ"
    override val activeStatusLabel = "ንቁ"
    override val unitLabel = "መለኪያ"
    override val customUnitOption = "በእጅ (ሌላ)"
    override val selectOrTypeUnitHint = "መለኪያ ይምረጡ ወይም በእጅ ይጻፉ"
    override val autoTranslatedStatus = "በራስ-ሰር ተተርጉሟል (EN • አማ • OM)"
    override val adjustStock = "ክምችት አስተካክል"
    override val stockMovements = "የክምችት እንቅስቃሴ"
    override val lowStockOnly = "ዝቅተኛ ክምችት"
    override val allItems = "ሁሉም"
    override val suppliersTitle = "አቅራቢዎች እና ግዢ"
    override val addSupplier = "አቅራቢ ጨምር"
    override val createPo = "አዲስ የግዢ ትዕዛዝ"
    override val receiveOrder = "እቃ ተቀበል"
    override val paySupplier = "ለአቅራቢ ክፈል"
    override val balanceOwed = "ቀሪ ዕዳ"
    override val customersTitle = "ደንበኞች እና ብድር"
    override val addCustomer = "ደንበኛ ጨምር"
    override val recordRepayment = "ክፍያ መዝግብ"
    override val customerStatement = "መግለጫ"
    override val creditBalance = "የብድር ቀሪ"
    override val expensesTitle = "የሱቅ ወጪዎች"
    override val addExpense = "ወጪ መዝግብ"
    override val amount = "መጠን"
    override val description = "መግለጫ"
    override val reportsTitle = "የፋይናንስ ሪፖርቶች"
    override val periodToday = "ዛሬ"
    override val periodYesterday = "ትናንት"
    override val periodWeek = "ይህ ሳምንት"
    override val periodMonth = "ይህ ወር"
    override val periodYear = "ይህ ዓመት"
    override val periodCustom = "የተመረጠ ቀን"
    override val grossSales = "ጠቅላላ ሽያጭ"
    override val netSales = "የተጣራ ሽያጭ"
    override val cogs = "የእቃ ዋጋ"
    override val grossProfit = "ጠቅላላ ትርፍ"
    override val netProfit = "የተጣራ ትርፍ"
    override val completedSales = "የተጠናቀቁ ሽያጮች"
    override val inventoryCostValue = "ክምችት (በመግዣ)"
    override val inventoryRetailValue = "ክምችት (በመሸጫ)"
    override val purchasesSummaryTitle = "የግዢ ትዕዛዞች ማጠቃለያ"
    override val paymentBreakdownTitle = "ክፍያ በዘዴ"
    override val receivables = "የደንበኛ ብድር"
    override val payables = "የአቅራቢ ዕዳ"
    override val productProfitTitle = "የእቃ ትርፍ ደረጃ"
    override val expenseBreakdownTitle = "ወጪዎች በምድብ"
    override val exportCsv = "CSV አውጣ"
    override val exportPdf = "PDF አውጣ"
    override val shopSetupTitle = "የሱቅ መገለጫ፣ ግብር እና ደረሰኝ"
    override val ownerNameLabel = "የባለቤት ስም"
    override val phoneLabel = "ስልክ"
    override val addressLabel = "አድራሻ"
    override val currencyLabel = "ምንዛሪ"
    override val taxPercentLabel = "ግብር %"
    override val receiptFooterLabel = "የደረሰኝ ግርጌ"
    override val allowNegativeStockLabel = "አሉታዊ ክምችት ፍቀድ (የባለቤት ፈቃድ)"
    override val usersTitle = "ሰራተኞች እና ገንዘብ ተቀባዮች"
    override val auditLogsTitle = "የደህንነት ኦዲት መዝገብ"
    override val securityTitle = "የባለቤት ግላዊነት እና መቆለፊያ"
    override val setOwnerPassword = "የባለቤት ይለፍ ቃል አዘጋጅ"
    override val setOwnerPin = "የባለቤት PIN አዘጋጅ"
    override val pinModeLabel = "ቁጥር PIN"
    override val passwordModeLabel = "የይለፍ ቃል"
    override val appLaunchLockLabel = "መተግበሪያው ሲከፈት የባለቤት PIN/ይለፍ ቃል ይጠይቅ"
    override val pinStrengthHint = "ከ4 እስከ 8 ቁጥሮች (PBKDF2-HMAC-SHA-256)።"
    override val switchRole = "ንቁ ሚና"
    override val passwordStrengthHint = "ቢያንስ 8 ቁምፊዎች (ትልቅ፣ ትንሽ ፊደል እና ቁጥር)።"
    override val themeTitle = "ገጽታ (ብርሃን / ጨለማ)"
    override val themeLight = "ብርሃን"
    override val themeDark = "ጨለማ"
    override val themeSystem = "ራስ-ሰር"
    override val devGateTitle = "የመሳሪያ ማግበር ያስፈልጋል"
    override val devGateSubtitle = "ለመጀመሪያ ጊዜ ወይም አዲስ መሳሪያ ተገኝቷል። መሳሪያውን ለማግበር የገንቢ የይለፍ ቃል ያስገቡ።"
    override val devGateInputLabel = "የገንቢ የይለፍ ቃል"
    override val devGateActivateButton = "መሳሪያውን አግብር"
    override val backupTitle = "የተመሰጠረ ባክአፕ (.msbak)"
    override val createBackup = "ባክአፕ ፍጠር"
    override val exportBackupFile = "ወደ ፋይል አስቀምጥ"
    override val shareBackup = ".msbak አጋራ"
    override val restoreBackup = "ከባክአፕ መልስ"
    override val pickBackupFile = ".msbak ፋይል ምረጥ"
    override val backupPassphrase = "የባክአፕ የይለፍ ሐረግ"
    override val restoreWarningTitle = "የማይመለስ የውሂብ መተካት"
    override val restoreWarningBody = "መመለስ ሁሉንም የአሁኑን እቃዎች፣ ሽያጮች፣ ክፍያዎች፣ አቅራቢዎች፣ ደንበኞች እና ወጪዎች በቋሚነት ይተካል።"
    override val restoreConfirmCheck = "ነባር ውሂብ በሙሉ እንደሚተካ ተረድቻለሁ"
    override val restoreAction = "ተካ እና መልስ"
    override val licenseTitle = "ፈቃድ እና Ed25519 ማረጋገጫ"
    override val deviceIdLabel = "የመሳሪያ መለያ"
    override val serverUrlLabel = "የፈቃድ ሰርቨር URL"
    override val activationKeyLabel = "የማግበሪያ ቁልፍ"
    override val signedTokenLabel = "የተፈረመ Ed25519 ቶከን"
    override val verifyOfflineToken = "ቶከን አረጋግጥ"
    override val activateOnline = "አግብር"
    override val renewLicense = "አድስ"
    override val languageTitle = "የመተግበሪያ ቋንቋ"
    override val ownerRestrictedNotice = "የገንዘብ ተቀባይ ሁነታ ነቅቷል — ሪፖርቶች፣ ዋጋ እና ባክአፕ የባለቤት PIN/ይለፍ ቃል ይፈልጋሉ።"
    override val lockedOutPrefix = "ተቆልፏል ለ"
    override val wrongPasswordPrefix = "የተሳሳተ መረጃ፤ ቀሪ ሙከራ:"
    override val cameraPermissionRequired = "ባርኮድ ለመቃኘት የካሜራ ፈቃድ ያስፈልጋል። ከታች በእጅ ማስገባትም ይችላሉ።"
    override val developerSupportTitle = "የገንቢ ድጋፍ እና መፍትሄዎች"
    override val supportPortalUrlLabel = "የገንቢ ፖርታል URL (አማራጭ)"
    override val supportSubjectLabel = "የችግሩ ርዕስ"
    override val supportMessageLabel = "ችግሩን በዝርዝር ይግለጹ"
    override val submitSupportRequest = "ጥያቄ ላክ / አስቀምጥ"
    override val syncSupportReplies = "መልሶችን አረጋግጥ"
    override val shareDiagnostics = "በመተግበሪያ አጋራ"
    override val developerSolutionLabel = "የገንቢ መፍትሄ"
    override val copyDeviceId = "መለያ ቅዳ"
    override val contactUsTitle = "ያግኙን"
    override val contactUsSubtitle = "ቡድናችንን ያግኙ ወይም ኦፊሴላዊ የFen Shop ቻናሎችን ይከተሉ።"
    override val noContactLinksMessage = "እስካሁን የመገናኛ አድራሻዎች አልተዋቀሩም።"
    override val sellingUnitLabel = "የመሸጫ መለኪያ"
    override val purchaseUnitLabel = "የመግዣ መለኪያ"
    override val piecesPerPackageLabel = "በፓኬጅ ውስጥ ያሉ እቃዎች"
    override val packageCostLabel = "የፓኬጅ ዋጋ"
    override val totalSellingUnitsLabel = "ጠቅላላ የመሸጫ ብዛት"
    override val costPerSellingUnitLabel = "የአንድ እቃ መግዣ ዋጋ"
    override val profitPerSellingUnitLabel = "የአንድ እቃ ትርፍ"
    override val expectedTotalProfitLabel = "የሚጠበቅ ጠቅላላ ትርፍ"
    override val realizedProfitTitle = "የተገኘ ትርፍ እና ኪሳራ"
    override val expectedProfitTitle = "ክምችት እና የሚጠበቅ ትርፍ"
    override val newAdminReplyBadge = "አዲስ"
    override val adminConsoleTitle = "የአስተዳዳሪ መቆጣጠሪያ"
    override val signOutLabel = "ውጣ"
    override val shopNameLabel = "የሱቅ ስም"
    override val shopTypeLabel = "የሱቅ አይነት"
    override val cityLabel = "ከተማ"
    override val costingMethodLabel = "የክምችት ዋጋ ስሌት ዘዴ"
    override val signInTitle = "ወደ ፌን ሱቅ ይግቡ"
    override val signInSubtitle = "የሱቅ ቅንብሮችን፣ መለኪያዎችን እና ድጋፍን ለማመሳሰል በGoogle መለያዎ ይግቡ።"
    override val signingInLabel = "በመግባት ላይ..."
    override val continueWithGoogle = "በGoogle ይቀጥሉ"
    override val onboardingTitle = "ሱቅዎን ያዋቅሩ"
    override val onboardingSubtitle = "POS እና ካታሎግዎን ለማዘጋጀት ስለ ንግድዎ ይንገሩን።"
    override val completeSetupButton = "ማዋቀሩን ጨርስ"
    override val accountSuspendedTitle = "መለያው ታግዷል"
    override val accountSuspendedSubtitle = "የFen Shop መለያዎ በአስተዳዳሪ ታግዷል። ለእገዛ ድጋፍን ያግኙ።"
    override val accountDeactivatedTitle = "መለያው ቦዝኗል"
    override val accountDeactivatedSubtitle = "የFen Shop መለያዎ በአሁኑ ጊዜ ቦዝኗል። መለያዎን ለማንቃት አስተዳዳሪውን ያግኙ።"
    override val statusReasonPrefix = "ምክንያት"
    override val priorityLabel = "ቅድሚያ"
    override val attachScreenshotLabel = "ስክሪንሾት አያይዝ"
    override val replyHint = "መልስ ይጻፉ..."
    override val sendReplyLabel = "ላክ"
    override val unitsAndPricingTitle = "መለኪያ እና ዋጋ"
    override val totalPurchasePriceLabel = "ጠቅላላ የመግዣ ዋጋ"
    override val purchaseQuantityLabel = "የግዢ ብዛት"
    override val costPerPurchaseUnitLabel = "የአንድ መግዣ ዋጋ"
    override val sameUnitDirectHint = "የመግዣና የመሸጫ መለኪያ ተመሳሳይ ነው — የአንድ እቃ ዋጋ በቀጥታ ይሰላል።"
    override val configuredUnitsSummaryLabel = "የተመረጠ መለኪያ"
    override val flexibleSaleLabel = "ተለዋዋጭ ሽያጭ"
    override val normalSaleLabel = "መደበኛ"
    override val resetToNormalLabel = "ወደ መደበኛ መልስ"
    override val customSellingPriceLabel = "ብጁ የመሸጫ ዋጋ"
    override val customPriceRequiredError = "ከ 0 የሚበልጥ ትክክለኛ ዋጋ ያስገቡ"
    override val quantityDisplayLabel = "ብዛት"
    override val knownQtyLabel = "መጠኑ ይታወቃል"
    override val unknownQtyLabel = "መጠኑ አልታወቀም"
    override val dispensedQtyLabel = "የተሸጠ መጠን"
    override val portionLabelHint = "የመሸጫ ቅርጽ (ምሳሌ፦ ወረቀት፣ ኩባያ)"
    override val unknownQtyWarningLabel = "ክምችት አይቀነስም • ትርፉ እስኪረጋገጥ ይቆያል"
    override val priceUnchangedNote = "ለዚህ ሽያጭ ብቻ • የእቃው መደበኛ ዋጋ አይቀየርም"
    override val allowCashierFlexibleSellingLabel = "ገንዘብ ተቀባይ ተለዋዋጭ ዋጋ እንዲጠቀም ፍቀድ"
    override val pendingReconciliationTitle = "ማረጋገጫ የሚጠብቁ ሽያጮች"
    override val reconcileActionLabel = "አረጋግጥ"
    override val reconcileDialogTitle = "የተሸጠውን መጠን አስተካክል"
    override val normalSalesRevenueLabel = "መደበኛ ሽያጭ"
    override val flexibleSalesRevenueLabel = "ተለዋዋጭ ሽያጭ"
    override val unresolvedProfitWarning = "መጠናቸው ያልተረጋገጠ እቃዎች እስኪስተካከሉ ድረስ በትርፍ ስሌት ውስጥ አይካተቱም።"
    override val unresolvedSaleBadge = "ማረጋገጫ ያስፈልገዋል"
    override val portionPresetTitle = "አማራጭ የክፍል መለኪያ (ምሳሌ፦ ወረቀት፣ ኩባያ)"
    override val portionPresetNameLabel = "የክፍል ስም"
    override val portionPresetQtyLabel = "መደበኛ መጠን"
    override val addAnotherFlexibleLine = "+ ተለዋዋጭ"
    override val agentReferralQuestion = "ማን አስተዋወቀዎት / የመዘገበዎት ወኪል ማን ነው? (አማራጭ)"
    override val agentReferralHint = "ወኪል ይምረጡ ወይም የወኪል ኮድ ያስገቡ"
    override val noAgentOption = "ያለ ወኪል ይቀጥሉ"
    override val agentCodeLabel = "የወኪል ኮድ"
    override val agentNameLabel = "የወኪል ስም"
    override val referringAgentLabel = "ያስተዋወቀው ወኪል"
    override val agentsTabLabel = "ወኪሎች"
    override val addAgentButton = "ወኪል አስቀምጥ"
    override val allAgentsFilter = "ሁሉም ወኪሎች"
    override val agentSavedMsg = "ወኪሉ ተቀምጧል"
    override val statusActiveLabel = "ንቁ"
    override val statusInactiveLabel = "የቦዘነ"
    override val statusSuspendedLabel = "የታገደ"
    override val actionActivate = "አንቃ"
    override val actionDeactivate = "አቦዝን"
    override val actionSuspend = "አግድ"
    override val actionReactivate = "ዳግም አንቃ"
    override val confirmStatusChangeTitle = "የመለያ ሁኔታ ለውጥን ያረጋግጡ"
    override val statusChangeReasonLabel = "ምክንያት (አማራጭ)"
    override val adminProtectedBadge = "የተጠበቀ አስተዳዳሪ"
    override val calendarModeLabel = "የቀን መቁጠሪያ"
    override val calendarGregorian = "ግሪጎሪያን"
    override val calendarEthiopian = "ኢትዮጵያዊ"
    override val selectDateRangeTitle = "የሪፖርት ቀን ክልል ይምረጡ"
    override val startDateLabel = "የመጀመሪያ ቀን"
    override val endDateLabel = "የመጨረሻ ቀን"
    override val invalidDateRangeError = "የመጀመሪያው ቀን ከመጨረሻው ቀን መብለጥ አይችልም"
    override val inventoryMovementsSummaryTitle = "የክምችት እንቅስቃሴዎች"
    override val yearLabel = "ዓመት"
    override val monthLabel = "ወር"
    override val dayLabel = "ቀን"
    override val ordersCountLabel = "ትዕዛዞች"
    override val refundedCountLabel = "የተመለሱ"
    override val activePeriodLabel = "ወቅት"
    override val ownerLockedDesc = "በባለቤት ተቆልፏል"
    override val activeCashierPrefix = "ንቁ ገንዘብ ተቀባይ"
    override val noStaffProfiles = "እስካሁን የተመዘገቡ ሰራተኞች የሉም።"
    override val staffDisabledLabel = "ቦዝኗል"
    override val selectedLabel = "ተመርጧል"
    override val useLabel = "ተጠቀም"
    override val addButton = "ጨምር"
    override val nameLabel = "ስም"
    override val emailLabel = "ኢሜይል"
    override val fifoLabel = "FIFO (መጀመሪያ የገባ)"
    override val weightedAvgLabel = "አማካይ ዋጋ"
    override val taxInclusiveLabel = "ግብርን ያካተተ ዋጋ"
    override val receiptHeaderLabel = "የደረሰኝ ራስጌ"
    override val noAuditLogs = "እስካሁን የተመዘገበ የደህንነት ክስተት የለም።"
    override val invoicesTitle = "ሽያጮች እና የብድር ደረሰኞች"
    override val noInvoicesYet = "እስካሁን ደረሰኝ የለም።"
    override val repaymentsTitle = "የብድር ክፍያዎች"
    override val noRepaymentsYet = "እስካሁን ክፍያ አልተመዘገበም።"
    override val addLineItemLabel = "+ እቃ ጨምር"
    override val supplierPaymentLabel = "የአቅራቢ ክፍያ"
    override val expenseDatePrefix = "ቀን"
    override val expenseRent = "ኪራይ"
    override val expenseUtilities = "መብራት እና ውሃ"
    override val expenseTransport = "ትራንስፖርት"
    override val expenseWages = "ደመወዝ"
    override val expenseSupplies = "አቅርቦቶች"
    override val expenseOther = "ሌላ"
    override val googleAccountLabel = "የGoogle መለያ"
    override val ownerPinSavedMsg = "የባለቤት PIN በደህንነት ተቀምጧል (PBKDF2)።"
    override val ownerPasswordSavedMsg = "የባለቤት የይለፍ ቃል በደህንነት ተቀምጧል (PBKDF2)።"
    override val statusPrefix = "ሁኔታ"
    override val portalUrlLabel = "ፖርታል URL"
    override val hidePortalUrlLabel = "ፖርታል URL ደብቅ"
    override val threadLabel = "ውይይት"
    override val noRepliesYet = "እስካሁን ምላሽ የለም።"
    override val removeLabel = "አስወግድ"
    override val officialEmailLabel = "ኦፊሴላዊ ኢሜይል"
    override val supportPhoneLabel = "የደንበኞች ድጋፍ ስልክ"
    override val officialWebsiteLabel = "ኦፊሴላዊ ድር ጣቢያ"
    override val noAppForLinkMsg = "አገናኙን የሚከፍት መተግበሪያ አልተገኘም"
    override val openPrefix = "ክፈት"
    override val showPasswordDesc = "የይለፍ ቃል አሳይ"
    override val hidePasswordDesc = "የይለፍ ቃል ደብቅ"
    override val backspaceDesc = "አጥፋ"
    override val decreaseDesc = "ቀንስ"
    override val increaseDesc = "ጨምር"
    override val balancePrefix = "ቀሪ"
    override val cannotDropBelowZeroMsg = "ከ 0 በታች መሆን አይችልም"
    override val englishLabel = "እንግሊዝኛ"
    override val amharicLabel = "አማርኛ"
    override val afaanOromoLabel = "ኦሮምኛ"
    override val placeholderCustomUnit = "ምሳሌ፦ ካርቶን"
    override val placeholderQtySample = "ምሳሌ፦ 100"
    override val placeholderPortionSample = "ወረቀት"
    override val searchUsersPlaceholder = "ተጠቃሚ፣ ሱቅ፣ ከተማ ወይም ወኪል ይፈልጉ"
    override val unnamedShopLabel = "ያልተሰየመ ሱቅ"
    override val adminResponseLabel = "የአስተዳዳሪ ምላሽ"
    override val updateTicketLabel = "ጥያቄውን አዘምን"
    override val addOrUpdateUnitLabel = "መለኪያ ጨምር / አዘምን"
    override val unitIdLabel = "የመለኪያ መለያ"
    override val symbolLabel = "ምልክት"
    override val saveUnitLabel = "መለኪያ አስቀምጥ"
    override val newShopCategoryLabel = "አዲስ የሱቅ አይነት"
    override val addCategoryLabel = "አይነት ጨምር"
    override val publishContactConfigLabel = "የመገናኛ መረጃ አትም"
    override val refreshLabel = "አድስ"
    override val usersTabLabel = "ተጠቃሚዎች"
    override val complaintsTabLabel = "ቅሬታዎች"
    override val unitsTabLabel = "መለኪያዎች"
    override val shopTypesTabLabel = "አይነቶች"
    override val contactTabLabel = "መገናኛ"
    override val reasonCountCorrection = "የቆጠራ ማስተካከያ"
    override val reasonDamaged = "የተበላሸ"
    override val reasonExpired = "ጊዜው ያለፈበት"
    override val reasonRestock = "አዲስ ገቢ"
    override val reasonOther = "ሌላ"
    override val msgSavedUser = "የሰራተኛ መገለጫ ተቀምጧል"
    override val msgShopSettingsSaved = "የሱቅ ቅንብር ተቀምጧል"
    override val msgOwnerPermRequiredFlex = "ተለዋዋጭ ዋጋ ለመጠቀም የባለቤት ፈቃድ ያስፈልጋል"
    override val msgOutOfStock = "ክምችት አልቋል"
    override val msgInsufficientStock = "በቂ ክምችት የለም"
    override val msgNoProductMatchesCode = "ከኮዱ ጋር የሚመሳሰል እቃ አልተገኘም"
    override val msgCheckoutFailed = "ሽያጩ አልተሳካም"
    override val msgSaleRefunded = "ሽያጩ ተመላሽ ሆኖ ክምችቱ ተመልሷል"
    override val msgRefundFailed = "ተመላሽ ማድረግ አልተሳካም"
    override val msgSavedProduct = "እቃው ተቀምጧል"
    override val msgStockUpdated = "ክምችቱ ዘምኗል"
    override val msgStockAdjustFailed = "ክምችት ማስተካከል አልተሳካም"
    override val msgStockReconciled = "ክምችት እና ትርፍ ተስተካክሏል"
    override val msgReconcileFailed = "ማስተካከል አልተሳካም"
    override val msgSupplierSaved = "አቅራቢው ተቀምጧል"
    override val msgPoCreated = "የግዢ ትዕዛዝ ተፈጥሯል"
    override val msgStockReceived = "እቃው ገብቶ ክምችቱ ዘምኗል"
    override val msgSupplierPaymentRecorded = "የአቅራቢ ክፍያ ተመዝግቧል"
    override val msgCustomerSaved = "ደንበኛው ተቀምጧል"
    override val msgRepaymentRecorded = "የብድር ክፍያ ተመዝግቧል"
    override val msgExpenseRecorded = "ወጪው ተመዝግቧል"
    override val msgSampleCatalogLoaded = "ናሙና እቃዎች ተጭነዋል"
    override val msgBackupCreated = "የተመሰጠረ ባክአፕ ተፈጥሯል"
    override val msgBackupExported = "ባክአፑ ወደ ፋይል ተቀምጧል"
    override val msgBackupFailed = "ባክአፕ አልተሳካም"
    override val msgExportFailed = "ማውጣት አልተሳካም"
    override val msgPrintFailed = "ማተም አልተሳካም"
    override val msgDecryptFailed = "መፍታት አልተሳካም"
    override val msgRestoreVerified = "ውሂቡ በተሳካ ሁኔታ ተመልሷል"
    override val msgRestoreMismatch = "የመመለስ ማረጋገጫ አልተጣጣመም"
    override val msgRestoreFailed = "መመለስ አልተሳካም"
    override val msgCopiedDeviceId = "የመሳሪያ መለያ ተቀድቷል"
    override val msgSupportSubmitted = "የድጋፍ ጥያቄ ተልኳል"
    override val msgSavedOfflinePending = "ከመስመር ውጭ ተቀምጧል፤ ማመሳሰል ይቀራል"
    override val msgShareViaAppHint = "ከመስመር ውጭ ተቀምጧል። ለገንቢ ለመላክ በመተግበሪያ አጋራን ይንኩ።"
    override val msgSupportSaveFailed = "የድጋፍ ጥያቄውን ማስቀመጥ አልተሳካም"
    override val msgReplySyncFailed = "ምላሹን ማመሳሰል አልተሳካም"
    override val msgShopSetupCompleted = "የሱቅ ማዋቀር ተጠናቋል"
    override val msgUserStatusUpdated = "የተጠቃሚ መለያ ሁኔታ ተዘምኗል"
    override val msgTicketUpdated = "ጥያቄው ተዘምኗል"
    override val msgUnitSaved = "መለኪያው ተቀምጧል"
    override val msgShopCategorySaved = "የሱቅ አይነት ተቀምጧል"
    override val msgContactConfigPublished = "የመገናኛ መረጃ ታትሟል"
    override val msgEnterPortalUrlFirst = "መጀመሪያ የገንቢ ፖርታል URL ያስገቡ"
    override val msgSyncedUpdatesPrefix = "የድጋፍ ማሻሻያዎች ተመሳስለዋል"
    override val msgPortalUnreachable = "የገንቢ ፖርታሉን ማግኘት አልተቻለም"
    override val msgDevSolutionSaved = "የገንቢ መፍትሄ ተቀምጧል"
    override val stockInLabel = "ገቢ ክምችት"
    override val stockOutLabel = "ወጪ ክምችት"
    override val referralsCountLabel = "ሪፈራሎች"
    override val planLabel = "ዕቅድ"
    override val expiresLabel = "የሚያበቃበት"
    override val daysShort = "ቀን"
    override val archiveLabel = "ማህደር"
    override val adminRoleLabel = "አስተዳዳሪ"
    override val userRoleLabel = "ተጠቃሚ"
    override val priorityLow = "ዝቅተኛ"
    override val priorityMedium = "መካከለኛ"
    override val priorityHigh = "ከፍተኛ"
    override val priorityUrgent = "አስቸኳይ"
    override val catComplaint = "ቅሬታ"
    override val catBug = "ስህተት"
    override val catCalcError = "የስሌት ስህተት"
    override val catAssistance = "እርዳታ"
    override val catFeatureRequest = "አዲስ ባህሪ"
    override val catLicense = "ፈቃድ"
    override val catBackup = "ባክአፕ"
    override val catOther = "ሌላ"
    override val ticketStatusSubmitted = "ተልኳል"
    override val ticketStatusUnderReview = "በመታየት ላይ"
    override val ticketStatusAwaitingReply = "ምላሽ በመጠበቅ ላይ"
    override val ticketStatusResolved = "ተፈትቷል"
    override val ticketStatusClosed = "ተዘግቷል"
    override val poStatusOrdered = "ታዟል"
    override val poStatusReceived = "ተቀብሏል"
    override val saleStatusCompleted = "ተጠናቅቋል"
    override val saleStatusRefunded = "ተመላሽ ሆኗል"
    override val telegramUrlLabel = "የTelegram አድራሻ"
    override val facebookUrlLabel = "የFacebook አድራሻ"
    override val tiktokUrlLabel = "የTikTok አድራሻ"
    override val xTwitterUrlLabel = "የX (Twitter) አድራሻ"
    override val instagramUrlLabel = "የInstagram አድራሻ"
    override val youtubeUrlLabel = "የYouTube አድራሻ"
    override val informalPortionLabel = "ያልተለካ ክፍል"
    override val msgAutoTranslationUnavailable = "ራስ-ሰር ትርጉም አልተገኘም። ስሞችን በእጅ ያስገቡ ወይም እንደገና ይሞክሩ።"
    override val msgActivationRequestFailed = "የማግበር ጥያቄው አልተሳካም"
    override val msgRenewalRequestFailed = "የማደስ ጥያቄው አልተሳካም"
    override val reasonSale = "ሽያጭ"
    override val driveBackupTitle = "የGoogle Drive ራስ-ሰር ባክአፕ"
    override val driveBackupFreeTag = "ነፃ • በግል Google መለያዎ ውስጥ"
    override val driveProtectedTitle = "ሱቅዎ ተጠብቋል"
    override val driveNotConnectedTitle = "ራስ-ሰር ባክአፕ ጠፍቷል"
    override val driveNeedsPermissionTitle = "ፈቃድ ያስፈልጋል"
    override val driveBackingUpLabel = "ባክአፕ በመስራት ላይ..."
    override val driveWaitingNetworkLabel = "ኢንተርኔት በመጠበቅ ላይ — ሲገኝ በራስ-ሰር ይቀመጣል"
    override val driveBackupBenefitDesc = "የሽያጭ፣ የክምችት እና የደንበኞች መረጃዎን በተመሰጠረ ሁኔታ ወደ Google Drive በራስ-ሰር ያስቀምጣል። ስልክዎ ቢጠፋ እንኳን ሁሉንም መመለስ ይችላሉ።"
    override val driveLastSavedPrefix = "መጨረሻ የተቀመጠው"
    override val driveRecordsWord = "መዝገቦች"
    override val driveTurnOnButton = "ራስ-ሰር ባክአፕ አብራ"
    override val driveBackUpNowButton = "አሁን ባክአፕ አድርግ"
    override val driveTurnOffButton = "አጥፋ"
    override val driveReconnectButton = "Google Drive እንደገና አገናኝ"
    override val driveRestoreFromCloudButton = "ከGoogle Drive መልስ"
    override val driveSetPasswordTitle = "የባክአፕ የይለፍ ቃል ይፍጠሩ"
    override val driveSetPasswordHint = "ቢያንስ 6 ቁምፊዎችን ይጠቀሙ። ይህን የይለፍ ቃል ያስታውሱ — በአዲስ ስልክ ላይ ሱቅዎን ለመመለስ ያስፈልግዎታል።"
    override val driveConfirmPasswordLabel = "የባክአፕ የይለፍ ቃል ያረጋግጡ"
    override val drivePasswordsMismatchError = "የይለፍ ቃሎቹ አይመሳሰሉም"
    override val drivePasswordMinLengthError = "ቢያንስ 6 ቁምፊዎችን ያስገቡ"
    override val driveSaveAndBackUpButton = "አስቀምጥ እና አሁን ባክአፕ አድርግ"
    override val driveCheckingBackupsLabel = "Google Drive በመፈለግ ላይ..."
    override val driveNoBackupsFoundLabel = "በዚህ የGoogle Drive መለያ ውስጥ እስካሁን የFen Shop ባክአፕ አልተገኘም።"
    override val driveFoundBackupTitle = "የሱቅ ባክአፕ ተገኝቷል!"
    override val driveFoundBackupSubtitle = "በGoogle Drive ውስጥ የተቀመጠ የሱቅዎ ባክአፕ ተገኝቷል። እቃዎችን፣ ሽያጮችን እና የብድር መዝገቦችን አሁን መመለስ ይፈልጋሉ?"
    override val driveUnlockAndRestoreButton = "ክፈት እና መልስ"
    override val driveEnterBackupPasswordHint = "ቀደም ብለው የፈጠሩትን የባክአፕ የይለፍ ቃል ያስገቡ"
    override val driveRestoreExistingShopButton = "ቀደም ብለው Fen Shop ተጠቅመዋል? ከGoogle Drive ይመልሱ"
    override val driveDashboardProtectTitle = "የሱቅዎን መረጃ በነፃ ይጠብቁ"
    override val driveDashboardProtectSubtitle = "ስልክዎ ቢጠፋ የሽያጭ እና የክምችት መረጃ እንዳይጠፋ የGoogle Drive ራስ-ሰር ባክአፕ ያብሩ።"
    override val driveBackupSuccessMsg = "የGoogle Drive ባክአፕ ተቀምጧል"
    override val driveBackupDisabledMsg = "የGoogle Drive ራስ-ሰር ባክአፕ ጠፍቷል"
    override val driveDownloadFailedMsg = "ባክአፑን ከGoogle Drive ማውረድ አልተቻለም"
    override val manualBackupSectionTitle = "በእጅ የሚሰራ ፋይል ባክአፕ (.msbak)"
    override val cloudSyncPendingLabel = "የክላውድ መገለጫ ማመሳሰል በመጠባበቅ ላይ"
    override val cloudSyncRetryButton = "እንደገና አመሳስል"
    override val cloudSyncSuccessMsg = "የሱቅ መገለጫ ከክላውድ ጋር ተመሳስሏል"
}

private object AfaanOromoStrings : AppStrings {
    override val appName = "Fen Shop"
    override val navDashboard = "Mana"
    override val navPos = "Gurgurtaa"
    override val navInventory = "Kuusaa"
    override val navMore = "Bulchiinsa"
    override val roleOwner = "Abbaa"
    override val roleCashier = "Kaashiyarii"
    override val unlockOwnerTitle = "Hayyama Abbaa Barbaachisa"
    override val unlockOwnerSubtitle = "Fuulawwan eegaman banuuf PIN ykn jecha iccitii abbaa galchi."
    override val enterOwnerPassword = "Jecha iccitii abbaa"
    override val enterOwnerPin = "PIN Abbaa (lakkoofsa 4–8)"
    override val unlock = "Bani"
    override val cancel = "Haqi"
    override val save = "Olkaa'i"
    override val delete = "Haqi"
    override val confirm = "Mirkaneessi"
    override val close = "Cufi"
    override val searchHint = "Maqaa, SKU ykn baarkoodii barbaadi..."
    override val scanBarcode = "Baarkoodii Iskaanii"
    override val manualBarcodeHint = "Baarkoodii ykn SKU galchi"
    override val apply = "Raawwadhu"
    override val todaySales = "Gurgurtaa Har'aa"
    override val todayProfit = "Bu'aa Har'aa"
    override val activeProducts = "Meeshaalee Jiran"
    override val lowStockAlert = "Kuusaa Xiqqaa"
    override val quickActions = "Tarkaanfii Saffisaa"
    override val newSale = "Gurgurtaa Haaraa"
    override val addProduct = "Meeshaa Dabali"
    override val suppliersAndPo = "Dhiyeessitoota fi Ajaja"
    override val customersAndCredit = "Maamiltoota fi Liqii"
    override val expenses = "Baasiiwwan"
    override val reports = "Gabaasota"
    override val backupAndSecurity = "Qindaa'ina, Nageenya fi Kuusaa"
    override val calculatorTitle = "Kaalkuleetarii"
    override val loadSampleData = "Meeshaalee Fakkeenyaa Fe'i"
    override val emptyShopTitle = "Kuusaan keessan qophaa'aa dha"
    override val emptyShopSubtitle = "Gurgurtaa jalqabuuf meeshaa jalqabaa dabali ykn fakkeenya fe'i."
    override val posTitle = "Bakka Gurgurtaa (POS)"
    override val cartTitle = "Gaarii Ammaa"
    override val emptyCart = "Dabaluuf meeshaa tuqi ykn baarkoodii iskaan godhi."
    override val subtotal = "Ida'ama Xiqqaa"
    override val discount = "Hir'ifama"
    override val taxLabel = "Gibira"
    override val total = "Ida'ama Waliigalaa"
    override val paymentMethod = "Haala Kaffaltii"
    override val methodCash = "Kaashii"
    override val methodTelebirr = "Telebirr"
    override val methodBank = "Baankii"
    override val methodCard = "Kaardii"
    override val methodCredit = "Liqii"
    override val methodMixed = "Makaa"
    override val selectCustomer = "Maamila Filadhu"
    override val paidAmount = "Hanga Kaffalame"
    override val saleNotes = "Yaadannoo"
    override val dueDateLabel = "Guyyaa Kaffaltii Liqii"
    override val completeSale = "Gurgurtaa Xumuri"
    override val receiptTitle = "Nagahee Gurgurtaa"
    override val reprintReceipt = "Irra Deebi'i Maxxansi"
    override val refundSale = "Deebisuu / Kaffaltii Deebii"
    override val refundReasonHint = "Sababa deebii"
    override val printReceipt = "Nagahee Maxxansi"
    override val sharePdf = "PDF Qoodi"
    override val salesHistoryTitle = "Gurgurtaa fi Deebii Dhihoo"
    override val productsTitle = "Meeshaalee fi Kuusaa"
    override val inventoryTitle = "Galmee Kuusaa"
    override val productName = "Maqaa Meeshaa"
    override val autoTranslate = "AI'n Hiiki"
    override val translatingLabel = "Hiikaa jira..."
    override val sku = "SKU"
    override val barcode = "Baarkoodii"
    override val category = "Ramaddii"
    override val costPrice = "Gatii Bittaa"
    override val sellPrice = "Gatii Gurgurtaa"
    override val stockQty = "Baay'ina Kuusaa"
    override val lowStockThreshold = "Akeekkachiisa Xiqqaa"
    override val expiryDateLabel = "Guyyaa Tajaajilaa"
    override val expiringSoonFilter = "Yeroon Darbu"
    override val activeStatusLabel = "Hojii Irra"
    override val unitLabel = "Safartuu"
    override val customUnitOption = "Kan biraa"
    override val selectOrTypeUnitHint = "Safartuu filadhu ykn harkaan galchi"
    override val autoTranslatedStatus = "Ofumaan hiikameera (EN • አማ • OM)"
    override val adjustStock = "Kuusaa Sirreessi"
    override val stockMovements = "Sochii Kuusaa"
    override val lowStockOnly = "Kuusaa Xiqqaa"
    override val allItems = "Hunda"
    override val suppliersTitle = "Dhiyeessitoota fi Bittaa"
    override val addSupplier = "Dhiyeessaa Dabali"
    override val createPo = "Ajaja Bittaa Haaraa"
    override val receiveOrder = "Meeshaa Fudhadhu"
    override val paySupplier = "Dhiyeessaaf Kaffali"
    override val balanceOwed = "Liqii Hafe"
    override val customersTitle = "Maamiltoota fi Liqii"
    override val addCustomer = "Maamila Dabali"
    override val recordRepayment = "Kaffaltii Galmeessi"
    override val customerStatement = "Ibsa Herregaa"
    override val creditBalance = "Liqii Maamilaa"
    override val expensesTitle = "Baasii Suuqii"
    override val addExpense = "Baasii Galmeessi"
    override val amount = "Hanga"
    override val description = "Ibsa"
    override val reportsTitle = "Gabaasa Faayinaansii"
    override val periodToday = "Har'a"
    override val periodYesterday = "Kaleessa"
    override val periodWeek = "Torban Kana"
    override val periodMonth = "Ji'a Kana"
    override val periodYear = "Waggaa Kana"
    override val periodCustom = "Guyyaa Filatame"
    override val grossSales = "Gurgurtaa Waliigalaa"
    override val netSales = "Gurgurtaa Qulqulluu"
    override val cogs = "Gatii Meeshaa"
    override val grossProfit = "Bu'aa Waliigalaa"
    override val netProfit = "Bu'aa Qulqulluu"
    override val completedSales = "Gurgurtaa Xumurame"
    override val inventoryCostValue = "Gatii Kuusaa (Bittaa)"
    override val inventoryRetailValue = "Gatii Kuusaa (Gurgurtaa)"
    override val purchasesSummaryTitle = "Cuunfaa Bittaa"
    override val paymentBreakdownTitle = "Haala Kaffaltiitiin"
    override val receivables = "Liqii Irraa Argamu"
    override val payables = "Liqii Kaffalamu"
    override val productProfitTitle = "Bu'aa Meeshaalee"
    override val expenseBreakdownTitle = "Baasii Ramaddiin"
    override val exportCsv = "CSV Baasi"
    override val exportPdf = "PDF Baasi"
    override val shopSetupTitle = "Eenyummaa Suuqii, Gibiraa fi Nagahee"
    override val ownerNameLabel = "Maqaa Abbaa"
    override val phoneLabel = "Bilbila"
    override val addressLabel = "Teessoo"
    override val currencyLabel = "Maallaqa"
    override val taxPercentLabel = "Gibira %"
    override val receiptFooterLabel = "Miila Nagahee"
    override val allowNegativeStockLabel = "Kuusaa Negeetiivii Eeyyami (Abbaa)"
    override val usersTitle = "Hojjettoota fi Kaashiyarii"
    override val auditLogsTitle = "Galmee Odiitii Nageenyaa"
    override val securityTitle = "Nageenya fi Iccitii Abbaa"
    override val setOwnerPassword = "Jecha Iccitii Abbaa Qindeessi"
    override val setOwnerPin = "PIN Abbaa Qindeessi"
    override val pinModeLabel = "PIN Lakkoofsaa"
    override val passwordModeLabel = "Jecha Iccitii"
    override val appLaunchLockLabel = "Yeroo appiin banamu PIN/Jecha Iccitii Abbaa gaafadhu"
    override val pinStrengthHint = "Lakkoofsa 4 hanga 8 (PBKDF2-HMAC-SHA-256)."
    override val switchRole = "Gahee Ammaa"
    override val passwordStrengthHint = "Yoo xiqqaate arfii 8 (guddaa, xiqqaa fi lakkoofsa)."
    override val themeTitle = "Bifa Mul'ataa"
    override val themeLight = "Ifaa"
    override val themeDark = "Dukkana"
    override val themeSystem = "Ofumaa"
    override val devGateTitle = "Kakaasa Meeshaa Barbaachisa"
    override val devGateSubtitle = "Yeroo jalqabaaf ykn meeshaa haaraa irratti argameera. Meeshaa kana banuuf jecha iccitii misoomsaa galchi."
    override val devGateInputLabel = "Jecha Iccitii Misoomsaa"
    override val devGateActivateButton = "Meeshaa Kakaasi"
    override val backupTitle = "Kuusaa Iccitii (.msbak)"
    override val createBackup = "Kuusaa Iccitii Uumi"
    override val exportBackupFile = "Faayilitti Olkaa'i"
    override val shareBackup = ".msbak Qoodi"
    override val restoreBackup = "Kuusaa Irraa Deebisi"
    override val pickBackupFile = "Faayila .msbak Filadhu"
    override val backupPassphrase = "Jecha Iccitii Kuusaa"
    override val restoreWarningTitle = "Jijjiirama Deetaa Hin Deebine"
    override val restoreWarningBody = "Deebisuun meeshaalee, gurgurtaa, kaffaltii, dhiyeessitoota, maamiltoota fi baasii ammaa hunda ni haqa."
    override val restoreConfirmCheck = "Deetaan suuqii ammaa hundi akka bakka bu'u hubadheera"
    override val restoreAction = "Bakka Buusi & Deebisi"
    override val licenseTitle = "Hayyama fi Mirkaneessa Ed25519"
    override val deviceIdLabel = "Eenyummaa Meeshaa"
    override val serverUrlLabel = "URL Sarvara Hayyamaa"
    override val activationKeyLabel = "Furtuu Kakaasaa"
    override val signedTokenLabel = "Tookanii Mallatteeffame Ed25519"
    override val verifyOfflineToken = "Tookanii Mirkaneessi"
    override val activateOnline = "Kakaasi"
    override val renewLicense = "Haaromsi"
    override val languageTitle = "Afaan Appii"
    override val ownerRestrictedNotice = "Haalli Kaashiyarii hojiirra jira — gabaasa, gatii fi kuusaaf PIN/jechi iccitii abbaa barbaachisa."
    override val lockedOutPrefix = "Cufameera:"
    override val wrongPasswordPrefix = "Dogoggora. Yaalii hafe:"
    override val cameraPermissionRequired = "Baarkoodii iskaan gochuuf hayyamni kaameraa barbaachisa. Akkasumas harkaan galchuu dandeessu."
    override val developerSupportTitle = "Deeggarsa Misoomsaa & Furmaata"
    override val supportPortalUrlLabel = "URL Poortaalii Misoomsaa (dirqama miti)"
    override val supportSubjectLabel = "Mata Duree Rakkichaa"
    override val supportMessageLabel = "Rakkicha bal'inaan ibsi"
    override val submitSupportRequest = "Ergi / Olkaa'i"
    override val syncSupportReplies = "Deebii Sakatta'i"
    override val shareDiagnostics = "Appiin Qoodi"
    override val developerSolutionLabel = "Furmaata Misoomsaa"
    override val copyDeviceId = "Eenyummaa Garagalchi"
    override val contactUsTitle = "Nu Quunnamaa"
    override val contactUsSubtitle = "Garee keenya quunnamaa ykn chaanaalota Fen Shop hordofaa."
    override val noContactLinksMessage = "Karaaleen quunnamtii ammaaf hin qindaa'in."
    override val sellingUnitLabel = "Safartuu Gurgurtaa"
    override val purchaseUnitLabel = "Safartuu Bittaa"
    override val piecesPerPackageLabel = "Baay'ina Paakeejii Keessaa"
    override val packageCostLabel = "Gatii Paakeejii"
    override val totalSellingUnitsLabel = "Ida'ama Safartuu Gurgurtaa"
    override val costPerSellingUnitLabel = "Gatii Bittaa Tokkoo"
    override val profitPerSellingUnitLabel = "Bu'aa Tokkoo"
    override val expectedTotalProfitLabel = "Bu'aa Waliigalaa Eegamu"
    override val realizedProfitTitle = "Bu'aa fi Kasaaraa Qabatamaa"
    override val expectedProfitTitle = "Kuusaa fi Bu'aa Eegamu"
    override val newAdminReplyBadge = "Haaraa"
    override val adminConsoleTitle = "Wiirtuu Bulchiinsaa"
    override val signOutLabel = "Ba'i"
    override val shopNameLabel = "Maqaa Suuqii"
    override val shopTypeLabel = "Gosa Suuqii"
    override val cityLabel = "Magaalaa"
    override val costingMethodLabel = "Mala Herrega Gatii Kuusaa"
    override val signInTitle = "Gara Fen Shop Seeni"
    override val signInSubtitle = "Qindaa'ina suuqii, safartuulee fi deeggarsa walsimsiisuuf akkawuntii Google fayyadami."
    override val signingInLabel = "Seenaa jira..."
    override val continueWithGoogle = "Google waliin itti fufi"
    override val onboardingTitle = "Suuqii Kee Qindeessi"
    override val onboardingSubtitle = "POS fi kaataaloogii kee qopheessuuf waa'ee daldala keetii nuuf himi."
    override val completeSetupButton = "Qindaa'ina Xumuri"
    override val accountSuspendedTitle = "Akkawuntiin Uggurameera"
    override val accountSuspendedSubtitle = "Akkawuntiin Fen Shop keetii bulchaadhaan uggurameera. Deeggarsa quunnami."
    override val accountDeactivatedTitle = "Akkawuntiin Cufameera"
    override val accountDeactivatedSubtitle = "Akkawuntiin Fen Shop keetii yeroof hojii irra hin jiru. Deebisanii banuuf bulchaa quunnami."
    override val statusReasonPrefix = "Sababa"
    override val priorityLabel = "Dursa"
    override val attachScreenshotLabel = "Suuraa Maxxansi"
    override val replyHint = "Deebii barreessi..."
    override val sendReplyLabel = "Ergi"
    override val unitsAndPricingTitle = "Safartuu fi Gatii"
    override val totalPurchasePriceLabel = "Gatii Bittaa Waliigalaa"
    override val purchaseQuantityLabel = "Baay'ina Bittaa"
    override val costPerPurchaseUnitLabel = "Gatii Safartuu Bittaa"
    override val sameUnitDirectHint = "Safartuun bittaa fi gurgurtaa wal fakkaata — gatiin tokkoo kallattiin herregama."
    override val configuredUnitsSummaryLabel = "Safartuu Qindaa'e"
    override val flexibleSaleLabel = "Gurgurtaa Jijjiiramaa"
    override val normalSaleLabel = "Idilee"
    override val resetToNormalLabel = "Gara Idileetti Deebisi"
    override val customSellingPriceLabel = "Gatii Gurgurtaa Harkaan"
    override val customPriceRequiredError = "Gatii sirrii 0 ol ta'e galchi"
    override val quantityDisplayLabel = "Baay'ina"
    override val knownQtyLabel = "Hangi Beekama"
    override val unknownQtyLabel = "Hangi Hin Beekamu"
    override val dispensedQtyLabel = "Hanga Kenname"
    override val portionLabelHint = "Maqaa qoodaa (fkn. waraqaa, kooppii)"
    override val unknownQtyWarningLabel = "Kuusaan hin hir'atu • Bu'aan hanga mirkanaa'utti tura"
    override val priceUnchangedNote = "Gurgurtaa kana qofaaf • Gatiin dhaabbataa hin jijjiiramu"
    override val allowCashierFlexibleSellingLabel = "Kaashiyariin Gatii Jijjiiramaa Akka Fayyadamu Eeyyami"
    override val pendingReconciliationTitle = "Gurgurtaawwan Mirkaneessa Eegatan"
    override val reconcileActionLabel = "Mirkaneessi"
    override val reconcileDialogTitle = "Hanga Qabatamaan Gurgurame Galchi"
    override val normalSalesRevenueLabel = "Gurgurtaa Idilee"
    override val flexibleSalesRevenueLabel = "Gurgurtaa Jijjiiramaa"
    override val unresolvedProfitWarning = "Meeshaaleen hangi isaanii hin beekamne hanga mirkanaa'anitti bu'aa keessa hin galan."
    override val unresolvedSaleBadge = "Mirkaneessa Barbaada"
    override val portionPresetTitle = "Qindaa'ina Qoodaa Filannoo (fkn. waraqaa, kooppii)"
    override val portionPresetNameLabel = "Maqaa Qoodaa"
    override val portionPresetQtyLabel = "Hanga Idilee Qoodaa"
    override val addAnotherFlexibleLine = "+ Flex"
    override val agentReferralQuestion = "Eenyutu isin beeksise / Ejennoo kamtu isin galmeesse? (Dirqama miti)"
    override val agentReferralHint = "Ejennoo filadhu ykn koodii galchi"
    override val noAgentOption = "Ejennoo malee itti fufi"
    override val agentCodeLabel = "Koodii Ejennoo"
    override val agentNameLabel = "Maqaa Ejennoo"
    override val referringAgentLabel = "Ejennoo Beeksise"
    override val agentsTabLabel = "Ejennoota"
    override val addAgentButton = "Ejennoo Olkaa'i"
    override val allAgentsFilter = "Ejennoota Hunda"
    override val agentSavedMsg = "Ejennoon olkaa'ameera"
    override val statusActiveLabel = "Hojii Irra"
    override val statusInactiveLabel = "Kan Cufame"
    override val statusSuspendedLabel = "Kan Uggurame"
    override val actionActivate = "Kakaasi"
    override val actionDeactivate = "Cufi"
    override val actionSuspend = "Ugguri"
    override val actionReactivate = "Deebisii Kakaasi"
    override val confirmStatusChangeTitle = "Jijjiirama Haala Akkawuntii Mirkaneessi"
    override val statusChangeReasonLabel = "Sababa (dirqama miti)"
    override val adminProtectedBadge = "Bulchaa Eegame"
    override val calendarModeLabel = "Kalaandarii"
    override val calendarGregorian = "Giriigooriyaan"
    override val calendarEthiopian = "Itoophiyaa"
    override val selectDateRangeTitle = "Daangaa Guyyaa Gabaasaa Filadhu"
    override val startDateLabel = "Guyyaa Jalqabaa"
    override val endDateLabel = "Guyyaa Xumuraa"
    override val invalidDateRangeError = "Guyyaan jalqabaa guyyaa xumuraa caaluu hin danda'u"
    override val inventoryMovementsSummaryTitle = "Sochii Kuusaa"
    override val yearLabel = "Waggaa"
    override val monthLabel = "Ji'a"
    override val dayLabel = "Guyyaa"
    override val ordersCountLabel = "Ajajoota"
    override val refundedCountLabel = "Kan Deebi'e"
    override val activePeriodLabel = "Yeroo"
    override val ownerLockedDesc = "Abbaan cufameera"
    override val activeCashierPrefix = "Kaashiyarii Hojii Irra"
    override val noStaffProfiles = "Hojjettoonni galmaa'an hin jiran."
    override val staffDisabledLabel = "Cufameera"
    override val selectedLabel = "Filatame"
    override val useLabel = "Fayyadami"
    override val addButton = "Dabali"
    override val nameLabel = "Maqaa"
    override val emailLabel = "Imeelii"
    override val fifoLabel = "FIFO (Kan Dura Seene)"
    override val weightedAvgLabel = "Giddugaleessa Ulfaataa"
    override val taxInclusiveLabel = "Gatii Gibira Dabalatu"
    override val receiptHeaderLabel = "Mata Duree Nagahee"
    override val noAuditLogs = "Gochoonni nageenyaa ammaaf hin galmoofne."
    override val invoicesTitle = "Nagahee Gurgurtaa fi Liqii"
    override val noInvoicesYet = "Nagaheen hin jiru."
    override val repaymentsTitle = "Kaffaltii Deebii Liqii"
    override val noRepaymentsYet = "Kaffaltiin galmaa'e hin jiru."
    override val addLineItemLabel = "+ Meeshaa Dabali"
    override val supplierPaymentLabel = "Kaffaltii dhiyeessaa"
    override val expenseDatePrefix = "Guyyaa"
    override val expenseRent = "Kiraa"
    override val expenseUtilities = "Ibsaa fi Bishaan"
    override val expenseTransport = "Geejjibaa"
    override val expenseWages = "Mindaa"
    override val expenseSupplies = "Meeshaalee"
    override val expenseOther = "Kan Biraa"
    override val googleAccountLabel = "Akkawuntii Google"
    override val ownerPinSavedMsg = "PIN Abbaa haala gaariin olkaa'ameera (PBKDF2)."
    override val ownerPasswordSavedMsg = "Jechi iccitii Abbaa olkaa'ameera (PBKDF2)."
    override val statusPrefix = "Haala"
    override val portalUrlLabel = "URL Poortaalii"
    override val hidePortalUrlLabel = "URL Poortaalii Dhoksi"
    override val threadLabel = "Marii"
    override val noRepliesYet = "Deebiin ammaaf hin jiru."
    override val removeLabel = "Balleessi"
    override val officialEmailLabel = "Imeelii Dhaabbataa"
    override val supportPhoneLabel = "Bilbila Deeggarsa Maamilaa"
    override val officialWebsiteLabel = "Weebsaayitii Dhaabbataa"
    override val noAppForLinkMsg = "Appiin liinkii kana banu hin argamne"
    override val openPrefix = "Bani"
    override val showPasswordDesc = "Jecha iccitii agarsiisi"
    override val hidePasswordDesc = "Jecha iccitii dhoksi"
    override val backspaceDesc = "Haqi"
    override val decreaseDesc = "Hir'isi"
    override val increaseDesc = "Dabali"
    override val balancePrefix = "Hafe"
    override val cannotDropBelowZeroMsg = "0 gadi bu'uu hin danda'u"
    override val englishLabel = "Ingiliziffa"
    override val amharicLabel = "Amaariffa"
    override val afaanOromoLabel = "Afaan Oromoo"
    override val placeholderCustomUnit = "fkn. kaartoonii"
    override val placeholderQtySample = "fkn. 100"
    override val placeholderPortionSample = "waraqaa"
    override val searchUsersPlaceholder = "Fayyadamaa, suuqii, magaalaa ykn ejennoo barbaadi"
    override val unnamedShopLabel = "Suuqii Maqaa Hin Qabne"
    override val adminResponseLabel = "Deebii Bulchaa"
    override val updateTicketLabel = "Gaaffii Haaromsi"
    override val addOrUpdateUnitLabel = "Safartuu Dabali / Haaromsi"
    override val unitIdLabel = "ID Safartuu"
    override val symbolLabel = "Mallattoo"
    override val saveUnitLabel = "Safartuu Olkaa'i"
    override val newShopCategoryLabel = "Gosa Suuqii Haaraa"
    override val addCategoryLabel = "Gosa Dabali"
    override val publishContactConfigLabel = "Odeeffannoo Quunnamtii Maxxansi"
    override val refreshLabel = "Haaromsi"
    override val usersTabLabel = "Fayyadamtoota"
    override val complaintsTabLabel = "Komiilee"
    override val unitsTabLabel = "Safartuulee"
    override val shopTypesTabLabel = "Gosoota"
    override val contactTabLabel = "Quunnamtii"
    override val reasonCountCorrection = "Sirreessa Lakkoofsaa"
    override val reasonDamaged = "Kan Miidhame"
    override val reasonExpired = "Kan Yeroon Darbe"
    override val reasonRestock = "Kuusaa Haaraa"
    override val reasonOther = "Kan Biraa"
    override val msgSavedUser = "Odeeffannoon hojjetaa olkaa'ameera"
    override val msgShopSettingsSaved = "Qindaa'inni suuqii olkaa'ameera"
    override val msgOwnerPermRequiredFlex = "Gatii jijjiiramaaf hayyama abbaa barbaachisa"
    override val msgOutOfStock = "kuusaa keessaa dhumeera"
    override val msgInsufficientStock = "Kuusaan gahaan hin jiru"
    override val msgNoProductMatchesCode = "Meeshaan koodii kanaan wal simu hin argamne"
    override val msgCheckoutFailed = "Gurgurtaan hin milkoofne"
    override val msgSaleRefunded = "Gurgurtaan deebi'ee kuusaan haaromeera"
    override val msgRefundFailed = "Deebisuun hin milkoofne"
    override val msgSavedProduct = "Meeshaan olkaa'ameera"
    override val msgStockUpdated = "Kuusaan haaromfameera"
    override val msgStockAdjustFailed = "Kuusaa sirreessuun hin milkoofne"
    override val msgStockReconciled = "Kuusaa fi bu'aan mirkanaa'eera"
    override val msgReconcileFailed = "Mirkaneessuun hin milkoofne"
    override val msgSupplierSaved = "Dhiyeessaan olkaa'ameera"
    override val msgPoCreated = "Ajajni bittaa uumameera"
    override val msgStockReceived = "Meeshaan fudhatamee kuusaan haaromeera"
    override val msgSupplierPaymentRecorded = "Kaffaltiin dhiyeessaa galmaa'eera"
    override val msgCustomerSaved = "Maamilli olkaa'ameera"
    override val msgRepaymentRecorded = "Kaffaltiin liqii galmaa'eera"
    override val msgExpenseRecorded = "Baasiin galmaa'eera"
    override val msgSampleCatalogLoaded = "Meeshaaleen fakkeenyaa fe'amaniiru"
    override val msgBackupCreated = "Kuusaan iccitii uumameera"
    override val msgBackupExported = "Kuusaan gara faayilaatti ergameera"
    override val msgBackupFailed = "Kuusaan hin milkoofne"
    override val msgExportFailed = "Erguun hin milkoofne"
    override val msgPrintFailed = "Maxxansuun hin milkoofne"
    override val msgDecryptFailed = "Banuun hin milkoofne"
    override val msgRestoreVerified = "Deebisuun sirnaan mirkanaa'eera"
    override val msgRestoreMismatch = "Mirkaneessi deebisuu wal hin simne"
    override val msgRestoreFailed = "Deebisuun hin milkoofne"
    override val msgCopiedDeviceId = "Eenyummaan meeshaa garagalfameera"
    override val msgSupportSubmitted = "Gaaffiin deeggarsaa ergameera"
    override val msgSavedOfflinePending = "Offline irratti olkaa'ameera; walsimsiisuuf eegaa jira"
    override val msgShareViaAppHint = "Offline irratti olkaa'ameera. Erguuf Appiin Qoodi tuqi."
    override val msgSupportSaveFailed = "Gaaffii deeggarsaa olkaa'uun hin milkoofne"
    override val msgReplySyncFailed = "Deebii walsimsiisuun hin milkoofne"
    override val msgShopSetupCompleted = "Qindaa'inni suuqii xumurameera"
    override val msgUserStatusUpdated = "Haalli akkawuntii haaromfameera"
    override val msgTicketUpdated = "Gaaffiin haaromfameera"
    override val msgUnitSaved = "Safartuun olkaa'ameera"
    override val msgShopCategorySaved = "Gosti suuqii olkaa'ameera"
    override val msgContactConfigPublished = "Odeeffannoon quunnamtii maxxanfameera"
    override val msgEnterPortalUrlFirst = "Dura URL poortaalii galchi"
    override val msgSyncedUpdatesPrefix = "Haaromsi deeggarsaa walsimeera"
    override val msgPortalUnreachable = "Poortaalii misoomsaa argachuun hin danda'amne"
    override val msgDevSolutionSaved = "Furmaanni misoomsaa olkaa'ameera"
    override val stockInLabel = "Kuusaa Gale"
    override val stockOutLabel = "Kuusaa Bahe"
    override val referralsCountLabel = "Ergaawwan"
    override val planLabel = "Karoora"
    override val expiresLabel = "Yeroon Darbu"
    override val daysShort = "g"
    override val archiveLabel = "Kuusaa"
    override val adminRoleLabel = "BULCHAA"
    override val userRoleLabel = "FAYYADAMAA"
    override val priorityLow = "Gadi Aanaa"
    override val priorityMedium = "Giddugaleessa"
    override val priorityHigh = "Ol Aanaa"
    override val priorityUrgent = "Ariifachiisaa"
    override val catComplaint = "Komii"
    override val catBug = "Dogoggora"
    override val catCalcError = "Dogoggora Herregaa"
    override val catAssistance = "Gargaarsa"
    override val catFeatureRequest = "Gaaffii Haaraa"
    override val catLicense = "Hayyama"
    override val catBackup = "Kuusaa Iccitii"
    override val catOther = "Kan Biraa"
    override val ticketStatusSubmitted = "Ergameera"
    override val ticketStatusUnderReview = "Ilaalamaa Jira"
    override val ticketStatusAwaitingReply = "Deebii Eegaa Jira"
    override val ticketStatusResolved = "Furmaata Argateera"
    override val ticketStatusClosed = "Cufameera"
    override val poStatusOrdered = "Ajajameera"
    override val poStatusReceived = "Fudhatameera"
    override val saleStatusCompleted = "Xumurameera"
    override val saleStatusRefunded = "Deebi'eera"
    override val telegramUrlLabel = "Teessoo Telegram"
    override val facebookUrlLabel = "Teessoo Facebook"
    override val tiktokUrlLabel = "Teessoo TikTok"
    override val xTwitterUrlLabel = "Teessoo X (Twitter)"
    override val instagramUrlLabel = "Teessoo Instagram"
    override val youtubeUrlLabel = "Teessoo YouTube"
    override val informalPortionLabel = "qooda hin safaramne"
    override val msgAutoTranslationUnavailable = "Hiikni ofumaa hin argamne. Maqaa harkaan galchi ykn irra deebi'i yaali."
    override val msgActivationRequestFailed = "Gaaffiin kakaasuu hin milkoofne"
    override val msgRenewalRequestFailed = "Gaaffiin haaromsuu hin milkoofne"
    override val reasonSale = "Gurgurtaa"
    override val driveBackupTitle = "Kuusaa Ofumaa Google Drive"
    override val driveBackupFreeTag = "Bilisaa • Akkawuntii Google Keessanitti"
    override val driveProtectedTitle = "Suuqii Keessan Eegamaadha"
    override val driveNotConnectedTitle = "Kuusaan Ofumaa Cufaadha"
    override val driveNeedsPermissionTitle = "Hayyamni Barbaachisa"
    override val driveBackingUpLabel = "Kuusaa olkaa'aa jira..."
    override val driveWaitingNetworkLabel = "Intarneetii eegaa jira — yeroo argamu ofumaan olkaa'ama"
    override val driveBackupBenefitDesc = "Gurgurtaa, kuusaa fi maamiltoota keessan iccitiidhaan gara Google Drive keessanitti ofumaan olkaa'a. Bilbilli yoo badellee hunda deebisuu dandeessu."
    override val driveLastSavedPrefix = "Yeroo dhumaa kan olkaa'ame"
    override val driveRecordsWord = "galmeewwan"
    override val driveTurnOnButton = "Kuusaa Ofumaa Bani"
    override val driveBackUpNowButton = "Amma Olkaa'i"
    override val driveTurnOffButton = "Cufi"
    override val driveReconnectButton = "Google Drive Irra Deebi'i Walqunnamsiisi"
    override val driveRestoreFromCloudButton = "Google Drive Irraa Deebisi"
    override val driveSetPasswordTitle = "Jecha Iccitii Kuusaa Uumi"
    override val driveSetPasswordHint = "Yoo xiqqaate arfii 6 fayyadami. Jecha iccitii kana yaadadhu — bilbila haaraa irratti suuqii kee deebisuuf si barbaachisa."
    override val driveConfirmPasswordLabel = "Jecha Iccitii Mirkaneessi"
    override val drivePasswordsMismatchError = "Jechi iccitii wal hin simne"
    override val drivePasswordMinLengthError = "Yoo xiqqaate arfii 6 galchi"
    override val driveSaveAndBackUpButton = "Olkaa'i & Amma Kuusi"
    override val driveCheckingBackupsLabel = "Google Drive sakatta'aa jira..."
    override val driveNoBackupsFoundLabel = "Akkawuntii Google Drive kana keessatti kuusaan Fen Shop hin argamne."
    override val driveFoundBackupTitle = "Kuusaan Suuqii Argameera!"
    override val driveFoundBackupSubtitle = "Kuusaan suuqii keetii Google Drive keessatti argameera. Meeshaalee, gurgurtaa fi galmee liqii amma deebisuu barbaaddaa?"
    override val driveUnlockAndRestoreButton = "Bani & Deebisi"
    override val driveEnterBackupPasswordHint = "Jecha iccitii kuusaa duraan uumte galchi"
    override val driveRestoreExistingShopButton = "Duraan Fen Shop fayyadamtee turtee? Google Drive irraa deebisi"
    override val driveDashboardProtectTitle = "Deetaa suuqii keetii bilisaan eegi"
    override val driveDashboardProtectSubtitle = "Bilbilli yoo bade gurgurtaa fi kuusaan akka hin badneef Kuusaa Ofumaa Google Drive bani."
    override val driveBackupSuccessMsg = "Kuusaan Google Drive olkaa'ameera"
    override val driveBackupDisabledMsg = "Kuusaan ofumaa Google Drive cufameera"
    override val driveDownloadFailedMsg = "Kuusaa Google Drive irraa buusuun hin danda'amne"
    override val manualBackupSectionTitle = "Kuusaa Faayilaa Harkaan (.msbak)"
    override val cloudSyncPendingLabel = "Walsimsiisni piroofaayilii eegaa jira"
    override val cloudSyncRetryButton = "Irra Deebi'i Walsimsiisi"
    override val cloudSyncSuccessMsg = "Piroofaayiliin suuqii gara kilaawudiitti walsimeera"
}

fun AppStrings.localizePaymentMethod(code: String): String = when (code.trim().uppercase()) {
    "CASH" -> methodCash
    "TELEBIRR" -> methodTelebirr
    "BANK_TRANSFER", "BANK" -> methodBank
    "CARD" -> methodCard
    "CREDIT" -> methodCredit
    "MIXED" -> methodMixed
    "CREDIT_REPAYMENT" -> recordRepayment
    "SUPPLIER_PAYMENT" -> supplierPaymentLabel
    "REFUND" -> refundSale
    else -> code
}

fun AppStrings.localizeExpenseCategory(code: String): String = when (code.trim().lowercase()) {
    "rent" -> expenseRent
    "utilities" -> expenseUtilities
    "transport" -> expenseTransport
    "wages" -> expenseWages
    "supplies" -> expenseSupplies
    "other" -> expenseOther
    else -> code
}

fun AppStrings.localizeStockReason(code: String): String = when (code.trim().uppercase()) {
    "SALE" -> reasonSale
    "REFUND" -> refundSale
    "PURCHASE_RECEIVE" -> receiveOrder
    "FLEXIBLE_RECONCILIATION" -> reconcileActionLabel
    "COUNT_CORRECTION" -> reasonCountCorrection
    "DAMAGED" -> reasonDamaged
    "EXPIRED" -> reasonExpired
    "RESTOCK" -> reasonRestock
    "OTHER" -> reasonOther
    "ADJUSTMENT_ADD", "ADJUSTMENT_REMOVE" -> adjustStock
    "OPENING" -> reasonRestock
    else -> code
}
