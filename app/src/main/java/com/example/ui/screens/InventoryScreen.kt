package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.local.ProductSalesStat
import com.example.data.local.StockMovementEntity
import com.example.data.local.StoreSettingsEntity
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    products: List<ProductEntity>,
    salesStats: List<ProductSalesStat>,
    movements: List<StockMovementEntity>,
    settings: StoreSettingsEntity,
    strings: AppStrings,
    onAdjustStock: (productId: Long, delta: Int, type: String, note: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var adjustingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var adjustIsIncoming by remember { mutableStateOf(true) }

    val soonMs = remember { System.currentTimeMillis() + 30L * 86_400_000L }
    val sortedProducts = remember(products) {
        products.sortedWith(compareBy<ProductEntity> { it.quantity }.thenBy { it.expiryDateMillis ?: Long.MAX_VALUE })
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(strings.inventory, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        val tabs = listOf(
            if (strings.isArabic) "المخزون والتنبيهات" else "Stock & Alerts",
            if (strings.isArabic) "الأكثر مبيعاً" else "Best Selling",
            if (strings.isArabic) "سجل الحركة" else "Movements"
        )
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                if (sortedProducts.isEmpty()) {
                    EmptyStateView(Icons.Default.Inventory2, strings.noData, "")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(sortedProducts, key = { it.id }) { prod ->
                            val isOut = prod.quantity <= 0
                            val isLow = prod.quantity in 1..prod.minStockAlert
                            val isExpiring = prod.expiryDateMillis != null && prod.expiryDateMillis <= soonMs

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(prod.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusChip(
                                                text = "${if (strings.isArabic) "المتوفر" else "Qty"}: ${prod.quantity}",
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
                                            if (isExpiring && prod.expiryDateMillis != null) {
                                                StatusChip(
                                                    text = "${if (strings.isArabic) "ينتهي" else "Exp"}: ${Formatters.formatDate(prod.expiryDateMillis)}",
                                                    containerColor = StatusDangerContainer,
                                                    contentColor = StatusDanger
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            adjustingProduct = prod
                                            adjustIsIncoming = false
                                        }
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Stock Out", tint = StatusDanger)
                                    }
                                    IconButton(
                                        onClick = {
                                            adjustingProduct = prod
                                            adjustIsIncoming = true
                                        },
                                        modifier = Modifier.testTag("stock_in_${prod.id}")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Stock In", tint = StatusSuccess)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (salesStats.isEmpty()) {
                    EmptyStateView(Icons.Default.TrendingUp, strings.noData, "")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(salesStats) { stat ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(stat.productName, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${if (strings.isArabic) "الكمية المباعة" else "Units Sold"}: ${stat.totalSold}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        Formatters.formatMoney(stat.totalRevenue, settings.currencySymbol),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (movements.isEmpty()) {
                    EmptyStateView(Icons.Default.History, strings.noData, "")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(movements, key = { it.id }) { mov ->
                            val positive = mov.quantityDelta >= 0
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
                                        Text(mov.productName, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${mov.note} • ${Formatters.formatDateTime(mov.timestamp)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        StatusChip(
                                            text = "${if (positive) "+" else ""}${mov.quantityDelta} (${mov.type})",
                                            containerColor = if (positive) StatusSuccessContainer else StatusWarningContainer,
                                            contentColor = if (positive) StatusSuccess else StatusWarning
                                        )
                                        Text(
                                            "${if (strings.isArabic) "الرصيد" else "Bal"}: ${mov.quantityAfter}",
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

    adjustingProduct?.let { prod ->
        var qtyInput by remember { mutableStateOf("10") }
        var noteInput by remember { mutableStateOf(if (adjustIsIncoming) (if (strings.isArabic) "بضاعة واردة" else "Incoming stock") else (if (strings.isArabic) "سحب / تالف" else "Outgoing stock")) }

        AlertDialog(
            onDismissRequest = { adjustingProduct = null },
            title = {
                Text(
                    if (adjustIsIncoming) {
                        if (strings.isArabic) "إضافة بضاعة واردة - ${prod.name}" else "Stock In - ${prod.name}"
                    } else {
                        if (strings.isArabic) "إخراج من المخزون - ${prod.name}" else "Stock Out - ${prod.name}"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = { Text(if (strings.isArabic) "الكمية" else "Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text(if (strings.isArabic) "الملاحظات" else "Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val qty = qtyInput.toIntOrNull() ?: 0
                        if (qty > 0) {
                            onAdjustStock(
                                prod.id,
                                if (adjustIsIncoming) qty else -qty,
                                if (adjustIsIncoming) "IN" else "OUT",
                                noteInput
                            )
                        }
                        adjustingProduct = null
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { adjustingProduct = null }) { Text(strings.cancel) }
            }
        )
    }
}
