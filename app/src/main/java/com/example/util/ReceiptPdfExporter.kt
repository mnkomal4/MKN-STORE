package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.model.Bill
import com.example.model.Product
import com.example.model.Shop
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream

object ReceiptPdfExporter {

    fun generateBillPdfFile(context: Context, shop: Shop, bill: Bill): File {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "${bill.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")}.pdf")
        FileOutputStream(file).use { out ->
            writeBillPdfToStream(shop, bill, out)
        }
        return file
    }

    fun writeBillPdfToStream(shop: Shop, bill: Bill, output: OutputStream) {
        val pageWidth = 420
        val estimatedHeight = 460 + (bill.items.size * 34)
        val pageHeight = estimatedHeight.coerceAtLeast(620)

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        drawBillOnCanvas(page.canvas, pageWidth, shop, bill)
        pdf.finishPage(page)

        pdf.writeTo(output)
        pdf.close()
    }

    fun saveBillPdfToFilesApp(context: Context, shop: Shop, bill: Bill): Result<SavedFileResult> {
        val safeName = "${bill.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")}.pdf"
        return FilesAppStorageHelper.saveFileToVisibleStorage(
            context = context,
            fileName = safeName,
            mimeType = "application/pdf"
        ) { out ->
            writeBillPdfToStream(shop, bill, out)
        }
    }

    private fun drawBillOnCanvas(canvas: Canvas, width: Int, shop: Shop, bill: Bill) {
        canvas.drawColor(Color.WHITE)
        val headerBgPaint = Paint().apply { color = Color.parseColor("#0D502F") }
        val goldPaint = Paint().apply { color = Color.parseColor("#D4AF37"); strokeWidth = 3f }
        val whiteTitlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val whiteSubPaint = Paint().apply {
            color = Color.parseColor("#D6F2E0")
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint().apply {
            color = Color.parseColor("#0F2418")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#22382B")
            textSize = 10.5f
        }
        val rightPaint = Paint().apply {
            color = Color.parseColor("#0F2418")
            textSize = 11f
            textAlign = Paint.Align.RIGHT
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#C5D6C9")
            strokeWidth = 1f
        }

        // Top Brand Header
        canvas.drawRect(0f, 0f, width.toFloat(), 78f, headerBgPaint)
        canvas.drawLine(0f, 78f, width.toFloat(), 78f, goldPaint)
        canvas.drawText(shop.name.ifBlank { "MKN PROVISION STORE" }, width / 2f, 30f, whiteTitlePaint)
        canvas.drawText(shop.address.take(52), width / 2f, 48f, whiteSubPaint)
        val metaLine = buildString {
            append(shop.phone)
            if (shop.gstNumber.isNotBlank()) append(" • GSTIN: ${shop.gstNumber}")
        }
        canvas.drawText(metaLine, width / 2f, 64f, whiteSubPaint)

        var y = 102f
        val left = 20f
        val right = width - 20f

        canvas.drawText("Invoice: ${bill.invoiceNumber}", left, y, boldPaint)
        canvas.drawText(formatDateTime(bill.createdAtMillis), right, y, rightPaint)
        y += 16f
        canvas.drawText("Cashier: ${bill.cashierName}", left, y, bodyPaint)
        canvas.drawText("Pay: ${bill.paymentMethod} (${bill.paymentStatus})", right, y, rightPaint)
        if (bill.customerName.isNotBlank()) {
            y += 15f
            canvas.drawText("Customer: ${bill.customerName} ${bill.customerPhone}".trim(), left, y, bodyPaint)
        }

        y += 14f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 16f

        // Table Header
        canvas.drawText("Item", left, y, boldPaint)
        canvas.drawText("Qty", 235f, y, boldPaint)
        canvas.drawText("Rate", 295f, y, boldPaint)
        canvas.drawText("Total", right, y, rightPaint)
        y += 10f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 18f

        bill.items.forEach { item ->
            canvas.drawText(item.name.take(26), left, y, bodyPaint)
            canvas.drawText("${formatQty(item.quantity)} ${item.unit}", 235f, y, bodyPaint)
            canvas.drawText(formatCurrency(item.unitPrice), 295f, y, bodyPaint)
            canvas.drawText(formatCurrency(item.lineTotal), right, y, rightPaint)
            y += 22f
        }

        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 18f

        canvas.drawText("Subtotal", left, y, bodyPaint)
        canvas.drawText(formatCurrency(bill.subtotal), right, y, rightPaint)
        y += 16f
        if (bill.taxAmount > 0.0) {
            canvas.drawText("Applicable Tax (GST)", left, y, bodyPaint)
            canvas.drawText(formatCurrency(bill.taxAmount), right, y, rightPaint)
            y += 16f
        }
        if (bill.discountAmount > 0.0) {
            canvas.drawText("Discount", left, y, bodyPaint)
            canvas.drawText("-${formatCurrency(bill.discountAmount)}", right, y, rightPaint)
            y += 16f
        }

        y += 4f
        val totalPaint = Paint(boldPaint).apply { textSize = 14f; color = Color.parseColor("#0D502F") }
        val totalRightPaint = Paint(totalPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("FINAL TOTAL", left, y, totalPaint)
        canvas.drawText(formatCurrency(bill.finalTotal), right, y, totalRightPaint)
        y += 18f

        if (bill.paymentMethod.equals("Cash", ignoreCase = true) && bill.cashReceived > 0.0) {
            canvas.drawText("Cash Received: ${formatCurrency(bill.cashReceived)}", left, y, bodyPaint)
            canvas.drawText("Change: ${formatCurrency(bill.changeDue)}", right, y, rightPaint)
            y += 18f
        }

        if (bill.upiTransactionRef.isNotBlank()) {
            canvas.drawText("Txn Ref: ${bill.upiTransactionRef}", left, y, bodyPaint)
            y += 18f
        }

        y += 12f
        canvas.drawLine(left, y, right, y, dividerPaint)
        y += 20f
        val footerPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER; color = Color.parseColor("#4A6354") }
        canvas.drawText(shop.invoiceFooter.ifBlank { "Thank you for shopping at MKN PROVISION STORE!" }, width / 2f, y, footerPaint)
    }

    fun printBill(context: Context, shop: Shop, bill: Bill) {
        val file = generateBillPdfFile(context, shop, bill)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "${shop.name} - ${bill.invoiceNumber}"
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
                val info = PrintDocumentInfo.Builder("${bill.invoiceNumber}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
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

    fun getShareableUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareBillPdf(context: Context, shop: Shop, bill: Bill) {
        val pdfFile = generateBillPdfFile(context, shop, bill)
        val uri = getShareableUri(context, pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${shop.name} Invoice ${bill.invoiceNumber}")
            putExtra(Intent.EXTRA_TEXT, buildWhatsAppBillText(shop, bill))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Download / Share Invoice PDF"))
    }

    fun shareViaWhatsApp(context: Context, shop: Shop, bill: Bill) {
        val pdfFile = generateBillPdfFile(context, shop, bill)
        val uri = getShareableUri(context, pdfFile)
        val summary = buildWhatsAppBillText(shop, bill)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_TEXT, summary)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage("com.whatsapp")
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, summary)
            }
            context.startActivity(Intent.createChooser(fallback, "Share Bill via WhatsApp or Messaging"))
        }
    }

    fun buildWhatsAppBillText(shop: Shop, bill: Bill): String = buildString {
        appendLine("*${shop.name}*")
        appendLine("Invoice: *${bill.invoiceNumber}*")
        appendLine("Date: ${formatDateTime(bill.createdAtMillis)}")
        appendLine("------------------------------")
        bill.items.forEach { item ->
            appendLine("• ${item.name} (${formatQty(item.quantity)} ${item.unit} × ${formatCurrency(item.unitPrice)}) = ${formatCurrency(item.lineTotal)}")
        }
        appendLine("------------------------------")
        appendLine("Subtotal: ${formatCurrency(bill.subtotal)}")
        if (bill.taxAmount > 0) appendLine("Tax: ${formatCurrency(bill.taxAmount)}")
        if (bill.discountAmount > 0) appendLine("Discount: -${formatCurrency(bill.discountAmount)}")
        appendLine("*Total Paid: ${formatCurrency(bill.finalTotal)}*")
        appendLine("Payment: ${bill.paymentMethod} (${bill.paymentStatus})")
        appendLine(shop.invoiceFooter)
    }

    fun buildSalesCsvText(bills: List<Bill>): String = buildString {
        appendLine("InvoiceNumber,Date,Cashier,PaymentMethod,PaymentStatus,Subtotal,Tax,Discount,FinalTotal,EstimatedProfit")
        bills.forEach { b ->
            appendLine(
                listOf(
                    b.invoiceNumber,
                    "\"${formatDateTime(b.createdAtMillis)}\"",
                    "\"${b.cashierName}\"",
                    b.paymentMethod,
                    b.paymentStatus,
                    b.subtotal,
                    b.taxAmount,
                    b.discountAmount,
                    b.finalTotal,
                    b.estimatedProfit
                ).joinToString(",")
            )
        }
    }

    fun saveSalesCsvToFilesApp(context: Context, shop: Shop, bills: List<Bill>): Result<SavedFileResult> {
        val fileName = "${shop.invoicePrefix}_Sales_Report_${System.currentTimeMillis()}.csv"
        val csv = buildSalesCsvText(bills)
        return FilesAppStorageHelper.saveFileToVisibleStorage(
            context = context,
            fileName = fileName,
            mimeType = "text/csv"
        ) { out ->
            out.write(csv.toByteArray(Charsets.UTF_8))
        }
    }

    fun shareSalesCsv(context: Context, shop: Shop, bills: List<Bill>) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "${shop.invoicePrefix}_Sales_Report_${System.currentTimeMillis()}.csv")
        file.writeText(buildSalesCsvText(bills))
        val uri = getShareableUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${shop.name} Sales Report")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Sales Report CSV"))
    }

    fun buildProductsCsvText(products: List<Product>): String = buildString {
        appendLine("Name,PrimaryBarcode,Category,SellingPrice,PurchasePrice,StockQty,Unit")
        products.forEach { p ->
            appendLine(
                listOf(
                    "\"${p.name}\"",
                    p.primaryBarcode,
                    "\"${p.category}\"",
                    p.sellingPrice,
                    p.purchasePrice,
                    p.stockQty,
                    p.unit
                ).joinToString(",")
            )
        }
    }

    fun saveProductsCsvToFilesApp(context: Context, shop: Shop, products: List<Product>): Result<SavedFileResult> {
        val fileName = "${shop.invoicePrefix}_Products_Barcodes_${System.currentTimeMillis()}.csv"
        val csv = buildProductsCsvText(products)
        return FilesAppStorageHelper.saveFileToVisibleStorage(
            context = context,
            fileName = fileName,
            mimeType = "text/csv"
        ) { out ->
            out.write(csv.toByteArray(Charsets.UTF_8))
        }
    }

    fun exportProductsCsv(context: Context, shop: Shop, products: List<Product>) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "${shop.invoicePrefix}_Products_Barcodes.csv")
        file.writeText(buildProductsCsvText(products))
        val uri = getShareableUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Product Barcode Catalog CSV"))
    }
}
