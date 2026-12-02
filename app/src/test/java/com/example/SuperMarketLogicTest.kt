package com.example

import com.example.data.ai.LocalVoiceCommandParser
import com.example.data.ai.PlaceholderAiRepository
import com.example.data.ai.VoiceIntent
import com.example.data.local.CustomerEntity
import com.example.data.local.FullDatabaseBackup
import com.example.data.local.ProductEntity
import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.StoreSettingsEntity
import com.example.util.ExportAndPrintUtils
import com.example.util.Formatters
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuperMarketLogicTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun voiceParser_recognizesAllSixArabicCommands() {
        val search = LocalVoiceCommandParser.parse("ابحث عن أرز بسمتي")
        assertTrue(search is VoiceIntent.SearchProduct)
        assertEquals("أرز بسمتي", (search as VoiceIntent.SearchProduct).query)

        val addProd = LocalVoiceCommandParser.parse("أضف منتج عصير مانجو بسعر ١٥٠٠ الكمية ٢٠")
        assertTrue(addProd is VoiceIntent.AddProduct)
        val ap = addProd as VoiceIntent.AddProduct
        assertEquals("عصير مانجو", ap.name)
        assertEquals(1500.0, ap.price, 0.01)
        assertEquals(20, ap.quantity)

        val sales = LocalVoiceCommandParser.parse("كم مبيعات اليوم")
        assertTrue(sales is VoiceIntent.QueryTodaySales)

        val debts = LocalVoiceCommandParser.parse("كم إجمالي الديون")
        assertTrue(debts is VoiceIntent.QueryTotalDebts)

        val customer = LocalVoiceCommandParser.parse("ابحث عن الزبون علي")
        assertTrue(customer is VoiceIntent.SearchCustomer)
        assertEquals("علي", (customer as VoiceIntent.SearchCustomer).query)

        val expense = LocalVoiceCommandParser.parse("سجل مصروف كهرباء 25000")
        assertTrue(expense is VoiceIntent.RecordExpense)
        val ex = expense as VoiceIntent.RecordExpense
        assertEquals("كهرباء", ex.category)
        assertEquals(25000.0, ex.amount, 0.01)
    }

    @Test
    fun voiceParser_recognizesEnglishCommands() {
        val search = LocalVoiceCommandParser.parse("search for milk")
        assertTrue(search is VoiceIntent.SearchProduct)
        assertEquals("milk", (search as VoiceIntent.SearchProduct).query)

        val addProd = LocalVoiceCommandParser.parse("add product juice price 2000 qty 15")
        assertTrue(addProd is VoiceIntent.AddProduct)
        val ap = addProd as VoiceIntent.AddProduct
        assertEquals("juice", ap.name)
        assertEquals(2000.0, ap.price, 0.01)
        assertEquals(15, ap.quantity)

        assertTrue(LocalVoiceCommandParser.parse("today sales") is VoiceIntent.QueryTodaySales)
        assertTrue(LocalVoiceCommandParser.parse("total debts") is VoiceIntent.QueryTotalDebts)

        val customer = LocalVoiceCommandParser.parse("search customer Ali")
        assertTrue(customer is VoiceIntent.SearchCustomer)
        assertEquals("Ali", (customer as VoiceIntent.SearchCustomer).query)

        val expense = LocalVoiceCommandParser.parse("record expense rent 50000")
        assertTrue(expense is VoiceIntent.RecordExpense)
        assertEquals(50000.0, (expense as VoiceIntent.RecordExpense).amount, 0.01)
    }

    @Test
    fun formatters_formatsIqdWithoutTrailingDecimals() {
        val formatted = Formatters.formatMoney(12500.0, "د.ع")
        assertEquals("12,500 د.ع", formatted)
    }

    @Test
    fun excelCsvExport_includesUtf8BomAndRows() {
        val bytes = ExportAndPrintUtils.buildExcelCsvBytes(
            headers = listOf("المنتج", "السعر"),
            rows = listOf(listOf("أرز", "12000"))
        )
        val text = bytes.toString(Charsets.UTF_8)
        assertTrue(text.startsWith("\uFEFF"))
        assertTrue(text.contains("\"أرز\",\"12000\""))
    }

    @Test
    fun shareBuilders_includeArabicDetailsAndTotals() {
        val settings = StoreSettingsEntity(storeName = "سوبر ماركت الخير", currencySymbol = "د.ع")
        val invoice = SaleInvoiceEntity(
            id = 1L,
            invoiceNumber = "INV-1001",
            timestamp = 1700000000000L,
            customerName = "زبون نقدي",
            cashierName = "المدير",
            subtotal = 15000.0,
            discount = 1000.0,
            total = 14000.0,
            paidAmount = 15000.0,
            changeAmount = 1000.0,
            profit = 3000.0
        )
        val items = listOf(
            SaleItemEntity(
                id = 1L,
                invoiceId = 1L,
                productId = 1L,
                productName = "أرز بسمتي",
                quantity = 2,
                unitPrice = 7500.0,
                unitCost = 5500.0,
                lineTotal = 15000.0
            )
        )
        val shareText = ExportAndPrintUtils.buildInvoiceShareText(settings, invoice, items, isArabic = true)
        assertTrue(shareText.contains("INV-1001"))
        assertTrue(shareText.contains("14,000 د.ع"))
        assertTrue(shareText.contains("أرز بسمتي"))

        val customer = CustomerEntity(id = 1L, name = "علي حسن", phone = "07701112233", totalDebt = 25000.0)
        val reminder = ExportAndPrintUtils.buildDebtReminderText(settings, customer, isArabic = true)
        assertTrue(reminder.contains("علي حسن"))
        assertTrue(reminder.contains("25,000 د.ع"))
    }

    @Test
    fun backupSerialization_roundTripsAllCollections() {
        val backup = FullDatabaseBackup(
            exportedAt = 1700000000000L,
            storeSettings = StoreSettingsEntity(storeName = "متجر النخبة"),
            products = listOf(
                ProductEntity(
                    id = 5L,
                    code = "P-5",
                    barcode = "629100005",
                    name = "شاي فاخر",
                    category = "مشروبات",
                    purchasePrice = 4000.0,
                    sellingPrice = 5500.0,
                    quantity = 12
                )
            )
        )
        val encoded = json.encodeToString(FullDatabaseBackup.serializer(), backup)
        val decoded = json.decodeFromString(FullDatabaseBackup.serializer(), encoded)
        assertEquals("متجر النخبة", decoded.storeSettings?.storeName)
        assertEquals(1, decoded.products.size)
        assertEquals("شاي فاخر", decoded.products.first().name)
    }

    @Test
    fun placeholderAiRepository_returnsLabeledSampleInsight() = runTest {
        val repo = PlaceholderAiRepository()
        val insight = repo.generateStoreInsight(
            prompt = "نصيحة للمتجر",
            todaySales = 50000.0,
            totalDebts = 15000.0,
            lowStockCount = 3,
            currencySymbol = "د.ع",
            isArabic = true
        )
        assertTrue(insight.contains("Firebase"))
        assertTrue(insight.contains("50,000"))
    }
}
