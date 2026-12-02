package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CartLineRequest
import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SuperMarketDatabase
import com.example.data.local.SuperMarketRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: SuperMarketDatabase
    private lateinit var repository: SuperMarketRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SuperMarketDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = SuperMarketRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `read app_name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Super Market Pro", appName)
    }

    @Test
    fun `completeSale deducts stock calculates profit and records customer debt`() = runTest {
        repository.ensureInitialized()
        val prodId = repository.saveProduct(
            ProductEntity(
                code = "T-100",
                barcode = "6291000011111",
                name = "حليب طازج",
                category = "ألبان",
                purchasePrice = 1000.0,
                sellingPrice = 1500.0,
                quantity = 10,
                minStockAlert = 2
            )
        )
        val custId = repository.saveCustomer(
            CustomerEntity(name = "أحمد كريم", phone = "07701234567", totalDebt = 0.0)
        )
        val product = repository.products.first().first { it.id == prodId }
        val customer = repository.customers.first().first { it.id == custId }

        val sale = repository.completeSale(
            cartLines = listOf(CartLineRequest(product = product, quantity = 3)),
            discount = 500.0,
            paidAmount = 3000.0,
            customer = customer,
            cashierName = "المدير"
        )

        // Subtotal = 4500, discount = 500 -> total = 4000, cost = 3000 -> profit = 1000
        assertEquals(4500.0, sale.invoice.subtotal, 0.01)
        assertEquals(4000.0, sale.invoice.total, 0.01)
        assertEquals(1000.0, sale.invoice.profit, 0.01)
        assertEquals(1000.0, sale.invoice.debtAdded, 0.01)

        val updatedProduct = repository.products.first().first { it.id == prodId }
        assertEquals(7, updatedProduct.quantity)

        val updatedCustomer = repository.customers.first().first { it.id == custId }
        assertEquals(1000.0, updatedCustomer.totalDebt, 0.01)

        // Record partial debt payment of 400
        repository.recordCustomerDebtTransaction(custId, isPayment = true, amount = 400.0, note = "دفعة")
        val afterPayment = repository.customers.first().first { it.id == custId }
        assertEquals(600.0, afterPayment.totalDebt, 0.01)
    }

    @Test
    fun `json backup export and restore roundtrip preserves data`() = runTest {
        repository.ensureInitialized()
        val json = repository.exportBackupJson()
        assertTrue(json.contains("Super Market Pro"))

        repository.clearAllStoreData()
        assertTrue(repository.products.first().isEmpty())

        repository.restoreBackupJson(json)
        assertTrue(repository.products.first().isNotEmpty())
        assertTrue(repository.users.first().size >= 2)
    }
}
