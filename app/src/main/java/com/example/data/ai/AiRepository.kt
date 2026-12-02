package com.example.data.ai

import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleInvoiceEntity
import java.text.NumberFormat
import java.util.Locale

sealed interface VoiceIntent {
    data class SearchProduct(val query: String) : VoiceIntent
    data class AddProduct(val name: String, val price: Double, val quantity: Int) : VoiceIntent
    data object QueryTodaySales : VoiceIntent
    data object QueryTotalDebts : VoiceIntent
    data class SearchCustomer(val query: String) : VoiceIntent
    data class RecordExpense(val category: String, val amount: Double) : VoiceIntent
    data class GeneralInsight(val prompt: String) : VoiceIntent
}

data class VoiceAssistantResponse(
    val recognizedCommand: String,
    val replyText: String,
    val matchedProducts: List<ProductEntity> = emptyList(),
    val matchedCustomers: List<CustomerEntity> = emptyList(),
    val actionPerformed: Boolean = false,
    val isPlaceholderCloudAi: Boolean = false
)

/**
 * Abstraction for Cloud Generative AI insights.
 * Backed by [PlaceholderAiRepository] when Firebase AI Logic is not enabled.
 */
interface AiRepository {
    val isFirebaseAiEnabled: Boolean
    suspend fun generateStoreInsight(
        prompt: String,
        todaySales: Double,
        totalDebts: Double,
        lowStockCount: Int,
        currencySymbol: String,
        isArabic: Boolean
    ): String
}

class PlaceholderAiRepository : AiRepository {
    override val isFirebaseAiEnabled: Boolean = false

    override suspend fun generateStoreInsight(
        prompt: String,
        todaySales: Double,
        totalDebts: Double,
        lowStockCount: Int,
        currencySymbol: String,
        isArabic: Boolean
    ): String {
        val fmt = NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 0 }
        return if (isArabic) {
            "[استجابة تجريبية - يتطلب تفعيل Firebase للذكاء الاصطناعي السحابي]\n" +
                "تحليل سريع لمتجرك بناءً على البيانات المحلية:\n" +
                "• مبيعات اليوم: ${fmt.format(todaySales)} $currencySymbol\n" +
                "• إجمالي الديون المستحقة: ${fmt.format(totalDebts)} $currencySymbol\n" +
                "• منتجات منخفضة أو نافدة: $lowStockCount منتج\n" +
                "توصية: راجع المنتجات منخفضة المخزون وأرسل تذكيرات واتساب للزبائن أصحاب الديون الأعلى."
        } else {
            "[Sample AI Response - Enable Firebase AI Logic for live Gemini insights]\n" +
                "Quick local store summary:\n" +
                "• Today's Sales: ${fmt.format(todaySales)} $currencySymbol\n" +
                "• Total Customer Debts: ${fmt.format(totalDebts)} $currencySymbol\n" +
                "• Low/Out-of-stock products: $lowStockCount items\n" +
                "Tip: Restock low-inventory items and send WhatsApp reminders to top debtors."
        }
    }
}

object LocalVoiceCommandParser {
    fun parse(rawText: String): VoiceIntent {
        val normalized = normalizeArabicDigits(rawText.trim())
        val lower = normalized.lowercase(Locale.ROOT)

        // 1. Add product: "أضف منتج [اسم] بسعر [رقم] الكمية [رقم]" or "add product ..."
        if (lower.startsWith("أضف منتج") || lower.startsWith("اضف منتج") || lower.startsWith("add product")) {
            val numbers = Regex("\\d+(?:\\.\\d+)?").findAll(normalized).map { it.value.toDouble() }.toList()
            val price = numbers.getOrNull(0) ?: 1000.0
            val qty = numbers.getOrNull(1)?.toInt() ?: 10
            val cleanedName = normalized
                .replace(Regex("^(أضف منتج|اضف منتج|add product)", RegexOption.IGNORE_CASE), "")
                .replace(Regex("(بسعر|سعر|الكمية|كمية|price|qty|quantity)"), " ")
                .replace(Regex("\\d+(?:\\.\\d+)?"), " ")
                .trim()
                .ifBlank { "منتج جديد" }
            return VoiceIntent.AddProduct(cleanedName, price, qty)
        }

        // 2. Record expense: "سجل مصروف [نوع] [مبلغ]" or "add expense ..."
        if (lower.contains("مصروف") || lower.contains("صرف") || lower.startsWith("add expense") || lower.startsWith("record expense")) {
            val amount = Regex("\\d+(?:\\.\\d+)?").find(normalized)?.value?.toDoubleOrNull() ?: 0.0
            val category = normalized
                .replace(Regex("(سجل|أضف|اضف|مصروف|مصاريف|بمبلغ|مبلغ|add|record|expense)", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("\\d+(?:\\.\\d+)?"), " ")
                .trim()
                .ifBlank { "مصروفات عامة" }
            return VoiceIntent.RecordExpense(category, amount)
        }

        // 3. Today's sales: "مبيعات اليوم" / "today sales"
        if (lower.contains("مبيعات") || lower.contains("المبيعات") || lower.contains("today sales") || lower.contains("sales today")) {
            return VoiceIntent.QueryTodaySales
        }

        // 4. Total debts: "الديون" / "إجمالي الديون" / "total debt"
        if ((lower.contains("ديون") || lower.contains("دين") || lower.contains("debt")) &&
            !lower.contains("زبون") && !lower.contains("عميل") && !lower.contains("customer")
        ) {
            return VoiceIntent.QueryTotalDebts
        }

        // 5. Search customer: "زبون ..." / "عميل ..." / "customer ..."
        if (lower.contains("زبون") || lower.contains("عميل") || lower.contains("customer")) {
            val query = normalized
                .replace(Regex("(ابحث عن|بحث عن|الزبون|زبون|العميل|عميل|دين|search|customer|for)", RegexOption.IGNORE_CASE), " ")
                .trim()
            return VoiceIntent.SearchCustomer(query)
        }

        // 6. Search product: "ابحث عن ..." / "سعر ..." / "search ..."
        if (lower.contains("ابحث") || lower.contains("بحث") || lower.contains("سعر") || lower.contains("منتج") || lower.contains("search") || lower.contains("price")) {
            val query = normalized
                .replace(Regex("(ابحث عن|بحث عن|كم سعر|سعر|المنتج|منتج|search|price|of|for)", RegexOption.IGNORE_CASE), " ")
                .trim()
            return VoiceIntent.SearchProduct(query)
        }

        return VoiceIntent.GeneralInsight(normalized)
    }

    private fun normalizeArabicDigits(input: String): String {
        val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = arabicDigits.indexOf(ch)
            if (idx >= 0) sb.append(('0'.code + idx).toChar()) else sb.append(ch)
        }
        return sb.toString()
    }
}
