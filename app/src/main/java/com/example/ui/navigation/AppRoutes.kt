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
}

fun AppRoute.requiresOwnerRole(): Boolean = when (this) {
    AppRoute.Reports,
    AppRoute.Suppliers,
    AppRoute.SecurityBackup,
    AppRoute.AdminConsole -> true
    else -> false
}
