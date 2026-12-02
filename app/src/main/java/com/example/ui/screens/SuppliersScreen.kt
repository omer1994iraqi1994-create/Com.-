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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseInvoiceEntity
import com.example.data.local.PurchaseLineRequest
import com.example.data.local.StoreSettingsEntity
import com.example.data.local.SupplierEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersScreen(
    suppliers: List<SupplierEntity>,
    purchases: List<PurchaseInvoiceEntity>,
    products: List<ProductEntity>,
    settings: StoreSettingsEntity,
    strings: AppStrings,
    onSaveSupplier: (SupplierEntity) -> Unit,
    onDeleteSupplier: (SupplierEntity) -> Unit,
    onRecordPurchase: (SupplierEntity, List<PurchaseLineRequest>, Double) -> Unit,
    onPaySupplier: (Long, Double) -> Unit
) {
    val sym = settings.currencySymbol
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var showPurchaseDialog by remember { mutableStateOf(false) }
    var payingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        editingSupplier = null
                        showSupplierDialog = true
                    } else {
                        showPurchaseDialog = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("suppliers_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.suppliers, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = { showPurchaseDialog = true },
                    enabled = suppliers.isNotEmpty() && products.isNotEmpty()
                ) {
                    Icon(Icons.Default.Receipt, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (strings.isArabic) "فاتورة شراء" else "New Purchase")
                }
            }
            Spacer(Modifier.height(8.dp))

            val tabs = listOf(
                if (strings.isArabic) "الموردون" else "Suppliers",
                if (strings.isArabic) "سجل المشتريات" else "Purchases"
            )
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title) })
                }
            }

            if (selectedTab == 0) {
                if (suppliers.isEmpty()) {
                    EmptyStateView(Icons.Default.LocalShipping, strings.noData, "")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 10.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(suppliers, key = { it.id }) { sup ->
                            val hasOwed = sup.totalOwed > 0
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    editingSupplier = sup
                                    showSupplierDialog = true
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sup.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                        Text("${sup.phone} • ${sup.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        StatusChip(
                                            text = "${if (strings.isArabic) "المتبقي" else "Owed"}: ${Formatters.formatMoney(sup.totalOwed, sym)}",
                                            containerColor = if (hasOwed) StatusDangerContainer else StatusSuccessContainer,
                                            contentColor = if (hasOwed) StatusDanger else StatusSuccess
                                        )
                                        if (hasOwed) {
                                            TextButton(onClick = { payingSupplier = sup }) {
                                                Icon(Icons.Default.Payments, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (strings.isArabic) "تسديد" else "Pay")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (purchases.isEmpty()) {
                    EmptyStateView(Icons.Default.Receipt, strings.noData, "")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 10.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(purchases, key = { it.id }) { pur ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(pur.invoiceNumber, fontWeight = FontWeight.Bold)
                                        Text(Formatters.formatMoney(pur.totalAmount, sym), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(pur.supplierName, style = MaterialTheme.typography.bodyMedium)
                                    Text(pur.itemsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(Formatters.formatDateTime(pur.timestamp), style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            "${if (strings.isArabic) "مدفوع" else "Paid"}: ${Formatters.formatMoney(pur.paidAmount, sym)} • ${if (strings.isArabic) "متبقي" else "Rem"}: ${Formatters.formatMoney(pur.remainingAmount, sym)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (pur.remainingAmount > 0) StatusDanger else StatusSuccess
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

    if (showSupplierDialog) {
        var name by remember { mutableStateOf(editingSupplier?.name ?: "") }
        var phone by remember { mutableStateOf(editingSupplier?.phone ?: "") }
        var address by remember { mutableStateOf(editingSupplier?.address ?: "") }

        AlertDialog(
            onDismissRequest = { showSupplierDialog = false },
            title = { Text(if (editingSupplier == null) (if (strings.isArabic) "إضافة مورد" else "Add Supplier") else (if (strings.isArabic) "تعديل المورد" else "Edit Supplier")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (strings.isArabic) "اسم المورد" else "Supplier Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(if (strings.isArabic) "رقم الهاتف" else "Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(if (strings.isArabic) "العنوان" else "Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSaveSupplier(
                            SupplierEntity(
                                id = editingSupplier?.id ?: 0L,
                                name = name.trim(),
                                phone = phone.trim(),
                                address = address.trim(),
                                totalOwed = editingSupplier?.totalOwed ?: 0.0,
                                createdAt = editingSupplier?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                        showSupplierDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                Row {
                    if (editingSupplier != null) {
                        TextButton(onClick = {
                            onDeleteSupplier(editingSupplier!!)
                            showSupplierDialog = false
                        }) { Text(strings.delete, color = StatusDanger) }
                    }
                    TextButton(onClick = { showSupplierDialog = false }) { Text(strings.cancel) }
                }
            }
        )
    }

    if (showPurchaseDialog && suppliers.isNotEmpty() && products.isNotEmpty()) {
        PurchaseInvoiceDialog(
            suppliers = suppliers,
            products = products,
            sym = sym,
            strings = strings,
            onSave = { sup, lines, paid ->
                onRecordPurchase(sup, lines, paid)
                showPurchaseDialog = false
            },
            onDismiss = { showPurchaseDialog = false }
        )
    }

    payingSupplier?.let { sup ->
        var amtInput by remember { mutableStateOf(sup.totalOwed.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { payingSupplier = null },
            title = { Text("${if (strings.isArabic) "تسديد للمورد" else "Pay"}: ${sup.name}") },
            text = {
                OutlinedTextField(
                    value = amtInput,
                    onValueChange = { amtInput = it },
                    label = { Text(if (strings.isArabic) "المبلغ المدفوع" else "Payment Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amtInput.toDoubleOrNull() ?: 0.0
                    if (amt > 0) onPaySupplier(sup.id, amt)
                    payingSupplier = null
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { payingSupplier = null }) { Text(strings.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurchaseInvoiceDialog(
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    sym: String,
    strings: AppStrings,
    onSave: (SupplierEntity, List<PurchaseLineRequest>, Double) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSupplier by remember { mutableStateOf(suppliers.first()) }
    var supExpanded by remember { mutableStateOf(false) }
    var selectedProduct by remember { mutableStateOf(products.first()) }
    var prodExpanded by remember { mutableStateOf(false) }
    var qtyInput by remember { mutableStateOf("10") }
    var costInput by remember { mutableStateOf(selectedProduct.purchasePrice.toInt().toString()) }
    val lines = remember { mutableStateListOf<PurchaseLineRequest>() }
    var paidInput by remember { mutableStateOf("") }

    val totalAmount = lines.sumOf { it.unitCost * it.quantity }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (strings.isArabic) "تسجيل فاتورة شراء" else "Record Purchase Invoice", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                ExposedDropdownMenuBox(expanded = supExpanded, onExpandedChange = { supExpanded = !supExpanded }) {
                    OutlinedTextField(
                        value = selectedSupplier.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (strings.isArabic) "المورد" else "Supplier") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(supExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = supExpanded, onDismissRequest = { supExpanded = false }) {
                        suppliers.forEach { s ->
                            DropdownMenuItem(text = { Text(s.name) }, onClick = { selectedSupplier = s; supExpanded = false })
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = !prodExpanded }) {
                    OutlinedTextField(
                        value = selectedProduct.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (strings.isArabic) "المنتج" else "Product") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(prodExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                        products.forEach { p ->
                            DropdownMenuItem(text = { Text(p.name) }, onClick = {
                                selectedProduct = p
                                costInput = p.purchasePrice.toInt().toString()
                                prodExpanded = false
                            })
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = { Text(if (strings.isArabic) "الكمية" else "Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costInput,
                        onValueChange = { costInput = it },
                        label = { Text(strings.purchasePrice) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val q = qtyInput.toIntOrNull() ?: 0
                            val c = costInput.toDoubleOrNull() ?: 0.0
                            if (q > 0 && c >= 0) {
                                lines.add(PurchaseLineRequest(selectedProduct, q, c))
                            }
                        }
                    ) { Text("+") }
                }

                if (lines.isNotEmpty()) {
                    HorizontalDivider()
                    lines.forEach { l ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${l.product.name} × ${l.quantity}", style = MaterialTheme.typography.bodySmall)
                            Text(Formatters.formatMoney(l.unitCost * l.quantity, sym), fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider()
                    Text("${strings.netTotal}: ${Formatters.formatMoney(totalAmount, sym)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }

                OutlinedTextField(
                    value = paidInput,
                    onValueChange = { paidInput = it },
                    label = { Text(strings.paidAmount) },
                    placeholder = { Text("${totalAmount.toInt()}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val paid = paidInput.toDoubleOrNull() ?: totalAmount
                            onSave(selectedSupplier, lines.toList(), paid)
                        },
                        enabled = lines.isNotEmpty()
                    ) { Text(strings.save) }
                }
            }
        }
    }
}
