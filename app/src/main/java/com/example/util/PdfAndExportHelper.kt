package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
import com.example.R
import com.example.model.AppStrings
import com.example.model.Debt
import com.example.model.Expense
import com.example.model.InventoryReport
import com.example.model.Invoice
import com.example.model.MonthlySalesRow
import com.example.model.PosConstants
import com.example.model.Product
import com.example.model.StoreConfig
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfAndExportHelper {

    private const val PAGE_W = 595 // A4 points
    private const val PAGE_H = 842
    private const val MARGIN = 36f
    private const val EMERALD = 0xFF1B7448.toInt()
    private const val INK = 0xFF1C2621.toInt()
    private const val MUTED = 0xFF66736C.toInt()
    private const val LINE = 0xFFE0DCD2.toInt()
    private const val CREAM = 0xFFF4F2ED.toInt()
    private const val HEAD_BG = 0xFFEEF4F0.toInt()
    private const val AMBER = 0xFFB45309.toInt()
    private const val CRIMSON = 0xFFB9261E.toInt()

    private fun money(value: Double, currency: String): String =
        String.format(Locale.US, "%.2f %s", value, currency.ifBlank { "$" })

    private fun exportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generateInvoicePdf(
        context: Context,
        config: StoreConfig,
        invoice: Invoice,
        s: AppStrings = AppStrings()
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val borderPaint = Paint().apply {
            color = EMERALD
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(18f, 18f, PAGE_W - 18f, PAGE_H - 18f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = EMERALD
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 12f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED
            textSize = 10.5f
        }
        val rightMutedPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBoldPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }

        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.trust_software_logo)
        }.getOrNull()
        val titleX = if (logoBitmap != null) {
            canvas.drawBitmap(logoBitmap, null, RectF(MARGIN, 28f, MARGIN + 30f, 58f), null)
            logoBitmap.recycle()
            MARGIN + 38f
        } else {
            MARGIN
        }
        canvas.drawText(config.resolvedStoreName(), titleX, 50f, titlePaint)
        var rightY = 44f
        if (config.phone.isNotBlank()) {
            canvas.drawText(config.phone, PAGE_W - MARGIN, rightY, rightMutedPaint)
            rightY += 15f
        }
        if (config.address.isNotBlank()) {
            val addr = if (config.address.length > 30) config.address.take(30) + "…" else config.address
            canvas.drawText(addr, PAGE_W - MARGIN, rightY, rightMutedPaint)
        }

        canvas.drawText(
            "${s.invoiceHash}${invoice.formattedNo()}   |   ${s.dateLabel}: ${invoice.dateStr}",
            MARGIN,
            78f,
            mutedPaint
        )

        val linePaint = Paint().apply {
            color = LINE
            strokeWidth = 1.2f
        }
        canvas.drawLine(MARGIN, 94f, PAGE_W - MARGIN, 94f, linePaint)

        var y = 116f
        canvas.drawText(s.itemCol, MARGIN, y, boldPaint)
        canvas.drawText(s.qtyPrefix, 310f, y, boldPaint)
        canvas.drawText(s.price, 375f, y, boldPaint)
        canvas.drawText(s.totalLabel, PAGE_W - MARGIN, y, rightBoldPaint)
        y += 10f
        canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, linePaint)
        y += 20f

        val cur = config.currency
        invoice.items.forEach { item ->
            if (y > PAGE_H - 180f) return@forEach
            val lineTotal = item.price * item.qty
            canvas.drawText(ellipsize(item.name, bodyPaint, 260f), MARGIN, y, bodyPaint)
            canvas.drawText(item.qty.toString(), 310f, y, bodyPaint)
            canvas.drawText(money(item.price, cur), 375f, y, bodyPaint)
            canvas.drawText(money(lineTotal, cur), PAGE_W - MARGIN, y, rightBodyPaint)
            y += 22f
        }

        y += 14f
        val boxFill = Paint().apply { color = CREAM; style = Paint.Style.FILL }
        val boxStroke = Paint().apply { color = LINE; style = Paint.Style.STROKE; strokeWidth = 1f }
        canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 96f, boxFill)
        canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 96f, boxStroke)

        canvas.drawText("${s.subtotal}: ${money(invoice.subtotal, cur)}", MARGIN + 16f, y + 26f, bodyPaint)
        canvas.drawText("${s.discount}: - ${money(invoice.discount, cur)}", MARGIN + 16f, y + 50f, bodyPaint)
        val netPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = EMERALD
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${s.netDue}: ${money(invoice.total, cur)}", MARGIN + 16f, y + 78f, netPaint)

        val footerPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(
            s.thankYouFooter,
            PAGE_W / 2f,
            PAGE_H - 36f,
            footerPaint
        )

        doc.finishPage(page)
        val file = File(exportDir(context), "Invoice-${invoice.formattedNo()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateInventoryReportPdf(
        context: Context,
        config: StoreConfig,
        report: InventoryReport,
        products: List<Product>,
        monthlyRows: List<MonthlySalesRow>,
        monthlyTotal: MonthlySalesRow,
        rangeLabel: String,
        year: Int,
        s: AppStrings = AppStrings(),
        languageCode: String = "en"
    ): File {
        val writer = MultiPagePdfWriter(s.pageLabel)
        val cur = config.currency
        val locale = Locale.forLanguageTag(languageCode)
        val locMonths = DateFormatSymbols.getInstance(locale).months

        writer.centerTitle(
            s.inventoryReportTitle,
            config.resolvedStoreName(),
            listOfNotNull(
                config.address.takeIf { it.isNotBlank() },
                config.phone.takeIf { it.isNotBlank() }
            ).joinToString("  ·  "),
            "${s.periodLabel}: $rangeLabel  ·  ${s.dateLabel}: ${SimpleDateFormat("M/d/yyyy", Locale.US).format(Date())}"
        )

        writer.heading(s.salesProfitSummary)
        writer.table(
            cols = listOf(s.itemCol to 0.6f, s.valueCol to 0.4f),
            rows = listOf(
                listOf(s.invoicesCount, report.invoiceCount.toString()),
                listOf(s.unitsSold, report.itemsSold.toString()),
                listOf(s.totalSales, money(report.sales, cur)),
                listOf(s.costOfGoods, money(report.cogs, cur)),
                listOf(s.grossProfit, money(report.grossProfit, cur)),
                listOf(s.expenses, money(report.expenses, cur)),
                listOf(s.netProfit, money(report.netProfit, cur))
            ),
            emptyText = s.noData
        )

        writer.heading(s.currentStockSummary)
        writer.table(
            cols = listOf(s.itemCol to 0.6f, s.valueCol to 0.4f),
            rows = listOf(
                listOf("${s.productsWord} (${s.maxWord} ${PosConstants.MAX_PRODUCTS})", "${products.size} / ${PosConstants.MAX_PRODUCTS}"),
                listOf(s.totalUnits, report.stockUnits.toString()),
                listOf(s.stockValueCost, money(report.stockCost, cur)),
                listOf(s.stockValueSale, money(report.stockSale, cur)),
                listOf(s.expectedProfit, money(report.stockSale - report.stockCost, cur)),
                listOf(s.totalDebts, money(report.debtTotal, cur))
            ),
            emptyText = s.noData
        )

        writer.heading("${s.monthlySales} - $year")
        fun mRow(name: String, m: MonthlySalesRow) = listOf(
            name, m.count.toString(), money(m.sales, cur),
            money(m.grossProfit, cur), money(m.expenses, cur), money(m.netProfit, cur)
        )
        val localizedRows = monthlyRows.mapIndexed { idx, row ->
            val mName = locMonths.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: row.name
            mRow(mName, row)
        } + listOf(mRow(s.totalLabel, monthlyTotal))
        writer.table(
            cols = listOf(
                s.colMonth to 0.2f, s.colInv to 0.1f, s.colSales to 0.17f,
                s.colGross to 0.18f, s.colExp to 0.17f, s.colNet to 0.18f
            ),
            rows = localizedRows,
            emptyText = s.noData
        )

        writer.heading(s.topSellingItems)
        writer.table(
            cols = listOf(s.productName to 0.5f, s.qtyPrefix to 0.2f, s.totalSales to 0.3f),
            rows = report.topProducts.map { listOf(it.name, it.qty.toString(), money(it.revenue, cur)) },
            emptyText = s.noSalesInPeriod
        )

        writer.heading(s.salesByCategory)
        writer.table(
            cols = listOf(s.category to 0.5f, s.qtyPrefix to 0.2f, s.totalSales to 0.3f),
            rows = report.categoryStats.map { listOf(it.name, it.qty.toString(), money(it.revenue, cur)) },
            emptyText = s.noSalesInPeriod
        )

        writer.heading(s.lowStockItems, AMBER)
        writer.table(
            cols = listOf(s.productName to 0.5f, s.category to 0.3f, s.leftPrefix to 0.2f),
            rows = report.lowStock.map { listOf(it.name, it.cat, it.stock.toString()) },
            emptyText = s.noLowStock
        )

        writer.heading(s.outOfStockItems, CRIMSON)
        writer.table(
            cols = listOf(s.productName to 0.6f, s.category to 0.4f),
            rows = report.outOfStock.map { listOf(it.name, it.cat) },
            emptyText = s.noOutOfStock
        )

        writer.heading(s.detailedInventory)
        writer.table(
            cols = listOf(s.productName to 0.34f, s.qtyPrefix to 0.1f, s.cost to 0.18f, s.price to 0.18f, s.valueCol to 0.2f),
            rows = products.map {
                listOf(it.name, it.stock.toString(), money(it.cost, cur), money(it.price, cur), money(it.stock * it.cost, cur))
            },
            emptyText = s.noProducts
        )

        val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val file = File(exportDir(context), "Inventory-Report-$dateTag.pdf")
        writer.writeTo(file)
        return file
    }

    fun generateBackupPdf(
        context: Context,
        config: StoreConfig,
        products: List<Product>,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        debts: List<Debt>,
        s: AppStrings = AppStrings()
    ): File {
        val writer = MultiPagePdfWriter(s.pageLabel)
        val cur = config.currency
        writer.centerTitle(
            s.backupSummaryTitle,
            config.resolvedStoreName(),
            listOfNotNull(config.address.takeIf { it.isNotBlank() }, config.phone.takeIf { it.isNotBlank() }).joinToString("  ·  "),
            "${s.dateLabel}: ${SimpleDateFormat("M/d/yyyy, h:mm a", Locale.US).format(Date())}"
        )

        val salesTotal = invoices.sumOf { it.total }
        writer.heading(s.overviewLabel)
        writer.table(
            cols = listOf(s.itemCol to 0.6f, s.valueCol to 0.4f),
            rows = listOf(
                listOf(s.productsWord, "${products.size} / ${PosConstants.MAX_PRODUCTS}"),
                listOf(s.invoicesCount, invoices.size.toString()),
                listOf(s.totalSales, money(salesTotal, cur)),
                listOf(s.expenses, expenses.size.toString()),
                listOf(s.debts, debts.size.toString())
            ),
            emptyText = ""
        )

        writer.heading(s.productsStockLabel)
        writer.table(
            cols = listOf(s.productName to 0.32f, s.category to 0.18f, s.cost to 0.17f, s.price to 0.17f, s.qtyPrefix to 0.16f),
            rows = products.map { listOf(it.name, it.cat, money(it.cost, cur), money(it.price, cur), it.stock.toString()) },
            emptyText = s.noProducts
        )

        writer.heading(s.navInvoices)
        writer.table(
            cols = listOf(s.invoiceHash to 0.12f, s.dateLabel to 0.16f, s.itemsWord to 0.38f, s.discount to 0.16f, s.netDue to 0.18f),
            rows = invoices.map { inv ->
                val names = inv.items.joinToString(", ") { "${it.name} x${it.qty}" }
                listOf("#${inv.formattedNo()}", inv.dateStr, names, money(inv.discount, cur), money(inv.total, cur))
            },
            emptyText = s.noInvoicesRecorded
        )

        writer.heading(s.expenses)
        writer.table(
            cols = listOf(s.description to 0.65f, s.amount to 0.35f),
            rows = expenses.map { listOf(it.title, money(it.amount, cur)) },
            emptyText = s.noExpenses
        )

        writer.heading(s.debts)
        writer.table(
            cols = listOf(s.name to 0.65f, s.amount to 0.35f),
            rows = debts.map { listOf(it.name, money(it.amount, cur)) },
            emptyText = s.noDebts
        )

        val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val file = File(exportDir(context), "Backup-$dateTag.pdf")
        writer.writeTo(file)
        return file
    }

    fun buildInventoryCsv(
        config: StoreConfig,
        report: InventoryReport,
        products: List<Product>,
        monthlyRows: List<MonthlySalesRow>,
        monthlyTotal: MonthlySalesRow,
        rangeLabel: String,
        year: Int,
        s: AppStrings = AppStrings(),
        languageCode: String = "en"
    ): String {
        val locale = Locale.forLanguageTag(languageCode)
        val locMonths = DateFormatSymbols.getInstance(locale).months
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("${s.inventoryReportTitle} - ${config.resolvedStoreName()}", rangeLabel, SimpleDateFormat("M/d/yyyy HH:mm", Locale.US).format(Date())))
        rows.add(emptyList())
        rows.add(listOf(s.salesProfitSummary))
        listOf(
            s.invoicesCount to report.invoiceCount.toString(),
            s.totalSales to String.format(Locale.US, "%.2f", report.sales),
            s.costOfGoods to String.format(Locale.US, "%.2f", report.cogs),
            s.grossProfit to String.format(Locale.US, "%.2f", report.grossProfit),
            s.expenses to String.format(Locale.US, "%.2f", report.expenses),
            s.netProfit to String.format(Locale.US, "%.2f", report.netProfit),
            s.stockValueCost to String.format(Locale.US, "%.2f", report.stockCost),
            s.stockValueSale to String.format(Locale.US, "%.2f", report.stockSale),
            s.totalDebts to String.format(Locale.US, "%.2f", report.debtTotal)
        ).forEach { (k, v) -> rows.add(listOf(k, v)) }

        rows.add(emptyList())
        rows.add(listOf("${s.monthlySales} - $year"))
        rows.add(listOf(s.colMonth, s.invoicesCount, s.colSales, s.grossProfit, s.expenses, s.netProfit))
        monthlyRows.forEachIndexed { idx, m ->
            val mName = locMonths.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: m.name
            rows.add(
                listOf(
                    mName,
                    m.count.toString(),
                    String.format(Locale.US, "%.2f", m.sales),
                    String.format(Locale.US, "%.2f", m.grossProfit),
                    String.format(Locale.US, "%.2f", m.expenses),
                    String.format(Locale.US, "%.2f", m.netProfit)
                )
            )
        }
        rows.add(
            listOf(
                s.totalLabel,
                monthlyTotal.count.toString(),
                String.format(Locale.US, "%.2f", monthlyTotal.sales),
                String.format(Locale.US, "%.2f", monthlyTotal.grossProfit),
                String.format(Locale.US, "%.2f", monthlyTotal.expenses),
                String.format(Locale.US, "%.2f", monthlyTotal.netProfit)
            )
        )

        rows.add(emptyList())
        rows.add(listOf(s.detailedInventory))
        rows.add(listOf(s.productName, s.category, s.qtyPrefix, s.cost, s.salePrice, s.stockValueCost, s.stockValueSale))
        products.forEach { p ->
            rows.add(
                listOf(
                    p.name,
                    p.cat,
                    p.stock.toString(),
                    String.format(Locale.US, "%.2f", p.cost),
                    String.format(Locale.US, "%.2f", p.price),
                    String.format(Locale.US, "%.2f", p.stock * p.cost),
                    String.format(Locale.US, "%.2f", p.stock * p.price)
                )
            )
        }

        return "\uFEFF" + rows.joinToString("\r\n") { row ->
            row.joinToString(",") { cell -> "\"${cell.replace("\"", "\"\"")}\"" }
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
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
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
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
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                    } else {
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var t = text
        while (t.length > 1 && paint.measureText("$t…") > maxWidth) {
            t = t.dropLast(1)
        }
        return "$t…"
    }

    private class MultiPagePdfWriter(private val pageLabel: String) {
        private val doc = PdfDocument()
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var pageNum = 0
        private var y = MARGIN
        private val contentWidth = PAGE_W - 2f * MARGIN

        private val h1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = EMERALD
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        private val subCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        private val mutedCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = EMERALD
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val headTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 9.5f
        }
        private val emptyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED
            textSize = 9.5f
        }

        init {
            startNewPage()
        }

        private fun finishCurrentPage() {
            currentPage?.let { page ->
                canvas?.drawText(
                    "$pageLabel $pageNum  ·  Trust Software Company",
                    PAGE_W / 2f,
                    PAGE_H - 18f,
                    mutedCenterPaint
                )
                doc.finishPage(page)
            }
            currentPage = null
            canvas = null
        }

        private fun startNewPage() {
            finishCurrentPage()
            pageNum++
            val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create()
            val p = doc.startPage(info)
            currentPage = p
            canvas = p.canvas.apply { drawColor(Color.WHITE) }
            y = MARGIN
        }

        private fun ensureSpace(height: Float) {
            if (y + height > PAGE_H - MARGIN - 24f) {
                startNewPage()
            }
        }

        fun centerTitle(title: String, store: String, sub1: String, sub2: String) {
            val c = canvas ?: return
            c.drawText(title, PAGE_W / 2f, y + 18f, h1Paint)
            y += 38f
            if (store.isNotBlank()) {
                c.drawText(store, PAGE_W / 2f, y, subCenterPaint)
                y += 18f
            }
            if (sub1.isNotBlank()) {
                c.drawText(sub1, PAGE_W / 2f, y, mutedCenterPaint)
                y += 15f
            }
            if (sub2.isNotBlank()) {
                c.drawText(sub2, PAGE_W / 2f, y, mutedCenterPaint)
                y += 18f
            }
            y += 8f
        }

        fun heading(title: String, colorInt: Int = EMERALD) {
            ensureSpace(42f)
            y += 8f
            val c = canvas ?: return
            sectionPaint.color = colorInt
            c.drawText(title, MARGIN, y + 12f, sectionPaint)
            val rule = Paint().apply { color = colorInt; strokeWidth = 1f }
            c.drawLine(MARGIN, y + 18f, PAGE_W - MARGIN, y + 18f, rule)
            y += 28f
        }

        fun table(cols: List<Pair<String, Float>>, rows: List<List<String>>, emptyText: String) {
            val rowH = 22f
            fun drawHeader() {
                ensureSpace(rowH * 2f)
                val c = canvas ?: return
                val bg = Paint().apply { color = HEAD_BG; style = Paint.Style.FILL }
                c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, bg)
                var x = MARGIN
                cols.forEach { (title, weight) ->
                    c.drawText(ellipsize(title, headTextPaint, contentWidth * weight - 8f), x + 5f, y + 14f, headTextPaint)
                    x += contentWidth * weight
                }
                y += rowH
            }

            drawHeader()
            if (rows.isEmpty()) {
                val c = canvas ?: return
                c.drawText(emptyText, MARGIN + 6f, y + 14f, emptyTextPaint)
                y += rowH + 6f
                return
            }

            val stripe = Paint().apply { color = 0xFFFAFCFB.toInt(); style = Paint.Style.FILL }
            val divider = Paint().apply { color = 0xFFE3EAE6.toInt(); strokeWidth = 0.6f }
            rows.forEachIndexed { idx, row ->
                if (y + rowH > PAGE_H - MARGIN - 24f) {
                    startNewPage()
                    drawHeader()
                }
                val c = canvas ?: return@forEachIndexed
                if (idx % 2 == 1) {
                    c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, stripe)
                }
                var x = MARGIN
                cols.forEachIndexed { colIdx, (_, weight) ->
                    val cw = contentWidth * weight
                    val text = row.getOrElse(colIdx) { "" }
                    c.drawText(ellipsize(text, cellTextPaint, cw - 10f), x + 5f, y + 14f, cellTextPaint)
                    x += cw
                }
                c.drawLine(MARGIN, y + rowH, PAGE_W - MARGIN, y + rowH, divider)
                y += rowH
            }
            y += 8f
        }

        fun writeTo(file: File) {
            finishCurrentPage()
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
        }
    }
}
