package com.powerpos.mobile.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.powerpos.mobile.data.ShopLogo
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.PriceTier
import com.powerpos.mobile.domain.PromptPay
import com.powerpos.mobile.domain.ReceiptPaper
import com.powerpos.mobile.domain.SaleRecord
import com.powerpos.mobile.domain.Shop
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private const val A4_PAGE_WIDTH = 595
private const val A4_PAGE_HEIGHT = 842
private const val A4_SIDE_MARGIN = 42f
private const val A4_TOP_MARGIN = 40f
private const val A4_BOTTOM_MARGIN = 40f
private const val THERMAL_PAGE_WIDTH = 227
private const val THERMAL_SIDE_MARGIN = 10f
private const val THERMAL_TOP_MARGIN = 10f
private const val THERMAL_BOTTOM_MARGIN = 12f
private const val MAX_THERMAL_PAGE_HEIGHT = 14400f

/**
 * Writes an emailed receipt as a real PDF using Android's PdfDocument. The
 * receipt content follows [com.powerpos.mobile.domain.ReceiptHtml] (shop
 * header and logo, items and add-ons, totals, PromptPay QR, note and footer),
 * with a 80 mm roll page or A4 pages according to [ReceiptPaper].
 */
class ReceiptPdfWriter(private val context: Context) {
    fun write(record: SaleRecord, paper: ReceiptPaper, output: File) {
        val fonts = Fonts(
            regular = Typeface.createFromAsset(context.assets, "Sarabun-Regular.ttf"),
            bold = Typeface.createFromAsset(context.assets, "Sarabun-Bold.ttf"),
        )
        val bitmaps = mutableListOf<Bitmap>()
        val document = PdfDocument()
        try {
            val ops = ReceiptPdfLayout(context, paper, record, fonts, bitmaps).build()
            val width = if (paper == ReceiptPaper.A4) A4_PAGE_WIDTH else THERMAL_PAGE_WIDTH
            val left = if (paper == ReceiptPaper.A4) A4_SIDE_MARGIN else THERMAL_SIDE_MARGIN
            val contentWidth = width - left * 2f
            val top = if (paper == ReceiptPaper.A4) A4_TOP_MARGIN else THERMAL_TOP_MARGIN
            val bottom = if (paper == ReceiptPaper.A4) A4_BOTTOM_MARGIN else THERMAL_BOTTOM_MARGIN
            if (paper == ReceiptPaper.A4) {
                writePaginated(document, ops, width, A4_PAGE_HEIGHT, left, contentWidth, top, bottom)
            } else {
                val contentHeight = ops.sumOf { it.height.toDouble() }.toFloat()
                val singlePageHeight = top + contentHeight + bottom
                if (singlePageHeight <= MAX_THERMAL_PAGE_HEIGHT) {
                    writeSinglePage(
                        document = document,
                        ops = ops,
                        width = width,
                        height = ceil(singlePageHeight).toInt().coerceAtLeast(1),
                        left = left,
                        contentWidth = contentWidth,
                        top = top,
                    )
                } else {
                    writePaginated(
                        document = document,
                        ops = ops,
                        width = width,
                        height = MAX_THERMAL_PAGE_HEIGHT.toInt(),
                        left = left,
                        contentWidth = contentWidth,
                        top = top,
                        bottom = bottom,
                    )
                }
            }
            output.parentFile?.mkdirs()
            FileOutputStream(output).use { document.writeTo(it) }
        } finally {
            document.close()
            bitmaps.forEach { runCatching { it.recycle() } }
        }
    }

    private fun writeSinglePage(
        document: PdfDocument,
        ops: List<PdfOp>,
        width: Int,
        height: Int,
        left: Float,
        contentWidth: Float,
        top: Float,
    ) {
        val page = document.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        var y = top
        for (op in ops) {
            op.draw(canvas, left, contentWidth, y)
            y += op.height
        }
        document.finishPage(page)
    }

    private fun writePaginated(
        document: PdfDocument,
        ops: List<PdfOp>,
        width: Int,
        height: Int,
        left: Float,
        contentWidth: Float,
        top: Float,
        bottom: Float,
    ) {
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(width, height, pageNumber).create())
        var canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        var y = top
        for (op in ops) {
            if (y > top && y + op.height > height - bottom) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(width, height, pageNumber).create())
                canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                y = top
            }
            op.draw(canvas, left, contentWidth, y)
            y += op.height
        }
        document.finishPage(page)
    }
}

private data class Fonts(
    val regular: Typeface,
    val bold: Typeface,
)

private fun contentWidth(paper: ReceiptPaper): Float =
    if (paper == ReceiptPaper.A4) {
        A4_PAGE_WIDTH - A4_SIDE_MARGIN * 2
    } else {
        THERMAL_PAGE_WIDTH - THERMAL_SIDE_MARGIN * 2
    }

private fun textPaint(
    typeface: Typeface,
    size: Float,
    align: Paint.Align = Paint.Align.LEFT,
): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    this.typeface = typeface
    textSize = size
    color = Color.BLACK
    textAlign = align
    isSubpixelText = true
}

private sealed class PdfOp {
    abstract val height: Float
    abstract fun draw(canvas: Canvas, left: Float, contentWidth: Float, top: Float)
}

private class Gap(override val height: Float) : PdfOp() {
    override fun draw(canvas: Canvas, left: Float, contentWidth: Float, top: Float) = Unit
}

private class RuleOp(
    override val height: Float,
    private val dashed: Boolean,
) : PdfOp() {
    override fun draw(canvas: Canvas, left: Float, contentWidth: Float, top: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = if (dashed) 0.6f else 1.1f
            if (dashed) pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }
        val y = top + height / 2f
        canvas.drawLine(left, y, left + contentWidth, y, paint)
    }
}

private class TextOp(
    private val layout: StaticLayout,
    private val indent: Float,
    private val line: Int,
    override val height: Float,
) : PdfOp() {
    override fun draw(canvas: Canvas, left: Float, contentWidth: Float, top: Float) {
        val lineTop = layout.getLineTop(line)
        val lineBottom = layout.getLineBottom(line)
        canvas.save()
        canvas.translate(left + indent, top - lineTop)
        canvas.clipRect(0f, lineTop.toFloat(), layout.width.toFloat(), lineBottom.toFloat())
        layout.draw(canvas)
        canvas.restore()
    }
}

private class RowOp(
    private val label: String,
    private val value: String,
    private val labelPaint: TextPaint,
    private val valuePaint: TextPaint,
    override val height: Float,
    private val indent: Float,
) : PdfOp() {
    override fun draw(canvas: Canvas, left: Float, contentWidth: Float, top: Float) {
        val ascent = max(-labelPaint.fontMetrics.ascent, -valuePaint.fontMetrics.ascent)
        val descent = max(labelPaint.fontMetrics.descent, valuePaint.fontMetrics.descent)
        val padding = (height - (ascent + descent)) / 2f
        val baseline = top + padding + ascent
        canvas.drawText(label, left + indent, baseline, labelPaint)
        canvas.drawText(value, left + contentWidth, baseline, valuePaint)
    }
}

private class ImageOp(
    private val bitmap: Bitmap,
    private val imageWidth: Float,
    private val imageHeight: Float,
    override val height: Float,
    private val filter: Boolean,
) : PdfOp() {
    override fun draw(canvas: Canvas, left: Float, contentWidth: Float, top: Float) {
        val x = left + (contentWidth - imageWidth) / 2f
        val paint = Paint().apply { isFilterBitmap = filter }
        canvas.drawBitmap(bitmap, null, RectF(x, top, x + imageWidth, top + imageHeight), paint)
    }
}

private class ReceiptPdfLayout(
    private val context: Context,
    private val paper: ReceiptPaper,
    private val record: SaleRecord,
    private val fonts: Fonts,
    private val bitmaps: MutableList<Bitmap>,
) {
    private val isA4 = paper == ReceiptPaper.A4
    private val shop = record.shop ?: Shop()
    private val symbol = shop.currencySymbol.ifBlank { "฿" }
    private val width = contentWidth(paper)
    private val ops = mutableListOf<PdfOp>()
    private val bodySize = if (isA4) 10.5f else 9.6f
    private val smallSize = if (isA4) 9f else 8.2f
    private val titleSize = if (isA4) 16f else 12.5f
    private val totalSize = if (isA4) 12.5f else 11f
    private val rowPadding = if (isA4) 2.6f else 2.2f
    private val body = textPaint(fonts.regular, bodySize)
    private val bodyRight = textPaint(fonts.regular, bodySize, Paint.Align.RIGHT)
    private val boldBody = textPaint(fonts.bold, bodySize)
    private val boldBodyRight = textPaint(fonts.bold, bodySize, Paint.Align.RIGHT)
    private val small = textPaint(fonts.regular, smallSize)
    private val title = textPaint(fonts.bold, titleSize)
    private val total = textPaint(fonts.bold, totalSize)
    private val totalRight = textPaint(fonts.bold, totalSize, Paint.Align.RIGHT)

    fun build(): List<PdfOp> {
        addHeader()
        addMeta()
        addItems()
        addTotals()
        addQr()
        addNoteAndFooter()
        return ops
    }

    private fun addHeader() {
        val logoAdded = addLogo()
        val header = shop.receiptHeader.ifBlank { shop.name }
        val showHeader = logoAdded ||
            header.isNotBlank() ||
            shop.address.isNotBlank() ||
            shop.phone.isNotBlank()
        if (!showHeader) return
        if (header.isNotBlank()) addParagraph(header, title, Layout.Alignment.ALIGN_CENTER)
        if (shop.address.isNotBlank()) addParagraph(shop.address, body, Layout.Alignment.ALIGN_CENTER)
        if (shop.phone.isNotBlank()) addParagraph("Tel: ${shop.phone}", body, Layout.Alignment.ALIGN_CENTER)
        addRule(dashed = true)
    }

    private fun addLogo(): Boolean {
        val file = ShopLogo.file(context, shop.imagePath) ?: return false
        val bitmap = runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() ?: return false
        bitmaps += bitmap
        val maxWidth = if (isA4) 181f else 125f
        val maxHeight = if (isA4) 62f else 43f
        val scale = min(1f, min(maxWidth / bitmap.width, maxHeight / bitmap.height))
        val imageWidth = bitmap.width * scale
        val imageHeight = bitmap.height * scale
        ops += ImageOp(bitmap, imageWidth, imageHeight, imageHeight + 4f, filter = true)
        return true
    }

    private fun addMeta() {
        addRow("Receipt:", record.receiptNo, boldBody, boldBodyRight)
        addRow("Date:", record.createdAt, boldBody, bodyRight)
        addRow("Cashier:", record.cashierName.ifBlank { "Staff" }, boldBody, bodyRight)
        addRow("Price:", PriceTier.label(record.priceTier), boldBody, bodyRight)
        addRule(dashed = true)
    }

    private fun addItems() {
        val itemIndent = if (isA4) 8.5f else 6f
        record.lines.forEachIndexed { index, line ->
            if (index > 0) ops += Gap(if (isA4) 3f else 2.5f)
            addParagraph(line.description, boldBody)
            line.options.forEach { option ->
                addParagraph("+ ${option.label(symbol)}", body, indent = itemIndent)
            }
            addRow(
                label = "${Money.quantity(line.qty)} x ${Money.money(line.unitPrice, symbol)}",
                value = Money.money(line.lineTotal, symbol),
                labelPaint = body,
                valuePaint = bodyRight,
                indent = itemIndent,
            )
        }
        addRule(dashed = true)
    }

    private fun addTotals() {
        addRow("Subtotal", Money.money(record.subtotal, symbol), body, bodyRight)
        if (record.discount > 0) {
            addRow("Discount", "-${Money.money(record.discount, symbol)}", body, bodyRight)
        }
        if (record.serviceCharge > 0) {
            addRow("Service charge", Money.money(record.serviceCharge, symbol), body, bodyRight)
        }
        if (record.vatAmount > 0) {
            addRow("VAT", Money.money(record.vatAmount, symbol), body, bodyRight)
        }
        addRow("TOTAL", Money.money(record.total, symbol), total, totalRight)
        addRow(
            "Paid (${Money.paymentLabel(record.paymentMethod)})",
            Money.money(record.paid, symbol),
            body,
            bodyRight,
        )
        if (record.change > 0) {
            addRow("Change", Money.money(record.change, symbol), body, bodyRight)
        }
    }

    private fun addQr() {
        val payload = PromptPay.buildPayload(shop.promptPayId, record.total) ?: return
        val bitmap = qrBitmap(payload) ?: return
        bitmaps += bitmap
        val size = if (isA4) 110f else 94f
        ops += Gap(if (isA4) 10f else 8f)
        ops += ImageOp(bitmap, size, size, size, filter = false)
        addParagraph("PromptPay", boldBody, Layout.Alignment.ALIGN_CENTER)
        if (shop.promptPayName.isNotBlank()) {
            addParagraph(shop.promptPayName, small, Layout.Alignment.ALIGN_CENTER)
        }
        ops += Gap(4f)
    }

    private fun addNoteAndFooter() {
        if (record.note.isNotBlank()) {
            ops += Gap(if (isA4) 7f else 5f)
            addParagraph("Note: ${record.note}", body)
        }
        addRule(dashed = false)
        if (shop.receiptFooter.isNotBlank()) {
            addParagraph(shop.receiptFooter, body, Layout.Alignment.ALIGN_CENTER)
        }
    }

    private fun addRule(dashed: Boolean) {
        ops += RuleOp(if (isA4) 9f else 7f, dashed)
    }

    private fun addParagraph(
        text: String,
        paint: TextPaint,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        indent: Float = 0f,
    ) {
        if (text.isBlank()) return
        val textWidth = (width - indent).coerceAtLeast(1f).toInt()
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, textWidth)
            .setAlignment(alignment)
            .setIncludePad(false)
            .build()
        for (line in 0 until layout.lineCount) {
            val top = layout.getLineTop(line)
            val bottom = layout.getLineBottom(line)
            ops += TextOp(layout, indent, line, (bottom - top).toFloat())
        }
    }

    private fun addRow(
        label: String,
        value: String,
        labelPaint: TextPaint,
        valuePaint: TextPaint,
        indent: Float = 0f,
    ) {
        val ascent = max(-labelPaint.fontMetrics.ascent, -valuePaint.fontMetrics.ascent)
        val descent = max(labelPaint.fontMetrics.descent, valuePaint.fontMetrics.descent)
        ops += RowOp(label, value, labelPaint, valuePaint, ascent + descent + rowPadding, indent)
    }

    private fun qrBitmap(payload: String): Bitmap? = runCatching {
        val matrix = QRCodeWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            QR_SIZE,
            QR_SIZE,
            mapOf(EncodeHintType.MARGIN to 1),
        )
        val matrixWidth = matrix.width
        val matrixHeight = matrix.height
        val pixels = IntArray(matrixWidth * matrixHeight)
        for (y in 0 until matrixHeight) {
            val offset = y * matrixWidth
            for (x in 0 until matrixWidth) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        Bitmap.createBitmap(matrixWidth, matrixHeight, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, matrixWidth, 0, 0, matrixWidth, matrixHeight)
        }
    }.getOrNull()

    private companion object {
        const val QR_SIZE = 720
    }
}
