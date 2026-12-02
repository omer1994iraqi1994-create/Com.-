package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.util.ExportAndPrintUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.CompletedSaleResult
import com.example.ui.SuperMarketViewModel
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.InvoiceReceiptDialog
import com.example.ui.components.PinLockScreen
import com.example.ui.components.VoiceAssistantDialog
import com.example.ui.i18n.AppStrings
import com.example.ui.navigation.AppRoute
import com.example.ui.screens.CashierScreen
import com.example.ui.screens.DebtsScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SuppliersScreen
import com.example.ui.theme.SuperMarketProTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SuperMarketProApp()
        }
    }
}

private data class NavTabItem(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun SuperMarketProApp(
    viewModel: SuperMarketViewModel = viewModel()
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val debtRecords by viewModel.debtRecords.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val salesStats by viewModel.productSalesStats.collectAsStateWithLifecycle()
    val stockMovements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val lastCompletedSale by viewModel.lastCompletedSale.collectAsStateWithLifecycle()
    val voiceResponse by viewModel.voiceResponse.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val isArabic = settings.language == "AR"
    val strings = remember(isArabic) { AppStrings(isArabic) }
    val darkTheme = when (settings.darkMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(lastCompletedSale?.invoice?.id) {
        val completed = lastCompletedSale
        if (completed != null && settings.autoPrint) {
            ExportAndPrintUtils.printReceipt(
                context = context,
                settings = settings,
                invoice = completed.invoice,
                items = completed.items,
                isArabic = isArabic
            )
        }
    }

    var showHomeBarcodeScanner by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var showUserSwitchDialog by remember { mutableStateOf(false) }
    var inspectedSale by remember { mutableStateOf<CompletedSaleResult?>(null) }

    SuperMarketProTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            if (isLocked) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PinLockScreen(
                        users = users,
                        settings = settings,
                        strings = strings,
                        onUnlock = viewModel::unlockWithPin
                    )
                }
            } else {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentDest = backStackEntry?.destination

                val navItems = remember(strings) {
                    listOf(
                        NavTabItem(AppRoute.Home, strings.home, Icons.Default.Home, "nav_home"),
                        NavTabItem(AppRoute.Cashier, strings.cashier, Icons.Default.PointOfSale, "nav_cashier"),
                        NavTabItem(AppRoute.Products(), strings.products, Icons.Default.ShoppingBag, "nav_products"),
                        NavTabItem(AppRoute.Debts, strings.debts, Icons.Default.AccountBalanceWallet, "nav_debts"),
                        NavTabItem(AppRoute.Reports, strings.reports, Icons.Default.Assessment, "nav_reports")
                    )
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                    navItems.forEach { item ->
                                        val selected = when (item.route) {
                                            is AppRoute.Home -> currentDest?.hasRoute<AppRoute.Home>() == true
                                            is AppRoute.Cashier -> currentDest?.hasRoute<AppRoute.Cashier>() == true
                                            is AppRoute.Products -> currentDest?.hasRoute<AppRoute.Products>() == true
                                            is AppRoute.Debts -> currentDest?.hasRoute<AppRoute.Debts>() == true
                                            is AppRoute.Reports -> currentDest?.hasRoute<AppRoute.Reports>() == true
                                            else -> false
                                        }
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(item.route) {
                                                    popUpTo(AppRoute.Home) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            modifier = Modifier.testTag(item.tag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (useRail) {
                                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                    navItems.forEach { item ->
                                        val selected = when (item.route) {
                                            is AppRoute.Home -> currentDest?.hasRoute<AppRoute.Home>() == true
                                            is AppRoute.Cashier -> currentDest?.hasRoute<AppRoute.Cashier>() == true
                                            is AppRoute.Products -> currentDest?.hasRoute<AppRoute.Products>() == true
                                            is AppRoute.Debts -> currentDest?.hasRoute<AppRoute.Debts>() == true
                                            is AppRoute.Reports -> currentDest?.hasRoute<AppRoute.Reports>() == true
                                            else -> false
                                        }
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(item.route) {
                                                    popUpTo(AppRoute.Home) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = { Text(item.label, maxLines = 1) },
                                            modifier = Modifier.testTag(item.tag)
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                NavHost(
                                    navController = navController,
                                    startDestination = AppRoute.Home
                                ) {
                                    composable<AppRoute.Home> {
                                        HomeScreen(
                                            settings = settings,
                                            currentUser = currentUser,
                                            products = products,
                                            customers = customers,
                                            invoices = invoices,
                                            strings = strings,
                                            onNavigate = { route -> navController.navigate(route) },
                                            onOpenScanner = { showHomeBarcodeScanner = true },
                                            onOpenVoice = { showVoiceDialog = true },
                                            onToggleLanguage = viewModel::toggleLanguage,
                                            onToggleTheme = viewModel::cycleDarkMode,
                                            onSwitchUser = { showUserSwitchDialog = true },
                                            onViewInvoice = { inv ->
                                                scope.launch {
                                                    val items = viewModel.getSaleItems(inv.id)
                                                    inspectedSale = CompletedSaleResult(inv, items)
                                                }
                                            }
                                        )
                                    }

                                    composable<AppRoute.Cashier> {
                                        CashierScreen(
                                            products = products,
                                            customers = customers,
                                            cart = cart,
                                            settings = settings,
                                            strings = strings,
                                            onAddToCart = viewModel::addToCart,
                                            onBarcodeScanned = viewModel::addBarcodeToCart,
                                            onUpdateQty = viewModel::updateCartQuantity,
                                            onRemoveFromCart = viewModel::removeFromCart,
                                            onClearCart = viewModel::clearCart,
                                            onCheckout = viewModel::checkoutCart
                                        )
                                    }

                                    composable<AppRoute.Products> { entry ->
                                        val args = entry.toRoute<AppRoute.Products>()
                                        ProductsScreen(
                                            products = products,
                                            settings = settings,
                                            strings = strings,
                                            initialFilter = args.initialFilter,
                                            initialSearch = args.initialSearch,
                                            onSaveProduct = viewModel::saveProduct,
                                            onDeleteProduct = viewModel::deleteProduct
                                        )
                                    }

                                    composable<AppRoute.Inventory> {
                                        InventoryScreen(
                                            products = products,
                                            salesStats = salesStats,
                                            movements = stockMovements,
                                            settings = settings,
                                            strings = strings,
                                            onAdjustStock = viewModel::adjustStock
                                        )
                                    }

                                    composable<AppRoute.Debts> {
                                        DebtsScreen(
                                            customers = customers,
                                            debtRecords = debtRecords,
                                            settings = settings,
                                            strings = strings,
                                            onSaveCustomer = viewModel::saveCustomer,
                                            onDeleteCustomer = viewModel::deleteCustomer,
                                            onRecordTransaction = { id, isPay, amt, note ->
                                                viewModel.recordCustomerDebt(id, isPay, amt, note)
                                            }
                                        )
                                    }

                                    composable<AppRoute.Expenses> {
                                        ExpensesScreen(
                                            expenses = expenses,
                                            settings = settings,
                                            strings = strings,
                                            onSaveExpense = viewModel::saveExpense,
                                            onDeleteExpense = viewModel::deleteExpense
                                        )
                                    }

                                    composable<AppRoute.Reports> {
                                        ReportsScreen(
                                            currentUser = currentUser,
                                            invoices = invoices,
                                            expenses = expenses,
                                            customers = customers,
                                            products = products,
                                            salesStats = salesStats,
                                            settings = settings,
                                            strings = strings,
                                            onVerifyManagerPin = viewModel::verifyManagerPin,
                                            onNotify = viewModel::showMessage
                                        )
                                    }

                                    composable<AppRoute.Suppliers> {
                                        SuppliersScreen(
                                            suppliers = suppliers,
                                            purchases = purchases,
                                            products = products,
                                            settings = settings,
                                            strings = strings,
                                            onSaveSupplier = viewModel::saveSupplier,
                                            onDeleteSupplier = viewModel::deleteSupplier,
                                            onRecordPurchase = viewModel::recordPurchase,
                                            onPaySupplier = viewModel::paySupplier
                                        )
                                    }

                                    composable<AppRoute.Settings> {
                                        SettingsScreen(
                                            settings = settings,
                                            users = users,
                                            currentUser = currentUser,
                                            strings = strings,
                                            onSaveSettings = viewModel::saveSettings,
                                            onSaveUser = viewModel::saveUser,
                                            onDeleteUser = viewModel::deleteUser,
                                            onExportBackupJson = viewModel::exportBackupJson,
                                            onRestoreBackupJson = viewModel::restoreBackupJson,
                                            onLoadDemoData = viewModel::loadDemoData,
                                            onClearAllData = viewModel::clearAllData,
                                            onLockApp = viewModel::lockApp,
                                            onVerifyManagerPin = viewModel::verifyManagerPin,
                                            onNotify = viewModel::showMessage
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Receipt Modal after POS Sale or Invoice Click
                    val activeReceipt = lastCompletedSale ?: inspectedSale
                    activeReceipt?.let { sale ->
                        InvoiceReceiptDialog(
                            invoice = sale.invoice,
                            items = sale.items,
                            settings = settings,
                            strings = strings,
                            onDismiss = {
                                viewModel.dismissCompletedSale()
                                inspectedSale = null
                            }
                        )
                    }

                    // Home Quick Barcode Scanner
                    if (showHomeBarcodeScanner) {
                        BarcodeScannerDialog(
                            strings = strings,
                            onBarcodeScanned = { code ->
                                showHomeBarcodeScanner = false
                                navController.navigate(AppRoute.Products(initialSearch = code))
                            },
                            onDismiss = { showHomeBarcodeScanner = false }
                        )
                    }

                    // Voice Assistant Modal
                    if (showVoiceDialog) {
                        VoiceAssistantDialog(
                            settings = settings,
                            strings = strings,
                            response = voiceResponse,
                            onSendCommand = viewModel::processVoiceCommand,
                            onDismiss = {
                                showVoiceDialog = false
                                viewModel.clearVoiceResponse()
                            }
                        )
                    }

                    // Quick User Switcher Dialog
                    if (showUserSwitchDialog) {
                        AlertDialog(
                            onDismissRequest = { showUserSwitchDialog = false },
                            title = { Text(strings.switchUser) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    users.filter { it.active }.forEach { user ->
                                        val isCurrent = currentUser?.id == user.id
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (settings.requirePinLock) {
                                                        showUserSwitchDialog = false
                                                        viewModel.lockApp()
                                                    } else {
                                                        viewModel.switchActiveUser(user)
                                                        showUserSwitchDialog = false
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    if (user.role == "MANAGER") Icons.Default.AdminPanelSettings else Icons.Default.Person,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Column {
                                                    Text(user.displayName, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        if (user.role == "MANAGER") strings.manager else strings.cashierRole,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    showUserSwitchDialog = false
                                    viewModel.lockApp()
                                }) {
                                    Text(if (strings.isArabic) "قفل برمز PIN" else "Lock with PIN")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showUserSwitchDialog = false }) { Text(strings.cancel) }
                            }
                        )
                    }
                }
            }
        }
    }
}
