package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ProductSalesStat
import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.StoreSettingsEntity
import com.example.data.local.UserAccountEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ManagerOverrideDialog
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.ExportAndPrintUtils
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    currentUser: UserAccountEntity?,
    invoices: List<SaleInvoiceEntity>,
    expenses: List<ExpenseEntity>,
    customers: List<CustomerEntity>,
    products: List<ProductEntity>,
    salesStats: List<ProductSalesStat>,
    settings: StoreSettingsEntity,
    strings: AppStrings,
    onVerifyManagerPin: (String) -> Boolean,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val sym = settings.currencySymbol
    var managerOverrideGranted by remember { mutableStateOf(false) }
    var showOverrideDialog by remember { mutableStateOf(false) }

    val canAccess = currentUser?.role == "MANAGER" || currentUser?.canViewReports == true || managerOverrideGranted
    if (!canAccess) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EmptyStateView(
                icon = Icons.Default.Lock,
                title = strings.permissionDenied,
                subtitle = if (strings.isArabic) "يتطلب عرض الأرباح والتقارير المالية صلاحية المدير" else "Financial reports require Manager access"
            )
            Button(onClick = { showOverrideDialog = true }) {
                Text(strings.unlockWithManagerPin)
            }
        }
        if (showOverrideDialog) {
            ManagerOverrideDialog(
                strings = strings,
                onVerifyPin = onVerifyManagerPin,
                onDismiss = { showOverrideDialog = false },
                onSuccess = {
                    managerOverrideGranted = true
                    showOverrideDialog = false
                }
            )
        }
        return
    }

    var period by remember { mutableStateOf("DAILY") } // DAILY, WEEKLY, MONTHLY, CUSTOM
    var customRange by remember { mutableStateOf(Formatters.daysAgoMillis(7) to System.currentTimeMillis()) }
    var showRangePicker by remember { mutableStateOf(false) }

    val (startMs, endMs) = remember(period, customRange) {
        val now = System.currentTimeMillis()
        when (period) {
            "DAILY" -> Formatters.startOfTodayMillis() to now
            "WEEKLY" -> Formatters.daysAgoMillis(7) to now
            "MONTHLY" -> Formatters.daysAgoMillis(30) to now
            else -> customRange.first to (customRange.second + 86_399_999L)
        }
    }

    val filteredInvoices = remember(invoices, startMs, endMs) {
        invoices.filter { it.timestamp in startMs..endMs }
    }
    val filteredExpenses = remember(expenses, startMs, endMs) {
        expenses.filter { it.dateMillis in startMs..endMs }
    }

    val grossSales = remember(filteredInvoices) { filteredInvoices.sumOf { it.subtotal } }
    val totalDiscounts = remember(filteredInvoices) { filteredInvoices.sumOf { it.discount } }
    val netSales = remember(filteredInvoices) { filteredInvoices.sumOf { it.total } }
    val totalCost = remember(filteredInvoices) { filteredInvoices.sumOf { it.totalCost } }
    val grossProfit = netSales - totalCost // Selling - Purchase - Discounts
    val totalExpenses = remember(filteredExpenses) { filteredExpenses.sumOf { it.amount } }
    val netProfit = grossProfit - totalExpenses
    val totalDebts = remember(customers) { customers.sumOf { it.totalDebt } }
    val inventoryValuation = remember(products) { products.sumOf { it.purchasePrice * it.quantity } }

    // Least selling products (products with fewest units sold including 0)
    val leastSelling = remember(products, salesStats) {
        val soldMap = salesStats.associateBy({ it.productId }, { it.totalSold })
        products.map { p -> p.name to (soldMap[p.id] ?: 0) }.sortedBy { it.second }.take(5)
    }

    val pdfSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val bytes = ExportAndPrintUtils.buildReportPdfBytes(
                title = if (strings.isArabic) "تقرير المبيعات والأرباح ($period)" else "Sales & Profit Report ($period)",
                storeName = settings.storeName,
                summaryLines = listOf(
                    "Net Sales: ${Formatters.formatMoney(netSales, sym)}",
                    "Gross Profit: ${Formatters.formatMoney(grossProfit, sym)}",
                    "Expenses: ${Formatters.formatMoney(totalExpenses, sym)}",
                    "Net Profit: ${Formatters.formatMoney(netProfit, sym)}",
                    "Total Debts: ${Formatters.formatMoney(totalDebts, sym)}"
                ),
                tableHeaders = listOf("Invoice", "Customer", "Total", "Profit"),
                tableRows = filteredInvoices.map {
                    listOf(it.invoiceNumber, it.customerName, Formatters.formatMoney(it.total, sym), Formatters.formatMoney(it.profit, sym))
                }
            )
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            onNotify(if (strings.isArabic) "تم تصدير تقرير PDF بنجاح" else "PDF report exported")
        }
    }

    val excelSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val bytes = ExportAndPrintUtils.buildExcelCsvBytes(
                headers = listOf("Invoice", "Date", "Customer", "Subtotal", "Discount", "Total", "Cost", "Profit"),
                rows = filteredInvoices.map {
                    listOf(
                        it.invoiceNumber,
                        Formatters.formatDateTime(it.timestamp),
                        it.customerName,
                        it.subtotal.toString(),
                        it.discount.toString(),
                        it.total.toString(),
                        it.totalCost.toString(),
                        it.profit.toString()
                    )
                }
            )
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            onNotify(if (strings.isArabic) "تم تصدير ملف Excel بنجاح" else "Excel CSV exported")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.reports, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Period Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val periods = listOf(
                    "DAILY" to (if (strings.isArabic) "يومي" else "Daily"),
                    "WEEKLY" to (if (strings.isArabic) "أسبوعي" else "Weekly"),
                    "MONTHLY" to (if (strings.isArabic) "شهري" else "Monthly"),
                    "CUSTOM" to (if (strings.isArabic) "حسب التاريخ" else "By Date")
                )
                items(periods) { (key, label) ->
                    FilterChip(
                        selected = period == key,
                        onClick = {
                            period = key
                            if (key == "CUSTOM") showRangePicker = true
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Export Buttons
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { pdfSaver.launch("SuperMarket_Report_${System.currentTimeMillis()}.pdf") },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.exportPdf)
                }
                OutlinedButton(
                    onClick = { excelSaver.launch("SuperMarket_Report_${System.currentTimeMillis()}.csv") },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_excel_button")
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.exportExcel)
                }
            }
        }

        // Profit & Revenue Summary Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportMetricCard(if (strings.isArabic) "صافي المبيعات" else "Net Sales", Formatters.formatMoney(netSales, sym), EmeraldPrimary, Modifier.weight(1f))
                    ReportMetricCard(if (strings.isArabic) "صافي الأرباح" else "Net Profit", Formatters.formatMoney(netProfit, sym), if (netProfit >= 0) StatusSuccess else StatusDanger, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportMetricCard(if (strings.isArabic) "الخصومات" else "Discounts", Formatters.formatMoney(totalDiscounts, sym), StatusWarning, Modifier.weight(1f))
                    ReportMetricCard(if (strings.isArabic) "المصروفات" else "Expenses", Formatters.formatMoney(totalExpenses, sym), StatusDanger, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportMetricCard(if (strings.isArabic) "إجمالي الديون" else "Total Debts", Formatters.formatMoney(totalDebts, sym), StatusInfo, Modifier.weight(1f))
                    ReportMetricCard(if (strings.isArabic) "قيمة المخزون" else "Inventory Value", Formatters.formatMoney(inventoryValuation, sym), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                }
            }
        }

        // Custom Bar Chart (Sales vs Cost vs Expenses vs Net Profit)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (strings.isArabic) "التحليل المالي (المبيعات مقابل التكلفة والمصروفات والربح)" else "Financial Breakdown",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val chartBars = listOf(
                        Triple(if (strings.isArabic) "مبيعات" else "Sales", netSales.coerceAtLeast(0.0), EmeraldPrimary),
                        Triple(if (strings.isArabic) "تكلفة" else "Cost", totalCost.coerceAtLeast(0.0), StatusInfo),
                        Triple(if (strings.isArabic) "مصروف" else "Exp", totalExpenses.coerceAtLeast(0.0), StatusDanger),
                        Triple(if (strings.isArabic) "ربح" else "Profit", netProfit.coerceAtLeast(0.0), StatusSuccess)
                    )
                    val maxVal = chartBars.maxOf { it.second }.coerceAtLeast(1.0)
                    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                        val barWidth = size.width / (chartBars.size * 2f)
                        chartBars.forEachIndexed { idx, (_, value, color) ->
                            val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                            val barHeight = size.height * 0.85f * ratio
                            val left = barWidth * (idx * 2f + 0.5f)
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(left, size.height - barHeight),
                                size = Size(barWidth, barHeight.coerceAtLeast(6f)),
                                cornerRadius = CornerRadius(14f, 14f)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        chartBars.forEach { (label, _, color) ->
                            Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Best Selling
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (strings.isArabic) "المنتجات الأكثر مبيعاً" else "Best-Selling Products", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (salesStats.isEmpty()) {
                        Text(strings.noData, style = MaterialTheme.typography.bodySmall)
                    } else {
                        salesStats.take(5).forEach { s ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(s.productName, style = MaterialTheme.typography.bodyMedium)
                                Text("${s.totalSold} (${Formatters.formatMoney(s.totalRevenue, sym)})", fontWeight = FontWeight.Bold, color = StatusSuccess)
                            }
                        }
                    }
                }
            }
        }

        // Least Selling
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (strings.isArabic) "المنتجات الأقل مبيعاً" else "Least-Selling Products", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    leastSelling.forEach { (name, sold) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(name, style = MaterialTheme.typography.bodyMedium)
                            Text("$sold ${if (strings.isArabic) "مباع" else "sold"}", color = StatusWarning, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Inventory Report Summary
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (strings.isArabic) "ملخص تقارير المخزون" else "Inventory Report", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${if (strings.isArabic) "إجمالي الأصناف" else "Total SKUs"}: ${products.size}")
                    Text("${if (strings.isArabic) "إجمالي القطع بالمخزن" else "Total Units"}: ${products.sumOf { it.quantity }}")
                    Text("${if (strings.isArabic) "أصناف نافدة" else "Out of Stock"}: ${products.count { it.quantity <= 0 }}", color = StatusDanger)
                    Text("${if (strings.isArabic) "أصناف منخفضة المخزون" else "Low Stock"}: ${products.count { it.quantity in 1..it.minStockAlert }}", color = StatusWarning)
                    Text("${if (strings.isArabic) "الربح الإجمالي قبل المصروفات" else "Gross Profit"}: ${Formatters.formatMoney(grossSales - totalDiscounts - totalCost, sym)}")
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    if (showRangePicker) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val start = state.selectedStartDateMillis
                    val end = state.selectedEndDateMillis
                    if (start != null && end != null) {
                        customRange = start to end
                    }
                    showRangePicker = false
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showRangePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DateRangePicker(state = state, modifier = Modifier.height(420.dp))
        }
    }
}

@Composable
private fun ReportMetricCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}
