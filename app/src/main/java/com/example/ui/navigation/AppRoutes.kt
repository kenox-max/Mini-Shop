package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable data object Dashboard : AppRoute
    @Serializable data object Pos : AppRoute
    @Serializable data object Inventory : AppRoute
    @Serializable data object ManageHub : AppRoute
    @Serializable data object Suppliers : AppRoute
    @Serializable data object Customers : AppRoute
    @Serializable data object Expenses : AppRoute
    @Serializable data object Reports : AppRoute
    @Serializable data object SecurityBackup : AppRoute
    @Serializable data object DeveloperSupport : AppRoute
    @Serializable data object ContactUs : AppRoute
    @Serializable data object AdminConsole : AppRoute
    @Serializable data object PharmacyHub : AppRoute
    @Serializable data object ElectronicsHub : AppRoute
    @Serializable data object VariantsHub : AppRoute
    @Serializable data object RestaurantHub : AppRoute
    @Serializable data object ShiftsPromosHub : AppRoute
    @Serializable data object BusinessModulesSettings : AppRoute
    @Serializable data object EmployeesRoles : AppRoute
    @Serializable data object AiAssistant : AppRoute
    @Serializable data object BiometricSettings : AppRoute
    @Serializable data object SyncStatus : AppRoute
    @Serializable data object OrganizationHub : AppRoute
    @Serializable data object AccountingHub : AppRoute
    @Serializable data object Subscription : AppRoute
    @Serializable data object OperationsHub : AppRoute
}

fun AppRoute.requiresOwnerRole(): Boolean = when (this) {
    AppRoute.Reports,
    AppRoute.Suppliers,
    AppRoute.SecurityBackup,
    AppRoute.AdminConsole,
    AppRoute.BusinessModulesSettings,
    AppRoute.OrganizationHub,
    AppRoute.AccountingHub,
    AppRoute.Subscription,
    AppRoute.OperationsHub -> true
    else -> false
}
