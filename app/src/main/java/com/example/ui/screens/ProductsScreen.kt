package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.local.ProductEntity
import com.example.data.local.StoreSettingsEntity
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.Formatters

@Composable
fun ProductsScreen(
    products: List<ProductEntity>,
    settings: StoreSettingsEntity,
    strings: AppStrings,
    initialFilter: String = "ALL",
    initialSearch: String = "",
    onSaveProduct: (ProductEntity) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit
) {
    var searchQuery by remember(initialSearch) { mutableStateOf(initialSearch) }
    var statusFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showScannerForSearch by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var deletingProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val categories = remember(products) {
        products.mapNotNull { it.category.takeIf(String::isNotBlank) }.distinct()
    }
    val soonMs = remember { System.currentTimeMillis() + 30L * 86_400_000L }

    val filteredProducts = remember(products, searchQuery, statusFilter, selectedCategory) {
        products.filter { prod ->
            val matchesQuery = searchQuery.isBlank() ||
                prod.name.contains(searchQuery, ignoreCase = true) ||
                prod.barcode.contains(searchQuery, ignoreCase = true) ||
                prod.code.contains(searchQuery, ignoreCase = true) ||
                prod.manufacturer.contains(searchQuery, ignoreCase = true)
            val matchesCat = selectedCategory == null || prod.category == selectedCategory
            val matchesStatus = when (statusFilter) {
                "OUT_OF_STOCK" -> prod.quantity <= 0
                "LOW_STOCK" -> prod.quantity in 1..prod.minStockAlert
                "EXPIRING" -> prod.expiryDateMillis != null && prod.expiryDateMillis <= soonMs
                else -> true
            }
            matchesQuery && matchesCat && matchesStatus
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showEditorDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.addProduct)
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
            Text(
                text = strings.products,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.quickSearchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showScannerForSearch = true }, modifier = Modifier.testTag("products_scan_button")) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode, tint = MaterialTheme.colorScheme.primary)
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("products_search_field")
            )

            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val statusChips = listOf(
                    "ALL" to strings.all,
                    "LOW_STOCK" to strings.lowStock,
                    "OUT_OF_STOCK" to strings.outOfStock,
                    "EXPIRING" to strings.expiringSoon
                )
                items(statusChips) { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label) }
                    )
                }
            }

            if (categories.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text(if (strings.isArabic) "كل الأقسام" else "All Categories") }
                        )
                    }
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (filteredProducts.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Inventory2,
                    title = strings.noData,
                    subtitle = if (strings.isArabic) "أضف منتجات جديدة بالضغط على زر +" else "Tap + to add new products"
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredProducts, key = { it.id }) { product ->
                        ProductItemCard(
                            product = product,
                            currencySymbol = settings.currencySymbol,
                            strings = strings,
                            onEdit = {
                                editingProduct = product
                                showEditorDialog = true
                            },
                            onDelete = { deletingProduct = product }
                        )
                    }
                }
            }
        }
    }

    if (showScannerForSearch) {
        BarcodeScannerDialog(
            strings = strings,
            onBarcodeScanned = { code ->
                searchQuery = code
                showScannerForSearch = false
            },
            onDismiss = { showScannerForSearch = false }
        )
    }

    if (showEditorDialog) {
        ProductEditorDialog(
            existing = editingProduct,
            strings = strings,
            onSave = { saved ->
                onSaveProduct(saved)
                showEditorDialog = false
            },
            onDismiss = { showEditorDialog = false }
        )
    }

    deletingProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text(strings.delete) },
            text = {
                Text(
                    if (strings.isArabic) "هل تريد حذف المنتج \"${prod.name}\"؟"
                    else "Delete product \"${prod.name}\"?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(prod)
                        deletingProduct = null
                    }
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ProductItemCard(
    product: ProductEntity,
    currencySymbol: String,
    strings: AppStrings,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isOut = product.quantity <= 0
    val isLow = product.quantity in 1..product.minStockAlert
    val isExpiring = product.expiryDateMillis != null && product.expiryDateMillis <= System.currentTimeMillis() + 30L * 86_400_000L

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (!product.imageUri.isNullOrBlank()) {
                    AsyncImage(
                        model = product.imageUri,
                        contentDescription = product.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.Inventory2,
                        contentDescription = product.name,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${product.category.ifBlank { "-" }} • ${product.barcode.ifBlank { product.code }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusChip(
                        text = "${if (strings.isArabic) "الكمية" else "Qty"}: ${product.quantity}",
                        containerColor = when {
                            isOut -> StatusDangerContainer
                            isLow -> StatusWarningContainer
                            else -> StatusSuccessContainer
                        },
                        contentColor = when {
                            isOut -> StatusDanger
                            isLow -> StatusWarning
                            else -> StatusSuccess
                        }
                    )
                    if (isExpiring && product.expiryDateMillis != null) {
                        StatusChip(
                            text = Formatters.formatDate(product.expiryDateMillis),
                            containerColor = StatusDangerContainer,
                            contentColor = StatusDanger
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatMoney(product.sellingPrice, currencySymbol),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${if (strings.isArabic) "شراء" else "Cost"}: ${Formatters.formatMoney(product.purchasePrice, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = StatusDanger, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorDialog(
    existing: ProductEntity?,
    strings: AppStrings,
    onSave: (ProductEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var code by remember { mutableStateOf(existing?.code ?: "P-${System.currentTimeMillis() % 10000}") }
    var barcode by remember { mutableStateOf(existing?.barcode ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: if (strings.isArabic) "مواد غذائية" else "Groceries") }
    var purchasePrice by remember { mutableStateOf(existing?.purchasePrice?.takeIf { it > 0 }?.toInt()?.toString() ?: "") }
    var sellingPrice by remember { mutableStateOf(existing?.sellingPrice?.takeIf { it > 0 }?.toInt()?.toString() ?: "") }
    var quantity by remember { mutableStateOf(existing?.quantity?.toString() ?: "10") }
    var minAlert by remember { mutableStateOf(existing?.minStockAlert?.toString() ?: "5") }
    var manufacturer by remember { mutableStateOf(existing?.manufacturer ?: "") }
    var expiryDateMillis by remember { mutableStateOf(existing?.expiryDateMillis) }
    var imageUri by remember { mutableStateOf(existing?.imageUri) }

    var showScanner by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            imageUri = uri.toString()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (existing == null) strings.addProduct else strings.editProduct,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Photo Picker Row
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(64.dp)
                    ) {
                        if (!imageUri.isNullOrBlank()) {
                            AsyncImage(
                                model = imageUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Text(strings.choosePhoto)
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text(strings.productName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_product_name")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text(strings.productCode) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(strings.category) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text(strings.barcode) },
                    trailingIcon = {
                        IconButton(onClick = { showScanner = true }) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode, tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it },
                        label = { Text(strings.purchasePrice) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellingPrice,
                        onValueChange = { sellingPrice = it },
                        label = { Text(strings.sellingPrice) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("editor_selling_price")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = { Text(strings.stockQuantity) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minAlert,
                        onValueChange = { minAlert = it },
                        label = { Text(strings.minAlert) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = manufacturer,
                    onValueChange = { manufacturer = it },
                    label = { Text(strings.manufacturer) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        expiryDateMillis?.let { "${strings.expiryDate}: ${Formatters.formatDate(it)}" }
                            ?: "${strings.expiryDate} (${if (strings.isArabic) "اختياري" else "Optional"})"
                    )
                }

                errorText?.let {
                    Text(it, color = StatusDanger, style = MaterialTheme.typography.bodySmall)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(strings.cancel) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val buy = purchasePrice.toDoubleOrNull() ?: 0.0
                            val sell = sellingPrice.toDoubleOrNull() ?: 0.0
                            val qty = quantity.toIntOrNull() ?: 0
                            val alert = minAlert.toIntOrNull() ?: 5
                            if (name.isBlank() || sell <= 0.0) {
                                errorText = if (strings.isArabic) "أدخل اسم المنتج وسعر بيع صحيح" else "Enter valid product name and selling price"
                                return@Button
                            }
                            onSave(
                                ProductEntity(
                                    id = existing?.id ?: 0L,
                                    code = code.trim(),
                                    barcode = barcode.trim(),
                                    name = name.trim(),
                                    category = category.trim(),
                                    purchasePrice = buy,
                                    sellingPrice = sell,
                                    quantity = qty.coerceAtLeast(0),
                                    minStockAlert = alert.coerceAtLeast(0),
                                    expiryDateMillis = expiryDateMillis,
                                    manufacturer = manufacturer.trim(),
                                    imageUri = imageUri,
                                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                        },
                        modifier = Modifier.testTag("save_product_button")
                    ) {
                        Text(strings.save)
                    }
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            strings = strings,
            onBarcodeScanned = { codeScanned ->
                barcode = codeScanned
                showScanner = false
            },
            onDismiss = { showScanner = false }
        )
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = expiryDateMillis ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    expiryDateMillis = dateState.selectedDateMillis
                    showDatePicker = false
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}
