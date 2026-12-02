package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.example.data.local.CustomerEntity
import com.example.data.local.DebtRecordEntity
import com.example.data.local.SaleInvoiceEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.StoreSettingsEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    fun formatMoney(amount: Double, symbol: String): String {
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        }
        return "${formatter.format(amount)} $symbol"
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd  hh:mm a", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun daysAgoMillis(days: Int): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}

object ExportAndPrintUtils {

    fun buildInvoiceShareText(
        settings: StoreSettingsEntity,
        invoice: SaleInvoiceEntity,
        items: List<SaleItemEntity>,
        isArabic: Boolean
    ): String {
        val sym = settings.currencySymbol
        val sb = StringBuilder()
        sb.appendLine("🧾 *${settings.storeName}*")
        if (settings.printerHeader.isNotBlank()) sb.appendLine(settings.printerHeader)
        sb.appendLine("━━━━━━━━━━━━━━")
        sb.appendLine(if (isArabic) "رقم الفاتورة: ${invoice.invoiceNumber}" else "Invoice: ${invoice.invoiceNumber}")
        sb.appendLine(if (isArabic) "التاريخ: ${Formatters.formatDateTime(invoice.timestamp)}" else "Date: ${Formatters.formatDateTime(invoice.timestamp)}")
        sb.appendLine(if (isArabic) "الزبون: ${invoice.customerName}" else "Customer: ${invoice.customerName}")
        sb.appendLine(if (isArabic) "الكاشير: ${invoice.cashierName}" else "Cashier: ${invoice.cashierName}")
        sb.appendLine("━━━━━━━━━━━━━━")
        items.forEach { item ->
            sb.appendLine("• ${item.productName} × ${item.quantity} = ${Formatters.formatMoney(item.lineTotal, sym)}")
        }
        sb.appendLine("━━━━━━━━━━━━━━")
        sb.appendLine(if (isArabic) "المجموع: ${Formatters.formatMoney(invoice.subtotal, sym)}" else "Subtotal: ${Formatters.formatMoney(invoice.subtotal, sym)}")
        if (invoice.discount > 0) {
            sb.appendLine(if (isArabic) "الخصم: ${Formatters.formatMoney(invoice.discount, sym)}" else "Discount: ${Formatters.formatMoney(invoice.discount, sym)}")
        }
        sb.appendLine(if (isArabic) "*الإجمالي: ${Formatters.formatMoney(invoice.total, sym)}*" else "*Total: ${Formatters.formatMoney(invoice.total, sym)}*")
        sb.appendLine(if (isArabic) "المدفوع: ${Formatters.formatMoney(invoice.paidAmount, sym)}" else "Paid: ${Formatters.formatMoney(invoice.paidAmount, sym)}")
        if (invoice.changeAmount > 0) {
            sb.appendLine(if (isArabic) "المتبقي للزبون: ${Formatters.formatMoney(invoice.changeAmount, sym)}" else "Change: ${Formatters.formatMoney(invoice.changeAmount, sym)}")
        }
        if (invoice.debtAdded > 0) {
            sb.appendLine(if (isArabic) "المتبقي ديناً: ${Formatters.formatMoney(invoice.debtAdded, sym)}" else "Credit Added: ${Formatters.formatMoney(invoice.debtAdded, sym)}")
        }
        if (settings.printerFooter.isNotBlank()) {
            sb.appendLine("━━━━━━━━━━━━━━")
            sb.appendLine(settings.printerFooter)
        }
        return sb.toString()
    }

    fun buildDebtReminderText(
        settings: StoreSettingsEntity,
        customer: CustomerEntity,
        isArabic: Boolean
    ): String {
        val amt = Formatters.formatMoney(customer.totalDebt, settings.currencySymbol)
        return if (isArabic) {
            "السلام عليكم أستاذ/ة ${customer.name}،\n" +
                "تذكير لطيف من ${settings.storeName} بخصوص الرصيد المتبقي في ذمتكم والبالغ: $amt.\n" +
                "شاكرين تعاونكم معنا."
        } else {
            "Hello ${customer.name},\n" +
                "Friendly reminder from ${settings.storeName} regarding your outstanding balance of $amt.\n" +
                "Thank you for your business!"
        }
    }

    fun buildCustomerStatementText(
        settings: StoreSettingsEntity,
        customer: CustomerEntity,
        records: List<DebtRecordEntity>,
        isArabic: Boolean
    ): String {
        val sym = settings.currencySymbol
        val sb = StringBuilder()
        sb.appendLine("📒 *${settings.storeName}*")
        sb.appendLine(if (isArabic) "كشف حساب الزبون: ${customer.name}" else "Customer Statement: ${customer.name}")
        sb.appendLine(if (isArabic) "الرصيد المتبقي الحالي: ${Formatters.formatMoney(customer.totalDebt, sym)}" else "Current Balance: ${Formatters.formatMoney(customer.totalDebt, sym)}")
        sb.appendLine("━━━━━━━━━━━━━━")
        records.take(25).forEach { rec ->
            val typeLabel = if (rec.type == "PAYMENT") (if (isArabic) "تسديد" else "Payment") else (if (isArabic) "دين" else "Debt")
            sb.appendLine("${Formatters.formatDate(rec.timestamp)} | $typeLabel: ${Formatters.formatMoney(rec.amount, sym)} (${rec.note})")
        }
        return sb.toString()
    }

    fun shareTextToWhatsAppOrChooser(context: Context, text: String, phone: String? = null) {
        val cleanedPhone = phone?.filter { it.isDigit() }?.let { raw ->
            if (raw.startsWith("0") && raw.length >= 10) "964${raw.drop(1)}" else raw
        }
        if (!cleanedPhone.isNullOrBlank()) {
            val uri = Uri.parse("https://wa.me/$cleanedPhone?text=${Uri.encode(text)}")
            val waIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(waIntent)
                return
            } catch (_: Exception) {
                // Fallback to chooser below
            }
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, "Share").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printReceipt(
        context: Context,
        settings: StoreSettingsEntity,
        invoice: SaleInvoiceEntity,
        items: List<SaleItemEntity>,
        isArabic: Boolean
    ) {
        val widthCss = when (settings.invoicePaperSize) {
            "MM58" -> "220px"
            "MM80" -> "300px"
            else -> "100%"
        }
        val dir = if (isArabic) "rtl" else "ltr"
        val sym = settings.currencySymbol
        val rowsHtml = items.joinToString("") {
            "<tr><td>${it.productName}</td><td>${it.quantity}</td><td>${Formatters.formatMoney(it.lineTotal, sym)}</td></tr>"
        }
        val html = """
            <!DOCTYPE html>
            <html dir="$dir">
            <head>
              <meta charset="UTF-8"/>
              <style>
                body { font-family: sans-serif; width: $widthCss; margin: 0 auto; padding: 12px; color: #111; }
                h2 { text-align: center; margin: 4px 0; color: #0B7A4B; }
                p { margin: 3px 0; font-size: 12px; }
                table { width: 100%; border-collapse: collapse; margin: 8px 0; font-size: 12px; }
                th, td { border-bottom: 1px dashed #ccc; padding: 5px 2px; text-align: start; }
                .tot { font-weight: bold; font-size: 14px; }
                .center { text-align: center; }
              </style>
            </head>
            <body>
              <h2>${settings.storeName}</h2>
              <p class="center">${settings.printerHeader}</p>
              <hr/>
              <p>${if (isArabic) "رقم الفاتورة" else "Invoice"}: ${invoice.invoiceNumber}</p>
              <p>${if (isArabic) "التاريخ" else "Date"}: ${Formatters.formatDateTime(invoice.timestamp)}</p>
              <p>${if (isArabic) "الزبون" else "Customer"}: ${invoice.customerName}</p>
              <p>${if (isArabic) "الكاشير" else "Cashier"}: ${invoice.cashierName}</p>
              <table>
                <thead><tr><th>${if (isArabic) "الصنف" else "Item"}</th><th>${if (isArabic) "الكمية" else "Qty"}</th><th>${if (isArabic) "المبلغ" else "Total"}</th></tr></thead>
                <tbody>$rowsHtml</tbody>
              </table>
              <p>${if (isArabic) "المجموع الفرعي" else "Subtotal"}: ${Formatters.formatMoney(invoice.subtotal, sym)}</p>
              <p>${if (isArabic) "الخصم" else "Discount"}: ${Formatters.formatMoney(invoice.discount, sym)}</p>
              <p class="tot">${if (isArabic) "الإجمالي" else "Net Total"}: ${Formatters.formatMoney(invoice.total, sym)}</p>
              <p>${if (isArabic) "المدفوع" else "Paid"}: ${Formatters.formatMoney(invoice.paidAmount, sym)}</p>
              <p>${if (isArabic) "المتبقي" else "Change"}: ${Formatters.formatMoney(invoice.changeAmount, sym)}</p>
              <hr/>
              <p class="center">${settings.printerFooter}</p>
            </body>
            </html>
        """.trimIndent()

        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val adapter = webView.createPrintDocumentAdapter("Invoice_${invoice.invoiceNumber}")
                val mediaSize = when (settings.invoicePaperSize) {
                    "MM58" -> PrintAttributes.MediaSize.ISO_A7
                    "MM80" -> PrintAttributes.MediaSize.ISO_A6
                    else -> PrintAttributes.MediaSize.ISO_A4
                }
                printManager.print(
                    "SuperMarketPro_${invoice.invoiceNumber}",
                    adapter,
                    PrintAttributes.Builder().setMediaSize(mediaSize).build()
                )
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
    }

    fun buildReportPdfBytes(
        title: String,
        storeName: String,
        summaryLines: List<String>,
        tableHeaders: List<String>,
        tableRows: List<List<String>>
    ): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        var page = doc.startPage(pageInfo)
        var canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0B7A4B")
            textSize = 20f
            isFakeBoldText = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 13f
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            isFakeBoldText = true
        }

        var y = 48f
        canvas.drawText(storeName, 40f, y, titlePaint)
        y += 24f
        canvas.drawText(title, 40f, y, boldPaint)
        y += 18f
        canvas.drawText(Formatters.formatDateTime(System.currentTimeMillis()), 40f, y, subtitlePaint)
        y += 24f

        summaryLines.forEach { line ->
            canvas.drawText(line, 40f, y, bodyPaint)
            y += 18f
        }

        y += 14f
        val colWidth = (pageWidth - 80f) / tableHeaders.size.coerceAtLeast(1)
        tableHeaders.forEachIndexed { idx, h ->
            canvas.drawText(h.take(18), 40f + idx * colWidth, y, boldPaint)
        }
        y += 16f

        for (row in tableRows) {
            if (y > pageHeight - 40f) {
                doc.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                page = doc.startPage(pageInfo)
                canvas = page.canvas
                y = 48f
            }
            row.forEachIndexed { idx, cell ->
                canvas.drawText(cell.take(20), 40f + idx * colWidth, y, bodyPaint)
            }
            y += 16f
        }

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    fun buildExcelCsvBytes(headers: List<String>, rows: List<List<String>>): ByteArray {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for proper Arabic display in Microsoft Excel
        sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
        rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun shareFileBytes(context: Context, fileName: String, mimeType: String, bytes: ByteArray) {
        val file = File(context.cacheDir, fileName)
        file.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, fileName).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}
