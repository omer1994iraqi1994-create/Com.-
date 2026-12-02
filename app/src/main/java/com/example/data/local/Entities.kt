package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String = "",
    val barcode: String = "",
    val name: String = "",
    val category: String = "",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val quantity: Int = 0,
    val minStockAlert: Int = 5,
    val expiryDateMillis: Long? = null,
    val manufacturer: String = "",
    val imageUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val phone: String = "",
    val notes: String = "",
    val totalDebt: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "debt_records")
data class DebtRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val customerName: String = "",
    val type: String = "DEBT", // DEBT or PAYMENT
    val amount: Double = 0.0,
    val remainingAfter: Double = 0.0,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val dueDateMillis: Long? = null
)

@Serializable
@Entity(tableName = "sale_invoices")
data class SaleInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String = "",
    val customerId: Long? = null,
    val customerName: String = "",
    val cashierName: String = "",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val total: Double = 0.0,
    val paidAmount: Double = 0.0,
    val changeAmount: Double = 0.0,
    val debtAdded: Double = 0.0,
    val totalCost: Double = 0.0,
    val profit: Double = 0.0,
    val paymentType: String = "CASH", // CASH, PARTIAL, CREDIT
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "sale_items")
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val productId: Long,
    val productName: String = "",
    val barcode: String = "",
    val quantity: Int = 1,
    val unitPrice: Double = 0.0,
    val unitCost: Double = 0.0,
    val lineTotal: Double = 0.0
)

@Serializable
@Entity(tableName = "stock_movements")
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productName: String = "",
    val type: String = "IN", // IN, OUT, SALE, PURCHASE, ADJUST
    val quantityDelta: Int = 0,
    val quantityAfter: Int = 0,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String = "",
    val amount: Double = 0.0,
    val dateMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val createdBy: String = ""
)

@Serializable
@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val totalOwed: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "purchase_invoices")
data class PurchaseInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val supplierId: Long,
    val supplierName: String = "",
    val invoiceNumber: String = "",
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val itemsSummary: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "user_accounts")
data class UserAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String = "",
    val displayName: String = "",
    val role: String = "CASHIER", // MANAGER or CASHIER
    val pinCode: String = "0000",
    val canViewReports: Boolean = false,
    val canManageInventory: Boolean = true,
    val canManageSettings: Boolean = false,
    val active: Boolean = true
)

@Serializable
@Entity(tableName = "store_settings")
data class StoreSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val storeName: String = "سوبر ماركت البركة",
    val logoUri: String? = null,
    val currencyCode: String = "IQD",
    val currencySymbol: String = "د.ع",
    val invoicePaperSize: String = "MM80", // MM58, MM80, A4
    val printerHeader: String = "أهلاً بكم - جودة وأسعار تنافسية",
    val printerFooter: String = "شكراً لتسوقكم معنا!",
    val autoPrint: Boolean = false,
    val requirePinLock: Boolean = false,
    val darkMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    val language: String = "AR" // AR, EN
)

data class ProductSalesStat(
    val productId: Long,
    val productName: String,
    val totalSold: Int,
    val totalRevenue: Double
)

@Serializable
data class FullDatabaseBackup(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val products: List<ProductEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val debtRecords: List<DebtRecordEntity> = emptyList(),
    val saleInvoices: List<SaleInvoiceEntity> = emptyList(),
    val saleItems: List<SaleItemEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val suppliers: List<SupplierEntity> = emptyList(),
    val purchaseInvoices: List<PurchaseInvoiceEntity> = emptyList(),
    val userAccounts: List<UserAccountEntity> = emptyList(),
    val storeSettings: StoreSettingsEntity? = null
)
