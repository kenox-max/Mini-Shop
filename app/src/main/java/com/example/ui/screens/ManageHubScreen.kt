package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.ContactSupport
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.category.BusinessModuleId
import com.example.core.category.LocalEnabledModules
import com.example.core.category.ModuleStrings
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.security.AccountType
import com.example.core.security.AppPermission
import com.example.core.security.BiometricStrings
import com.example.core.security.LocalPermissionSession
import com.example.core.security.StaffStrings
import com.example.core.security.UserRole
import com.example.ui.navigation.AppRoute

@Composable
fun ManageHubScreen(
    currentRole: UserRole,
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    unreadSupportCount: Int = 0,
    isAdmin: Boolean = false,
    showMultiBusiness: Boolean = false,
    showMultiBranch: Boolean = false,
    onNavigate: (AppRoute) -> Unit,
    onOpenCalculator: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val enabledModules = LocalEnabledModules.current
    val session = LocalPermissionSession.current
    val isCashier = currentRole == UserRole.CASHIER
    val isCloudEmployee = session.accountType == AccountType.EMPLOYEE && session.roleId != "local_cashier"
    var showEmployeeSignOutConfirm by remember { mutableStateOf(false) }
    val canViewSuppliers = session.isOwner || session.has(AppPermission.INVENTORY_RECEIVE_PURCHASE)
    val canViewCustomers = session.isOwner || session.has(AppPermission.CUSTOMERS_VIEW)
    val canViewExpenses = session.isOwner || session.has(AppPermission.FINANCIAL_VIEW_EXPENSES)
    val canViewReports = session.isOwner || session.hasAny(
        AppPermission.REPORTS_SALES,
        AppPermission.REPORTS_INVENTORY,
        AppPermission.REPORTS_FINANCIAL
    )
    val canViewStaff = session.isOwner || session.has(AppPermission.EMPLOYEES_VIEW)
    val canManageBusinessSettings = session.isOwner || session.has(AppPermission.SETTINGS_BUSINESS)

    val showPharmacy = BusinessModuleId.BATCH_FEFO in enabledModules || BusinessModuleId.PHARMACY_RX in enabledModules
    val showElectronics = BusinessModuleId.SERIAL_WARRANTY in enabledModules || BusinessModuleId.REPAIR_SERVICE in enabledModules
    val showVariants = BusinessModuleId.PRODUCT_VARIANTS in enabledModules
    val showRestaurant = BusinessModuleId.RESTAURANT_TABLES_ORDERS in enabledModules || BusinessModuleId.RECIPES_WASTE in enabledModules
    val showShiftsPromos = BusinessModuleId.CASHIER_SHIFTS in enabledModules || BusinessModuleId.PROMOTIONS in enabledModules
    val hasIndustryModules = showPharmacy || showElectronics || showVariants || showRestaurant || showShiftsPromos

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.navMore, style = MaterialTheme.typography.headlineMedium)
        }

        if (hasIndustryModules) {
            item {
                Text(
                    ModuleStrings.sectionIndustry(currentLanguage),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (showPharmacy) {
                item {
                    ManageTile(
                        title = ModuleStrings.pharmacyTitle(currentLanguage),
                        icon = Icons.Default.Medication,
                        locked = false,
                        onClick = { onNavigate(AppRoute.PharmacyHub) },
                        modifier = Modifier.testTag("manage_pharmacy_hub")
                    )
                }
            }
            if (showElectronics) {
                item {
                    ManageTile(
                        title = ModuleStrings.electronicsTitle(currentLanguage),
                        icon = Icons.Default.Build,
                        locked = false,
                        onClick = { onNavigate(AppRoute.ElectronicsHub) },
                        modifier = Modifier.testTag("manage_electronics_hub")
                    )
                }
            }
            if (showVariants) {
                item {
                    ManageTile(
                        title = ModuleStrings.variantsTitle(currentLanguage),
                        icon = Icons.Default.Style,
                        locked = false,
                        onClick = { onNavigate(AppRoute.VariantsHub) },
                        modifier = Modifier.testTag("manage_variants_hub")
                    )
                }
            }
            if (showRestaurant) {
                item {
                    ManageTile(
                        title = ModuleStrings.restaurantTitle(currentLanguage),
                        icon = Icons.Default.Restaurant,
                        locked = false,
                        onClick = { onNavigate(AppRoute.RestaurantHub) },
                        modifier = Modifier.testTag("manage_restaurant_hub")
                    )
                }
            }
            if (showShiftsPromos) {
                item {
                    ManageTile(
                        title = ModuleStrings.shiftsTitle(currentLanguage),
                        icon = Icons.Default.PointOfSale,
                        locked = false,
                        onClick = { onNavigate(AppRoute.ShiftsPromosHub) },
                        modifier = Modifier.testTag("manage_shifts_hub")
                    )
                }
            }
        }

        item {
            Text(
                ModuleStrings.sectionCore(currentLanguage),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        item {
            ManageTile(
                title = strings.calculatorTitle,
                icon = Icons.Default.Calculate,
                locked = false,
                onClick = onOpenCalculator,
                modifier = Modifier.testTag("manage_calculator")
            )
        }
        if (canViewSuppliers || !isCloudEmployee) {
            item {
                ManageTile(
                    title = strings.suppliersAndPo,
                    icon = Icons.Default.LocalShipping,
                    locked = isCashier && !canViewSuppliers,
                    onClick = { onNavigate(AppRoute.Suppliers) },
                    modifier = Modifier.testTag("manage_suppliers")
                )
            }
        }
        if (canViewCustomers || !isCloudEmployee) {
            item {
                ManageTile(
                    title = strings.customersAndCredit,
                    icon = Icons.Default.People,
                    locked = false,
                    onClick = { onNavigate(AppRoute.Customers) },
                    modifier = Modifier.testTag("manage_customers")
                )
            }
        }
        if (canViewExpenses || !isCloudEmployee) {
            item {
                ManageTile(
                    title = strings.expenses,
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    locked = false,
                    onClick = { onNavigate(AppRoute.Expenses) },
                    modifier = Modifier.testTag("manage_expenses")
                )
            }
        }
        if (canViewReports || !isCloudEmployee) {
            item {
                ManageTile(
                    title = strings.reports,
                    icon = Icons.Default.Assessment,
                    locked = isCashier && !canViewReports,
                    onClick = { onNavigate(AppRoute.Reports) },
                    modifier = Modifier.testTag("manage_reports")
                )
            }
        }
        if (canManageBusinessSettings || !isCloudEmployee) {
            item {
                ManageTile(
                    title = "Daily Operations",
                    icon = Icons.Default.Inventory,
                    locked = isCashier && !canManageBusinessSettings,
                    onClick = { onNavigate(AppRoute.OperationsHub) },
                    modifier = Modifier.testTag("manage_operations_hub")
                )
            }
        }

        item {
            Text(
                ModuleStrings.sectionAdmin(currentLanguage),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (canViewStaff || !isCloudEmployee) {
            item {
                ManageTile(
                    title = StaffStrings.employeesAndRolesTitle(currentLanguage),
                    icon = Icons.Default.Badge,
                    locked = !canViewStaff,
                    onClick = { onNavigate(AppRoute.EmployeesRoles) },
                    modifier = Modifier.testTag("manage_employees_roles")
                )
            }
        }
        if ((canManageBusinessSettings || !isCloudEmployee) && (showMultiBusiness || showMultiBranch)) {
            val orgTitle = when {
                showMultiBusiness && showMultiBranch -> "Organization & Branches"
                showMultiBusiness -> "My Businesses"
                else -> "Branches & Transfers"
            }
            item {
                ManageTile(
                    title = orgTitle,
                    icon = Icons.Default.Business,
                    locked = isCashier && !canManageBusinessSettings,
                    onClick = { onNavigate(AppRoute.OrganizationHub) },
                    modifier = Modifier.testTag("manage_organization_hub")
                )
            }
        }
        item {
            ManageTile(
                title = if (isCloudEmployee) "Plan (Covered by Owner)" else "Subscription & Gifts",
                icon = Icons.Default.CardMembership,
                locked = !isCloudEmployee && isCashier,
                badgeText = if (isCloudEmployee) "FREE" else null,
                onClick = { onNavigate(AppRoute.Subscription) },
                modifier = Modifier.testTag("manage_subscription")
            )
        }
        if (!isCloudEmployee) {
            item {
                ManageTile(
                    title = strings.backupAndSecurity,
                    icon = Icons.Default.Security,
                    locked = isCashier,
                    onClick = { onNavigate(AppRoute.SecurityBackup) },
                    modifier = Modifier.testTag("manage_security")
                )
            }
        }
        item {
            ManageTile(
                title = strings.developerSupportTitle,
                icon = Icons.Default.SupportAgent,
                locked = false,
                badgeText = if (unreadSupportCount > 0) "$unreadSupportCount ${strings.newAdminReplyBadge}" else null,
                onClick = { onNavigate(AppRoute.DeveloperSupport) },
                modifier = Modifier.testTag("manage_support")
            )
        }
        item {
            ManageTile(
                title = strings.contactUsTitle,
                icon = Icons.Default.ContactSupport,
                locked = false,
                onClick = { onNavigate(AppRoute.ContactUs) },
                modifier = Modifier.testTag("manage_contact_us")
            )
        }
        if (isAdmin) {
            item {
                ManageTile(
                    title = strings.adminConsoleTitle,
                    icon = Icons.Default.AdminPanelSettings,
                    locked = isCashier,
                    onClick = { onNavigate(AppRoute.AdminConsole) },
                    modifier = Modifier.testTag("manage_admin_console")
                )
            }
        }
        if (isCloudEmployee) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showEmployeeSignOutConfirm = true }
                        .testTag("manage_employee_sign_out"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sign Out",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                            val emailText = session.actorEmail.ifBlank { session.roleName }
                            if (emailText.isNotBlank()) {
                                Text(
                                    text = emailText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showEmployeeSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showEmployeeSignOutConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Sign Out?") },
            text = {
                Text(
                    "You will be signed out of your employee account. You can sign back in anytime using your invited email."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEmployeeSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_employee_sign_out_btn")
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmployeeSignOutConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun ManageTile(
    title: String,
    icon: ImageVector,
    locked: Boolean,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            if (!badgeText.isNullOrBlank()) {
                Badge { Text(badgeText) }
            }
            if (locked) {
                val strings = LocalAppStrings.current
                Icon(Icons.Default.Lock, contentDescription = strings.ownerLockedDesc, tint = MaterialTheme.colorScheme.secondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}
