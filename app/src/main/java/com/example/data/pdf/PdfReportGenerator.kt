package com.example.data.pdf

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
import com.example.data.model.MemberPaymentReport
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class PdfTableReport(
    val title: String,
    val subtitle: String,
    val summaryPairs: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>,
    val footerTotalLine: String? = null
)

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in PostScript points
    private const val PAGE_HEIGHT = 842 // A4 height
    private const val MARGIN = 32f

    fun buildMemberReportPdfModel(report: MemberPaymentReport): PdfTableReport {
        val summary = listOf(
            "ሙሉእ ስም" to report.member.fullName,
            "ቁፅሪ ስልኪ" to report.member.phoneNumber,
            "ጉሩፓት" to report.groupBreakdowns.joinToString(", ") { it.group.name }.ifEmpty { "-" },
            "ብዝሒ ብፅሒት (Shares)" to "${report.totalShares}",
            "ቁፅርታት ትኬት" to report.allTickets.joinToString(", ") { it.ticket.ticketNumber }.ifEmpty { "-" },
            "ዝፅበ ኣብ ሓደ ዙር" to CurrencyFormatter.formatEtb(report.totalExpectedPerRoundMinor),
            "ክሳብ ሎሚ ዝተኸፈለ" to CurrencyFormatter.formatEtb(report.totalPaidMinor),
            "ዘይተኸፈለ ዕዳ" to CurrencyFormatter.formatEtb(report.totalOutstandingMinor),
            "ብዝሒ ክፍሊታት" to "${report.totalPaymentsCount}",
            "መወዳእታ ክፍሊት" to (report.lastPaymentDate?.let { CurrencyFormatter.formatDate(it) } ?: "-"),
            "መንገዲ ክፍሊት" to report.paymentMethodsUsed.joinToString(", ").ifEmpty { "-" }
        )

        val rows = report.paymentHistory.map { item ->
            listOf(
                "ዙር ${item.roundNumber}",
                item.ticketNumber,
                CurrencyFormatter.formatEtb(item.amountMinor),
                item.paymentMethod,
                CurrencyFormatter.formatDate(item.paymentDate)
            )
        }

        return PdfTableReport(
            title = "ጎጀይ ዕቁብ - ሪፖርት ክፍሊት ዓሚል",
            subtitle = "${report.member.fullName} (${report.member.phoneNumber}) • ዕለት: ${CurrencyFormatter.formatDate(System.currentTimeMillis())}",
            summaryPairs = summary,
            headers = listOf("ዙር", "ትኬት", "መጠን (ETB)", "መንገዲ", "ዕለት"),
            rows = rows,
            footerTotalLine = "ጠቕላላ ዝተኸፈለ: ${CurrencyFormatter.formatEtb(report.totalPaidMinor)}  |  ቀሪ ዕዳ: ${CurrencyFormatter.formatEtb(report.totalOutstandingMinor)}"
        )
    }

    fun generatePdfBytes(report: PdfTableReport): ByteArray {
        return try {
            generateWithAndroidPdfDocument(report)
        } catch (_: Throwable) {
            generateFallbackPdf14Bytes(report)
        }
    }

    private fun generateWithAndroidPdfDocument(report: PdfTableReport): ByteArray {
        val document = PdfDocument()

        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#0E4D2E")
            style = Paint.Style.FILL
        }
        val goldAccentPaint = Paint().apply {
            color = Color.parseColor("#D4AF37")
            style = Paint.Style.FILL
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#FAF3DC")
            textSize = 10f
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#445249")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#132018")
            textSize = 10f
            isAntiAlias = true
        }
        val tableHeaderBg = Paint().apply {
            color = Color.parseColor("#145C39")
            style = Paint.Style.FILL
        }
        val tableHeaderText = Paint().apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val altRowPaint = Paint().apply {
            color = Color.parseColor("#F8F5EB")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#D3CBB8")
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }
        val footerPaint = Paint().apply {
            color = Color.parseColor("#0E4D2E")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val contentWidth = PAGE_WIDTH - MARGIN * 2
        val colCount = report.headers.size.coerceAtLeast(1)
        val colWidth = contentWidth / colCount

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas: Canvas = page.canvas

        fun drawHeader(c: Canvas): Float {
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 72f, headerBgPaint)
            c.drawRect(0f, 72f, PAGE_WIDTH.toFloat(), 76f, goldAccentPaint)
            c.drawText(report.title, MARGIN, 34f, titlePaint)
            c.drawText(report.subtitle, MARGIN, 54f, subtitlePaint)
            return 94f
        }

        fun drawTableHeaders(c: Canvas, yPos: Float): Float {
            c.drawRect(MARGIN, yPos, PAGE_WIDTH - MARGIN, yPos + 22f, tableHeaderBg)
            report.headers.forEachIndexed { idx, h ->
                val x = MARGIN + idx * colWidth + 4f
                c.drawText(h.take(20), x, yPos + 15f, tableHeaderText)
            }
            return yPos + 22f
        }

        var y = drawHeader(canvas)

        if (report.summaryPairs.isNotEmpty()) {
            val halfWidth = contentWidth / 2f
            val pairs = report.summaryPairs
            var i = 0
            while (i < pairs.size) {
                val left = pairs[i]
                val right = pairs.getOrNull(i + 1)
                canvas.drawText("${left.first}:", MARGIN, y, labelPaint)
                canvas.drawText(left.second.take(36), MARGIN + 95f, y, valuePaint)
                if (right != null) {
                    canvas.drawText("${right.first}:", MARGIN + halfWidth, y, labelPaint)
                    canvas.drawText(right.second.take(34), MARGIN + halfWidth + 95f, y, valuePaint)
                }
                y += 16f
                i += 2
            }
            y += 10f
        }

        y = drawTableHeaders(canvas, y)

        report.rows.forEachIndexed { rowIndex, row ->
            if (y > PAGE_HEIGHT - 64f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawHeader(canvas)
                y = drawTableHeaders(canvas, y)
            }

            if (rowIndex % 2 == 1) {
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, altRowPaint)
            }
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, borderPaint)

            row.forEachIndexed { colIdx, cellText ->
                if (colIdx < colCount) {
                    val x = MARGIN + colIdx * colWidth + 4f
                    canvas.drawText(cellText.take(22), x, y + 14f, valuePaint)
                }
            }
            y += 20f
        }

        report.footerTotalLine?.let { totalLine ->
            if (y > PAGE_HEIGHT - 50f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawHeader(canvas)
            }
            y += 16f
            canvas.drawText(totalLine, MARGIN, y, footerPaint)
        }

        document.finishPage(page)
        val out = ByteArrayOutputStream()
        document.writeTo(out)
        document.close()
        return out.toByteArray()
    }

    private fun generateFallbackPdf14Bytes(report: PdfTableReport): ByteArray {
        val lines = buildList {
            add(report.title)
            if (report.subtitle.isNotBlank()) add(report.subtitle)
            add("---")
            report.summaryPairs.forEach { (k, v) -> add("$k: $v") }
            add("---")
            add(report.headers.joinToString(" | "))
            report.rows.forEach { row -> add(row.joinToString(" | ")) }
            report.footerTotalLine?.let {
                add("---")
                add(it)
            }
        }
        fun escPdf(s: String): String = buildString {
            for (ch in s) {
                when (ch) {
                    '\\', '(', ')' -> append('\\').append(ch)
                    else -> if (ch.code in 32..126) append(ch) else append('?')
                }
            }
        }
        val streamContent = buildString {
            append("BT\n/F1 10 Tf\n40 800 Td\n14 TL\n")
            lines.take(50).forEachIndexed { idx, line ->
                if (idx == 0) append("(${escPdf(line)}) Tj\n")
                else append("T* (${escPdf(line)}) Tj\n")
            }
            append("ET\n")
        }
        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n",
            "4 0 obj\n<< /Length ${streamContent.toByteArray(Charsets.US_ASCII).size} >>\nstream\n$streamContent\nendstream\nendobj\n",
            "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"
        )
        val sb = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        for (obj in objects) {
            offsets.add(sb.length)
            sb.append(obj)
        }
        val xrefOffset = sb.length
        sb.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        for (off in offsets) {
            sb.append(String.format("%010d 00000 n \n", off))
        }
        sb.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        return sb.toString().toByteArray(Charsets.US_ASCII)
    }

    suspend fun savePdfToUri(context: Context, uri: Uri, report: PdfTableReport): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val bytes = generatePdfBytes(report)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: return@withContext false
                true
            } catch (_: Exception) {
                false
            }
        }

    suspend fun shareBytesOffline(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        chooserTitle: String
    ) = withContext(Dispatchers.IO) {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(reportsDir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        withContext(Dispatchers.Main) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        }
    }

    fun printPdfReport(context: Context, jobName: String, report: PdfTableReport) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val pdfBytes = generatePdfBytes(report)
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
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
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
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        out.write(pdfBytes)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
