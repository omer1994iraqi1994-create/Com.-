package com.example.data.local

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CartLineRequest(
    val product: ProductEntity,
    val quantity: Int
)

data class PurchaseLineRequest(
    val product: ProductEntity,
    val quantity: Int,
    val unitCost: Double
)

data class CompletedSaleResult(
    val invoice: SaleInvoiceEntity,
    val items: List<SaleItemEntity>
)

class SuperMarketRepository(private val db: SuperMarketDatabase) {
    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val debtDao = db.debtDao()
    private val saleDao = db.saleDao()
    private val stockDao = db.stockMovementDao()
    private val expenseDao = db.expenseDao()
    private val supplierDao = db.supplierDao()
    private val userSettingsDao = db.userAndSettingsDao()

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val products: Flow<List<ProductEntity>> = productDao.observeAll()
    val customers: Flow<List<CustomerEntity>> = customerDao.observeAll()
    val debtRecords: Flow<List<DebtRecordEntity>> = debtDao.observeAll()
    val invoices: Flow<List<SaleInvoiceEntity>> = saleDao.observeAllInvoices()
    val saleItems: Flow<List<SaleItemEntity>> = saleDao.observeAllSaleItems()
    val productSalesStats: Flow<List<ProductSalesStat>> = saleDao.observeProductSalesStats()
    val stockMovements: Flow<List<StockMovementEntity>> = stockDao.observeAll()
    val expenses: Flow<List<ExpenseEntity>> = expenseDao.observeAll()
    val suppliers: Flow<List<SupplierEntity>> = supplierDao.observeAll()
    val purchases: Flow<List<PurchaseInvoiceEntity>> = supplierDao.observePurchases()
    val users: Flow<List<UserAccountEntity>> = userSettingsDao.observeUsers()
    val settings: Flow<StoreSettingsEntity> = userSettingsDao.observeSettings().map {
        it ?: StoreSettingsEntity()
    }

    suspend fun ensureInitialized() {
        db.withTransaction {
            if (userSettingsDao.getSettings() == null) {
                userSettingsDao.saveSettings(StoreSettingsEntity())
            }
            if (userSettingsDao.getUsers().isEmpty()) {
                userSettingsDao.insertUsers(
                    listOf(
                        UserAccountEntity(
                            username = "manager",
                            displayName = "المدير العام",
                            role = "MANAGER",
                            pinCode = "1234",
                            canViewReports = true,
                            canManageInventory = true,
                            canManageSettings = true,
                            active = true
                        ),
                        UserAccountEntity(
                            username = "cashier",
                            displayName = "الكاشير",
                            role = "CASHIER",
                            pinCode = "0000",
                            canViewReports = false,
                            canManageInventory = true,
                            canManageSettings = false,
                            active = true
                        )
                    )
                )
            }
            if (productDao.getAll().isEmpty() && saleDao.getAllInvoices().isEmpty()) {
                seedDemoDataInternal()
            }
        }
    }

    suspend fun saveProduct(product: ProductEntity): Long {
        val now = System.currentTimeMillis()
        return if (product.id == 0L) {
            val insertedId = productDao.insert(product.copy(createdAt = now, updatedAt = now))
            if (product.quantity > 0) {
                stockDao.insert(
                    StockMovementEntity(
                        productId = insertedId,
                        productName = product.name,
                        type = "IN",
                        quantityDelta = product.quantity,
                        quantityAfter = product.quantity,
                        note = "رصيد افتتاحي للمنتج",
                        timestamp = now
                    )
                )
            }
            insertedId
        } else {
            val existing = productDao.getById(product.id)
            productDao.update(product.copy(updatedAt = now))
            if (existing != null && existing.quantity != product.quantity) {
                stockDao.insert(
                    StockMovementEntity(
                        productId = product.id,
                        productName = product.name,
                        type = "ADJUST",
                        quantityDelta = product.quantity - existing.quantity,
                        quantityAfter = product.quantity,
                        note = "تعديل الكمية من إدارة المنتجات",
                        timestamp = now
                    )
                )
            }
            product.id
        }
    }

    suspend fun deleteProduct(product: ProductEntity) = productDao.delete(product)

    suspend fun findProductByBarcode(barcode: String): ProductEntity? =
        productDao.findByBarcodeOrCode(barcode.trim())

    suspend fun adjustStock(productId: Long, delta: Int, type: String, note: String) {
        db.withTransaction {
            val product = productDao.getById(productId) ?: return@withTransaction
            val newQty = (product.quantity + delta).coerceAtLeast(0)
            val actualDelta = newQty - product.quantity
            productDao.update(product.copy(quantity = newQty, updatedAt = System.currentTimeMillis()))
            stockDao.insert(
                StockMovementEntity(
                    productId = product.id,
                    productName = product.name,
                    type = type,
                    quantityDelta = actualDelta,
                    quantityAfter = newQty,
                    note = note.ifBlank { type },
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun completeSale(
        cartLines: List<CartLineRequest>,
        discount: Double,
        paidAmount: Double,
        customer: CustomerEntity?,
        cashierName: String
    ): CompletedSaleResult {
        require(cartLines.isNotEmpty()) { "Cart is empty" }
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val subtotal = cartLines.sumOf { it.product.sellingPrice * it.quantity }
            val safeDiscount = discount.coerceIn(0.0, subtotal)
            val netTotal = (subtotal - safeDiscount).coerceAtLeast(0.0)
            val safePaid = paidAmount.coerceAtLeast(0.0)
            val change = (safePaid - netTotal).coerceAtLeast(0.0)
            val debtAdded = if (customer != null && safePaid < netTotal) (netTotal - safePaid) else 0.0
            val paymentType = when {
                debtAdded <= 0.0 -> "CASH"
                safePaid <= 0.0 -> "CREDIT"
                else -> "PARTIAL"
            }

            var totalCost = 0.0
            val preparedItems = mutableListOf<SaleItemEntity>()
            for (line in cartLines) {
                val fresh = productDao.getById(line.product.id) ?: line.product
                val qty = line.quantity.coerceAtLeast(1)
                val newQty = (fresh.quantity - qty).coerceAtLeast(0)
                productDao.update(fresh.copy(quantity = newQty, updatedAt = now))
                totalCost += fresh.purchasePrice * qty

                stockDao.insert(
                    StockMovementEntity(
                        productId = fresh.id,
                        productName = fresh.name,
                        type = "SALE",
                        quantityDelta = -qty,
                        quantityAfter = newQty,
                        note = "بيع كاشير",
                        timestamp = now
                    )
                )
            }

            val profit = netTotal - totalCost
            val datePrefix = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
            val suffix = (now % 10000).toString().padStart(4, '0')
            val invoiceNumber = "INV-$datePrefix-$suffix"

            val invoice = SaleInvoiceEntity(
                invoiceNumber = invoiceNumber,
                customerId = customer?.id,
                customerName = customer?.name ?: "زبون نقدي",
                cashierName = cashierName,
                subtotal = subtotal,
                discount = safeDiscount,
                total = netTotal,
                paidAmount = safePaid,
                changeAmount = change,
                debtAdded = debtAdded,
                totalCost = totalCost,
                profit = profit,
                paymentType = paymentType,
                timestamp = now
            )
            val invoiceId = saleDao.insertInvoice(invoice)
            val savedInvoice = invoice.copy(id = invoiceId)

            for (line in cartLines) {
                preparedItems += SaleItemEntity(
                    invoiceId = invoiceId,
                    productId = line.product.id,
                    productName = line.product.name,
                    barcode = line.product.barcode,
                    quantity = line.quantity,
                    unitPrice = line.product.sellingPrice,
                    unitCost = line.product.purchasePrice,
                    lineTotal = line.product.sellingPrice * line.quantity
                )
            }
            saleDao.insertItems(preparedItems)

            if (customer != null && debtAdded > 0.0) {
                val freshCustomer = customerDao.getById(customer.id) ?: customer
                val updatedDebt = freshCustomer.totalDebt + debtAdded
                customerDao.update(freshCustomer.copy(totalDebt = updatedDebt))
                debtDao.insert(
                    DebtRecordEntity(
                        customerId = freshCustomer.id,
                        customerName = freshCustomer.name,
                        type = "DEBT",
                        amount = debtAdded,
                        remainingAfter = updatedDebt,
                        note = "متبقي فاتورة $invoiceNumber",
                        timestamp = now
                    )
                )
            }

            CompletedSaleResult(savedInvoice, preparedItems)
        }
    }

    suspend fun getSaleItemsForInvoice(invoiceId: Long): List<SaleItemEntity> =
        saleDao.getItemsForInvoice(invoiceId)

    suspend fun saveCustomer(customer: CustomerEntity): Long =
        if (customer.id == 0L) customerDao.insert(customer) else {
            customerDao.update(customer)
            customer.id
        }

    suspend fun deleteCustomer(customer: CustomerEntity) = customerDao.delete(customer)

    suspend fun recordCustomerDebtTransaction(
        customerId: Long,
        isPayment: Boolean,
        amount: Double,
        note: String,
        dueDateMillis: Long? = null
    ) {
        if (amount <= 0.0) return
        db.withTransaction {
            val customer = customerDao.getById(customerId) ?: return@withTransaction
            val newBalance = if (isPayment) {
                (customer.totalDebt - amount).coerceAtLeast(0.0)
            } else {
                customer.totalDebt + amount
            }
            customerDao.update(customer.copy(totalDebt = newBalance))
            debtDao.insert(
                DebtRecordEntity(
                    customerId = customer.id,
                    customerName = customer.name,
                    type = if (isPayment) "PAYMENT" else "DEBT",
                    amount = amount,
                    remainingAfter = newBalance,
                    note = note.ifBlank { if (isPayment) "تسديد دفعة" else "تسجيل دين" },
                    timestamp = System.currentTimeMillis(),
                    dueDateMillis = dueDateMillis
                )
            )
        }
    }

    suspend fun saveExpense(expense: ExpenseEntity): Long =
        if (expense.id == 0L) expenseDao.insert(expense) else {
            expenseDao.update(expense)
            expense.id
        }

    suspend fun deleteExpense(expense: ExpenseEntity) = expenseDao.delete(expense)

    suspend fun saveSupplier(supplier: SupplierEntity): Long =
        if (supplier.id == 0L) supplierDao.insert(supplier) else {
            supplierDao.update(supplier)
            supplier.id
        }

    suspend fun deleteSupplier(supplier: SupplierEntity) = supplierDao.delete(supplier)

    suspend fun recordPurchaseInvoice(
        supplier: SupplierEntity,
        lines: List<PurchaseLineRequest>,
        paidAmount: Double
    ) {
        if (lines.isEmpty()) return
        db.withTransaction {
            val now = System.currentTimeMillis()
            val totalAmount = lines.sumOf { it.unitCost * it.quantity }
            val safePaid = paidAmount.coerceIn(0.0, totalAmount)
            val remaining = (totalAmount - safePaid).coerceAtLeast(0.0)
            val summary = lines.joinToString(" • ") { "${it.product.name} (${it.quantity})" }
            val invNo = "PUR-${SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))}-${(now % 1000).toString().padStart(3, '0')}"

            for (line in lines) {
                val fresh = productDao.getById(line.product.id) ?: line.product
                val newQty = fresh.quantity + line.quantity
                productDao.update(
                    fresh.copy(
                        quantity = newQty,
                        purchasePrice = line.unitCost,
                        updatedAt = now
                    )
                )
                stockDao.insert(
                    StockMovementEntity(
                        productId = fresh.id,
                        productName = fresh.name,
                        type = "PURCHASE",
                        quantityDelta = line.quantity,
                        quantityAfter = newQty,
                        note = "شراء من ${supplier.name} ($invNo)",
                        timestamp = now
                    )
                )
            }

            val freshSupplier = supplierDao.getById(supplier.id) ?: supplier
            supplierDao.update(freshSupplier.copy(totalOwed = freshSupplier.totalOwed + remaining))
            supplierDao.insertPurchase(
                PurchaseInvoiceEntity(
                    supplierId = supplier.id,
                    supplierName = supplier.name,
                    invoiceNumber = invNo,
                    totalAmount = totalAmount,
                    paidAmount = safePaid,
                    remainingAmount = remaining,
                    itemsSummary = summary,
                    timestamp = now
                )
            )
        }
    }

    suspend fun paySupplierDebt(supplierId: Long, amount: Double) {
        if (amount <= 0.0) return
        db.withTransaction {
            val supplier = supplierDao.getById(supplierId) ?: return@withTransaction
            val remaining = (supplier.totalOwed - amount).coerceAtLeast(0.0)
            supplierDao.update(supplier.copy(totalOwed = remaining))
        }
    }

    suspend fun saveUser(user: UserAccountEntity): Long =
        if (user.id == 0L) userSettingsDao.insertUser(user) else {
            userSettingsDao.updateUser(user)
            user.id
        }

    suspend fun deleteUser(user: UserAccountEntity) = userSettingsDao.deleteUser(user)

    suspend fun saveSettings(settings: StoreSettingsEntity) = userSettingsDao.saveSettings(settings)

    suspend fun exportBackupJson(): String {
        val backup = FullDatabaseBackup(
            products = productDao.getAll(),
            customers = customerDao.getAll(),
            debtRecords = debtDao.getAll(),
            saleInvoices = saleDao.getAllInvoices(),
            saleItems = saleDao.getAllSaleItems(),
            stockMovements = stockDao.getAll(),
            expenses = expenseDao.getAll(),
            suppliers = supplierDao.getAll(),
            purchaseInvoices = supplierDao.getAllPurchases(),
            userAccounts = userSettingsDao.getUsers(),
            storeSettings = userSettingsDao.getSettings()
        )
        return json.encodeToString(FullDatabaseBackup.serializer(), backup)
    }

    suspend fun restoreBackupJson(rawJson: String) {
        val backup = json.decodeFromString(FullDatabaseBackup.serializer(), rawJson)
        db.withTransaction {
            clearAllDataInternal()
            if (backup.products.isNotEmpty()) productDao.insertAll(backup.products)
            if (backup.customers.isNotEmpty()) customerDao.insertAll(backup.customers)
            if (backup.debtRecords.isNotEmpty()) debtDao.insertAll(backup.debtRecords)
            if (backup.saleInvoices.isNotEmpty()) saleDao.insertInvoices(backup.saleInvoices)
            if (backup.saleItems.isNotEmpty()) saleDao.insertItems(backup.saleItems)
            if (backup.stockMovements.isNotEmpty()) stockDao.insertAll(backup.stockMovements)
            if (backup.expenses.isNotEmpty()) expenseDao.insertAll(backup.expenses)
            if (backup.suppliers.isNotEmpty()) supplierDao.insertAll(backup.suppliers)
            if (backup.purchaseInvoices.isNotEmpty()) supplierDao.insertPurchases(backup.purchaseInvoices)
            if (backup.userAccounts.isNotEmpty()) userSettingsDao.insertUsers(backup.userAccounts)
            backup.storeSettings?.let { userSettingsDao.saveSettings(it) }
        }
    }

    suspend fun loadDemoData() {
        db.withTransaction {
            clearAllDataInternal()
            seedDemoDataInternal()
            if (userSettingsDao.getUsers().isEmpty()) {
                userSettingsDao.insertUsers(
                    listOf(
                        UserAccountEntity(
                            username = "manager",
                            displayName = "المدير العام",
                            role = "MANAGER",
                            pinCode = "1234",
                            canViewReports = true,
                            canManageInventory = true,
                            canManageSettings = true
                        ),
                        UserAccountEntity(
                            username = "cashier",
                            displayName = "الكاشير",
                            role = "CASHIER",
                            pinCode = "0000",
                            canViewReports = false,
                            canManageInventory = true,
                            canManageSettings = false
                        )
                    )
                )
            }
        }
    }

    suspend fun clearAllStoreData() {
        db.withTransaction {
            clearAllDataInternal()
        }
    }

    private suspend fun clearAllDataInternal() {
        saleDao.deleteAllItems()
        saleDao.deleteAllInvoices()
        debtDao.deleteAll()
        stockDao.deleteAll()
        expenseDao.deleteAll()
        supplierDao.deleteAllPurchases()
        supplierDao.deleteAll()
        customerDao.deleteAll()
        productDao.deleteAll()
    }

    private suspend fun seedDemoDataInternal() {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        val demoProducts = listOf(
            ProductEntity(
                code = "P-101",
                barcode = "6291003010011",
                name = "أرز بسمتي 5 كغم",
                category = "مواد غذائية",
                purchasePrice = 9500.0,
                sellingPrice = 12000.0,
                quantity = 34,
                minStockAlert = 8,
                expiryDateMillis = now + 180 * dayMs,
                manufacturer = "شركة الرافدين"
            ),
            ProductEntity(
                code = "P-102",
                barcode = "6291003010028",
                name = "زيت نباتي 1 لتر",
                category = "زيوت",
                purchasePrice = 2250.0,
                sellingPrice = 3000.0,
                quantity = 42,
                minStockAlert = 10,
                expiryDateMillis = now + 240 * dayMs,
                manufacturer = "الدار للزيوت"
            ),
            ProductEntity(
                code = "P-103",
                barcode = "6291003010035",
                name = "حليب مجفف 900 غرام",
                category = "ألبان",
                purchasePrice = 7000.0,
                sellingPrice = 8500.0,
                quantity = 4,
                minStockAlert = 6,
                expiryDateMillis = now + 12 * dayMs,
                manufacturer = "نسلة"
            ),
            ProductEntity(
                code = "P-104",
                barcode = "6291003010042",
                name = "شاي سيلاني فاخر 500غ",
                category = "مشروبات",
                purchasePrice = 4500.0,
                sellingPrice = 6000.0,
                quantity = 25,
                minStockAlert = 5,
                expiryDateMillis = now + 320 * dayMs,
                manufacturer = "محمود"
            ),
            ProductEntity(
                code = "P-105",
                barcode = "6291003010059",
                name = "سكر أبيض 2 كغم",
                category = "مواد غذائية",
                purchasePrice = 2400.0,
                sellingPrice = 3250.0,
                quantity = 0,
                minStockAlert = 10,
                expiryDateMillis = now + 400 * dayMs,
                manufacturer = "السنابل"
            ),
            ProductEntity(
                code = "P-106",
                barcode = "6291003010066",
                name = "معجون طماطم 800غ",
                category = "معلبات",
                purchasePrice = 1500.0,
                sellingPrice = 2000.0,
                quantity = 19,
                minStockAlert = 5,
                expiryDateMillis = now + 18 * dayMs,
                manufacturer = "ألطونسا"
            ),
            ProductEntity(
                code = "P-107",
                barcode = "6291003010073",
                name = "مياه معدنية صندوق 12 عبوة",
                category = "مشروبات",
                purchasePrice = 2000.0,
                sellingPrice = 3000.0,
                quantity = 60,
                minStockAlert = 12,
                expiryDateMillis = now + 365 * dayMs,
                manufacturer = "الينبوع"
            ),
            ProductEntity(
                code = "P-108",
                barcode = "6291003010080",
                name = "سائل جلي ليمون 1 لتر",
                category = "منظفات",
                purchasePrice = 1800.0,
                sellingPrice = 2500.0,
                quantity = 3,
                minStockAlert = 6,
                expiryDateMillis = now + 500 * dayMs,
                manufacturer = "النظافة الحديثة"
            )
        )
        val pIds = demoProducts.map { productDao.insert(it) }

        val c1 = customerDao.insert(
            CustomerEntity(
                name = "علي حسين الجبوري",
                phone = "07701234567",
                notes = "زبون دائم - تسديد شهري",
                totalDebt = 45000.0,
                createdAt = now - 5 * dayMs
            )
        )
        val c2 = customerDao.insert(
            CustomerEntity(
                name = "فاطمة كريم محمد",
                phone = "07807654321",
                notes = "طلبات منزلية",
                totalDebt = 18500.0,
                createdAt = now - 3 * dayMs
            )
        )
        customerDao.insert(
            CustomerEntity(
                name = "سعد عبد الله",
                phone = "07509988776",
                notes = "دفع نقدي",
                totalDebt = 0.0,
                createdAt = now - 2 * dayMs
            )
        )

        debtDao.insertAll(
            listOf(
                DebtRecordEntity(
                    customerId = c1,
                    customerName = "علي حسين الجبوري",
                    type = "DEBT",
                    amount = 65000.0,
                    remainingAfter = 65000.0,
                    note = "مشتريات مواد غذائية",
                    timestamp = now - 5 * dayMs,
                    dueDateMillis = now + 10 * dayMs
                ),
                DebtRecordEntity(
                    customerId = c1,
                    customerName = "علي حسين الجبوري",
                    type = "PAYMENT",
                    amount = 20000.0,
                    remainingAfter = 45000.0,
                    note = "دفعة جزئية",
                    timestamp = now - 2 * dayMs
                ),
                DebtRecordEntity(
                    customerId = c2,
                    customerName = "فاطمة كريم محمد",
                    type = "DEBT",
                    amount = 18500.0,
                    remainingAfter = 18500.0,
                    note = "فاتورة آجلة",
                    timestamp = now - 1 * dayMs,
                    dueDateMillis = now + 7 * dayMs
                )
            )
        )

        val sup1 = supplierDao.insert(
            SupplierEntity(
                name = "مخازن النور للجملة",
                phone = "07714455667",
                address = "بغداد - جميلة التجارية",
                totalOwed = 120000.0,
                createdAt = now - 10 * dayMs
            )
        )
        supplierDao.insert(
            SupplierEntity(
                name = "شركة دجلة للتوزيع",
                phone = "07812233445",
                address = "البصرة - العشار",
                totalOwed = 0.0,
                createdAt = now - 7 * dayMs
            )
        )
        supplierDao.insertPurchase(
            PurchaseInvoiceEntity(
                supplierId = sup1,
                supplierName = "مخازن النور للجملة",
                invoiceNumber = "PUR-20261201-001",
                totalAmount = 420000.0,
                paidAmount = 300000.0,
                remainingAmount = 120000.0,
                itemsSummary = "أرز بسمتي 5 كغم (20) • زيت نباتي 1 لتر (30)",
                timestamp = now - 2 * dayMs
            )
        )

        val inv1 = saleDao.insertInvoice(
            SaleInvoiceEntity(
                invoiceNumber = "INV-20261202-1001",
                customerName = "زبون نقدي",
                cashierName = "المدير العام",
                subtotal = 30000.0,
                discount = 1000.0,
                total = 29000.0,
                paidAmount = 30000.0,
                changeAmount = 1000.0,
                debtAdded = 0.0,
                totalCost = 21500.0,
                profit = 7500.0,
                paymentType = "CASH",
                timestamp = now - 3_600_000L
            )
        )
        saleDao.insertItems(
            listOf(
                SaleItemEntity(
                    invoiceId = inv1,
                    productId = pIds[0],
                    productName = "أرز بسمتي 5 كغم",
                    barcode = "6291003010011",
                    quantity = 2,
                    unitPrice = 12000.0,
                    unitCost = 9500.0,
                    lineTotal = 24000.0
                ),
                SaleItemEntity(
                    invoiceId = inv1,
                    productId = pIds[1],
                    productName = "زيت نباتي 1 لتر",
                    barcode = "6291003010028",
                    quantity = 2,
                    unitPrice = 3000.0,
                    unitCost = 2250.0,
                    lineTotal = 6000.0
                )
            )
        )

        val inv2 = saleDao.insertInvoice(
            SaleInvoiceEntity(
                invoiceNumber = "INV-20261201-0945",
                customerId = c2,
                customerName = "فاطمة كريم محمد",
                cashierName = "الكاشير",
                subtotal = 20500.0,
                discount = 2000.0,
                total = 18500.0,
                paidAmount = 0.0,
                changeAmount = 0.0,
                debtAdded = 18500.0,
                totalCost = 14500.0,
                profit = 4000.0,
                paymentType = "CREDIT",
                timestamp = now - dayMs
            )
        )
        saleDao.insertItems(
            listOf(
                SaleItemEntity(
                    invoiceId = inv2,
                    productId = pIds[2],
                    productName = "حليب مجفف 900 غرام",
                    barcode = "6291003010035",
                    quantity = 1,
                    unitPrice = 8500.0,
                    unitCost = 7000.0,
                    lineTotal = 8500.0
                ),
                SaleItemEntity(
                    invoiceId = inv2,
                    productId = pIds[3],
                    productName = "شاي سيلاني فاخر 500غ",
                    barcode = "6291003010042",
                    quantity = 2,
                    unitPrice = 6000.0,
                    unitCost = 4500.0,
                    lineTotal = 12000.0
                )
            )
        )

        expenseDao.insertAll(
            listOf(
                ExpenseEntity(
                    category = "كهرباء ومولد",
                    amount = 25000.0,
                    dateMillis = now,
                    notes = "اشتراك مولد السوبر ماركت",
                    createdBy = "المدير العام"
                ),
                ExpenseEntity(
                    category = "نقل وتوصيل",
                    amount = 15000.0,
                    dateMillis = now - 2 * dayMs,
                    notes = "نقل بضائع من الجملة",
                    createdBy = "المدير العام"
                )
            )
        )

        stockDao.insertAll(
            listOf(
                StockMovementEntity(
                    productId = pIds[0],
                    productName = "أرز بسمتي 5 كغم",
                    type = "PURCHASE",
                    quantityDelta = 20,
                    quantityAfter = 34,
                    note = "توريد مخازن النور",
                    timestamp = now - 2 * dayMs
                ),
                StockMovementEntity(
                    productId = pIds[0],
                    productName = "أرز بسمتي 5 كغم",
                    type = "SALE",
                    quantityDelta = -2,
                    quantityAfter = 34,
                    note = "فاتورة INV-20261202-1001",
                    timestamp = now - 3_600_000L
                )
            )
        )
    }
}
