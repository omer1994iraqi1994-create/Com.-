package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiRepository
import com.example.data.ai.LocalVoiceCommandParser
import com.example.data.ai.PlaceholderAiRepository
import com.example.data.ai.VoiceAssistantResponse
import com.example.data.ai.VoiceIntent
import com.example.data.local.CartLineRequest
import com.example.data.local.CompletedSaleResult
import com.example.data.local.CustomerEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ProductSalesStat
import com.example.data.local.PurchaseInvoiceEntity
import com.example.data.local.PurchaseLineRequest
import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.StoreSettingsEntity
import com.example.data.local.SuperMarketDatabase
import com.example.data.local.SuperMarketRepository
import com.example.data.local.SupplierEntity
import com.example.data.local.UserAccountEntity
import com.example.util.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CartItemUi(
    val product: ProductEntity,
    val quantity: Int
) {
    val lineTotal: Double get() = product.sellingPrice * quantity
}

class SuperMarketViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = SuperMarketDatabase.getInstance(application)
    val repository = SuperMarketRepository(db)
    private val aiRepository: AiRepository = PlaceholderAiRepository()

    val products: StateFlow<List<ProductEntity>> = repository.products
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debtRecords: StateFlow<List<DebtRecordEntity>> = repository.debtRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<SaleInvoiceEntity>> = repository.invoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val saleItems: StateFlow<List<SaleItemEntity>> = repository.saleItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val productSalesStats: StateFlow<List<ProductSalesStat>> = repository.productSalesStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stockMovements: StateFlow<List<StockMovementEntity>> = repository.stockMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> = repository.suppliers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val purchases: StateFlow<List<PurchaseInvoiceEntity>> = repository.purchases
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val users: StateFlow<List<UserAccountEntity>> = repository.users
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<StoreSettingsEntity> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreSettingsEntity())

    private val _currentUser = MutableStateFlow<UserAccountEntity?>(null)
    val currentUser: StateFlow<UserAccountEntity?> = _currentUser.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _cart = MutableStateFlow<List<CartItemUi>>(emptyList())
    val cart: StateFlow<List<CartItemUi>> = _cart.asStateFlow()

    private val _lastCompletedSale = MutableStateFlow<CompletedSaleResult?>(null)
    val lastCompletedSale: StateFlow<CompletedSaleResult?> = _lastCompletedSale.asStateFlow()

    private val _voiceResponse = MutableStateFlow<VoiceAssistantResponse?>(null)
    val voiceResponse: StateFlow<VoiceAssistantResponse?> = _voiceResponse.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            val loadedUsers = repository.users.first()
            val loadedSettings = repository.settings.first()
            _currentUser.value = loadedUsers.firstOrNull { it.role == "MANAGER" } ?: loadedUsers.firstOrNull()
            _isLocked.value = loadedSettings.requirePinLock
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun unlockWithPin(user: UserAccountEntity, pin: String): Boolean {
        return if (user.pinCode == pin) {
            _currentUser.value = user
            _isLocked.value = false
            true
        } else {
            false
        }
    }

    fun switchActiveUser(user: UserAccountEntity) {
        _currentUser.value = user
    }

    fun lockApp() {
        _isLocked.value = true
    }

    fun verifyManagerPin(pin: String): Boolean =
        users.value.any { it.role == "MANAGER" && it.active && it.pinCode == pin }

    fun toggleLanguage() {
        val current = settings.value
        val next = if (current.language == "AR") "EN" else "AR"
        saveSettings(current.copy(language = next))
    }

    fun cycleDarkMode() {
        val current = settings.value
        val next = when (current.darkMode) {
            "LIGHT" -> "DARK"
            "DARK" -> "SYSTEM"
            else -> "LIGHT"
        }
        saveSettings(current.copy(darkMode = next))
    }

    // --- Products ---
    fun saveProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.saveProduct(product)
            _snackbarMessage.value = if (settings.value.language == "AR") "تم حفظ المنتج بنجاح" else "Product saved"
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            _snackbarMessage.value = if (settings.value.language == "AR") "تم حذف المنتج" else "Product deleted"
        }
    }

    fun adjustStock(productId: Long, delta: Int, type: String, note: String) {
        viewModelScope.launch {
            repository.adjustStock(productId, delta, type, note)
            _snackbarMessage.value = if (settings.value.language == "AR") "تم تحديث المخزون" else "Stock updated"
        }
    }

    // --- POS & Cart ---
    fun addToCart(product: ProductEntity) {
        if (product.quantity <= 0) {
            _snackbarMessage.value = if (settings.value.language == "AR") "المنتج نافد من المخزون!" else "Product is out of stock!"
            return
        }
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val existing = current[idx]
            if (existing.quantity + 1 > product.quantity) {
                _snackbarMessage.value = if (settings.value.language == "AR") "الكمية المطلوبة تتجاوز المخزون المتاح" else "Exceeds available stock"
                return
            }
            current[idx] = existing.copy(quantity = existing.quantity + 1)
        } else {
            current.add(CartItemUi(product, 1))
        }
        _cart.value = current
    }

    fun addBarcodeToCart(barcode: String): Boolean {
        val match = products.value.firstOrNull {
            it.barcode.equals(barcode.trim(), ignoreCase = true) ||
                it.code.equals(barcode.trim(), ignoreCase = true)
        }
        return if (match != null) {
            addToCart(match)
            true
        } else {
            _snackbarMessage.value = if (settings.value.language == "AR") "لم يتم العثور على منتج بهذا الباركود: $barcode" else "No product found for barcode: $barcode"
            false
        }
    }

    fun updateCartQuantity(productId: Long, newQty: Int) {
        if (newQty <= 0) {
            removeFromCart(productId)
            return
        }
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == productId }
        if (idx >= 0) {
            val maxQty = current[idx].product.quantity
            if (newQty > maxQty) {
                _snackbarMessage.value = if (settings.value.language == "AR") "الحد الأقصى المتوفر هو $maxQty" else "Max available is $maxQty"
                return
            }
            current[idx] = current[idx].copy(quantity = newQty)
            _cart.value = current
        }
    }

    fun removeFromCart(productId: Long) {
        _cart.value = _cart.value.filterNot { it.product.id == productId }
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun checkoutCart(discount: Double, paidAmount: Double, customer: CustomerEntity?) {
        val items = _cart.value
        if (items.isEmpty()) return
        val cashierName = _currentUser.value?.displayName ?: "الكاشير"
        viewModelScope.launch {
            val result = repository.completeSale(
                cartLines = items.map { CartLineRequest(it.product, it.quantity) },
                discount = discount,
                paidAmount = paidAmount,
                customer = customer,
                cashierName = cashierName
            )
            _cart.value = emptyList()
            _lastCompletedSale.value = result
        }
    }

    fun dismissCompletedSale() {
        _lastCompletedSale.value = null
    }

    suspend fun getSaleItems(invoiceId: Long): List<SaleItemEntity> =
        repository.getSaleItemsForInvoice(invoiceId)

    // --- Customers & Debts ---
    fun saveCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.saveCustomer(customer)
            _snackbarMessage.value = if (settings.value.language == "AR") "تم حفظ بيانات الزبون" else "Customer saved"
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.deleteCustomer(customer)
        }
    }

    fun recordCustomerDebt(customerId: Long, isPayment: Boolean, amount: Double, note: String, dueDateMillis: Long? = null) {
        viewModelScope.launch {
            repository.recordCustomerDebtTransaction(customerId, isPayment, amount, note, dueDateMillis)
            _snackbarMessage.value = if (settings.value.language == "AR") "تم تسجيل العملية المالية بنجاح" else "Transaction recorded"
        }
    }

    // --- Expenses ---
    fun saveExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            val createdBy = _currentUser.value?.displayName ?: "المدير"
            repository.saveExpense(expense.copy(createdBy = expense.createdBy.ifBlank { createdBy }))
            _snackbarMessage.value = if (settings.value.language == "AR") "تم حفظ المصروف" else "Expense saved"
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
            _snackbarMessage.value = if (settings.value.language == "AR") "تم حذف المصروف" else "Expense deleted"
        }
    }

    // --- Suppliers & Purchases ---
    fun saveSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            repository.saveSupplier(supplier)
            _snackbarMessage.value = if (settings.value.language == "AR") "تم حفظ المورد" else "Supplier saved"
        }
    }

    fun deleteSupplier(supplier: SupplierEntity) {
        viewModelScope.launch { repository.deleteSupplier(supplier) }
    }

    fun recordPurchase(supplier: SupplierEntity, lines: List<PurchaseLineRequest>, paidAmount: Double) {
        viewModelScope.launch {
            repository.recordPurchaseInvoice(supplier, lines, paidAmount)
            _snackbarMessage.value = if (settings.value.language == "AR") "تم تسجيل فاتورة الشراء وتحديث المخزون" else "Purchase recorded & stock updated"
        }
    }

    fun paySupplier(supplierId: Long, amount: Double) {
        viewModelScope.launch {
            repository.paySupplierDebt(supplierId, amount)
            _snackbarMessage.value = if (settings.value.language == "AR") "تم تسجيل تسديد المورد" else "Supplier payment recorded"
        }
    }

    // --- Users & Settings ---
    fun saveUser(user: UserAccountEntity) {
        viewModelScope.launch {
            repository.saveUser(user)
            if (_currentUser.value?.id == user.id) {
                _currentUser.value = user
            }
            _snackbarMessage.value = if (settings.value.language == "AR") "تم تحديث المستخدم" else "User saved"
        }
    }

    fun deleteUser(user: UserAccountEntity) {
        viewModelScope.launch {
            repository.deleteUser(user)
        }
    }

    fun saveSettings(newSettings: StoreSettingsEntity) {
        viewModelScope.launch {
            repository.saveSettings(newSettings)
        }
    }

    // --- Backup & Demo Data ---
    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun restoreBackupJson(json: String) {
        viewModelScope.launch {
            try {
                repository.restoreBackupJson(json)
                _snackbarMessage.value = if (settings.value.language == "AR") "تمت استعادة النسخة الاحتياطية بنجاح" else "Backup restored successfully"
            } catch (e: Exception) {
                _snackbarMessage.value = if (settings.value.language == "AR") "ملف النسخة الاحتياطية غير صالح" else "Invalid backup file"
            }
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            repository.loadDemoData()
            _snackbarMessage.value = if (settings.value.language == "AR") "تم تحميل البيانات التجريبية بنجاح" else "Sample store data loaded"
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllStoreData()
            _cart.value = emptyList()
            _snackbarMessage.value = if (settings.value.language == "AR") "تم مسح جميع بيانات المتجر" else "Store data cleared"
        }
    }

    // --- Smart Voice Assistant ---
    fun clearVoiceResponse() {
        _voiceResponse.value = null
    }

    fun processVoiceCommand(transcript: String) {
        if (transcript.isBlank()) return
        viewModelScope.launch {
            val isAr = settings.value.language == "AR"
            val sym = settings.value.currencySymbol
            val intent = LocalVoiceCommandParser.parse(transcript)

            when (intent) {
                is VoiceIntent.SearchProduct -> {
                    val matches = products.value.filter {
                        it.name.contains(intent.query, ignoreCase = true) ||
                            it.barcode.contains(intent.query, ignoreCase = true) ||
                            it.category.contains(intent.query, ignoreCase = true)
                    }
                    val reply = if (matches.isEmpty()) {
                        if (isAr) "لم أجد منتجات مطابقة لـ \"${intent.query}\"." else "No products found matching \"${intent.query}\"."
                    } else {
                        if (isAr) "وجدت ${matches.size} منتج مطابق لـ \"${intent.query}\":" else "Found ${matches.size} matching product(s):"
                    }
                    _voiceResponse.value = VoiceAssistantResponse(transcript, reply, matchedProducts = matches)
                }

                is VoiceIntent.AddProduct -> {
                    val code = "V-${System.currentTimeMillis() % 10000}"
                    val newProduct = ProductEntity(
                        code = code,
                        barcode = (6291000000000L + (System.currentTimeMillis() % 999999)).toString(),
                        name = intent.name,
                        category = if (isAr) "عام" else "General",
                        purchasePrice = (intent.price * 0.8),
                        sellingPrice = intent.price,
                        quantity = intent.quantity,
                        minStockAlert = 5
                    )
                    val id = repository.saveProduct(newProduct)
                    val saved = newProduct.copy(id = id)
                    val reply = if (isAr) {
                        "تمت إضافة المنتج \"${intent.name}\" بسعر ${Formatters.formatMoney(intent.price, sym)} والكمية ${intent.quantity} إلى المخزن."
                    } else {
                        "Added product \"${intent.name}\" at ${Formatters.formatMoney(intent.price, sym)} (Qty: ${intent.quantity})."
                    }
                    _voiceResponse.value = VoiceAssistantResponse(
                        transcript,
                        reply,
                        matchedProducts = listOf(saved),
                        actionPerformed = true
                    )
                }

                is VoiceIntent.QueryTodaySales -> {
                    val startToday = Formatters.startOfTodayMillis()
                    val todayInvs = invoices.value.filter { it.timestamp >= startToday }
                    val totalSales = todayInvs.sumOf { it.total }
                    val totalProfit = todayInvs.sumOf { it.profit }
                    val reply = if (isAr) {
                        "إجمالي مبيعات اليوم: ${Formatters.formatMoney(totalSales, sym)} (${todayInvs.size} فاتورة)، بصافي ربح مبدئي ${Formatters.formatMoney(totalProfit, sym)}."
                    } else {
                        "Today's sales: ${Formatters.formatMoney(totalSales, sym)} across ${todayInvs.size} invoice(s), profit ${Formatters.formatMoney(totalProfit, sym)}."
                    }
                    _voiceResponse.value = VoiceAssistantResponse(transcript, reply)
                }

                is VoiceIntent.QueryTotalDebts -> {
                    val totalDebt = customers.value.sumOf { it.totalDebt }
                    val debtorsCount = customers.value.count { it.totalDebt > 0 }
                    val reply = if (isAr) {
                        "إجمالي الديون المستحقة لدى $debtorsCount زبائن هو ${Formatters.formatMoney(totalDebt, sym)}."
                    } else {
                        "Total customer debts across $debtorsCount customer(s): ${Formatters.formatMoney(totalDebt, sym)}."
                    }
                    _voiceResponse.value = VoiceAssistantResponse(transcript, reply, matchedCustomers = customers.value.filter { it.totalDebt > 0 })
                }

                is VoiceIntent.SearchCustomer -> {
                    val matches = customers.value.filter {
                        it.name.contains(intent.query, ignoreCase = true) || it.phone.contains(intent.query)
                    }
                    val reply = if (matches.isEmpty()) {
                        if (isAr) "لم أجد زبوناً باسم \"${intent.query}\"." else "No customer found matching \"${intent.query}\"."
                    } else {
                        if (isAr) "تم العثور على ${matches.size} زبون:" else "Found ${matches.size} customer(s):"
                    }
                    _voiceResponse.value = VoiceAssistantResponse(transcript, reply, matchedCustomers = matches)
                }

                is VoiceIntent.RecordExpense -> {
                    if (intent.amount <= 0.0) {
                        val reply = if (isAr) "يرجى تحديد مبلغ المصروف مثل: سجل مصروف كهرباء 25000" else "Please specify an amount, e.g.: record expense electricity 25000"
                        _voiceResponse.value = VoiceAssistantResponse(transcript, reply)
                    } else {
                        repository.saveExpense(
                            ExpenseEntity(
                                category = intent.category,
                                amount = intent.amount,
                                dateMillis = System.currentTimeMillis(),
                                notes = if (isAr) "سُجل عبر المساعد الصوتي" else "Recorded via Voice Assistant",
                                createdBy = _currentUser.value?.displayName ?: "User"
                            )
                        )
                        val reply = if (isAr) {
                            "تم تسجيل مصروف \"${intent.category}\" بمبلغ ${Formatters.formatMoney(intent.amount, sym)} بنجاح."
                        } else {
                            "Recorded expense \"${intent.category}\" of ${Formatters.formatMoney(intent.amount, sym)}."
                        }
                        _voiceResponse.value = VoiceAssistantResponse(transcript, reply, actionPerformed = true)
                    }
                }

                is VoiceIntent.GeneralInsight -> {
                    val startToday = Formatters.startOfTodayMillis()
                    val todaySales = invoices.value.filter { it.timestamp >= startToday }.sumOf { it.total }
                    val totalDebts = customers.value.sumOf { it.totalDebt }
                    val lowStockCount = products.value.count { it.quantity <= it.minStockAlert }
                    val reply = aiRepository.generateStoreInsight(
                        prompt = intent.prompt,
                        todaySales = todaySales,
                        totalDebts = totalDebts,
                        lowStockCount = lowStockCount,
                        currencySymbol = sym,
                        isArabic = isAr
                    )
                    _voiceResponse.value = VoiceAssistantResponse(
                        transcript,
                        reply,
                        isPlaceholderCloudAi = !aiRepository.isFirebaseAiEnabled
                    )
                }
            }
        }
    }
}
