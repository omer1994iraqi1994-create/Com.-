package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProductEntity::class,
        CustomerEntity::class,
        DebtRecordEntity::class,
        SaleInvoiceEntity::class,
        SaleItemEntity::class,
        StockMovementEntity::class,
        ExpenseEntity::class,
        SupplierEntity::class,
        PurchaseInvoiceEntity::class,
        UserAccountEntity::class,
        StoreSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SuperMarketDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun debtDao(): DebtDao
    abstract fun saleDao(): SaleDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun supplierDao(): SupplierDao
    abstract fun userAndSettingsDao(): UserAndSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: SuperMarketDatabase? = null

        fun getInstance(context: Context): SuperMarketDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SuperMarketDatabase::class.java,
                    "super_market_pro.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
