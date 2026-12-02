package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.CustomerEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.StoreSettingsEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.util.ExportAndPrintUtils
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtsScreen(
    customers: List<CustomerEntity>,
    debtRecords: List<DebtRecordEntity>,
    settings: StoreSettingsEntity,
    strings: AppStrings,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit,
    onRecordTransaction: (customerId: Long, isPayment: Boolean, amount: Double, note: String) -> Unit
) {
    val context = LocalContext.current
    val sym = settings.currencySymbol
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var transactionTarget by remember { mutableStateOf<Pair<CustomerEntity, Boolean>?>(null) } // customer, isPayment
    var statementCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    val totalAllDebts = remember(customers) { customers.sumOf { it.totalDebt } }
    val filteredCustomers = remember(customers, searchQuery) {
        if (searchQuery.isBlank()) customers
        else customers.filter {
            it.name.contains(searchQuery, ignoreCase = true) || it.phone.contains(searchQuery)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showCustomerDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = if (strings.isArabic) "إضافة زبون" else "Add Customer")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Text(strings.debts, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))

            // Total Debts Banner
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            if (strings.isArabic) "إجمالي الديون المستحقة" else "Total Outstanding Debts",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            Formatters.formatMoney(totalAllDebts, sym),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    StatusChip(
                        text = "${customers.count { it.totalDebt > 0 }} ${if (strings.isArabic) "مدين" else "Debtors"}",
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            val tabs = listOf(
                if (strings.isArabic) "الزبائن" else "Customers",
                if (strings.isArabic) "سجل الديون والتسديدات" else "Debt Ledger"
            )
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label) })
                }
            }

            if (selectedTab == 0) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(if (strings.isArabic) "ابحث عن زبون بالاسم أو الهاتف..." else "Search customer by name or phone...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                if (filteredCustomers.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = strings.noData,
                        subtitle = if (strings.isArabic) "أضف زبوناً جديداً لمتابعة ديونه" else "Add a customer to track debts"
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 88.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredCustomers, key = { it.id }) { customer ->
                            val hasDebt = customer.totalDebt > 0
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f).clickable {
                                                editingCustomer = customer
                                                showCustomerDialog = true
                                            }
                                        ) {
                                            Text(customer.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                            Text(customer.phone.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                Formatters.formatMoney(customer.totalDebt, sym),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hasDebt) StatusDanger else StatusSuccess
                                            )
                                            StatusChip(
                                                text = if (hasDebt) (if (strings.isArabic) "مستحق" else "Owes") else (if (strings.isArabic) "مسدد" else "Settled"),
                                                containerColor = if (hasDebt) StatusDangerContainer else StatusSuccessContainer,
                                                contentColor = if (hasDebt) StatusDanger else StatusSuccess
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { transactionTarget = customer to false },
                                            modifier = Modifier.weight(1f).height(42.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (strings.isArabic) "دين" else "Debt", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                        }
                                        Button(
                                            onClick = { transactionTarget = customer to true },
                                            enabled = hasDebt,
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                            modifier = Modifier.weight(1f).height(42.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (strings.isArabic) "تسديد" else "Pay", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                        }
                                        IconButton(
                                            onClick = { statementCustomer = customer }
                                        ) {
                                            Icon(Icons.Default.Description, contentDescription = if (strings.isArabic) "كشف حساب" else "Statement", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            onClick = {
                                                val msg = ExportAndPrintUtils.buildDebtReminderText(settings, customer, strings.isArabic)
                                                ExportAndPrintUtils.shareTextToWhatsAppOrChooser(context, msg, customer.phone)
                                            }
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = "WhatsApp Reminder", tint = EmeraldPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (debtRecords.isEmpty()) {
                    EmptyStateView(Icons.Default.Description, strings.noData, "")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 10.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(debtRecords, key = { it.id }) { rec ->
                            val isPayment = rec.type == "PAYMENT"
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.customerName, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${rec.note} • ${Formatters.formatDateTime(rec.timestamp)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "${if (isPayment) "-" else "+"}${Formatters.formatMoney(rec.amount, sym)}",
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPayment) StatusSuccess else StatusDanger
                                        )
                                        Text(
                                            "${if (strings.isArabic) "المتبقي" else "Bal"}: ${Formatters.formatMoney(rec.remainingAfter, sym)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomerDialog) {
        var name by remember { mutableStateOf(editingCustomer?.name ?: "") }
        var phone by remember { mutableStateOf(editingCustomer?.phone ?: "") }
        var notes by remember { mutableStateOf(editingCustomer?.notes ?: "") }
        var initialDebt by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCustomerDialog = false },
            title = {
                Text(
                    if (editingCustomer == null) (if (strings.isArabic) "إضافة زبون جديد" else "New Customer")
                    else (if (strings.isArabic) "تعديل بيانات الزبون" else "Edit Customer")
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (strings.isArabic) "اسم الزبون" else "Customer Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(if (strings.isArabic) "رقم الهاتف" else "Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (editingCustomer == null) {
                        OutlinedTextField(
                            value = initialDebt,
                            onValueChange = { initialDebt = it },
                            label = { Text(if (strings.isArabic) "المبلغ المستحق الابتدائي (اختياري)" else "Initial Debt (Optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(if (strings.isArabic) "ملاحظات" else "Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val initAmt = initialDebt.toDoubleOrNull() ?: 0.0
                            onSaveCustomer(
                                CustomerEntity(
                                    id = editingCustomer?.id ?: 0L,
                                    name = name.trim(),
                                    phone = phone.trim(),
                                    notes = notes.trim(),
                                    totalDebt = editingCustomer?.totalDebt ?: initAmt.coerceAtLeast(0.0),
                                    createdAt = editingCustomer?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                            showCustomerDialog = false
                        }
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                Row {
                    if (editingCustomer != null) {
                        TextButton(
                            onClick = {
                                onDeleteCustomer(editingCustomer!!)
                                showCustomerDialog = false
                            }
                        ) { Text(strings.delete, color = StatusDanger) }
                    }
                    TextButton(onClick = { showCustomerDialog = false }) { Text(strings.cancel) }
                }
            }
        )
    }

    transactionTarget?.let { (customer, isPayment) ->
        var amountInput by remember { mutableStateOf("") }
        var noteInput by remember {
            mutableStateOf(
                if (isPayment) (if (strings.isArabic) "دفعة تسديد" else "Debt payment")
                else (if (strings.isArabic) "مشتريات بالدين" else "Credit purchase")
            )
        }
        AlertDialog(
            onDismissRequest = { transactionTarget = null },
            title = {
                Text(
                    if (isPayment) {
                        if (strings.isArabic) "تسجيل دفعة - ${customer.name}" else "Record Payment - ${customer.name}"
                    } else {
                        if (strings.isArabic) "تسجيل دين - ${customer.name}" else "Add Debt - ${customer.name}"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${if (strings.isArabic) "الرصيد الحالي" else "Current Balance"}: ${Formatters.formatMoney(customer.totalDebt, sym)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text(if (strings.isArabic) "المبلغ" else "Amount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text(if (strings.isArabic) "البيان / الملاحظة" else "Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountInput.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            onRecordTransaction(customer.id, isPayment, amt, noteInput)
                            transactionTarget = null
                        }
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { transactionTarget = null }) { Text(strings.cancel) }
            }
        )
    }

    statementCustomer?.let { customer ->
        val customerRecords = remember(debtRecords, customer.id) {
            debtRecords.filter { it.customerId == customer.id }
        }
        Dialog(onDismissRequest = { statementCustomer = null }) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${if (strings.isArabic) "كشف حساب" else "Statement"}: ${customer.name}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${if (strings.isArabic) "المبلغ المتبقي" else "Remaining"}: ${Formatters.formatMoney(customer.totalDebt, sym)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = StatusDanger,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider()
                    if (customerRecords.isEmpty()) {
                        Text(strings.noData, modifier = Modifier.padding(vertical = 12.dp))
                    } else {
                        LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(customerRecords, key = { it.id }) { rec ->
                                val isPay = rec.type == "PAYMENT"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.note, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(Formatters.formatDateTime(rec.timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "${if (isPay) "-" else "+"}${Formatters.formatMoney(rec.amount, sym)}",
                                            color = if (isPay) StatusSuccess else StatusDanger,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "${if (strings.isArabic) "المتبقي" else "Bal"}: ${Formatters.formatMoney(rec.remainingAfter, sym)}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val text = ExportAndPrintUtils.buildCustomerStatementText(settings, customer, customerRecords, strings.isArabic)
                                ExportAndPrintUtils.shareTextToWhatsAppOrChooser(context, text, customer.phone)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isArabic) "مشاركة" else "Share")
                        }
                        TextButton(onClick = { statementCustomer = null }) {
                            Text(strings.close)
                        }
                    }
                }
            }
        }
    }
}
