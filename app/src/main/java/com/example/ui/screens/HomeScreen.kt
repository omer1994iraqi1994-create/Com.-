package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.StoreSettingsEntity
import com.example.data.local.UserAccountEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusChip
import com.example.ui.components.StoreLogoAvatar
import com.example.ui.i18n.AppStrings
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.ui.theme.TealSecondary
import com.example.util.Formatters

@Composable
fun HomeScreen(
    settings: StoreSettingsEntity,
    currentUser: UserAccountEntity?,
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    invoices: List<SaleInvoiceEntity>,
    strings: AppStrings,
    onNavigate: (AppRoute) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenVoice: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onSwitchUser: () -> Unit,
    onViewInvoice: (SaleInvoiceEntity) -> Unit
) {
    var quickQuery by remember { mutableStateOf("") }
    val startToday = remember { Formatters.startOfTodayMillis() }
    val todayInvoices = remember(invoices, startToday) { invoices.filter { it.timestamp >= startToday } }
    val todaySales = remember(todayInvoices) { todayInvoices.sumOf { it.total } }
    val todayProfit = remember(todayInvoices) { todayInvoices.sumOf { it.profit } }

    val availableCount = remember(products) { products.count { it.quantity > 0 } }
    val outOfStockCount = remember(products) { products.count { it.quantity <= 0 } }
    val lowOrExpiringCount = remember(products) {
        val soon = System.currentTimeMillis() + 30L * 86_400_000L
        products.count { it.quantity in 1..it.minStockAlert || (it.expiryDateMillis != null && it.expiryDateMillis <= soon) }
    }

    val searchMatches = remember(quickQuery, products) {
        if (quickQuery.isBlank()) emptyList()
        else products.filter {
            it.name.contains(quickQuery, ignoreCase = true) ||
                it.barcode.contains(quickQuery, ignoreCase = true) ||
                it.code.contains(quickQuery, ignoreCase = true)
        }.take(5)
    }

    val sym = settings.currencySymbol

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Store Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StoreLogoAvatar(logoUri = settings.logoUri, size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = settings.storeName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable(onClick = onSwitchUser)
                        ) {
                            Text(
                                text = "${currentUser?.displayName ?: strings.manager} (${if (currentUser?.role == "MANAGER") strings.manager else strings.cashierRole})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = strings.switchUser,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onToggleLanguage, modifier = Modifier.testTag("toggle_language_button")) {
                        Icon(Icons.Default.Language, contentDescription = "Language")
                    }
                    IconButton(onClick = onToggleTheme, modifier = Modifier.testTag("toggle_theme_button")) {
                        Icon(Icons.Default.DarkMode, contentDescription = "Theme")
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp).clickable(onClick = onOpenVoice).testTag("home_voice_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Mic, contentDescription = strings.voiceAssistant, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Quick Search Bar with Barcode Scanner
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = quickQuery,
                    onValueChange = { quickQuery = it },
                    placeholder = { Text(strings.quickSearchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = onOpenScanner, modifier = Modifier.testTag("home_scan_button")) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode, tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("home_search_field")
                )

                if (searchMatches.isNotEmpty()) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            searchMatches.forEach { prod ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            quickQuery = ""
                                            onNavigate(AppRoute.Products(initialSearch = prod.name))
                                        }
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${prod.barcode} • ${if (strings.isArabic) "المتوفر" else "Qty"}: ${prod.quantity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(Formatters.formatMoney(prod.sellingPrice, sym), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Emerald Hero Sales Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(EmeraldPrimary, TealSecondary)))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_store_hero),
                        contentDescription = null,
                        alpha = 0.16f,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = strings.todaySales,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = Formatters.formatMoney(todaySales, sym),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = strings.todayProfit,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                    Text(
                                        text = Formatters.formatMoney(todayProfit, sym),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { onNavigate(AppRoute.Cashier) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = EmeraldPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("home_new_sale_button")
                        ) {
                            Icon(Icons.Default.PointOfSale, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.newSale, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 4 KPI Cards Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardKpiCard(
                        title = strings.availableProducts,
                        value = availableCount.toString(),
                        icon = Icons.Default.ShoppingBag,
                        accent = StatusSuccess,
                        container = StatusSuccessContainer,
                        onClick = { onNavigate(AppRoute.Products("ALL")) },
                        modifier = Modifier.weight(1f)
                    )
                    DashboardKpiCard(
                        title = strings.outOfStock,
                        value = outOfStockCount.toString(),
                        icon = Icons.Default.WarningAmber,
                        accent = StatusDanger,
                        container = StatusDangerContainer,
                        onClick = { onNavigate(AppRoute.Products("OUT_OF_STOCK")) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardKpiCard(
                        title = strings.totalCustomers,
                        value = customers.size.toString(),
                        icon = Icons.Default.AccountBalanceWallet,
                        accent = StatusInfo,
                        container = StatusInfoContainer,
                        onClick = { onNavigate(AppRoute.Debts) },
                        modifier = Modifier.weight(1f)
                    )
                    DashboardKpiCard(
                        title = strings.alertsCount,
                        value = lowOrExpiringCount.toString(),
                        icon = Icons.Default.Inventory2,
                        accent = StatusWarning,
                        container = StatusWarningContainer,
                        onClick = { onNavigate(AppRoute.Inventory) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Modules Carousel
        item {
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val modules = listOf(
                    Triple(strings.cashier, Icons.Default.PointOfSale, AppRoute.Cashier),
                    Triple(strings.products, Icons.Default.ShoppingBag, AppRoute.Products()),
                    Triple(strings.inventory, Icons.Default.Inventory2, AppRoute.Inventory),
                    Triple(strings.debts, Icons.Default.AccountBalanceWallet, AppRoute.Debts),
                    Triple(strings.suppliers, Icons.Default.LocalShipping, AppRoute.Suppliers),
                    Triple(strings.expenses, Icons.Default.ReceiptLong, AppRoute.Expenses),
                    Triple(strings.reports, Icons.Default.Assessment, AppRoute.Reports),
                    Triple(strings.settings, Icons.Default.Settings, AppRoute.Settings)
                )
                items(modules) { (label, icon, route) ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .width(104.dp)
                            .clickable { onNavigate(route) }
                            .testTag("quick_module_${label}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Recent Transactions Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.recentTransactions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${invoices.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (invoices.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.ReceiptLong,
                    title = if (strings.isArabic) "لا توجد عمليات بيع مسجلة بعد" else "No sales recorded yet",
                    subtitle = if (strings.isArabic) "ابدأ أول فاتورة من شاشة الكاشير" else "Start your first receipt from Cashier"
                )
            }
        } else {
            items(invoices.take(8), key = { it.id }) { inv ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onViewInvoice(inv) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(inv.invoiceNumber, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${inv.customerName} • ${Formatters.formatDateTime(inv.timestamp)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                Formatters.formatMoney(inv.total, sym),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusChip(
                                text = when (inv.paymentType) {
                                    "CREDIT" -> if (strings.isArabic) "آجل" else "Credit"
                                    "PARTIAL" -> if (strings.isArabic) "جزئي" else "Partial"
                                    else -> if (strings.isArabic) "نقدي" else "Cash"
                                },
                                containerColor = if (inv.paymentType == "CASH") StatusSuccessContainer else StatusWarningContainer,
                                contentColor = if (inv.paymentType == "CASH") StatusSuccess else StatusWarning
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun DashboardKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = container,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = accent)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
