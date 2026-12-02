package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable data object Home : AppRoute
    @Serializable data object Cashier : AppRoute
    @Serializable data class Products(val initialFilter: String = "ALL", val initialSearch: String = "") : AppRoute
    @Serializable data object Inventory : AppRoute
    @Serializable data object Debts : AppRoute
    @Serializable data object Expenses : AppRoute
    @Serializable data object Reports : AppRoute
    @Serializable data object Suppliers : AppRoute
    @Serializable data object Settings : AppRoute
}
