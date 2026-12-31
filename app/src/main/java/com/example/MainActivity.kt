package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.BusinessSwitchBanner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.category.LocalCategoryProfile
import com.example.core.category.LocalEnabledModules
import com.example.core.firebase.GoogleAuthHelper
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.core.security.AccountType
import com.example.core.security.AppPermission
import com.example.core.security.BiometricAvailability
import com.example.core.security.BiometricPolicy
import com.example.core.security.BiometricPromptOutcome
import com.example.core.security.BiometricStrings
import com.example.core.security.DriveBackupSyncStatus
import com.example.core.security.LocalPermissionSession
import com.example.core.security.UserRole
import com.example.core.security.configureAppCheck
import com.example.core.update.AppUpdateNotifier
import com.example.ui.MiniShopViewModel
import com.example.ui.components.BiometricEnrollmentDialog
import com.example.ui.components.CalculatorDialog
import com.example.ui.components.DriveRestoreDialog
import com.example.ui.components.EnableDriveBackupPasswordDialog
import com.example.ui.components.FreshInstallDriveBackupDialog
import com.example.ui.components.OwnerUnlockDialog
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.RestoreConfirmationDialog
import com.example.ui.navigation.AppRoute
import com.example.ui.navigation.requiresOwnerRole
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AppPrivacyLockScreen
import com.example.ui.screens.BiometricSettingsScreen
import com.example.ui.screens.ContactUsScreen
import com.example.ui.screens.CustomersCreditScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeactivatedAccountScreen
import com.example.ui.screens.EmployeeRolesManagementScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.GoogleSignInScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ManageHubScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsBackupSecurityScreen
import com.example.ui.screens.ShopOnboardingScreen
import com.example.ui.screens.SuppliersPurchasesScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.SyncStatusScreen
import com.example.ui.screens.OrganizationHubScreen
import com.example.ui.screens.OperationsHubScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.modules.BusinessModulesSettingsScreen
import com.example.ui.screens.modules.ElectronicsHubScreen
import com.example.ui.screens.modules.PharmacyHubScreen
import com.example.ui.screens.modules.RestaurantHubScreen
import com.example.ui.screens.modules.ShiftsPromosHubScreen
import com.example.ui.screens.modules.VariantsHubScreen
import com.example.ui.theme.MiniShopTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MiniShopApp()
        }
    }
}

@Composable
fun MiniShopApp(vm: MiniShopViewModel = viewModel()) {
    val language by vm.language.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val strings = remember(language) { stringsFor(language) }

    val isAppUnlockedForSession by vm.isAppUnlockedForSession.collectAsStateWithLifecycle()
    val firebaseUser by vm.firebaseUser.collectAsStateWithLifecycle()
    val accountBootstrapState by vm.accountBootstrapState.collectAsStateWithLifecycle()
    val isSigningIn by vm.isSigningIn.collectAsStateWithLifecycle()
    val signInError by vm.signInError.collectAsStateWithLifecycle()
    val measurementUnits by vm.measurementUnits.collectAsStateWithLifecycle()
    val shopTypes by vm.shopTypes.collectAsStateWithLifecycle()
    val activeAgents by vm.activeAgents.collectAsStateWithLifecycle()
    val unreadSupportCount by vm.unreadSupportCount.collectAsStateWithLifecycle()
    val contactConfig by vm.contactConfig.collectAsStateWithLifecycle()
    val shopSettings by vm.shopSettings.collectAsStateWithLifecycle()
    val activeCategoryProfile by vm.activeCategoryProfile.collectAsStateWithLifecycle()
    val enabledModules by vm.enabledModules.collectAsStateWithLifecycle()
    val currentRole by vm.currentRole.collectAsStateWithLifecycle()
    val permissionSession by vm.permissionSession.collectAsStateWithLifecycle()
    val isOwnerPasswordSet by vm.isOwnerPasswordSet.collectAsStateWithLifecycle()
    val ownerCredentialType by vm.ownerCredentialType.collectAsStateWithLifecycle()
    val lastReceipt by vm.lastReceipt.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()
    val driveBackupStatus by vm.driveBackupStatus.collectAsStateWithLifecycle()
    val isDriveBusy by vm.isDriveBusy.collectAsStateWithLifecycle()
    val driveBackupsList by vm.driveBackupsList.collectAsStateWithLifecycle()
    val showDriveSetupPasswordDialog by vm.showDriveSetupPasswordDialog.collectAsStateWithLifecycle()
    val showDriveRestoreDialog by vm.showDriveRestoreDialog.collectAsStateWithLifecycle()
    val driveRestoreError by vm.driveRestoreError.collectAsStateWithLifecycle()
    val freshInstallPromptBackup by vm.freshInstallDrivePromptBackup.collectAsStateWithLifecycle()
    val pendingDriveConsentIntent by vm.pendingDriveConsentIntent.collectAsStateWithLifecycle()
    val pendingRestoreGlobal by vm.pendingRestoreInspection.collectAsStateWithLifecycle()
    val appUpdateState by vm.appUpdateState.collectAsStateWithLifecycle()
    val biometricState by vm.biometricState.collectAsStateWithLifecycle()
    val biometricStatusMessage by vm.biometricStatusMessage.collectAsStateWithLifecycle()
    val showBiometricEnrollPrompt by vm.showBiometricEnrollPrompt.collectAsStateWithLifecycle()
    val isAppLaunchLockEnabled by vm.isAppLaunchLockEnabled.collectAsStateWithLifecycle()
    val bioStrings = remember(language) { BiometricStrings.get(language) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val firebaseReady = remember(context) { GoogleAuthHelper.isFirebaseReady(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        vm.handleDriveConsentActivityResult(result.resultCode, result.data)
    }

    LaunchedEffect(pendingDriveConsentIntent) {
        val intentSender = pendingDriveConsentIntent ?: return@LaunchedEffect
        runCatching {
            driveConsentLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
        }.onFailure {
            vm.handleDriveConsentActivityResult(Activity.RESULT_CANCELED, null)
        }
    }

    var resumeRoute by remember { mutableStateOf<AppRoute>(AppRoute.Dashboard) }
    var pendingProtectedRoute by remember { mutableStateOf<AppRoute?>(null) }
    var showOwnerUnlockDialog by remember { mutableStateOf(false) }
    var showCalculatorDialog by remember { mutableStateOf(false) }

    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }

    fun toggleQuickTheme() {
        vm.setThemeMode(if (useDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK)
    }

    fun openDeviceBiometricSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
        }
    }

    fun triggerBiometricUnlock() {
        val host = context as? FragmentActivity ?: return
        val uid = biometricState.accountUid
        val label = biometricState.accountEmail.ifBlank { shopSettings.shopName.ifBlank { strings.appName } }
        val negativeText = if (isOwnerPasswordSet) bioStrings.usePinFallback else bioStrings.cancelButton
        vm.biometricManager.authenticateForUnlock(
            activity = host,
            uid = uid,
            title = bioStrings.promptUnlockTitle,
            subtitle = "${bioStrings.promptUnlockSubtitlePrefix} $label",
            negativeButtonText = negativeText,
            onResult = vm::handleBiometricUnlockOutcome
        )
    }

    fun triggerBiometricEnrollment() {
        val host = context as? FragmentActivity ?: return
        vm.refreshBiometricState(offerEnrollmentAfterLogin = false)
        val latestBio = vm.biometricState.value
        val uid = latestBio.accountUid
        if (uid.isBlank()) {
            vm.showStatus("Sign in to enable biometric unlock.")
            return
        }
        val allowWeak = latestBio.config.allowWeakFallback ||
            latestBio.availability == BiometricAvailability.READY_WEAK_ONLY
        if (latestBio.availability == BiometricAvailability.READY_WEAK_ONLY &&
            !latestBio.config.allowWeakFallback &&
            !showBiometricEnrollPrompt
        ) {
            vm.showStatus(bioStrings.weakOnlyOptInRequired)
            return
        }
        vm.biometricManager.authenticateForEnrollment(
            activity = host,
            uid = uid,
            title = bioStrings.promptEnrollTitle,
            subtitle = bioStrings.promptEnrollSubtitle,
            negativeButtonText = bioStrings.cancelButton,
            allowWeakFallback = allowWeak
        ) { outcome, strength ->
            if (outcome is BiometricPromptOutcome.Success) {
                vm.completeBiometricEnrollment(strength)
            } else {
                vm.handleBiometricEnrollmentError(outcome)
            }
        }
    }

    fun handleToggleBiometricEnabled(enabled: Boolean) {
        if (enabled) {
            triggerBiometricEnrollment()
        } else {
            vm.disableBiometricForCurrentAccount()
        }
    }

    fun triggerBiometricForOwnerUnlock(onSuccess: () -> Unit) {
        val host = context as? FragmentActivity ?: return
        val uid = biometricState.accountUid
        vm.biometricManager.authenticateForUnlock(
            activity = host,
            uid = uid,
            title = bioStrings.promptSensitiveTitle,
            subtitle = bioStrings.promptSensitiveSubtitle,
            negativeButtonText = bioStrings.usePinFallback
        ) { outcome ->
            when (outcome) {
                BiometricPromptOutcome.Success -> {
                    vm.unlockOwnerViaBiometric()
                    onSuccess()
                }
                BiometricPromptOutcome.KeyInvalidated -> {
                    vm.handleBiometricEnrollmentError(outcome)
                }
                is BiometricPromptOutcome.Error -> {
                    vm.showStatus(if (outcome.isLockout) bioStrings.lockoutMessage else outcome.message)
                }
                else -> Unit
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val isConfigChange = (context as? Activity)?.isChangingConfigurations == true
                    if (!isConfigChange) {
                        showOwnerUnlockDialog = false
                        vm.lockOnAppBackground()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    vm.onAppForegrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            appUpdateState.availableRelease?.let { AppUpdateNotifier.notifyIfNewer(context, it) }
        }
    }

    LaunchedEffect(Unit) {
        vm.attemptSilentSignIn(context)
        vm.checkForAppUpdates(isManual = false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            AppUpdateNotifier.shouldRequestPermissionOnce(context)
        ) {
            AppUpdateNotifier.markPermissionPrompted(context)
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatusMessage()
        }
    }

    val isCloudEmployee = permissionSession.accountType == AccountType.EMPLOYEE && permissionSession.roleId != "local_cashier"

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalCategoryProfile provides activeCategoryProfile,
        LocalEnabledModules provides enabledModules,
        LocalPermissionSession provides permissionSession
    ) {
        MiniShopTheme(darkTheme = useDarkTheme, language = language) {
            if (firebaseReady && firebaseUser == null) {
                GoogleSignInScreen(
                    currentLanguage = language,
                    themeMode = themeMode,
                    isSigningIn = isSigningIn,
                    errorMessage = signInError,
                    onSelectLanguage = vm::setLanguage,
                    onToggleTheme = ::toggleQuickTheme,
                    onSignInClick = { vm.signInWithGoogle(context) }
                )
            } else if (!isAppUnlockedForSession) {
                val bioUnlockReady = biometricState.isActiveForUnlock && biometricState.config.requireOnReopen
                val roleLabel = if (isCloudEmployee) {
                    permissionSession.roleName
                } else if (isOwnerPasswordSet) {
                    strings.roleOwner
                } else ""
                AppPrivacyLockScreen(
                    shopName = shopSettings.shopName,
                    credentialType = ownerCredentialType,
                    currentLanguage = language,
                    themeMode = themeMode,
                    onSelectLanguage = vm::setLanguage,
                    onToggleTheme = ::toggleQuickTheme,
                    onVerify = vm::unlockAppLaunch,
                    accountEmail = firebaseUser?.email.orEmpty().ifBlank { biometricState.accountEmail },
                    accountRoleLabel = roleLabel,
                    biometricAvailable = bioUnlockReady,
                    autoPromptBiometric = bioUnlockReady,
                    hasPasswordFallback = isOwnerPasswordSet && isAppLaunchLockEnabled,
                    biometricStatusMessage = biometricStatusMessage,
                    onTriggerBiometric = ::triggerBiometricUnlock,
                    onSwitchAccount = if (firebaseReady) ({ vm.signOutAndSwitchAccount(context) }) else null
                )
            } else if (accountBootstrapState?.isRestricted == true || !permissionSession.isActive) {
                DeactivatedAccountScreen(
                    email = firebaseUser?.email.orEmpty(),
                    accountStatus = if (!permissionSession.isActive) permissionSession.status.name else accountBootstrapState?.accountStatus.orEmpty(),
                    statusReason = accountBootstrapState?.statusReason?.ifBlank { null }
                        ?: "Your employee account is currently ${permissionSession.status.name.lowercase()}. Please contact your business owner.",
                    onSignOut = { vm.signOut(context) }
                )
            } else if (
                firebaseReady &&
                accountBootstrapState == null &&
                !isCloudEmployee &&
                !(shopSettings.onboardingCompleted &&
                    shopSettings.ownerEmail.equals(firebaseUser?.email, ignoreCase = true))
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Opening your account…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (
                !isCloudEmployee && if (firebaseReady) {
                    val sameOwnerLocalDone = shopSettings.onboardingCompleted &&
                        shopSettings.ownerEmail.equals(firebaseUser?.email, ignoreCase = true)
                    !(accountBootstrapState?.onboardingCompleted ?: false) && !sameOwnerLocalDone
                } else {
                    !shopSettings.onboardingCompleted
                }
            ) {
                ShopOnboardingScreen(
                    email = firebaseUser?.email.orEmpty(),
                    initialShopName = shopSettings.shopName,
                    initialOwnerName = shopSettings.ownerName,
                    initialShopType = shopSettings.shopType,
                    initialCity = shopSettings.city,
                    initialPhone = shopSettings.phone,
                    shopTypes = shopTypes,
                    activeAgents = activeAgents,
                    currentLanguage = language,
                    onCompleteSetup = vm::completeShopOnboarding,
                    onSignOut = { vm.signOut(context) },
                    onRestoreFromGoogleDrive = vm::openDriveRestoreFlow
                )
            } else {
            key(firebaseUser?.uid ?: "local") {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = backStackEntry?.destination

            LaunchedEffect(firebaseUser?.uid) {
                resumeRoute = AppRoute.Dashboard
            }

            LaunchedEffect(Unit) {
                val safeResume = if (isCloudEmployee && (resumeRoute == AppRoute.SecurityBackup || resumeRoute == AppRoute.AdminConsole)) {
                    AppRoute.Dashboard
                } else {
                    resumeRoute
                }
                if (safeResume != AppRoute.Dashboard) {
                    navController.navigate(safeResume) { launchSingleTop = true }
                }
            }

            LaunchedEffect(currentDestination) {
                currentDestination?.let { dest ->
                    resumeRoute = when {
                        dest.hasRoute<AppRoute.Pos>() -> AppRoute.Pos
                        dest.hasRoute<AppRoute.Inventory>() -> AppRoute.Inventory
                        dest.hasRoute<AppRoute.ManageHub>() -> AppRoute.ManageHub
                        dest.hasRoute<AppRoute.Suppliers>() -> AppRoute.Suppliers
                        dest.hasRoute<AppRoute.Customers>() -> AppRoute.Customers
                        dest.hasRoute<AppRoute.Expenses>() -> AppRoute.Expenses
                        dest.hasRoute<AppRoute.Reports>() -> AppRoute.Reports
                        dest.hasRoute<AppRoute.SecurityBackup>() -> AppRoute.SecurityBackup
                        dest.hasRoute<AppRoute.DeveloperSupport>() -> AppRoute.DeveloperSupport
                        dest.hasRoute<AppRoute.ContactUs>() -> AppRoute.ContactUs
                        dest.hasRoute<AppRoute.AdminConsole>() -> AppRoute.AdminConsole
                        dest.hasRoute<AppRoute.PharmacyHub>() -> AppRoute.PharmacyHub
                        dest.hasRoute<AppRoute.ElectronicsHub>() -> AppRoute.ElectronicsHub
                        dest.hasRoute<AppRoute.VariantsHub>() -> AppRoute.VariantsHub
                        dest.hasRoute<AppRoute.RestaurantHub>() -> AppRoute.RestaurantHub
                        dest.hasRoute<AppRoute.ShiftsPromosHub>() -> AppRoute.ShiftsPromosHub
                        dest.hasRoute<AppRoute.BusinessModulesSettings>() -> AppRoute.BusinessModulesSettings
                        dest.hasRoute<AppRoute.EmployeesRoles>() -> AppRoute.EmployeesRoles
                        dest.hasRoute<AppRoute.BiometricSettings>() -> AppRoute.BiometricSettings
                        dest.hasRoute<AppRoute.SyncStatus>() -> AppRoute.SyncStatus
                        dest.hasRoute<AppRoute.OrganizationHub>() -> AppRoute.OrganizationHub
                        dest.hasRoute<AppRoute.Subscription>() -> AppRoute.Subscription
                        dest.hasRoute<AppRoute.OperationsHub>() -> AppRoute.OperationsHub
                        else -> AppRoute.Dashboard
                    }
                }
            }

            fun navigateWithRbac(route: AppRoute) {
                if (isCloudEmployee) {
                    val requiredPerm = when (route) {
                        AppRoute.Suppliers -> AppPermission.INVENTORY_RECEIVE_PURCHASE
                        AppRoute.Customers -> AppPermission.CUSTOMERS_VIEW
                        AppRoute.Expenses -> AppPermission.FINANCIAL_VIEW_EXPENSES
                        AppRoute.EmployeesRoles -> AppPermission.EMPLOYEES_VIEW
                        AppRoute.BusinessModulesSettings -> AppPermission.SETTINGS_BUSINESS
                        AppRoute.OrganizationHub -> AppPermission.SETTINGS_BUSINESS
                        AppRoute.SecurityBackup -> null // Employee-scoped Settings & Security allowed
                        AppRoute.Reports -> null // Checked with hasAny below
                        else -> null
                    }
                    val allowed = when (route) {
                        AppRoute.SecurityBackup -> true
                        AppRoute.AdminConsole -> false
                        AppRoute.Reports -> permissionSession.hasAny(
                            AppPermission.REPORTS_SALES,
                            AppPermission.REPORTS_INVENTORY,
                            AppPermission.REPORTS_FINANCIAL
                        )
                        else -> requiredPerm == null || permissionSession.has(requiredPerm)
                    }
                    if (!allowed) {
                        vm.showStatus("Access denied for your current role (${permissionSession.roleName}).")
                        return
                    }
                    navController.navigate(route) { launchSingleTop = true }
                    return
                }
                val needsOwner = (route.requiresOwnerRole() || route == AppRoute.EmployeesRoles) &&
                    isOwnerPasswordSet &&
                    currentRole != UserRole.OWNER
                if (needsOwner) {
                    pendingProtectedRoute = route
                    showOwnerUnlockDialog = true
                } else {
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                }
            }

            val topLevelItems = remember(strings, activeCategoryProfile, language) {
                listOf(
                    Triple(AppRoute.Dashboard, strings.navDashboard, Icons.Default.Dashboard),
                    Triple(AppRoute.Pos, activeCategoryProfile.terms.posTabShort.resolve(language), Icons.Default.PointOfSale),
                    Triple(AppRoute.Inventory, activeCategoryProfile.terms.stockTabShort.resolve(language), Icons.Default.Inventory2),
                    Triple(AppRoute.ManageHub, strings.navMore, Icons.Default.Apps)
                )
            }
            val showTopLevelNav = currentDestination?.let { dest ->
                dest.hasRoute<AppRoute.Dashboard>() ||
                    dest.hasRoute<AppRoute.Pos>() ||
                    dest.hasRoute<AppRoute.Inventory>() ||
                    dest.hasRoute<AppRoute.ManageHub>()
            } ?: true

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 700.dp

                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (showTopLevelNav && !useRail) {
                            NavigationBar {
                                topLevelItems.forEach { (route, label, icon) ->
                                    val selected = when (route) {
                                        AppRoute.Dashboard -> currentDestination?.hasRoute<AppRoute.Dashboard>() == true
                                        AppRoute.Pos -> currentDestination?.hasRoute<AppRoute.Pos>() == true
                                        AppRoute.Inventory -> currentDestination?.hasRoute<AppRoute.Inventory>() == true
                                        AppRoute.ManageHub -> currentDestination?.hasRoute<AppRoute.ManageHub>() == true
                                        else -> false
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = {
                                            Text(
                                                text = label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_${route::class.simpleName}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (showTopLevelNav && useRail) {
                            NavigationRail {
                                topLevelItems.forEach { (route, label, icon) ->
                                    val selected = when (route) {
                                        AppRoute.Dashboard -> currentDestination?.hasRoute<AppRoute.Dashboard>() == true
                                        AppRoute.Pos -> currentDestination?.hasRoute<AppRoute.Pos>() == true
                                        AppRoute.Inventory -> currentDestination?.hasRoute<AppRoute.Inventory>() == true
                                        AppRoute.ManageHub -> currentDestination?.hasRoute<AppRoute.ManageHub>() == true
                                        else -> false
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = {
                                            Text(
                                                text = label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = AppRoute.Dashboard
                            ) {
                                composable<AppRoute.Dashboard> {
                                    val activeProductCount by vm.activeProductCount.collectAsStateWithLifecycle()
                                    val todaySnapshot by vm.todaySnapshot.collectAsStateWithLifecycle()
                                    val recentSales by vm.recentSales.collectAsStateWithLifecycle()
                                    val moduleCounters by vm.moduleCounters.collectAsStateWithLifecycle()
                                    val dashBusinesses by vm.businesses.collectAsStateWithLifecycle()
                                    val dashBranches by vm.branches.collectAsStateWithLifecycle()
                                    val dashActiveBid by vm.activeBusinessId.collectAsStateWithLifecycle()
                                    val dashActiveBranch by vm.activeBranchKey.collectAsStateWithLifecycle()
                                    val dashPendingBorrows by vm.pendingBorrowCount.collectAsStateWithLifecycle()
                                    val dashScopedSubs by vm.scopedSubscriptions.collectAsStateWithLifecycle()
                                    val dashUnpaidScope = if (dashScopedSubs.isNotEmpty() || dashBusinesses.size > 1 || dashBranches.size > 1) {
                                        vm.unpaidActiveScopeLabel()
                                    } else null
                                    LaunchedEffect(Unit) { vm.ensureAndRefreshOrganization() }
                                    DashboardScreen(
                                        settings = shopSettings,
                                        activeProductCount = activeProductCount,
                                        todaySnapshot = todaySnapshot,
                                        recentSales = recentSales,
                                        currentRole = currentRole,
                                        currentLanguage = language,
                                        themeMode = themeMode,
                                        onSelectLanguage = vm::setLanguage,
                                        onToggleTheme = ::toggleQuickTheme,
                                        onOpenCalculator = { showCalculatorDialog = true },
                                        onRoleChipClick = {
                                            if (isCloudEmployee) {
                                                vm.showStatus("Signed in as ${permissionSession.roleName}.")
                                            } else if (currentRole == UserRole.OWNER && isOwnerPasswordSet) {
                                                vm.switchToCashier()
                                            } else if (isOwnerPasswordSet) {
                                                showOwnerUnlockDialog = true
                                            } else {
                                                navigateWithRbac(AppRoute.SecurityBackup)
                                            }
                                        },
                                        onNavigate = ::navigateWithRbac,
                                        onLoadSampleData = vm::loadSampleShopData,
                                        onOpenReceipt = vm::openReceipt,
                                        driveBackupStatus = driveBackupStatus,
                                        canManageDriveBackup = !isCloudEmployee && (!isOwnerPasswordSet || currentRole == UserRole.OWNER),
                                        onDriveBackupBannerClick = {
                                            if (driveBackupStatus.enabled &&
                                                driveBackupStatus.syncStatus == DriveBackupSyncStatus.NEEDS_PERMISSION
                                            ) {
                                                vm.backUpToGoogleDriveNow()
                                            } else {
                                                vm.requestEnableDriveAutoBackup()
                                            }
                                        },
                                        appUpdateState = appUpdateState,
                                        onUpdateNowClick = vm::startAppUpdate,
                                        onDismissUpdateBanner = vm::dismissAppUpdateBanner,
                                        moduleCounters = moduleCounters,
                                        enabledModules = enabledModules,
                                        subscription = vm.userSubscription.collectAsStateWithLifecycle().value,
                                        unreadSubNotifications = vm.subscriptionNotifications.collectAsStateWithLifecycle().value.count { !it.read },
                                        businesses = dashBusinesses,
                                        branches = dashBranches,
                                        activeBusinessId = dashActiveBid,
                                        activeBranchKey = dashActiveBranch,
                                        pendingBorrowCount = dashPendingBorrows,
                                        unpaidScopeLabel = dashUnpaidScope,
                                        scopedSubscriptions = dashScopedSubs,
                                        availablePaidSlotsCount = remember(dashScopedSubs, dashBusinesses) { vm.availablePaidBusinessScopes().size },
                                        onAddBusinessRequest = {
                                            vm.requestNewBusinessSubscription("")
                                            navController.navigate(AppRoute.Subscription) { launchSingleTop = true }
                                        },
                                        onSwitchBusiness = vm::switchActiveBusiness,
                                        onSwitchBranch = vm::switchActiveBranch
                                    )
                                }

                                composable<AppRoute.Pos> {
                                    val activeProducts by vm.activeProducts.collectAsStateWithLifecycle()
                                    val categories by vm.categories.collectAsStateWithLifecycle()
                                    val customers by vm.customers.collectAsStateWithLifecycle()
                                    val cart by vm.cart.collectAsStateWithLifecycle()
                                    val canUseFlexible = if (isCloudEmployee) {
                                        permissionSession.has(AppPermission.SALES_APPLY_DISCOUNT)
                                    } else {
                                        !isOwnerPasswordSet ||
                                            currentRole == UserRole.OWNER ||
                                            shopSettings.allowCashierFlexibleSelling
                                    }
                                    PosScreen(
                                        settings = shopSettings,
                                        currentRole = currentRole,
                                        currentLanguage = language,
                                        products = activeProducts,
                                        categories = categories,
                                        customers = customers,
                                        cart = cart,
                                        measurementUnits = measurementUnits,
                                        canUseFlexibleSelling = canUseFlexible,
                                        onRequestOwnerUnlock = { showOwnerUnlockDialog = true },
                                        onAddProduct = vm::addToCart,
                                        onUpdateCartQty = vm::updateCartQty,
                                        onToggleFlexible = vm::toggleLineFlexibleMode,
                                        onUpdateFlexibleLine = vm::updateFlexibleLine,
                                        onAddFlexibleLine = vm::addFlexibleLineToCart,
                                        onRemoveCartLine = vm::removeCartLine,
                                        onClearCart = vm::clearCart,
                                        onScanBarcode = { code -> vm.scanAndAddToCart(code) },
                                        onCheckout = { discount, method, paid, custId, notes, dueMs, legs ->
                                            vm.checkout(discount, method, paid, custId, notes, dueMs, legs) {}
                                        }
                                    )
                                }

                                composable<AppRoute.Inventory> {
                                    val allProducts by vm.allProducts.collectAsStateWithLifecycle()
                                    val categories by vm.categories.collectAsStateWithLifecycle()
                                    val stockMovements by vm.stockMovements.collectAsStateWithLifecycle()
                                    val translationState by vm.translationState.collectAsStateWithLifecycle()
                                    InventoryScreen(
                                        settings = shopSettings,
                                        currentLanguage = language,
                                        products = allProducts,
                                        categories = categories,
                                        movements = stockMovements,
                                        currentRole = currentRole,
                                        translationState = translationState,
                                        measurementUnits = measurementUnits,
                                        onAutoTranslate = vm::autoTranslateProductName,
                                        onResetTranslationState = vm::resetTranslationState,
                                        onSaveProduct = vm::saveProduct,
                                        onToggleActive = vm::toggleProductActive,
                                        onDeleteProduct = vm::deleteProduct,
                                        onSaveCategory = vm::saveCategory,
                                        onAdjustStock = vm::adjustStock,
                                        onAdjustStockMilli = vm::adjustStockMilli
                                    )
                                }

                                composable<AppRoute.ManageHub> {
                                    val businesses by vm.businesses.collectAsStateWithLifecycle()
                                    val branches by vm.branches.collectAsStateWithLifecycle()
                                    val allowMultiBusiness = shopSettings.hasMultipleBusinesses || businesses.size > 1
                                    val allowMultiBranch = shopSettings.hasMultipleBranches || branches.size > 1
                                    ManageHubScreen(
                                        currentRole = currentRole,
                                        currentLanguage = language,
                                        unreadSupportCount = unreadSupportCount,
                                        isAdmin = accountBootstrapState?.isAdmin == true,
                                        showMultiBusiness = allowMultiBusiness,
                                        showMultiBranch = allowMultiBranch,
                                        onNavigate = ::navigateWithRbac,
                                        onOpenCalculator = { showCalculatorDialog = true },
                                        onSignOut = { vm.signOut(context) }
                                    )
                                }

                                composable<AppRoute.Suppliers> {
                                    val suppliers by vm.suppliers.collectAsStateWithLifecycle()
                                    val purchaseOrders by vm.purchaseOrders.collectAsStateWithLifecycle()
                                    val activeProducts by vm.activeProducts.collectAsStateWithLifecycle()
                                    SuppliersPurchasesScreen(
                                        currency = shopSettings.currency,
                                        suppliers = suppliers,
                                        purchaseOrders = purchaseOrders,
                                        products = activeProducts,
                                        currentLanguage = language,
                                        measurementUnits = measurementUnits,
                                        onSaveSupplier = vm::saveSupplier,
                                        onCreatePurchaseOrder = vm::createPurchaseOrder,
                                        onReceiveOrder = vm::receivePurchaseOrder,
                                        onPaySupplier = vm::paySupplier,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.Customers> {
                                    val customers by vm.customers.collectAsStateWithLifecycle()
                                    val selectedStatement by vm.selectedStatement.collectAsStateWithLifecycle()
                                    CustomersCreditScreen(
                                        currency = shopSettings.currency,
                                        customers = customers,
                                        selectedStatement = selectedStatement,
                                        onSaveCustomer = vm::saveCustomer,
                                        onRecordRepayment = vm::recordCustomerRepayment,
                                        onViewStatement = vm::loadCustomerStatement,
                                        onShareStatementPdf = { statement ->
                                            vm.shareCustomerStatementPdf(statement, strings.customerStatement)
                                        },
                                        onDismissStatement = vm::dismissCustomerStatement,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.Expenses> {
                                    val expenses by vm.expenses.collectAsStateWithLifecycle()
                                    ExpensesScreen(
                                        currency = shopSettings.currency,
                                        expenses = expenses,
                                        onAddExpense = vm::addExpense,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.Reports> {
                                    val reportPeriod by vm.reportPeriod.collectAsStateWithLifecycle()
                                    val reportCalendarMode by vm.reportCalendarMode.collectAsStateWithLifecycle()
                                    val reportSnapshot by vm.reportSnapshot.collectAsStateWithLifecycle()
                                    val pendingReconciliations by vm.pendingReconciliationItems.collectAsStateWithLifecycle()
                                    val allProducts by vm.allProducts.collectAsStateWithLifecycle()
                                    ReportsScreen(
                                        settings = shopSettings,
                                        period = reportPeriod,
                                        snapshot = reportSnapshot,
                                        currentLanguage = language,
                                        calendarMode = reportCalendarMode,
                                        measurementUnits = measurementUnits,
                                        pendingReconciliations = pendingReconciliations,
                                        products = allProducts,
                                        onSelectCalendarMode = vm::setReportCalendarMode,
                                        onReconcileItem = { itemId, qtyMilli ->
                                            vm.reconcileFlexibleSaleItem(itemId, qtyMilli)
                                        },
                                        onSelectPeriod = vm::selectReportPeriod,
                                        onExportCsv = { snap ->
                                            vm.shareReportCsv(snap, strings.exportCsv)
                                        },
                                        onExportPdf = { snap ->
                                            vm.shareReportPdf(snap, strings.exportPdf)
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.SecurityBackup> {
                                    LaunchedEffect(firebaseUser?.uid) {
                                        vm.refreshBackupsList()
                                        vm.refreshBiometricState(offerEnrollmentAfterLogin = false)
                                    }
                                    val activeCashierName by vm.activeCashierName.collectAsStateWithLifecycle()
                                    val isAppLaunchLockEnabled by vm.isAppLaunchLockEnabled.collectAsStateWithLifecycle()
                                    val shopUsers by vm.shopUsers.collectAsStateWithLifecycle()
                                    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
                                    val localBackups by vm.localBackups.collectAsStateWithLifecycle()
                                    val pendingRestore by vm.pendingRestoreInspection.collectAsStateWithLifecycle()
                                    val licenseState by vm.licenseState.collectAsStateWithLifecycle()
                                    val pendingProfileCloudSync by vm.pendingProfileCloudSync.collectAsStateWithLifecycle()
                                    val cloudSyncError by vm.cloudSyncError.collectAsStateWithLifecycle()
                                    val syncSummary by vm.syncStatusSummary.collectAsStateWithLifecycle()
                                    val isEmployeeOnWork by vm.isEmployeeOnWork.collectAsStateWithLifecycle()
                                    val employeeWorkStartedAtMs by vm.employeeWorkStartedAtMs.collectAsStateWithLifecycle()
                                    SettingsBackupSecurityScreen(
                                        settings = shopSettings,
                                        currentLanguage = language,
                                        themeMode = themeMode,
                                        currentRole = currentRole,
                                        activeCashierName = activeCashierName,
                                        isOwnerPasswordSet = isOwnerPasswordSet,
                                        ownerCredentialType = ownerCredentialType,
                                        isAppLaunchLockEnabled = isAppLaunchLockEnabled,
                                        securityService = vm.securityService,
                                        shopUsers = shopUsers,
                                        shopTypes = shopTypes,
                                        userEmail = firebaseUser?.email.orEmpty(),
                                        pendingProfileCloudSync = pendingProfileCloudSync,
                                        cloudSyncError = cloudSyncError,
                                        onRetryCloudSync = { vm.retryPendingProfileCloudSync() },
                                        auditLogs = auditLogs,
                                        localBackups = localBackups,
                                        pendingRestore = pendingRestore,
                                        licenseState = licenseState,
                                        onSelectLanguage = vm::setLanguage,
                                        onSelectThemeMode = vm::setThemeMode,
                                        onSaveShopSettings = vm::saveShopSettings,
                                        onSaveShopUser = vm::saveShopUser,
                                        onSelectActiveCashier = vm::setActiveCashierName,
                                        onSignOut = { vm.signOut(context) },
                                        onSetOwnerPassword = vm::setOwnerPassword,
                                        onSetOwnerPin = vm::setOwnerPin,
                                        onToggleAppLaunchLock = vm::setAppLaunchLockEnabled,
                                        onSwitchToCashier = { vm.switchToCashier() },
                                        onRequestOwnerUnlock = { showOwnerUnlockDialog = true },
                                        onCreateBackup = { pass -> vm.createEncryptedBackup(pass) },
                                        onExportBackupUri = vm::exportEncryptedBackupToUri,
                                        onShareBackupFile = { file ->
                                            vm.exporter.shareFile(file, "application/octet-stream", strings.shareBackup)
                                        },
                                        onInspectBackupFile = vm::inspectBackupFile,
                                        onInspectBackupUri = vm::inspectBackupUri,
                                        onConfirmRestore = vm::confirmAndRestorePendingBackup,
                                        onCancelRestore = vm::cancelPendingRestore,
                                        onVerifyOfflineToken = vm::verifyOfflineLicenseToken,
                                        onActivateOnline = vm::activateLicenseOnline,
                                        onRenewOnline = vm::renewLicenseOnline,
                                        onClearLicense = vm::clearLicense,
                                        onBack = { navController.popBackStack() },
                                        driveBackupStatus = driveBackupStatus,
                                        isDriveBusy = isDriveBusy,
                                        onRequestEnableDriveAutoBackup = vm::requestEnableDriveAutoBackup,
                                        onBackUpToDriveNow = vm::backUpToGoogleDriveNow,
                                        onDisableDriveAutoBackup = vm::disableDriveAutoBackup,
                                        onOpenDriveRestore = vm::openDriveRestoreFlow,
                                        renderRestoreDialog = false,
                                        appUpdateState = appUpdateState,
                                        onCheckForUpdates = { vm.checkForAppUpdates(isManual = true) },
                                        onStartAppUpdate = vm::startAppUpdate,
                                        biometricState = biometricState,
                                        onToggleBiometricEnabled = ::handleToggleBiometricEnabled,
                                        onToggleBiometricRequireReopen = vm::setBiometricRequireOnReopen,
                                        onSelectBiometricTimeout = vm::setBiometricAutoLockTimeout,
                                        onToggleBiometricSensitiveOps = vm::setBiometricRequireForSensitiveOps,
                                        onToggleBiometricWeakFallback = vm::setBiometricAllowWeakFallback,
                                        onOpenDeviceBiometricSettings = ::openDeviceBiometricSettings,
                                        syncStatusSummary = syncSummary,
                                        onOpenSyncStatus = { navController.navigate(AppRoute.SyncStatus) },
                                        isCloudEmployee = isCloudEmployee,
                                        employeeName = permissionSession.actorName,
                                        employeeRoleName = permissionSession.roleName,
                                        isEmployeeOnWork = isEmployeeOnWork,
                                        employeeWorkStartedAtMs = employeeWorkStartedAtMs,
                                        onToggleEmployeeWorkStatus = vm::toggleEmployeeWorkStatus
                                    )
                                }

                                composable<AppRoute.SyncStatus> {
                                    val syncSummary by vm.syncStatusSummary.collectAsStateWithLifecycle()
                                    val syncOps by vm.syncOperations.collectAsStateWithLifecycle()
                                    val isSyncing by vm.isSyncingQueue.collectAsStateWithLifecycle()
                                    SyncStatusScreen(
                                        summary = syncSummary,
                                        operations = syncOps,
                                        isSyncing = isSyncing,
                                        onSyncNow = vm::syncQueueNow,
                                        onRetryAllFailed = vm::retryAllFailedSync,
                                        onRetryOperation = vm::retrySyncOperation,
                                        onKeepLocalConflict = vm::resolveSyncConflictKeepLocal,
                                        onAcceptServerConflict = vm::resolveSyncConflictAcceptServer,
                                        onClearSynced = vm::clearSyncedQueueHistory,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.OrganizationHub> {
                                    val activeBid by vm.activeBusinessId.collectAsStateWithLifecycle()
                                    val businesses by vm.businesses.collectAsStateWithLifecycle()
                                    val branches by vm.branches.collectAsStateWithLifecycle()
                                    val departments by vm.departments.collectAsStateWithLifecycle()
                                    val allProducts by vm.allProducts.collectAsStateWithLifecycle()
                                    val branchInv by vm.branchInventory.collectAsStateWithLifecycle()
                                    val transfers by vm.stockTransfers.collectAsStateWithLifecycle()
                                    val transferItems by vm.stockTransferItems.collectAsStateWithLifecycle()
                                    val orgSummary by vm.organizationSummary.collectAsStateWithLifecycle()
                                    LaunchedEffect(Unit) { vm.ensureAndRefreshOrganization() }
                                    val allowMultiBusiness = shopSettings.hasMultipleBusinesses || businesses.size > 1
                                    val allowMultiBranch = shopSettings.hasMultipleBranches || branches.size > 1
                                    val activeBranchKey by vm.activeBranchKey.collectAsStateWithLifecycle()
                                    val orgScopedSubs by vm.scopedSubscriptions.collectAsStateWithLifecycle()
                                    val orgPaymentSubs by vm.paymentSubmissions.collectAsStateWithLifecycle()
                                    val availablePaidSlots = remember(orgScopedSubs, businesses) { vm.availablePaidBusinessScopes() }
                                    val pendingBizPayments = remember(orgPaymentSubs, orgScopedSubs, businesses) { vm.pendingNewBusinessPayments() }
                                    OrganizationHubScreen(
                                        currency = shopSettings.currency,
                                        activeBusinessId = activeBid,
                                        activeBranchKey = activeBranchKey,
                                        isOwner = currentRole == UserRole.OWNER,
                                        businesses = businesses,
                                        branches = branches,
                                        departments = departments,
                                        products = allProducts,
                                        branchInventory = branchInv,
                                        transfers = transfers,
                                        transferItems = transferItems,
                                        summary = orgSummary,
                                        allowMultiBusiness = allowMultiBusiness,
                                        allowMultiBranch = allowMultiBranch,
                                        shopTypes = shopTypes,
                                        scopedSubscriptions = orgScopedSubs,
                                        availablePaidSlots = availablePaidSlots,
                                        pendingBusinessPayments = pendingBizPayments,
                                        onRequireSubscriptionForNewBusiness = { desiredName ->
                                            vm.requestNewBusinessSubscription(desiredName)
                                            navController.navigate(AppRoute.Subscription) { launchSingleTop = true }
                                        },
                                        onOpenSubscription = {
                                            navController.navigate(AppRoute.Subscription) { launchSingleTop = true }
                                        },
                                        onCreateBusiness = { name, type, curr, paidSlotKey ->
                                            vm.createBusiness(
                                                name = name,
                                                shopType = type,
                                                currency = curr,
                                                paidSlotScopeKey = paidSlotKey,
                                                onRequireSubscription = {
                                                    navController.navigate(AppRoute.Subscription) { launchSingleTop = true }
                                                }
                                            )
                                        },
                                        onSwitchBusiness = vm::switchActiveBusiness,
                                        onSwitchBranch = vm::switchActiveBranch,
                                        onSetBranchStock = vm::setBranchStock,
                                        onCreateTransfer = vm::createStockTransfer,
                                        onRequestBorrow = vm::requestBranchBorrow,
                                        onApproveBorrow = vm::approveBranchBorrow,
                                        onDispatchTransfer = vm::dispatchStockTransfer,
                                        onReceiveTransfer = vm::receiveStockTransfer,
                                        onRejectTransfer = vm::rejectStockTransfer,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.Subscription> {
                                    val sub by vm.userSubscription.collectAsStateWithLifecycle()
                                    val scopedSubs by vm.scopedSubscriptions.collectAsStateWithLifecycle()
                                    val subBusinesses by vm.businesses.collectAsStateWithLifecycle()
                                    val subBranches by vm.branches.collectAsStateWithLifecycle()
                                    val plans by vm.subscriptionPlans.collectAsStateWithLifecycle()
                                    val methods by vm.subscriptionMethods.collectAsStateWithLifecycle()
                                    val submissions by vm.paymentSubmissions.collectAsStateWithLifecycle()
                                    val gifts by vm.giftRecords.collectAsStateWithLifecycle()
                                    val notifications by vm.subscriptionNotifications.collectAsStateWithLifecycle()
                                    val loadError by vm.subscriptionLoadError.collectAsStateWithLifecycle()
                                    val isSubmitting by vm.isSubmittingSubscription.collectAsStateWithLifecycle()
                                    val pendingNewBizScope by vm.pendingNewBusinessScope.collectAsStateWithLifecycle()
                                    val billingScopes = remember(subBusinesses, subBranches, shopSettings.shopName, pendingNewBizScope) { vm.billingScopes() }
                                    val activeScopeKey = remember(billingScopes, subBusinesses, subBranches, pendingNewBizScope) {
                                        pendingNewBizScope?.scopeKey ?: vm.activeBillingScope().scopeKey
                                    }
                                    LaunchedEffect(firebaseUser?.uid, isCloudEmployee) {
                                        if (!isCloudEmployee) vm.startSubscriptionListeners()
                                    }
                                    SubscriptionScreen(
                                        shopName = shopSettings.shopName,
                                        ownerName = shopSettings.ownerName,
                                        subscription = sub,
                                        plans = plans,
                                        paymentMethods = methods,
                                        submissions = submissions,
                                        gifts = gifts,
                                        notifications = notifications,
                                        loadError = loadError,
                                        isSubmitting = isSubmitting,
                                        onSubmitPayment = { plan, method, phone, accountName, ref, notes, onDone ->
                                            vm.submitSubscriptionPayment(plan, method, phone, accountName, ref, notes, onDone)
                                        },
                                        onMarkNotificationRead = vm::markSubscriptionNotificationRead,
                                        onSubmitGift = vm::submitSupportGift,
                                        onNotify = vm::postStatusMessage,
                                        onBack = { navController.popBackStack() },
                                        isCloudEmployee = isCloudEmployee,
                                        employeeEmail = permissionSession.actorEmail.ifBlank { firebaseUser?.email.orEmpty() },
                                        billingScopes = billingScopes,
                                        scopedSubscriptions = scopedSubs,
                                        initialScopeKey = activeScopeKey,
                                        onSubmitPaymentForScope = { scope, plan, method, phone, accountName, ref, notes, onDone ->
                                            vm.submitSubscriptionPayment(plan, method, phone, accountName, ref, notes, onDone, scope = scope)
                                        }
                                    )
                                }

                                composable<AppRoute.OperationsHub> {
                                    val products by vm.allProducts.collectAsStateWithLifecycle()
                                    val counts by vm.stockCounts.collectAsStateWithLifecycle()
                                    val writeOffs by vm.stockWriteOffs.collectAsStateWithLifecycle()
                                    val returns by vm.purchaseReturns.collectAsStateWithLifecycle()
                                    val movements by vm.cashDrawerMovements.collectAsStateWithLifecycle()
                                    val totals by vm.cashDrawerTotals.collectAsStateWithLifecycle()
                                    val recurring by vm.recurringExpenses.collectAsStateWithLifecycle()
                                    LaunchedEffect(Unit) { vm.refreshCashDrawerTotals() }
                                    OperationsHubScreen(
                                        currency = shopSettings.currency,
                                        products = products,
                                        stockCounts = counts,
                                        writeOffs = writeOffs,
                                        purchaseReturns = returns,
                                        cashDrawerMovements = movements,
                                        cashDrawerTotals = totals,
                                        recurringExpenses = recurring,
                                        onCreateStockCount = vm::recordStockCount,
                                        onCreateWriteOff = vm::recordStockWriteOff,
                                        onCreatePurchaseReturn = vm::recordPurchaseReturn,
                                        onRecordCashMovement = vm::recordCashDrawerMovement,
                                        onCreateRecurringExpense = vm::createRecurringExpense,
                                        onToggleRecurringExpense = vm::toggleRecurringExpense,
                                        onRunDueRecurring = vm::runDueRecurringExpenses,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.BiometricSettings> {
                                    LaunchedEffect(firebaseUser?.uid) {
                                        vm.refreshBiometricState(offerEnrollmentAfterLogin = false)
                                    }
                                    BiometricSettingsScreen(
                                        state = biometricState,
                                        language = language,
                                        onToggleEnabled = ::handleToggleBiometricEnabled,
                                        onToggleRequireOnReopen = vm::setBiometricRequireOnReopen,
                                        onSelectAutoLockTimeout = vm::setBiometricAutoLockTimeout,
                                        onToggleRequireSensitiveOps = vm::setBiometricRequireForSensitiveOps,
                                        onToggleAllowWeakFallback = vm::setBiometricAllowWeakFallback,
                                        onOpenDeviceSettings = ::openDeviceBiometricSettings,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.DeveloperSupport> {
                                    val licenseState by vm.licenseState.collectAsStateWithLifecycle()
                                    val supportTickets by vm.supportTickets.collectAsStateWithLifecycle()
                                    val complaintMessages by vm.complaintMessages.collectAsStateWithLifecycle()
                                    SupportScreen(
                                        deviceId = licenseState.deviceId,
                                        initialPortalUrl = licenseState.serverUrl,
                                        tickets = supportTickets,
                                        onCopyDeviceId = vm::copySupportDeviceId,
                                        onSubmitTicket = vm::submitSupportTicket,
                                        onSyncReplies = vm::syncSupportTickets,
                                        onShareTicket = vm::shareSupportTicket,
                                        onSaveManualSolution = vm::saveManualDeveloperSolution,
                                        onDeleteTicket = vm::deleteSupportTicket,
                                        onBack = { navController.popBackStack() },
                                        complaintMessages = complaintMessages,
                                        isCloudSignedIn = firebaseUser != null,
                                        onProcessScreenshotUri = vm::compressScreenshotUri,
                                        onSubmitComplaint = { portal, cat, prio, subj, msg, b64, name ->
                                            vm.submitSupportTicket(portal, cat, subj, msg, prio, b64, name)
                                        },
                                        onObserveMessages = vm::observeTicketMessages,
                                        onSendReply = vm::sendComplaintReply,
                                        onMarkTicketRead = vm::markTicketAsRead
                                    )
                                }

                                composable<AppRoute.ContactUs> {
                                    ContactUsScreen(
                                        contactConfig = contactConfig,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.AdminConsole> {
                                    val adminUsers by vm.adminUsers.collectAsStateWithLifecycle()
                                    val adminAgents by vm.adminAgents.collectAsStateWithLifecycle()
                                    val adminComplaints by vm.adminComplaints.collectAsStateWithLifecycle()
                                    val adminLoading by vm.adminLoading.collectAsStateWithLifecycle()
                                    AdminConsoleScreen(
                                        users = adminUsers,
                                        agents = adminAgents,
                                        complaints = adminComplaints,
                                        units = measurementUnits,
                                        shopTypes = shopTypes,
                                        contactConfig = contactConfig,
                                        isLoading = adminLoading,
                                        onRefresh = vm::loadAdminConsoleData,
                                        onChangeUserStatus = vm::changeUserStatusAdmin,
                                        onSaveAgent = vm::saveAgentAdmin,
                                        onUpdateComplaint = vm::updateComplaintAdmin,
                                        onSaveUnit = vm::saveMeasurementUnitAdmin,
                                        onSaveShopType = vm::saveShopTypeAdmin,
                                        onSaveContactConfig = vm::saveContactConfigAdmin,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.PharmacyHub> {
                                    val allProducts by vm.allProducts.collectAsStateWithLifecycle()
                                    val batches by vm.batches.collectAsStateWithLifecycle()
                                    val prescriptions by vm.prescriptions.collectAsStateWithLifecycle()
                                    val patients by vm.patients.collectAsStateWithLifecycle()
                                    PharmacyHubScreen(
                                        language = language,
                                        currentRole = currentRole,
                                        products = allProducts,
                                        batches = batches,
                                        prescriptions = prescriptions,
                                        patients = patients,
                                        regulatoryNotes = shopSettings.regulatoryNotes,
                                        onSaveBatch = vm::saveBatch,
                                        onDeleteBatch = vm::deleteBatch,
                                        onSavePatient = vm::savePatient,
                                        onDeletePatient = vm::deletePatient,
                                        onSavePrescription = vm::savePrescription,
                                        onTransitionRx = vm::transitionPrescriptionStatus,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.ElectronicsHub> {
                                    val allProducts by vm.allProducts.collectAsStateWithLifecycle()
                                    val serialUnits by vm.serialUnits.collectAsStateWithLifecycle()
                                    val repairOrders by vm.repairOrders.collectAsStateWithLifecycle()
                                    ElectronicsHubScreen(
                                        language = language,
                                        currency = shopSettings.currency,
                                        products = allProducts,
                                        serialUnits = serialUnits,
                                        repairOrders = repairOrders,
                                        onSaveSerial = vm::saveSerialUnit,
                                        onDeleteSerial = vm::deleteSerialUnit,
                                        onSaveRepair = vm::saveRepairOrder,
                                        onDeleteRepair = vm::deleteRepairOrder,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.VariantsHub> {
                                    val allProducts by vm.allProducts.collectAsStateWithLifecycle()
                                    val variants by vm.variants.collectAsStateWithLifecycle()
                                    VariantsHubScreen(
                                        language = language,
                                        currency = shopSettings.currency,
                                        products = allProducts,
                                        variants = variants,
                                        onSaveVariant = vm::saveVariant,
                                        onDeleteVariant = vm::deleteVariant,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.RestaurantHub> {
                                    val allProducts by vm.allProducts.collectAsStateWithLifecycle()
                                    val tables by vm.tables.collectAsStateWithLifecycle()
                                    val kitchenOrders by vm.kitchenOrders.collectAsStateWithLifecycle()
                                    val recipes by vm.recipes.collectAsStateWithLifecycle()
                                    val wasteLogs by vm.foodWasteLogs.collectAsStateWithLifecycle()
                                    RestaurantHubScreen(
                                        language = language,
                                        currency = shopSettings.currency,
                                        serviceChargeBps = if (shopSettings.serviceChargeBps > 0) shopSettings.serviceChargeBps else activeCategoryProfile.rules.defaultServiceChargeBps,
                                        taxRateBps = shopSettings.taxRateBps,
                                        products = allProducts,
                                        tables = tables,
                                        kitchenOrders = kitchenOrders,
                                        recipes = recipes,
                                        wasteLogs = wasteLogs,
                                        onSaveTable = vm::saveTable,
                                        onDeleteTable = vm::deleteTable,
                                        onSaveKitchenOrder = vm::saveKitchenOrder,
                                        onAdvanceKitchenOrder = vm::advanceKitchenOrderStatus,
                                        onSaveRecipe = vm::saveRecipe,
                                        onDeleteRecipe = vm::deleteRecipe,
                                        onConsumeRecipe = vm::consumeIngredientsForDish,
                                        onRecordWaste = vm::recordFoodWaste,
                                        onDeleteWaste = vm::deleteFoodWaste,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.ShiftsPromosHub> {
                                    val shifts by vm.shifts.collectAsStateWithLifecycle()
                                    val promotions by vm.promotions.collectAsStateWithLifecycle()
                                    ShiftsPromosHubScreen(
                                        language = language,
                                        currency = shopSettings.currency,
                                        defaultTerminalLabel = shopSettings.activeTerminalLabel,
                                        shifts = shifts,
                                        promotions = promotions,
                                        onSaveShift = vm::saveShift,
                                        onSavePromotion = vm::savePromotion,
                                        onDeletePromotion = vm::deletePromotion,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.BusinessModulesSettings> {
                                    BusinessModulesSettingsScreen(
                                        language = language,
                                        profile = activeCategoryProfile,
                                        settings = shopSettings,
                                        enabledModules = enabledModules,
                                        onToggleModule = vm::toggleBusinessModule,
                                        onSaveConfig = vm::saveModuleConfig,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<AppRoute.EmployeesRoles> {
                                    val shopUsers by vm.shopUsers.collectAsStateWithLifecycle()
                                    val customRoles by vm.customRoles.collectAsStateWithLifecycle()
                                    val branches by vm.branches.collectAsStateWithLifecycle()
                                    val departments by vm.departments.collectAsStateWithLifecycle()
                                    val businesses by vm.businesses.collectAsStateWithLifecycle()
                                    val activeBizId by vm.activeBusinessId.collectAsStateWithLifecycle()
                                    val activeBizName = businesses.firstOrNull { it.businessId == activeBizId }?.name
                                        ?: businesses.firstOrNull { it.isDefault }?.name
                                        ?: shopSettings.shopName
                                    val selectedActivity by vm.selectedEmployeeActivity.collectAsStateWithLifecycle()
                                    val employeePresenceMap by vm.employeePresenceMap.collectAsStateWithLifecycle()
                                    val allowMultiBranch = shopSettings.hasMultipleBranches || branches.size > 1
                                    EmployeeRolesManagementScreen(
                                        language = language,
                                        currency = shopSettings.currency,
                                        session = permissionSession,
                                        employees = shopUsers,
                                        roles = customRoles,
                                        branches = branches,
                                        departments = departments,
                                        selectedActivity = selectedActivity,
                                        onSaveEmployee = vm::saveEmployee,
                                        onChangeEmployeeRole = vm::changeEmployeeRole,
                                        onChangeEmployeeStatus = vm::changeEmployeeStatus,
                                        onLoadEmployeeActivity = vm::loadEmployeeActivity,
                                        onClearEmployeeActivity = vm::clearEmployeeActivity,
                                        onSaveRole = vm::saveRole,
                                        onDuplicateRole = vm::duplicateRole,
                                        onDeleteRole = vm::deleteRole,
                                        onSaveBranch = vm::saveBranch,
                                        onDeleteBranch = vm::deleteBranch,
                                        onSaveDepartment = vm::saveDepartment,
                                        onDeleteDepartment = vm::deleteDepartment,
                                        allowMultiBranch = allowMultiBranch,
                                        activeBusinessName = activeBizName,
                                        hasMultipleBusinesses = businesses.size > 1 || shopSettings.hasMultipleBusinesses,
                                        presenceMap = employeePresenceMap,
                                        onEndEmployeeShift = vm::ownerEndEmployeeShift,
                                        onDeleteEmployee = vm::deleteEmployee,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }
                }

                if (showOwnerUnlockDialog) {
                    val canUseBioForOwner = !isCloudEmployee && BiometricPolicy.shouldRequireBiometricForSensitiveOp(
                        accountUid = biometricState.accountUid,
                        config = biometricState.config,
                        availability = biometricState.availability,
                        isAccountRestricted = accountBootstrapState?.isRestricted == true
                    )
                    val onUnlockSuccess: () -> Unit = {
                        showOwnerUnlockDialog = false
                        pendingProtectedRoute?.let { target ->
                            pendingProtectedRoute = null
                            navController.navigate(target) { launchSingleTop = true }
                        }
                    }
                    OwnerUnlockDialog(
                        credentialType = ownerCredentialType,
                        onVerify = vm::unlockOwner,
                        onUnlocked = onUnlockSuccess,
                        onDismiss = {
                            showOwnerUnlockDialog = false
                            pendingProtectedRoute = null
                        },
                        showBiometricButton = canUseBioForOwner,
                        biometricButtonLabel = bioStrings.useBiometricsButton,
                        onBiometricClick = { triggerBiometricForOwnerUnlock(onUnlockSuccess) }
                    )
                }

                if (showCalculatorDialog) {
                    CalculatorDialog(
                        currency = shopSettings.currency,
                        onDismiss = { showCalculatorDialog = false }
                    )
                }

                val businessSwitchNotice by vm.businessSwitchNotice.collectAsStateWithLifecycle()
                BusinessSwitchBanner(
                    notice = businessSwitchNotice,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 10.dp)
                )

                lastReceipt?.let { receipt ->
                    val allProductsForReceipt by vm.allProducts.collectAsStateWithLifecycle()
                    ReceiptPreviewDialog(
                        settings = shopSettings,
                        receipt = receipt,
                        canRefund = if (isCloudEmployee) {
                            permissionSession.has(AppPermission.SALES_PROCESS_RETURN)
                        } else {
                            !isOwnerPasswordSet || currentRole == UserRole.OWNER
                        },
                        onPrint = {
                            vm.printReceiptPdf(receipt)
                        },
                        onSharePdf = {
                            vm.shareReceiptPdf(receipt, strings.receiptTitle)
                        },
                        onRefund = { reason -> vm.refundSale(receipt.sale.id, reason) },
                        onDismiss = vm::dismissReceipt,
                        currentLanguage = language,
                        products = allProductsForReceipt
                    )
                }

                if (appUpdateState.isUpdateRequired && currentDestination?.hasRoute<AppRoute.SecurityBackup>() != true) {
                    val rel = appUpdateState.availableRelease
                    AlertDialog(
                        onDismissRequest = { /* Mandatory update — cannot be dismissed */ },
                        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                        title = {
                            Text(
                                text = if (rel != null) "Update Required (v${rel.displayVersion})" else "Update Required"
                            )
                        },
                        text = {
                            Column {
                                Text(
                                    text = "This version (${appUpdateState.currentVersionName}) is no longer supported. " +
                                        "Please update to continue using Fen Shop safely. Your local data remains intact, " +
                                        "and you can export an encrypted backup before updating.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (rel != null && rel.releaseNotes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = rel.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (rel != null && rel.signature.isNotBlank() && !rel.signatureVerified) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Signature check pending operator public key rotation.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (appUpdateState.isUpdating) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    val pct = appUpdateState.progressPercent
                                    if (pct != null) {
                                        LinearProgressIndicator(
                                            progress = { (pct / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                }
                                appUpdateState.statusMessage?.let { msg ->
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = vm::startAppUpdate,
                                enabled = !appUpdateState.isUpdating,
                                modifier = Modifier.testTag("mandatory_update_now_button")
                            ) {
                                Text(if (appUpdateState.isUpdating) "Downloading..." else "Update Now")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { navController.navigate(AppRoute.SecurityBackup) { launchSingleTop = true } },
                                modifier = Modifier.testTag("mandatory_update_backup_button")
                            ) {
                                Text("Export Backup First")
                            }
                        }
                    )
                }
            }
            }
            }

            if (showDriveSetupPasswordDialog) {
                EnableDriveBackupPasswordDialog(
                    isBusy = isDriveBusy,
                    onConfirm = vm::confirmEnableDriveAutoBackup,
                    onDismiss = vm::dismissDriveSetupPasswordDialog
                )
            }

            if (showDriveRestoreDialog) {
                DriveRestoreDialog(
                    backups = driveBackupsList,
                    isBusy = isDriveBusy,
                    errorMessage = driveRestoreError,
                    onUnlockAndRestore = vm::unlockAndInspectDriveBackup,
                    onDismiss = vm::dismissDriveRestoreDialog
                )
            }

            freshInstallPromptBackup?.let { latestDriveBackup ->
                FreshInstallDriveBackupDialog(
                    latestBackup = latestDriveBackup,
                    onRestoreNow = vm::openDriveRestoreFlow,
                    onDismiss = vm::dismissFreshInstallDrivePrompt
                )
            }

            pendingRestoreGlobal?.let { inspection ->
                RestoreConfirmationDialog(
                    inspection = inspection,
                    onConfirm = vm::confirmAndRestorePendingBackup,
                    onCancel = vm::cancelPendingRestore
                )
            }

            if (showBiometricEnrollPrompt &&
                isAppUnlockedForSession &&
                (!firebaseReady || firebaseUser != null) &&
                accountBootstrapState?.isRestricted != true &&
                permissionSession.isActive
            ) {
                BiometricEnrollmentDialog(
                    language = language,
                    accountEmail = firebaseUser?.email.orEmpty(),
                    isWeakOnly = biometricState.availability == BiometricAvailability.READY_WEAK_ONLY,
                    onEnable = ::triggerBiometricEnrollment,
                    onDismiss = { vm.dismissBiometricEnrollPrompt(permanentlyForAccount = true) }
                )
            }
        }
    }
}
