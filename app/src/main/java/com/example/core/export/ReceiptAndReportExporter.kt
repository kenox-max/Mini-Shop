package com.example.core.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.core.finance.UnitConversionCalculator
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.MeasurementUnitsCatalog
import com.example.core.security.ShopSettings
import com.example.core.time.EthiopianCalendar
import com.example.data.local.CompletedSaleReceipt
import com.example.data.local.CustomerStatement
import com.example.data.local.ReportSnapshot
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReceiptAndReportExporter(private val context: Context) {

    private fun getExportsDir(): File = File(context.cacheDir, "exports").apply { mkdirs() }

    fun generateReceiptPdf(settings: ShopSettings, receipt: CompletedSaleReceipt): File {
        val doc = PdfDocument()
        val width = 320
        val extraHeaderLines = listOf(settings.phone, settings.address, settings.receiptHeader).count { it.isNotBlank() }
        val height = (340 + receipt.items.size * 30 + receipt.payments.size * 14 + extraHeaderLines * 14).coerceAtLeast(400)
        val pageInfo = PdfDocument.PageInfo.Builder(width, height, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 15f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val centerPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 9.5f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.MONOSPACE
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.DKGRAY
            strokeWidth = 1f
        }

        var y = 24f
        canvas.drawText(settings.shopName.uppercase(), width / 2f, y, titlePaint)
        y += 14f
        if (settings.address.isNotBlank()) {
            canvas.drawText(settings.address.take(36), width / 2f, y, centerPaint)
            y += 12f
        }
        if (settings.phone.isNotBlank()) {
            canvas.drawText(settings.phone.take(36), width / 2f, y, centerPaint)
            y += 12f
        }
        if (settings.receiptHeader.isNotBlank()) {
            canvas.drawText(settings.receiptHeader.take(38), width / 2f, y, centerPaint)
            y += 12f
        }

        y += 6f
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(receipt.sale.createdAt))
        canvas.drawText("Receipt: ${receipt.sale.receiptNumber}", 16f, y, bodyPaint)
        y += 13f
        canvas.drawText("Date: $dateStr", 16f, y, bodyPaint)
        y += 13f
        canvas.drawText("Cashier: ${receipt.sale.cashierName}", 16f, y, bodyPaint)
        receipt.sale.customerNameSnapshot?.let {
            y += 13f
            canvas.drawText("Customer: $it", 16f, y, bodyPaint)
        }
        if (receipt.sale.status == "REFUNDED") {
            y += 14f
            canvas.drawText("*** REFUNDED ***", width / 2f, y, titlePaint)
        }
        y += 10f
        canvas.drawLine(16f, y, width - 16f, y, linePaint)
        y += 16f

        val cur = settings.currency
        for (item in receipt.items) {
            val unitSym = MeasurementUnitsCatalog.symbolFor(item.sellingUnitId)
            val qtyPrefix = if (item.isQuantityKnown) {
                "${UnitConversionCalculator.formatScaledMilli(item.quantityMilli)} $unitSym"
            } else {
                item.portionLabel.ifBlank { "portion" }
            }
            val lineLabel = "$qtyPrefix ${item.productNameSnapshot.take(17)}"
            val priceLabel = formatMoney(item.lineTotalCents, cur)
            canvas.drawText(lineLabel, 16f, y, bodyPaint)
            val pWidth = bodyPaint.measureText(priceLabel)
            canvas.drawText(priceLabel, width - 16f - pWidth, y, bodyPaint)
            y += 14f
            val subInfo = if (!item.isQuantityKnown) {
                "   Qty pending reconciliation"
            } else if (item.isFlexibleSale) {
                "   Flex @ ${formatMoney(item.unitPriceCentsSnapshot, cur)}/$unitSym"
            } else {
                "   @ ${formatMoney(item.unitPriceCentsSnapshot, cur)}/$unitSym"
            }
            canvas.drawText(subInfo, 16f, y, bodyPaint)
            y += 14f
        }

        canvas.drawLine(16f, y, width - 16f, y, linePaint)
        y += 15f
        drawKeyValue(canvas, width, y, "Subtotal", formatMoney(receipt.sale.subtotalCents, cur), bodyPaint)
        y += 13f
        if (receipt.sale.discountCents > 0) {
            drawKeyValue(canvas, width, y, "Discount", "-${formatMoney(receipt.sale.discountCents, cur)}", bodyPaint)
            y += 13f
        }
        if (receipt.sale.taxCents > 0) {
            drawKeyValue(canvas, width, y, "Tax", formatMoney(receipt.sale.taxCents, cur), bodyPaint)
            y += 13f
        }
        drawKeyValue(canvas, width, y, "TOTAL", formatMoney(receipt.sale.totalCents, cur), boldPaint)
        y += 15f
        drawKeyValue(canvas, width, y, "Method", receipt.sale.paymentMethod, bodyPaint)
        y += 13f
        for (leg in receipt.payments) {
            drawKeyValue(canvas, width, y, "  ${leg.method}", formatMoney(leg.amountCents, cur), bodyPaint)
            y += 12f
        }
        drawKeyValue(canvas, width, y, "Paid", formatMoney(receipt.sale.paidCents, cur), bodyPaint)
        val balance = (receipt.sale.totalCents - receipt.sale.paidCents).coerceAtLeast(0L)
        if (balance > 0) {
            y += 13f
            drawKeyValue(canvas, width, y, "Credit Due", formatMoney(balance, cur), boldPaint)
        }
        y += 20f
        canvas.drawText(settings.receiptFooter.ifBlank { "Thank you!" }.take(38), width / 2f, y, centerPaint)

        doc.finishPage(page)
        val outFile = File(getExportsDir(), "receipt_${receipt.sale.receiptNumber}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateCustomerStatementPdf(settings: ShopSettings, statement: CustomerStatement): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val cur = settings.currency

        val headerPaint = Paint().apply {
            color = Color.rgb(17, 94, 89)
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply { color = Color.BLACK; textSize = 11f }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        var y = 44f
        canvas.drawText("${settings.shopName} — Customer Statement", 36f, y, headerPaint)
        y += 22f
        canvas.drawText("Customer: ${statement.customer.name} (${statement.customer.phone})", 36f, y, boldPaint)
        y += 18f
        canvas.drawText("Outstanding Credit Balance: ${formatMoney(statement.customer.creditBalanceCents, cur)}", 36f, y, boldPaint)
        y += 24f

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        canvas.drawText("Credit Sales", 36f, y, headerPaint.apply { textSize = 14f })
        y += 18f
        for (sale in statement.creditSales.take(20)) {
            val dueStr = sale.creditDueDateMs?.let { " | Due ${sdf.format(Date(it))}" } ?: ""
            canvas.drawText(
                "${sdf.format(Date(sale.createdAt))} • ${sale.receiptNumber} • Total ${formatMoney(sale.totalCents, cur)} • Paid ${formatMoney(sale.paidCents, cur)}$dueStr",
                36f, y, bodyPaint
            )
            y += 16f
            if (y > 760f) break
        }
        y += 14f
        canvas.drawText("Repayments", 36f, y, headerPaint)
        y += 18f
        for (pay in statement.repayments.filter { it.method == "CREDIT_REPAYMENT" }.take(20)) {
            canvas.drawText(
                "${sdf.format(Date(pay.createdAt))} • ${formatMoney(pay.amountCents, cur)} • ${pay.note}",
                36f, y, bodyPaint
            )
            y += 16f
            if (y > 810f) break
        }

        doc.finishPage(page)
        val file = File(getExportsDir(), "statement_${statement.customer.id}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun printPdfFile(jobName: String, pdfFile: File) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    pdfFile.inputStream().use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun generateReportCsv(
        settings: ShopSettings,
        snapshot: ReportSnapshot,
        useEthiopianCalendar: Boolean = false,
        language: AppLanguage = AppLanguage.ENGLISH
    ): File {
        val cur = settings.currency
        val sb = StringBuilder("\uFEFF") // UTF-8 BOM for Excel compatibility
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val startDateLabel = formatPeriodDate(snapshot.startMs, useEthiopianCalendar, language, sdf)
        val endDateLabel = formatPeriodDate(snapshot.endMs, useEthiopianCalendar, language, sdf)
        sb.appendLine("Fen Shop Financial Report - ${settings.shopName} ($cur)")
        sb.appendLine("Period ($startDateLabel to $endDateLabel),$startDateLabel,$endDateLabel")
        sb.appendLine("Metric,Amount ($cur)")
        sb.appendLine("Gross Sales,${formatPlainMoney(snapshot.grossSalesCents)}")
        sb.appendLine("Discounts,${formatPlainMoney(snapshot.totalDiscountsCents)}")
        sb.appendLine("Tax Collected,${formatPlainMoney(snapshot.taxCollectedCents)}")
        sb.appendLine("Net Sales,${formatPlainMoney(snapshot.netSalesCents)}")
        sb.appendLine("Cost of Goods Sold,${formatPlainMoney(snapshot.cogsCents)}")
        sb.appendLine("Gross Profit,${formatPlainMoney(snapshot.grossProfitCents)}")
        sb.appendLine("Total Expenses,${formatPlainMoney(snapshot.expensesCents)}")
        sb.appendLine("Net Profit,${formatPlainMoney(snapshot.netProfitCents)}")
        sb.appendLine("Completed Sales Count,${snapshot.completedSalesCount}")
        sb.appendLine("Refunded Sales Count,${snapshot.refundedSalesCount}")
        sb.appendLine("Normal Sales Revenue,${formatPlainMoney(snapshot.normalSalesRevenueCents)}")
        sb.appendLine("Flexible Sales Revenue,${formatPlainMoney(snapshot.flexibleSalesRevenueCents)}")
        sb.appendLine("Flexible Sales Count,${snapshot.flexibleSalesCount}")
        sb.appendLine("Unresolved Items Count,${snapshot.unresolvedItemsCount}")
        sb.appendLine("Unresolved Revenue Pending Cost,${formatPlainMoney(snapshot.unresolvedRevenueCents)}")
        sb.appendLine("Stock Movements Count,${snapshot.stockMovementsCount}")
        sb.appendLine("Stock In Qty,+${UnitConversionCalculator.formatScaledMilli(snapshot.stockInMilli)}")
        sb.appendLine("Stock Out Qty,-${UnitConversionCalculator.formatScaledMilli(snapshot.stockOutMilli)}")
        sb.appendLine("Purchases Count,${snapshot.purchasesCount}")
        sb.appendLine("Purchases Total,${formatPlainMoney(snapshot.purchasesTotalCents)}")
        sb.appendLine("Purchases Paid,${formatPlainMoney(snapshot.purchasesPaidCents)}")
        sb.appendLine("Low Stock Items,${snapshot.lowStockCount}")
        sb.appendLine("Expiring/Expired Items,${snapshot.expiringSoonCount + snapshot.expiredCount}")
        sb.appendLine("Inventory Cost Valuation,${formatPlainMoney(snapshot.inventoryCostValuationCents)}")
        sb.appendLine("Inventory Retail Valuation,${formatPlainMoney(snapshot.inventoryRetailValuationCents)}")
        sb.appendLine("Expected Inventory Profit,${formatPlainMoney(snapshot.expectedInventoryProfitCents)}")
        sb.appendLine("Customer Receivables,${formatPlainMoney(snapshot.customerReceivablesCents)}")
        sb.appendLine("Supplier Payables,${formatPlainMoney(snapshot.supplierPayablesCents)}")
        sb.appendLine()
        sb.appendLine("Payment Method,Total ($cur)")
        for ((method, amt) in snapshot.paymentMethodTotals) {
            sb.appendLine("$method,${formatPlainMoney(amt)}")
        }
        sb.appendLine()
        sb.appendLine("Product,Qty Sold,Unit,Revenue ($cur),COGS ($cur),Profit ($cur),Margin %,Pending Unresolved Items")
        for (p in snapshot.productProfits) {
            val unitSym = MeasurementUnitsCatalog.symbolFor(p.sellingUnitId)
            val qtyStr = UnitConversionCalculator.formatScaledMilli(p.unitsSoldMilli)
            sb.appendLine("\"${p.productName.replace("\"", "\"\"")}\",$qtyStr,$unitSym,${formatPlainMoney(p.revenueCents)},${formatPlainMoney(p.cogsCents)},${formatPlainMoney(p.profitCents)},${String.format(Locale.US, "%.1f", p.marginPercent)},${p.unresolvedCount}")
        }
        val file = File(getExportsDir(), "minishop_report_${System.currentTimeMillis()}.csv")
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun generateReportPdf(
        settings: ShopSettings,
        snapshot: ReportSnapshot,
        useEthiopianCalendar: Boolean = false,
        language: AppLanguage = AppLanguage.ENGLISH
    ): File {
        val cur = settings.currency
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint().apply {
            color = Color.rgb(17, 94, 89)
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint().apply { color = Color.DKGRAY; textSize = 11f }
        val bodyPaint = Paint().apply { color = Color.BLACK; textSize = 11.5f }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val startDateLabel = formatPeriodDate(snapshot.startMs, useEthiopianCalendar, language, sdf)
        val endDateLabel = formatPeriodDate(snapshot.endMs, useEthiopianCalendar, language, sdf)
        var y = 44f
        canvas.drawText("${settings.shopName} — Financial & Inventory Report", 36f, y, headerPaint)
        y += 18f
        canvas.drawText("Period: $startDateLabel to $endDateLabel | Currency: $cur", 36f, y, subPaint)
        y += 24f

        val lines = mutableListOf(
            "Net Sales" to formatMoney(snapshot.netSalesCents, cur),
            "Normal / Flexible Sales" to "${formatMoney(snapshot.normalSalesRevenueCents, cur)} / ${formatMoney(snapshot.flexibleSalesRevenueCents, cur)}",
            "Tax Collected" to formatMoney(snapshot.taxCollectedCents, cur),
            "Cost of Goods Sold" to formatMoney(snapshot.cogsCents, cur),
            "Realized Gross Profit" to formatMoney(snapshot.grossProfitCents, cur),
            "Operating Expenses" to formatMoney(snapshot.expensesCents, cur),
            "Realized Net Profit" to formatMoney(snapshot.netProfitCents, cur),
            "Expected Inventory Profit" to formatMoney(snapshot.expectedInventoryProfitCents, cur),
            "Completed / Refunded Sales" to "${snapshot.completedSalesCount} / ${snapshot.refundedSalesCount}",
            "Purchases (${snapshot.purchasesCount} POs)" to formatMoney(snapshot.purchasesTotalCents, cur),
            "Inventory Movements (In / Out)" to "${snapshot.stockMovementsCount} (+${UnitConversionCalculator.formatScaledMilli(snapshot.stockInMilli)} / -${UnitConversionCalculator.formatScaledMilli(snapshot.stockOutMilli)})",
            "Inventory Valuation (Cost / Retail)" to "${formatMoney(snapshot.inventoryCostValuationCents, cur)} / ${formatMoney(snapshot.inventoryRetailValuationCents, cur)}",
            "Customer Debt / Supplier Payables" to "${formatMoney(snapshot.customerReceivablesCents, cur)} / ${formatMoney(snapshot.supplierPayablesCents, cur)}"
        )
        if (snapshot.hasUnresolvedProfit) {
            lines += "Pending Reconciliation" to "${snapshot.unresolvedItemsCount} items (${formatMoney(snapshot.unresolvedRevenueCents, cur)})"
        }
        for ((k, v) in lines) {
            canvas.drawText(k, 36f, y, bodyPaint)
            canvas.drawText(v, 330f, y, boldPaint)
            y += 18f
        }

        if (snapshot.paymentMethodTotals.isNotEmpty()) {
            y += 12f
            canvas.drawText("Payment Methods", 36f, y, headerPaint.apply { textSize = 14f })
            y += 18f
            for ((m, amt) in snapshot.paymentMethodTotals) {
                canvas.drawText(m, 36f, y, bodyPaint)
                canvas.drawText(formatMoney(amt, cur), 330f, y, bodyPaint)
                y += 16f
            }
        }

        y += 14f
        canvas.drawText("Top Product Profit Breakdown", 36f, y, headerPaint.apply { textSize = 14f })
        y += 18f
        for (p in snapshot.productProfits.take(12)) {
            val unitSym = MeasurementUnitsCatalog.symbolFor(p.sellingUnitId)
            val qtyStr = UnitConversionCalculator.formatScaledMilli(p.unitsSoldMilli)
            val pendingNote = if (!p.isProfitComplete) "*" else ""
            canvas.drawText("${p.productName.take(24)} ($qtyStr $unitSym)$pendingNote", 36f, y, bodyPaint)
            canvas.drawText("Profit: ${formatMoney(p.profitCents, cur)}", 330f, y, bodyPaint)
            y += 16f
            if (y > 800f) break
        }

        doc.finishPage(page)
        val file = File(getExportsDir(), "minishop_report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun shareFile(file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun formatPeriodDate(
        epochMs: Long,
        useEthiopianCalendar: Boolean,
        language: AppLanguage,
        sdf: SimpleDateFormat
    ): String {
        return if (useEthiopianCalendar) {
            EthiopianCalendar.formatEthiopian(EthiopianCalendar.epochMillisToEthiopian(epochMs), language)
        } else {
            sdf.format(Date(epochMs))
        }
    }

    private fun drawKeyValue(
        canvas: android.graphics.Canvas,
        width: Int,
        y: Float,
        label: String,
        value: String,
        paint: Paint
    ) {
        canvas.drawText(label, 16f, y, paint)
        val vWidth = paint.measureText(value)
        canvas.drawText(value, width - 16f - vWidth, y, paint)
    }
}

fun formatPlainMoney(cents: Long): String {
    val neg = cents < 0
    val abs = kotlin.math.abs(cents)
    val whole = abs / 100
    val frac = abs % 100
    return "${if (neg) "-" else ""}$whole.${frac.toString().padStart(2, '0')}"
}

fun formatMoney(cents: Long, currency: String = "ETB"): String =
    "${formatPlainMoney(cents)} $currency"
