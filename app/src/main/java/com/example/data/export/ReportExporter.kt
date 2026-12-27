package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.formatDate
import com.example.core.formatTaka
import com.example.domain.AccountingTransaction
import com.example.domain.BusinessProfile
import com.example.domain.FinancialSummary
import com.example.domain.Party
import com.example.domain.Product
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    fun exportPdfReport(
        context: Context,
        business: BusinessProfile?,
        summary: FinancialSummary,
        products: List<Product>,
        parties: List<Party>,
        aiNarrative: String?,
        language: AppLanguage
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, "hishab_report_${System.currentTimeMillis()}.pdf")

            val doc = PdfDocument()
            var pageNum = 1
            var pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
            var page = doc.startPage(pageInfo)
            var canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#0B1F3A")
                textSize = 20f
                isFakeBoldText = true
            }
            val headerPaint = Paint().apply {
                color = Color.parseColor("#0B1F3A")
                textSize = 14f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 11f
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 10f
            }

            var y = 48f
            fun nextPageIfNeeded(requiredHeight: Float = 24f) {
                if (y + requiredHeight > 790f) {
                    doc.finishPage(page)
                    pageNum++
                    pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                    page = doc.startPage(pageInfo)
                    canvas = page.canvas
                    y = 48f
                }
            }

            fun drawLine(text: String, paint: Paint = bodyPaint, step: Float = 18f) {
                nextPageIfNeeded(step)
                canvas.drawText(text, 40f, y, paint)
                y += step
            }

            drawLine(
                bi("হিসাব AI — আর্থিক রিপোর্ট", "Hishab AI — Financial Report", language),
                titlePaint,
                26f
            )
            drawLine(
                "${business?.businessName ?: "Business"} | ${formatDate(System.currentTimeMillis(), language)}",
                mutedPaint,
                24f
            )

            drawLine(bi("লাভ-ক্ষতি সারাংশ (Profit & Loss)", "Profit & Loss Summary", language), headerPaint, 22f)
            drawLine("${bi("মোট বার্ষিক আয়:", "Annual Revenue:", language)} ${formatTaka(summary.yearlyRevenue, language)}")
            drawLine("${bi("বিক্রিত পণ্যের ব্যয় (COGS):", "Cost of Goods Sold:", language)} ${formatTaka(summary.yearlyCogs, language)}")
            drawLine("${bi("মোট লাভ (Gross Profit):", "Gross Profit:", language)} ${formatTaka(summary.yearlyGrossProfit, language)}")
            drawLine("${bi("পরিচালন খরচ:", "Operating Expenses:", language)} ${formatTaka(summary.yearlyOperatingExpenses, language)}")
            drawLine("${bi("নিট লাভ (Net Profit):", "Net Profit:", language)} ${formatTaka(summary.yearlyNetProfit, language)}")

            y += 10f
            drawLine(bi("নগদ ও বকেয়া অবস্থান (Cash & Dues)", "Cash & Dues Summary", language), headerPaint, 22f)
            drawLine("${bi("বর্তমান নগদ ব্যালেন্স:", "Current Cash Balance:", language)} ${formatTaka(summary.currentCashBalance, language)}")
            drawLine("${bi("ক্রেতাদের কাছে পাওনা:", "Customer Receivables:", language)} ${formatTaka(summary.outstandingCustomerDues, language)}")
            drawLine("${bi("সাপ্লায়ার দেনা:", "Supplier Payables:", language)} ${formatTaka(summary.outstandingSupplierDues, language)}")
            drawLine("${bi("সমাপনী মজুদ মূল্য:", "Closing Inventory Value:", language)} ${formatTaka(summary.closingInventoryValue, language)}")

            if (products.isNotEmpty()) {
                y += 10f
                drawLine(bi("মজুদ পণ্য তালিকা", "Inventory Summary", language), headerPaint, 22f)
                products.take(25).forEach { p ->
                    drawLine("${p.displayName(language)} — ${p.stockQuantity} ${p.unit} (${formatTaka(p.sellingPrice, language)})")
                }
            }

            if (parties.isNotEmpty()) {
                y += 10f
                drawLine(bi("বাকি ও দেনা তালিকা", "Customer & Supplier Balances", language), headerPaint, 22f)
                parties.take(25).forEach { party ->
                    drawLine("${party.name} (${party.typeEnum.label(language)}): ${formatTaka(party.balanceDue, language)}")
                }
            }

            if (!aiNarrative.isNullOrBlank()) {
                y += 10f
                drawLine(bi("AI আর্থিক বিশ্লেষণ", "AI Financial Narrative", language), headerPaint, 22f)
                aiNarrative.lines().forEach { rawLine ->
                    rawLine.chunked(82).forEach { chunk ->
                        drawLine(chunk, bodyPaint, 16f)
                    }
                }
            }

            doc.finishPage(page)
            FileOutputStream(file).use { out ->
                doc.writeTo(out)
            }
            doc.close()
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportCsvSpreadsheet(
        context: Context,
        business: BusinessProfile?,
        transactions: List<AccountingTransaction>,
        language: AppLanguage
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(dir, "hishab_ledger_${System.currentTimeMillis()}.csv")
            val sb = StringBuilder()
            // UTF-8 BOM so Microsoft Excel opens Bangla script cleanly
            sb.append('\uFEFF')
            sb.appendLine("Business,Date,Type,Product/Category,Party,Quantity,Amount(BDT),Paid(BDT),Due(BDT),COGS(BDT),PaymentMethod,Note")
            val bizName = (business?.businessName ?: "Hishab AI").replace(",", " ")
            for (tx in transactions.filter { !it.voided }) {
                val date = formatDate(tx.txDateMillis, AppLanguage.EN).replace(",", " ")
                val item = (tx.productName ?: tx.category ?: "").replace(",", " ")
                val party = (tx.partyName ?: "").replace(",", " ")
                val note = (tx.note ?: "").replace(",", " ")
                sb.appendLine(
                    "$bizName,$date,${tx.typeEnum.label(language)},$item,$party,${tx.quantity},${tx.amount},${tx.paidAmount},${tx.dueAmount},${tx.cogsAmount},${tx.paymentEnum.label(language)},$note"
                )
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareExportedFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
