package com.powerpos.mobile.ui.components

import android.content.Context
import android.graphics.Canvas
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
import com.powerpos.mobile.domain.ReceiptFormatter
import com.powerpos.mobile.domain.ReceiptPaper
import com.powerpos.mobile.domain.SaleRecord
import java.io.FileOutputStream

/**
 * Streams a text receipt into a PDF for Android's print framework. 80 mm pages
 * are narrow thermal strips; A4 pages use a larger readable type.
 */
class ReceiptPrintAdapter(
    context: Context,
    private val record: SaleRecord,
    private val paper: ReceiptPaper,
) : PrintDocumentAdapter() {
    private val appContext = context.applicationContext

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder("PowerPOS-${record.receiptNo}.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
            .build()
        callback.onLayoutFinished(info, oldAttributes != newAttributes)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        val document = PdfDocument()
        try {
            val a4 = paper == ReceiptPaper.A4
            val pageWidth = if (a4) 595f else 226.77f
            val pageHeight = 842f
            val margin = if (a4) 42f else 9f
            val fontSize = if (a4) 10.5f else 8.2f
            val lineHeight = fontSize * 1.42f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                textSize = fontSize
            }
            val titlePaint = Paint(paint).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = if (a4) 15f else 11.5f
            }
            val source = ReceiptFormatter.text(record).lines()
            var pageNumber = 1
            var page = document.startPage(
                PdfDocument.PageInfo.Builder(pageWidth.toInt(), pageHeight.toInt(), pageNumber).create(),
            )
            var canvas: Canvas = page.canvas
            var y = margin + titlePaint.textSize
            val contentWidth = pageWidth - margin * 2

            fun newPage() {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth.toInt(), pageHeight.toInt(), pageNumber).create(),
                )
                canvas = page.canvas
                y = margin + titlePaint.textSize
            }

            for (rawLine in source) {
                val linePaint = if (rawLine.startsWith("Receipt:") || rawLine == source.firstOrNull { it.isNotBlank() }) titlePaint else paint
                val maxChars = (contentWidth / linePaint.measureText("M")).toInt().coerceAtLeast(12)
                val chunks = wrap(rawLine, maxChars)
                for (chunk in chunks) {
                    if (cancellationSignal?.isCanceled == true) {
                        document.finishPage(page)
                        document.close()
                        callback.onWriteCancelled()
                        return
                    }
                    if (y + linePaint.textSize > pageHeight - margin) newPage()
                    canvas.drawText(chunk, margin, y, linePaint)
                    y += lineHeight
                }
            }
            document.finishPage(page)
            FileOutputStream(destination.fileDescriptor).use { output -> document.writeTo(output) }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (exception: Exception) {
            runCatching { document.close() }
            callback.onWriteFailed(exception.message ?: "The receipt PDF could not be created.")
            return
        }
        runCatching { document.close() }
    }

    private fun wrap(line: String, maxChars: Int): List<String> {
        if (line.isEmpty()) return listOf("")
        if (line.length <= maxChars) return listOf(line)
        val result = mutableListOf<String>()
        var remaining = line
        while (remaining.length > maxChars) {
            var cut = remaining.lastIndexOf(' ', maxChars)
            if (cut <= 0) cut = maxChars
            result += remaining.substring(0, cut).trimEnd()
            remaining = remaining.substring(cut).trimStart()
        }
        if (remaining.isNotEmpty()) result += remaining
        return result
    }
}
