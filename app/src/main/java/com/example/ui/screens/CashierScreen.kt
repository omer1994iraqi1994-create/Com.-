package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StoreSettingsEntity
import com.example.ui.CartItemUi
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.util.Formatters

@Composable
fun CashierScreen(
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    cart: List<CartItemUi>,
    settings: StoreSettingsEntity,
    strings: AppStrings,
    onAddToCart: (ProductEntity) -> Unit,
    onBarcodeScanned: (String) -> Boolean,
    onUpdateQty: (Long, Int) -> Unit,
    onRemoveFromCart: (Long) -> Unit,
    onClearCart: () -> Unit,
    onCheckout: (discount: Double, paidAmount: Double, customer: CustomerEntity?) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var discountInput by remember { mutableStateOf("") }
    var paidInput by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var cartExpanded by remember { mutableStateOf(true) }

    val filteredProducts = remember(products, searchQuery) {
        if (searchQuery.isBlank()) products
        else products.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.barcode.contains(searchQuery, ignoreCase = true) ||
                it.code.contains(searchQuery, ignoreCase = true)
        }
    }

    val subtotal = remember(cart) { cart.sumOf { it.lineTotal } }
    val discount = discountInput.toDoubleOrNull()?.coerceIn(0.0, subtotal) ?: 0.0
    val netTotal = (subtotal - discount).coerceAtLeast(0.0)
    val paidAmount = paidInput.toDoubleOrNull() ?: netTotal
    val changeAmount = (paidAmount - netTotal).coerceAtLeast(0.0)
    val creditAdded = if (selectedCustomer != null && paidAmount < netTotal) (netTotal - paidAmount) else 0.0
    val sym = settings.currencySymbol

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProductPickerPane(
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onOpenScanner = { showScanner = true },
                    filteredProducts = filteredProducts,
                    sym = sym,
                    strings = strings,
                    onAddToCart = onAddToCart,
                    modifier = Modifier.weight(1.1f).fillMaxHeight()
                )
                CartCheckoutPane(
                    cart = cart,
                    customers = customers,
                    selectedCustomer = selectedCustomer,
                    onSelectCustomer = { selectedCustomer = it },
                    discountInput = discountInput,
                    onDiscountChange = { discountInput = it },
                    paidInput = paidInput,
                    onPaidChange = { paidInput = it },
                    subtotal = subtotal,
                    netTotal = netTotal,
                    changeAmount = changeAmount,
                    creditAdded = creditAdded,
                    sym = sym,
                    strings = strings,
                    onUpdateQty = onUpdateQty,
                    onRemoveFromCart = onRemoveFromCart,
                    onClearCart = {
                        onClearCart()
                        discountInput = ""
                        paidInput = ""
                    },
                    onCheckout = {
                        onCheckout(discount, paidAmount, selectedCustomer)
                        discountInput = ""
                        paidInput = ""
                        selectedCustomer = null
                    },
                    modifier = Modifier.weight(0.9f).fillMaxHeight()
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                Spacer(Modifier.height(10.dp))
                ProductPickerPane(
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onOpenScanner = { showScanner = true },
                    filteredProducts = filteredProducts,
                    sym = sym,
                    strings = strings,
                    onAddToCart = onAddToCart,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { cartExpanded = !cartExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${strings.cart} (${cart.sumOf { it.quantity }})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    Formatters.formatMoney(netTotal, sym),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    if (cartExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                    contentDescription = null
                                )
                            }
                        }

                        if (cartExpanded) {
                            Spacer(Modifier.height(8.dp))
                            CartCheckoutPane(
                                cart = cart,
                                customers = customers,
                                selectedCustomer = selectedCustomer,
                                onSelectCustomer = { selectedCustomer = it },
                                discountInput = discountInput,
                                onDiscountChange = { discountInput = it },
                                paidInput = paidInput,
                                onPaidChange = { paidInput = it },
                                subtotal = subtotal,
                                netTotal = netTotal,
                                changeAmount = changeAmount,
                                creditAdded = creditAdded,
                                sym = sym,
                                strings = strings,
                                onUpdateQty = onUpdateQty,
                                onRemoveFromCart = onRemoveFromCart,
                                onClearCart = {
                                    onClearCart()
                                    discountInput = ""
                                    paidInput = ""
                                },
                                onCheckout = {
                                    onCheckout(discount, paidAmount, selectedCustomer)
                                    discountInput = ""
                                    paidInput = ""
                                    selectedCustomer = null
                                },
                                modifier = Modifier.fillMaxWidth().height(340.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            strings = strings,
            onBarcodeScanned = { code ->
                onBarcodeScanned(code)
                showScanner = false
            },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
private fun ProductPickerPane(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenScanner: () -> Unit,
    filteredProducts: List<ProductEntity>,
    sym: String,
    strings: AppStrings,
    onAddToCart: (ProductEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(strings.quickSearchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = onOpenScanner, modifier = Modifier.testTag("pos_scan_button")) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode, tint = MaterialTheme.colorScheme.primary)
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("pos_search_field")
        )
        Spacer(Modifier.height(8.dp))

        if (filteredProducts.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.PointOfSale,
                title = strings.noData,
                subtitle = if (strings.isArabic) "لا توجد منتجات مطابقة" else "No matching products"
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredProducts, key = { it.id }) { prod ->
                    val available = prod.quantity > 0
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = available) { onAddToCart(prod) }
                            .testTag("pos_product_${prod.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${prod.barcode.ifBlank { prod.code }} • ${prod.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    Formatters.formatMoney(prod.sellingPrice, sym),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StatusChip(
                                    text = if (available) "${if (strings.isArabic) "متوفر" else "Stock"}: ${prod.quantity}" else strings.outOfStock,
                                    containerColor = if (available) StatusSuccessContainer else StatusDangerContainer,
                                    contentColor = if (available) StatusSuccess else StatusDanger
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartCheckoutPane(
    cart: List<CartItemUi>,
    customers: List<CustomerEntity>,
    selectedCustomer: CustomerEntity?,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    discountInput: String,
    onDiscountChange: (String) -> Unit,
    paidInput: String,
    onPaidChange: (String) -> Unit,
    subtotal: Double,
    netTotal: Double,
    changeAmount: Double,
    creditAdded: Double,
    sym: String,
    strings: AppStrings,
    onUpdateQty: (Long, Int) -> Unit,
    onRemoveFromCart: (Long) -> Unit,
    onClearCart: () -> Unit,
    onCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var customerDropdownExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (cart.isEmpty()) {
            Text(
                text = strings.emptyCart,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            cart.forEach { line ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(line.product.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Formatters.formatMoney(line.lineTotal, sym), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.size(32.dp).clickable { onUpdateQty(line.product.id, line.quantity - 1) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Remove, contentDescription = "-", modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = "${line.quantity}",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(32.dp).clickable { onUpdateQty(line.product.id, line.quantity + 1) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Add, contentDescription = "+", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(onClick = { onRemoveFromCart(line.product.id) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = StatusDanger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = discountInput,
                    onValueChange = onDiscountChange,
                    label = { Text(strings.discount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = paidInput,
                    onValueChange = onPaidChange,
                    label = { Text(strings.paidAmount) },
                    placeholder = { Text("${netTotal.toInt()}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            ExposedDropdownMenuBox(
                expanded = customerDropdownExpanded,
                onExpandedChange = { customerDropdownExpanded = !customerDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = selectedCustomer?.name ?: strings.cashCustomer,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(strings.selectCustomer) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerDropdownExpanded) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = customerDropdownExpanded,
                    onDismissRequest = { customerDropdownExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.cashCustomer) },
                        onClick = {
                            onSelectCustomer(null)
                            customerDropdownExpanded = false
                        }
                    )
                    customers.forEach { c ->
                        DropdownMenuItem(
                            text = { Text("${c.name} (${c.phone})") },
                            onClick = {
                                onSelectCustomer(c)
                                customerDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${strings.subtotal}: ${Formatters.formatMoney(subtotal, sym)}", style = MaterialTheme.typography.bodySmall)
                if (creditAdded > 0) {
                    Text(
                        "${if (strings.isArabic) "دين مضاف" else "Debt"}: ${Formatters.formatMoney(creditAdded, sym)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusDanger,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        "${strings.changeAmount}: ${Formatters.formatMoney(changeAmount, sym)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusSuccess,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onClearCart,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (strings.isArabic) "إفراغ" else "Clear")
                }
                Button(
                    onClick = onCheckout,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("complete_sale_button")
                ) {
                    Text(strings.completeSale, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
