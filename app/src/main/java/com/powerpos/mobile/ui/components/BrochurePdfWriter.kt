package com.powerpos.mobile.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.powerpos.mobile.data.ShopLogo
import com.powerpos.mobile.domain.Brochure
import com.powerpos.mobile.domain.BrochureSection
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.QrSvg
import com.powerpos.mobile.domain.SelfOrderLink
import com.powerpos.mobile.domain.Shop
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN_X = 36f
private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2
private const val CONTENT_TOP = 64f
private const val CONTENT_BOTTOM = 790f
private const val CONTENT_HEIGHT = CONTENT_BOTTOM - CONTENT_TOP
private const val HEADER_BASELINE = 37f
private const val HEADER_RULE_Y = 48f
private const val FOOTER_RULE_Y = 803f
private const val FOOTER_BASELINE = 820f
private const val SECTION_TOP_GAP = 8f
private const val SECTION_TITLE_HEIGHT = 22f
private const val SECTION_HEADER_HEIGHT = SECTION_TOP_GAP + SECTION_TITLE_HEIGHT
private const val CONTINUATION_HEIGHT = 20f
private const val CARD_HEIGHT = 92f
private const val CARD_GAP = 12f
private const val CARD_WIDTH = (CONTENT_WIDTH - CARD_GAP) / 2f
private const val CARD_RADIUS = 8f
private const val CARD_PADDING = 10f
private const val THUMB_SIZE = 64f
private const val THUMB_TEXT_GAP = 9f
private const val ROW_GAP = 6f
private const val CARD_NAME_TOP = 9f
private const val CARD_PRICE_BASELINE = 55.5f
private const val CARD_TIER_BASELINE = 67.5f
private const val CARD_TIER_STEP = 9.2f
private const val THUMBNAIL_TARGET = 220
private const val MAX_INDEX_ROWS = 22
private const val SELF_ORDER_PANEL_WIDTH = 360f
private const val SELF_ORDER_PANEL_HEIGHT = 124f

private val INK = Color.rgb(20, 28, 38)
private val MUTED = Color.rgb(101, 113, 126)
private val RULE = Color.rgb(230, 225, 216)
private val BRAND = Color.rgb(241, 74, 24)
private val BRAND_DARK = Color.rgb(194, 57, 20)
private val BRAND_SOFT = Color.rgb(255, 239, 232)
private val SOFT = Color.rgb(248, 245, 239)
private val WHITE = Color.WHITE

/**
 * Draws the exported product-menu brochure as an A4 PDF. A branded cover lists
 * the shop and categories; the following pages hold two-column product cards
 * grouped by category, with photos, descriptions, unit, Walk-in price and
 * Member/VIP tiers when they are configured.
 */
class BrochurePdfWriter(private val context: Context) {
    fun write(
        shop: Shop,
        sections: List<BrochureSection>,
        output: File,
    ) {
        require(sections.isNotEmpty()) { "Add at least one product before exporting a brochure." }
        val fonts = Fonts(
            regular = Typeface.createFromAsset(context.assets, "Sarabun-Regular.ttf"),
            bold = Typeface.createFromAsset(context.assets, "Sarabun-Bold.ttf"),
        )
        val plan = plan(sections)
        val dateLabel = SimpleDateFormat("d MMM yyyy", Locale.US).format(Date())
        val totalPages = plan.pages.size + 1
        val document = PdfDocument()
        val logo = loadLogo(shop)
        try {
            val cover = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create(),
            )
            try {
                drawCover(
                    canvas = cover.canvas,
                    shop = shop,
                    sections = sections,
                    plan = plan,
                    fonts = fonts,
                    logo = logo,
                    dateLabel = dateLabel,
                )
                document.finishPage(cover)
            } finally {
                logo?.let { runCatching { it.recycle() } }
            }

            plan.pages.forEachIndexed { index, pagePlan ->
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 2).create(),
                )
                val photos = mutableListOf<Bitmap>()
                try {
                    drawContentPage(
                        canvas = page.canvas,
                        shop = shop,
                        pagePlan = pagePlan,
                        fonts = fonts,
                        photos = photos,
                        pageNumber = index + 2,
                        totalPages = totalPages,
                        dateLabel = dateLabel,
                    )
                    document.finishPage(page)
                } finally {
                    photos.forEach { runCatching { it.recycle() } }
                }
            }
            output.parentFile?.mkdirs()
            FileOutputStream(output).use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }

    private fun plan(sections: List<BrochureSection>): BrochurePlan {
        val pages = mutableListOf<PageBuilder>()
        pages += PageBuilder()
        val sectionStartPages = mutableMapOf<Int, Int>()

        fun newPage() {
            pages += PageBuilder()
        }

        sections.forEachIndexed { sectionIndex, section ->
            val page = pages.last()
            if (page.used > 0f && page.used + SECTION_HEADER_HEIGHT + CARD_HEIGHT > CONTENT_HEIGHT) {
                newPage()
            }
            // Content page 0 is PDF page 2 because the cover is page 1.
            sectionStartPages[sectionIndex] = pages.size + 1
            val headingPage = pages.last()
            headingPage.blocks += SectionHeading(
                title = section.title,
                count = section.products.size,
                continued = false,
                height = SECTION_HEADER_HEIGHT,
            )
            headingPage.used += SECTION_HEADER_HEIGHT

            val rows = section.products.chunked(2)
            rows.forEachIndexed { rowIndex, row ->
                val current = pages.last()
                if (current.used + CARD_HEIGHT > CONTENT_HEIGHT) {
                    newPage()
                    val next = pages.last()
                    next.blocks += SectionHeading(
                        title = section.title,
                        count = section.products.size,
                        continued = true,
                        height = CONTINUATION_HEIGHT,
                    )
                    next.used += CONTINUATION_HEIGHT
                }
                val rowPage = pages.last()
                rowPage.blocks += ProductRowBlock(row[0], row.getOrNull(1), CARD_HEIGHT)
                rowPage.used += CARD_HEIGHT
                if (rowIndex != rows.lastIndex &&
                    rowPage.used + ROW_GAP + CARD_HEIGHT <= CONTENT_HEIGHT
                ) {
                    rowPage.blocks += RowGapBlock(ROW_GAP)
                    rowPage.used += ROW_GAP
                }
            }
        }
        return BrochurePlan(
            pages = pages.map { PagePlan(it.blocks.toList()) },
            sectionStartPages = sectionStartPages,
        )
    }

    private fun drawCover(
        canvas: Canvas,
        shop: Shop,
        sections: List<BrochureSection>,
        plan: BrochurePlan,
        fonts: Fonts,
        logo: Bitmap?,
        dateLabel: String,
    ) {
        canvas.drawColor(WHITE)
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 12f, brandPaint)
        canvas.drawRect(0f, PAGE_HEIGHT - 10f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), brandPaint)

        val center = PAGE_WIDTH / 2f
        val contact = buildList {
            if (shop.phone.isNotBlank()) add("Tel: ${shop.phone.trim()}")
            if (shop.email.isNotBlank()) add(shop.email.trim())
        }.joinToString("  ·  ")
        val palette = CoverPalette(fonts)
        var y = 56f
        if (logo != null) {
            val maxWidth = 150f
            val maxHeight = 66f
            val scale = min(1f, min(maxWidth / logo.width, maxHeight / logo.height))
            val width = logo.width * scale
            val height = logo.height * scale
            val destination = RectF(center - width / 2f, y, center + width / 2f, y + height)
            canvas.drawBitmap(logo, null, destination, Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true })
            y += height + 14f
        } else {
            y += 26f
        }

        val name = shop.name.trim().ifBlank { "PowerPOS" }
        val nameLayout = centeredLayout(name, palette.name, 450f, maxLines = 2, ellipsize = true)
        drawLayout(canvas, nameLayout, center - 225f, y)
        y += nameLayout.height + 5f

        if (shop.address.isNotBlank()) {
            val addressLayout = centeredLayout(shop.address.trim(), palette.detail, 450f, maxLines = 2, ellipsize = true)
            drawLayout(canvas, addressLayout, center - 225f, y)
            y += addressLayout.height + 3f
        }
        if (contact.isNotBlank()) {
            val contactLayout = centeredLayout(contact, palette.detail, 450f, maxLines = 2, ellipsize = true)
            drawLayout(canvas, contactLayout, center - 225f, y)
            y += contactLayout.height + 3f
        }

        y += 8f
        val divisor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(center - 34f, y, center + 34f, y, divisor)
        y += 17f

        val titleLayout = centeredLayout("PRODUCT MENU", palette.title, CONTENT_WIDTH, maxLines = 1, ellipsize = false)
        drawLayout(canvas, titleLayout, MARGIN_X, y)
        y += titleLayout.height + 3f

        val totalProducts = sections.sumOf { it.products.size }
        val countText = "${totalProducts} ${productWord(totalProducts)} · ${sections.size} ${categoryWord(sections.size)}"
        val countLayout = centeredLayout(countText, palette.count, CONTENT_WIDTH, maxLines = 1, ellipsize = true)
        drawLayout(canvas, countLayout, MARGIN_X, y)
        y += countLayout.height

        val symbol = shop.currencySymbol.ifBlank { "฿" }
        val legendBaseline = 787f
        val dateBaseline = 812f
        val legend = "Prices in $symbol  ·  Walk-in, Member and VIP tiers are shown when set."
        val legendPaint = palette.legend
        canvas.drawText(ellipsize(legend, legendPaint, CONTENT_WIDTH), center, legendBaseline, legendPaint)
        val datePaint = palette.footer
        canvas.drawText("Updated $dateLabel", center, dateBaseline, datePaint)

        var indexTop = y + 16f
        val regionBottom = legendBaseline - 29f
        val selfOrderUrl = SelfOrderLink.qrContent(shop.selfOrderUrl)
        if (selfOrderUrl != null) {
            val panelHeight = drawSelfOrderPanel(canvas, selfOrderUrl, indexTop, fonts)
            if (panelHeight > 0f) indexTop += panelHeight + 12f
        }
        drawIndex(canvas, sections, plan, indexTop, regionBottom, fonts)
    }

    private fun drawSelfOrderPanel(
        canvas: Canvas,
        content: String,
        top: Float,
        fonts: Fonts,
    ): Float {
        val matrix = runCatching { QrSvg.matrix(content) }.getOrNull() ?: return 0f
        val left = (PAGE_WIDTH - SELF_ORDER_PANEL_WIDTH) / 2f
        val panel = RectF(left, top, left + SELF_ORDER_PANEL_WIDTH, top + SELF_ORDER_PANEL_HEIGHT)
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_SOFT }
        canvas.drawRoundRect(panel, 14f, 14f, background)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        canvas.drawRoundRect(panel, 14f, 14f, border)

        val backingSize = 104f
        val backingLeft = panel.left + 12f
        val backingTop = panel.top + (SELF_ORDER_PANEL_HEIGHT - backingSize) / 2f
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = WHITE }
        canvas.drawRoundRect(
            RectF(
                backingLeft,
                backingTop,
                backingLeft + backingSize,
                backingTop + backingSize,
            ),
            8f,
            8f,
            white,
        )

        val qrSize = 96f
        val qrLeft = backingLeft + 4f
        val qrTop = backingTop + 4f
        val module = qrSize / matrix.width
        val qrPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        for (row in 0 until matrix.height) {
            var column = 0
            while (column < matrix.width) {
                if (!matrix.get(column, row)) {
                    column++
                    continue
                }
                val start = column
                while (column < matrix.width && matrix.get(column, row)) column++
                canvas.drawRect(
                    qrLeft + start * module,
                    qrTop + row * module,
                    qrLeft + column * module,
                    qrTop + (row + 1) * module,
                    qrPaint,
                )
            }
        }

        val textLeft = backingLeft + backingSize + 16f
        val textWidth = panel.right - 14f - textLeft
        val kicker = textPaint(fonts.bold, 8.4f, BRAND_DARK).apply { letterSpacing = 0.14f }
        canvas.drawText("SELF-ORDER", textLeft, panel.top + 35f, kicker)
        val title = textPaint(fonts.bold, 15.5f, INK)
        canvas.drawText("Scan to order", textLeft, panel.top + 58f, title)
        val body = leftLayout(
            "Scan with your phone camera to open the menu and send your order.",
            textPaint(fonts.regular, 8.4f, MUTED),
            textWidth,
            maxLines = 3,
            ellipsize = false,
        )
        drawLayout(canvas, body, textLeft, panel.top + 67f)
        return SELF_ORDER_PANEL_HEIGHT
    }

    private fun drawIndex(
        canvas: Canvas,
        sections: List<BrochureSection>,
        plan: BrochurePlan,
        regionTop: Float,
        regionBottom: Float,
        fonts: Fonts,
    ) {
        if (sections.isEmpty() || regionBottom <= regionTop) return
        val columns = when {
            sections.size <= 10 -> 1
            sections.size <= 32 -> 2
            else -> 3
        }
        val rows = ceil(sections.size / columns.toDouble()).toInt()
        if (rows > MAX_INDEX_ROWS) return
        val firstRowBaseline = 36f
        val rowStep = 13.2f
        val panelHeight = firstRowBaseline + (rows - 1) * rowStep + 10f
        val available = regionBottom - regionTop
        if (panelHeight > available) return
        val top = regionTop + (available - panelHeight) / 2f
        val panel = RectF(MARGIN_X, top, MARGIN_X + CONTENT_WIDTH, top + panelHeight)
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT }
        canvas.drawRoundRect(panel, 12f, 12f, panelPaint)
        val panelBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        canvas.drawRoundRect(panel, 12f, 12f, panelBorder)

        val titlePaint = textPaint(fonts.bold, 9.6f, INK)
        canvas.drawText("Inside this menu", panel.left + 14f, panel.top + 18f, titlePaint)
        val hintPaint = textPaint(fonts.regular, 6.9f, MUTED, Paint.Align.RIGHT)
        canvas.drawText("items · page", panel.right - 14f, panel.top + 18f, hintPaint)

        val namePaint = textPaint(fonts.regular, 7.5f, INK)
        val numberPaint = textPaint(fonts.regular, 6.8f, MUTED, Paint.Align.RIGHT)
        val innerLeft = panel.left + 14f
        val columnWidth = (panel.width() - 28f) / columns
        sections.forEachIndexed { index, section ->
            val column = index / rows
            val row = index % rows
            val columnLeft = innerLeft + column * columnWidth
            val columnRight = columnLeft + columnWidth - 6f
            val baseline = panel.top + firstRowBaseline + row * rowStep
            val page = plan.sectionStartPages[index] ?: 0
            val number = "${section.products.size} · p.$page"
            val numberWidth = numberPaint.measureText(number)
            val nameWidth = (columnRight - columnLeft - numberWidth - 8f).coerceAtLeast(1f)
            canvas.drawText(
                ellipsize(section.title, namePaint, nameWidth),
                columnLeft,
                baseline,
                namePaint,
            )
            canvas.drawText(number, columnRight, baseline, numberPaint)
        }
    }

    private fun drawContentPage(
        canvas: Canvas,
        shop: Shop,
        pagePlan: PagePlan,
        fonts: Fonts,
        photos: MutableList<Bitmap>,
        pageNumber: Int,
        totalPages: Int,
        dateLabel: String,
    ) {
        canvas.drawColor(WHITE)
        val symbol = shop.currencySymbol.ifBlank { "฿" }
        val headerLeft = textPaint(fonts.bold, 8.3f, INK)
        val headerRight = textPaint(fonts.regular, 7.6f, MUTED, Paint.Align.RIGHT)
        val shopName = elideToWidth(
            shop.name.trim().ifBlank { "PowerPOS" },
            headerLeft,
            CONTENT_WIDTH - headerRight.measureText("PRODUCT MENU") - 16f,
        )
        canvas.drawText(shopName, MARGIN_X, HEADER_BASELINE, headerLeft)
        canvas.drawText("PRODUCT MENU", MARGIN_X + CONTENT_WIDTH, HEADER_BASELINE, headerRight)
        canvas.drawLine(
            MARGIN_X,
            HEADER_RULE_Y,
            MARGIN_X + CONTENT_WIDTH,
            HEADER_RULE_Y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = RULE
                strokeWidth = 0.8f
            },
        )

        val sectionTitle = textPaint(fonts.bold, 13.4f, INK)
        val sectionCount = textPaint(fonts.regular, 8.2f, MUTED, Paint.Align.RIGHT)
        val continuationTitle = textPaint(fonts.regular, 8.4f, MUTED)
        val namePaint = textPaint(fonts.bold, 9.0f, INK)
        val pricePaint = textPaint(fonts.bold, 11.3f, BRAND_DARK)
        val unitPaint = textPaint(fonts.regular, 7.2f, MUTED)
        val tierPaint = textPaint(fonts.regular, 7.0f, MUTED)
        val cardLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = WHITE }
        var y = CONTENT_TOP
        for (block in pagePlan.blocks) {
            when (block) {
                is SectionHeading -> {
                    if (block.continued) {
                        val text = "${block.title}  ·  continued"
                        canvas.drawText(
                            elideToWidth(text, continuationTitle, CONTENT_WIDTH),
                            MARGIN_X,
                            y + 13f,
                            continuationTitle,
                        )
                    } else {
                        val count = "${block.count} ${if (block.count == 1) "item" else "items"}"
                        val countWidth = sectionCount.measureText(count)
                        val title = elideToWidth(
                            block.title,
                            sectionTitle,
                            CONTENT_WIDTH - countWidth - 14f,
                        )
                        val baseline = y + SECTION_TOP_GAP + 15f
                        canvas.drawText(title, MARGIN_X, baseline, sectionTitle)
                        canvas.drawText(count, MARGIN_X + CONTENT_WIDTH, baseline, sectionCount)
                        canvas.drawLine(
                            MARGIN_X,
                            y + SECTION_HEADER_HEIGHT - 1f,
                            MARGIN_X + CONTENT_WIDTH,
                            y + SECTION_HEADER_HEIGHT - 1f,
                            cardLine,
                        )
                    }
                }
                is ProductRowBlock -> {
                    drawCard(
                        canvas = canvas,
                        product = block.left,
                        cardLeft = MARGIN_X,
                        cardTop = y,
                        symbol = symbol,
                        namePaint = namePaint,
                        pricePaint = pricePaint,
                        unitPaint = unitPaint,
                        tierPaint = tierPaint,
                        cardFill = cardFill,
                        cardLine = cardLine,
                        photos = photos,
                    )
                    block.right?.let { product ->
                        drawCard(
                            canvas = canvas,
                            product = product,
                            cardLeft = MARGIN_X + CARD_WIDTH + CARD_GAP,
                            cardTop = y,
                            symbol = symbol,
                            namePaint = namePaint,
                            pricePaint = pricePaint,
                            unitPaint = unitPaint,
                            tierPaint = tierPaint,
                            cardFill = cardFill,
                            cardLine = cardLine,
                            photos = photos,
                        )
                    }
                }
                is RowGapBlock -> Unit
            }
            y += block.height
        }

        canvas.drawLine(
            MARGIN_X,
            FOOTER_RULE_Y,
            MARGIN_X + CONTENT_WIDTH,
            FOOTER_RULE_Y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = RULE
                strokeWidth = 0.8f
            },
        )
        val footer = textPaint(fonts.regular, 7.2f, MUTED)
        val footerRight = textPaint(fonts.regular, 7.2f, MUTED, Paint.Align.RIGHT)
        val left = "Prices in $symbol  ·  Updated $dateLabel"
        canvas.drawText(
            elideToWidth(left, footer, CONTENT_WIDTH - 90f),
            MARGIN_X,
            FOOTER_BASELINE,
            footer,
        )
        canvas.drawText(
            "Page $pageNumber of $totalPages",
            MARGIN_X + CONTENT_WIDTH,
            FOOTER_BASELINE,
            footerRight,
        )
    }

    private fun drawCard(
        canvas: Canvas,
        product: Product,
        cardLeft: Float,
        cardTop: Float,
        symbol: String,
        namePaint: TextPaint,
        pricePaint: TextPaint,
        unitPaint: TextPaint,
        tierPaint: TextPaint,
        cardFill: Paint,
        cardLine: Paint,
        photos: MutableList<Bitmap>,
    ) {
        val card = RectF(cardLeft, cardTop, cardLeft + CARD_WIDTH, cardTop + CARD_HEIGHT)
        canvas.drawRoundRect(card, CARD_RADIUS, CARD_RADIUS, cardFill)
        canvas.drawRoundRect(card, CARD_RADIUS, CARD_RADIUS, cardLine)

        val thumb = RectF(
            cardLeft + CARD_PADDING,
            cardTop + (CARD_HEIGHT - THUMB_SIZE) / 2f,
            cardLeft + CARD_PADDING + THUMB_SIZE,
            cardTop + (CARD_HEIGHT + THUMB_SIZE) / 2f,
        )
        val photo = loadThumbnail(product.imagePath)
        if (photo != null) {
            photos += photo
            drawThumbnail(canvas, photo, thumb)
        } else {
            drawPhotoFallback(canvas, product.description, thumb)
        }

        val textLeft = thumb.right + THUMB_TEXT_GAP
        val textWidth = card.right - CARD_PADDING - textLeft
        val name = product.description.trim().ifBlank { "Item" }
        val nameLayout = leftLayout(
            text = name,
            paint = namePaint,
            width = textWidth,
            maxLines = 3,
            ellipsize = true,
        )
        drawLayout(canvas, nameLayout, textLeft, cardTop + CARD_NAME_TOP)

        val priceText = "Walk-in ${Money.money(product.price1, symbol)}"
        val fittedPrice = elideToWidth(priceText, pricePaint, textWidth)
        val priceBaseline = cardTop + CARD_PRICE_BASELINE
        canvas.drawText(fittedPrice, textLeft, priceBaseline, pricePaint)
        if (fittedPrice == priceText && product.unit.isNotBlank()) {
            val mainWidth = pricePaint.measureText(fittedPrice)
            val available = textWidth - mainWidth
            if (available > 14f) {
                val unitText = ellipsize(" / ${product.unit.trim()}", unitPaint, available)
                canvas.drawText(unitText, textLeft + mainWidth, priceBaseline, unitPaint)
            }
        }

        val tiers = buildList {
            if (product.price2 > 0) add("Member ${Money.money(product.price2, symbol)}")
            if (product.price3 > 0) add("VIP ${Money.money(product.price3, symbol)}")
        }
        tiers.take(2).forEachIndexed { index, tier ->
            val baseline = cardTop + CARD_TIER_BASELINE + index * CARD_TIER_STEP
            canvas.drawText(
                elideToWidth(tier, tierPaint, textWidth),
                textLeft,
                baseline,
                tierPaint,
            )
        }
    }

    private fun drawThumbnail(canvas: Canvas, bitmap: Bitmap, destination: RectF) {
        val radius = 6f
        val path = Path().apply {
            addRoundRect(destination, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(path)
        val sourceSize = min(bitmap.width, bitmap.height)
        val source = Rect(
            (bitmap.width - sourceSize) / 2,
            (bitmap.height - sourceSize) / 2,
            (bitmap.width + sourceSize) / 2,
            (bitmap.height + sourceSize) / 2,
        )
        canvas.drawBitmap(
            bitmap,
            source,
            destination,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true },
        )
        canvas.restore()
    }

    private fun drawPhotoFallback(canvas: Canvas, description: String, destination: RectF) {
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_SOFT }
        canvas.drawRoundRect(destination, 6f, 6f, background)
        val initial = description.trim().firstOrNull()?.toString()?.uppercase(Locale.US) ?: "P"
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND_DARK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 25f
            textAlign = Paint.Align.CENTER
        }
        val metrics = paint.fontMetrics
        val baseline = destination.centerY() - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(initial, destination.centerX(), baseline, paint)
    }

    private fun loadThumbnail(path: String): Bitmap? {
        if (path.isBlank()) return null
        return runCatching {
            val file = File(path)
            if (!file.isFile) return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= THUMBNAIL_TARGET ||
                bounds.outHeight / (sample * 2) >= THUMBNAIL_TARGET
            ) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeFile(path, options) ?: return@runCatching null
            val longest = max(decoded.width, decoded.height)
            if (longest <= THUMBNAIL_TARGET) {
                decoded
            } else {
                val ratio = THUMBNAIL_TARGET.toFloat() / longest
                val scaled = Bitmap.createScaledBitmap(
                    decoded,
                    max(1, (decoded.width * ratio).roundToInt()),
                    max(1, (decoded.height * ratio).roundToInt()),
                    true,
                )
                if (scaled !== decoded) decoded.recycle()
                scaled
            }
        }.getOrNull()
    }

    private fun loadLogo(shop: Shop): Bitmap? {
        val file = ShopLogo.file(context, shop.imagePath) ?: return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 640 || bounds.outHeight / (sample * 2) >= 640) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.path, options)
        }.getOrNull()
    }

    private data class Fonts(
        val regular: Typeface,
        val bold: Typeface,
    )

    private class CoverPalette(fonts: Fonts) {
        val name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bold
            textSize = 25.5f
            color = INK
        }
        val detail = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 9.4f
            color = MUTED
        }
        val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.bold
            textSize = 30.5f
            color = BRAND_DARK
            letterSpacing = 0.11f
        }
        val count = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 10.4f
            color = INK
        }
        val legend = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 8.2f
            color = MUTED
            textAlign = Paint.Align.CENTER
        }
        val footer = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 8.0f
            color = BRAND_DARK
            textAlign = Paint.Align.CENTER
        }
    }

    private sealed interface ContentBlock {
        val height: Float
    }

    private data class SectionHeading(
        val title: String,
        val count: Int,
        val continued: Boolean,
        override val height: Float,
    ) : ContentBlock

    private data class ProductRowBlock(
        val left: Product,
        val right: Product?,
        override val height: Float,
    ) : ContentBlock

    private data class RowGapBlock(override val height: Float) : ContentBlock

    private data class PagePlan(val blocks: List<ContentBlock>)

    private data class BrochurePlan(
        val pages: List<PagePlan>,
        val sectionStartPages: Map<Int, Int>,
    )

    private class PageBuilder {
        val blocks = mutableListOf<ContentBlock>()
        var used = 0f
    }
}

private fun textPaint(
    typeface: Typeface,
    size: Float,
    color: Int,
    align: Paint.Align = Paint.Align.LEFT,
): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    this.typeface = typeface
    textSize = size
    this.color = color
    textAlign = align
    isSubpixelText = true
}

private fun elideToWidth(text: String, paint: TextPaint, width: Float): String {
    if (width <= 0f) return ""
    if (paint.measureText(text) <= width) return text
    return TextUtils.ellipsize(text, paint, width, TextUtils.TruncateAt.END).toString()
}

private fun ellipsize(text: String, paint: TextPaint, width: Float): String =
    elideToWidth(text, paint, width)

private fun leftLayout(
    text: String,
    paint: TextPaint,
    width: Float,
    maxLines: Int,
    ellipsize: Boolean,
): StaticLayout {
    val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, max(1, width.roundToInt()))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .setMaxLines(maxLines)
    if (ellipsize) builder.setEllipsize(TextUtils.TruncateAt.END)
    return builder.build()
}

private fun centeredLayout(
    text: String,
    paint: TextPaint,
    width: Float,
    maxLines: Int,
    ellipsize: Boolean,
): StaticLayout {
    val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, max(1, width.roundToInt()))
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setIncludePad(false)
        .setMaxLines(maxLines)
    if (ellipsize) builder.setEllipsize(TextUtils.TruncateAt.END)
    return builder.build()
}

private fun drawLayout(canvas: Canvas, layout: StaticLayout, left: Float, top: Float) {
    canvas.save()
    canvas.translate(left, top)
    layout.draw(canvas)
    canvas.restore()
}

private fun productWord(count: Int): String = if (count == 1) "product" else "products"

private fun categoryWord(count: Int): String = if (count == 1) "category" else "categories"
