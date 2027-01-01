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
private const val HEADER_BASELINE = 34f
private const val HEADER_HEIGHT = 52f
private const val FOOTER_RULE_Y = 803f
private const val FOOTER_BASELINE = 820f
private const val SECTION_TOP_GAP = 8f
private const val SECTION_PANEL_HEIGHT = 78f
private const val SECTION_BOTTOM_GAP = 6f
private const val SECTION_HEADER_HEIGHT = SECTION_TOP_GAP + SECTION_PANEL_HEIGHT + SECTION_BOTTOM_GAP
private const val CONTINUATION_HEIGHT = 22f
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
private const val COVER_PHOTO_TARGET = 420
private const val MAX_INDEX_ROWS = 22
private const val SELF_ORDER_PANEL_WIDTH = 360f
private const val SELF_ORDER_PANEL_HEIGHT = 124f
private const val COVER_PANEL_LEFT = 24f
private const val COVER_PANEL_TOP = 22f
private const val COVER_PANEL_BOTTOM = 342f
private const val COVER_PANEL_RADIUS = 24f
private const val COVER_INFO_GAP = 7f
private const val COVER_INFO_HEIGHT = 40f
private const val COVER_QR_GAP = 6f
private const val COVER_INDEX_GAP = 10f
private const val COVER_INDEX_GAP_NO_QR = 14f
private const val INDEX_TITLE_BASELINE = 18f
private const val INDEX_FIRST_ROW_BASELINE = 33f
private const val INDEX_ROW_STEP = 12.4f
private const val INDEX_BOTTOM_PADDING = 10f

private val INK = Color.rgb(24, 36, 29)
private val MUTED = Color.rgb(95, 105, 94)
private val RULE = Color.rgb(220, 213, 196)
private val FOREST = Color.rgb(19, 67, 44)
private val FOREST_DARK = Color.rgb(11, 45, 30)
private val CREAM = Color.rgb(247, 243, 232)
private val CARD = Color.rgb(255, 253, 248)
private val GOLD = Color.rgb(201, 163, 82)
private val GOLD_DARK = Color.rgb(139, 103, 36)
private val PLACEHOLDER = Color.rgb(238, 231, 214)
private val WHITE = Color.WHITE

/**
 * Draws the exported product-menu brochure as an A4 PDF in a magazine style:
 * a deep-green, cream and gold photo-collage cover with the category index,
 * photo-led category openers, and two-column product cards grouped by
 * category with photos, descriptions, unit, Walk-in price and Member/VIP
 * tiers when they are configured.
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
            serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD),
            serifItalic = Typeface.create(Typeface.SERIF, Typeface.ITALIC),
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
            val heroes = loadCoverHeroes(sections)
            try {
                drawCover(
                    canvas = cover.canvas,
                    shop = shop,
                    sections = sections,
                    plan = plan,
                    fonts = fonts,
                    logo = logo,
                    heroes = heroes,
                    dateLabel = dateLabel,
                )
                document.finishPage(cover)
            } finally {
                logo?.let { runCatching { it.recycle() } }
                heroes.forEach { hero -> hero.bitmap?.let { runCatching { it.recycle() } } }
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
                photoPath = section.products.firstOrNull { it.imagePath.isNotBlank() }?.imagePath,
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
                        photoPath = null,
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
        heroes: List<CoverHero>,
        dateLabel: String,
    ) {
        canvas.drawColor(CREAM)

        val panel = RectF(COVER_PANEL_LEFT, COVER_PANEL_TOP, PAGE_WIDTH - COVER_PANEL_LEFT, COVER_PANEL_BOTTOM)
        canvas.drawRoundRect(
            panel,
            COVER_PANEL_RADIUS,
            COVER_PANEL_RADIUS,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FOREST },
        )

        val leftX = panel.left + 18f
        val textWidth = 202f
        val name = shop.name.trim().ifBlank { "PowerPOS" }
        val namePaint = textPaint(displayTypeface(name, fonts), 16.0f, CREAM)
        val nameLayout = leftLayout(name, namePaint, textWidth, maxLines = 2, ellipsize = true)
        val productPaint = textPaint(fonts.serifItalic, 39f, CREAM)
        fitText(productPaint, "Product", textWidth)
        val menuPaint = textPaint(fonts.serifBold, 55f, GOLD).apply { letterSpacing = 0.04f }
        fitText(menuPaint, "MENU", textWidth)
        val totalProducts = sections.sumOf { it.products.size }
        val countText = "$totalProducts ${productWord(totalProducts)} · ${sections.size} ${categoryWord(sections.size)}"
        val countPaint = textPaint(fonts.regular, 8.4f, CREAM)
        val countLayout = leftLayout(countText, countPaint, textWidth, maxLines = 1, ellipsize = true)

        val logoPlateHeight = if (logo != null) 56f else 0f
        val productMetrics = productPaint.fontMetrics
        val menuMetrics = menuPaint.fontMetrics
        val titleHeight = (productMetrics.descent - productMetrics.ascent) + 1f +
            (menuMetrics.descent - menuMetrics.ascent)
        val ruleGapTop = 11f
        val ruleThickness = 1.2f
        val ruleGapBottom = 8f
        val totalColumnHeight = logoPlateHeight +
            (if (logo != null) 10f else 0f) +
            nameLayout.height +
            14f +
            titleHeight +
            ruleGapTop + ruleThickness + ruleGapBottom +
            countLayout.height
        var y = panel.top + max(16f, (panel.height() - totalColumnHeight) / 2f)

        if (logo != null) {
            val maxLogoWidth = 154f
            val maxLogoHeight = 42f
            val scale = min(1f, min(maxLogoWidth / logo.width, maxLogoHeight / logo.height))
            val logoWidth = logo.width * scale
            val logoHeight = logo.height * scale
            val plate = RectF(leftX, y, leftX + textWidth, y + logoPlateHeight)
            canvas.drawRoundRect(
                plate,
                12f,
                12f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CARD },
            )
            val logoLeft = plate.left + (plate.width() - logoWidth) / 2f
            val logoTop = plate.top + (plate.height() - logoHeight) / 2f
            canvas.drawBitmap(
                logo,
                null,
                RectF(logoLeft, logoTop, logoLeft + logoWidth, logoTop + logoHeight),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true },
            )
            y += logoPlateHeight + 10f
        }
        drawLayout(canvas, nameLayout, leftX, y)
        y += nameLayout.height + 14f

        val productBaseline = y - productMetrics.ascent
        canvas.drawText("Product", leftX, productBaseline, productPaint)
        y = productBaseline + productMetrics.descent + 1f
        val menuBaseline = y - menuMetrics.ascent
        canvas.drawText("MENU", leftX, menuBaseline, menuPaint)
        y = menuBaseline + menuMetrics.descent

        y += ruleGapTop
        canvas.drawRect(
            leftX,
            y,
            leftX + 68f,
            y + ruleThickness,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD },
        )
        y += ruleThickness + ruleGapBottom
        drawLayout(canvas, countLayout, leftX, y)

        drawCoverHeroes(canvas, heroes, panel)

        val center = PAGE_WIDTH / 2f
        val address = shop.address.trim()
        val contact = buildList {
            if (shop.phone.isNotBlank()) add("Tel: ${shop.phone.trim()}")
            if (shop.email.isNotBlank()) add(shop.email.trim())
        }.joinToString("  ·  ")
        val infoTop = panel.bottom + COVER_INFO_GAP
        val addressPaint = textPaint(fonts.regular, 8.8f, FOREST)
        val contactPaint = textPaint(fonts.regular, 8.0f, MUTED)
        var infoY = infoTop
        if (address.isNotBlank()) {
            val layout = centeredLayout(address, addressPaint, CONTENT_WIDTH, maxLines = 2, ellipsize = true)
            drawLayout(canvas, layout, MARGIN_X, infoY)
            infoY += layout.height + 1f
        }
        if (contact.isNotBlank()) {
            val layout = centeredLayout(contact, contactPaint, CONTENT_WIDTH, maxLines = 1, ellipsize = true)
            drawLayout(canvas, layout, MARGIN_X, infoY)
        }

        val symbol = shop.currencySymbol.ifBlank { "฿" }
        val legendBaseline = 787f
        val dateBaseline = 812f
        canvas.drawLine(
            MARGIN_X,
            766f,
            MARGIN_X + CONTENT_WIDTH,
            766f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = RULE
                strokeWidth = 0.8f
            },
        )
        val legend = "Prices in $symbol  ·  Walk-in, Member and VIP tiers are shown when set."
        val legendPaint = textPaint(fonts.regular, 8.2f, MUTED, Paint.Align.CENTER)
        canvas.drawText(ellipsize(legend, legendPaint, CONTENT_WIDTH), center, legendBaseline, legendPaint)
        val datePaint = textPaint(fonts.regular, 8.0f, GOLD_DARK, Paint.Align.CENTER)
        canvas.drawText("Updated $dateLabel", center, dateBaseline, datePaint)

        val infoBottom = infoTop + COVER_INFO_HEIGHT
        val regionBottom = legendBaseline - 29f
        val selfOrderUrl = SelfOrderLink.qrContent(shop.selfOrderUrl)
        val indexTop = if (selfOrderUrl != null) {
            val qrTop = infoBottom + COVER_QR_GAP
            if (drawSelfOrderPanel(canvas, selfOrderUrl, qrTop, fonts) > 0f) {
                qrTop + SELF_ORDER_PANEL_HEIGHT + COVER_INDEX_GAP
            } else {
                infoBottom + COVER_INDEX_GAP_NO_QR
            }
        } else {
            infoBottom + COVER_INDEX_GAP_NO_QR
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
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CARD }
        canvas.drawRoundRect(panel, 14f, 14f, background)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = FOREST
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
        val kicker = textPaint(fonts.bold, 8.4f, GOLD_DARK).apply { letterSpacing = 0.14f }
        canvas.drawText("SELF-ORDER", textLeft, panel.top + 35f, kicker)
        val title = textPaint(fonts.bold, 15.5f, FOREST_DARK)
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
        val panelHeight = INDEX_FIRST_ROW_BASELINE + (rows - 1) * INDEX_ROW_STEP + INDEX_BOTTOM_PADDING
        val available = regionBottom - regionTop
        if (panelHeight > available) return
        val top = regionTop + (available - panelHeight) / 2f
        val panel = RectF(MARGIN_X, top, MARGIN_X + CONTENT_WIDTH, top + panelHeight)
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FOREST }
        canvas.drawRoundRect(panel, 14f, 14f, panelPaint)
        val panelBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GOLD
            style = Paint.Style.STROKE
            strokeWidth = 0.65f
        }
        canvas.drawRoundRect(panel, 14f, 14f, panelBorder)

        val titlePaint = textPaint(fonts.serifBold, 10.4f, CREAM)
        canvas.drawText("Inside this menu", panel.left + 14f, panel.top + INDEX_TITLE_BASELINE, titlePaint)
        val hintPaint = textPaint(fonts.regular, 6.9f, GOLD, Paint.Align.RIGHT)
        canvas.drawText("items · page", panel.right - 14f, panel.top + INDEX_TITLE_BASELINE, hintPaint)

        val namePaint = textPaint(fonts.regular, 7.5f, CREAM)
        val numberPaint = textPaint(fonts.regular, 6.8f, GOLD, Paint.Align.RIGHT)
        val innerLeft = panel.left + 14f
        val columnWidth = (panel.width() - 28f) / columns
        sections.forEachIndexed { index, section ->
            val column = index / rows
            val row = index % rows
            val columnLeft = innerLeft + column * columnWidth
            val columnRight = columnLeft + columnWidth - 6f
            val baseline = panel.top + INDEX_FIRST_ROW_BASELINE + row * INDEX_ROW_STEP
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
        canvas.drawColor(CREAM)
        val symbol = shop.currencySymbol.ifBlank { "฿" }
        canvas.drawRect(
            0f,
            0f,
            PAGE_WIDTH.toFloat(),
            HEADER_HEIGHT,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FOREST },
        )
        canvas.drawRect(
            0f,
            HEADER_HEIGHT - 1.4f,
            PAGE_WIDTH.toFloat(),
            HEADER_HEIGHT,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD },
        )
        val headerLeft = textPaint(fonts.bold, 8.8f, CREAM)
        val headerRight = textPaint(fonts.serifBold, 8.2f, GOLD, Paint.Align.RIGHT).apply {
            letterSpacing = 0.12f
        }
        val shopName = elideToWidth(
            shop.name.trim().ifBlank { "PowerPOS" },
            headerLeft,
            CONTENT_WIDTH - headerRight.measureText("PRODUCT MENU") - 16f,
        )
        canvas.drawText(shopName, MARGIN_X, HEADER_BASELINE, headerLeft)
        canvas.drawText("PRODUCT MENU", MARGIN_X + CONTENT_WIDTH, HEADER_BASELINE, headerRight)

        val namePaint = textPaint(fonts.bold, 9.0f, INK)
        val pricePaint = textPaint(fonts.bold, 11.3f, FOREST_DARK)
        val unitPaint = textPaint(fonts.regular, 7.2f, MUTED)
        val tierPaint = textPaint(fonts.regular, 7.0f, MUTED)
        val cardLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CARD }
        var y = CONTENT_TOP
        for (block in pagePlan.blocks) {
            when (block) {
                is SectionHeading -> {
                    if (block.continued) {
                        val text = "${block.title}  ·  continued"
                        val continuationTitle = textPaint(
                            displayTypeface(text, fonts, italic = true),
                            9.6f,
                            FOREST,
                        )
                        canvas.drawText(
                            elideToWidth(text, continuationTitle, CONTENT_WIDTH),
                            MARGIN_X,
                            y + 14f,
                            continuationTitle,
                        )
                        canvas.drawLine(
                            MARGIN_X,
                            y + block.height - 1f,
                            MARGIN_X + CONTENT_WIDTH,
                            y + block.height - 1f,
                            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = RULE
                                strokeWidth = 0.7f
                            },
                        )
                    } else {
                        drawSectionOpener(canvas, block, y, fonts, photos)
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
                color = GOLD
                strokeWidth = 0.8f
            },
        )
        val footer = textPaint(fonts.regular, 7.2f, MUTED)
        val footerRight = textPaint(fonts.bold, 7.2f, FOREST, Paint.Align.RIGHT)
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

    private fun drawSectionOpener(
        canvas: Canvas,
        block: SectionHeading,
        top: Float,
        fonts: Fonts,
        photos: MutableList<Bitmap>,
    ) {
        val panel = RectF(
            MARGIN_X,
            top + SECTION_TOP_GAP,
            MARGIN_X + CONTENT_WIDTH,
            top + SECTION_TOP_GAP + SECTION_PANEL_HEIGHT,
        )
        canvas.drawRoundRect(
            panel,
            14f,
            14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FOREST },
        )
        canvas.drawRoundRect(
            RectF(panel.left, panel.top + 20f, panel.left + 2.4f, panel.bottom - 20f),
            1.2f,
            1.2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD },
        )

        val photoSize = 60f
        val tile = RectF(
            panel.left + 12f,
            panel.top + (SECTION_PANEL_HEIGHT - photoSize) / 2f,
            panel.left + 12f + photoSize,
            panel.top + (SECTION_PANEL_HEIGHT + photoSize) / 2f,
        )
        val photo = loadThumbnail(block.photoPath.orEmpty())
        if (photo != null) {
            photos += photo
            drawThumbnail(canvas, photo, tile, radius = 10f)
        } else {
            drawPhotoFallback(canvas, block.title, tile, radius = 10f, initialSize = 25f)
        }

        val textLeft = panel.left + 84f
        val textWidth = panel.right - textLeft - 14f
        val kickerPaint = textPaint(fonts.bold, 7.0f, GOLD).apply { letterSpacing = 0.14f }
        val kicker = "COLLECTION  ·  ${block.count} ${if (block.count == 1) "ITEM" else "ITEMS"}"
        canvas.drawText(
            elideToWidth(kicker, kickerPaint, textWidth),
            textLeft,
            panel.top + 21f,
            kickerPaint,
        )
        val titlePaint = textPaint(displayTypeface(block.title, fonts), 18.0f, CREAM)
        val titleLayout = leftLayout(block.title, titlePaint, textWidth, maxLines = 2, ellipsize = true)
        drawLayout(canvas, titleLayout, textLeft, panel.top + 26f)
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

    private fun drawThumbnail(canvas: Canvas, bitmap: Bitmap, destination: RectF, radius: Float = 6f) {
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

    /** Centre-crops a photo to fill a rounded rectangle of any aspect ratio. */
    private fun drawCoverPhoto(canvas: Canvas, bitmap: Bitmap, destination: RectF, radius: Float) {
        val path = Path().apply {
            addRoundRect(destination, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(path)
        val destinationAspect = destination.width() / destination.height()
        val bitmapAspect = bitmap.width.toFloat() / bitmap.height.toFloat()
        val cropWidth: Float
        val cropHeight: Float
        if (bitmapAspect > destinationAspect) {
            cropHeight = bitmap.height.toFloat()
            cropWidth = cropHeight * destinationAspect
        } else {
            cropWidth = bitmap.width.toFloat()
            cropHeight = cropWidth / destinationAspect
        }
        val left = ((bitmap.width - cropWidth) / 2f).roundToInt().coerceAtLeast(0)
        val top = ((bitmap.height - cropHeight) / 2f).roundToInt().coerceAtLeast(0)
        val source = Rect(
            left,
            top,
            (left + cropWidth.roundToInt()).coerceAtMost(bitmap.width),
            (top + cropHeight.roundToInt()).coerceAtMost(bitmap.height),
        )
        canvas.drawBitmap(
            bitmap,
            source,
            destination,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true },
        )
        canvas.restore()
    }

    private fun drawCoverHeroes(canvas: Canvas, heroes: List<CoverHero>, panel: RectF) {
        val photoTop = panel.top + 18f
        val photoBottom = panel.bottom - 18f
        val tiles = listOf(
            RectF(262f, photoTop, 430f, photoBottom) to 16f,
            RectF(442f, photoTop, 553f, photoTop + 136f) to 14f,
            RectF(442f, photoTop + 148f, 553f, photoBottom) to 14f,
        )
        tiles.forEachIndexed { index, (destination, radius) ->
            val hero = heroes.getOrNull(index)
            val bitmap = hero?.bitmap
            if (bitmap != null) {
                drawCoverPhoto(canvas, bitmap, destination, radius)
            } else {
                drawHeroFallback(canvas, hero?.label.orEmpty(), destination, radius)
            }
        }
    }

    private fun drawHeroFallback(canvas: Canvas, description: String, destination: RectF, radius: Float) {
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(31, 87, 59) }
        canvas.drawRoundRect(destination, radius, radius, background)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 201, 163, 82)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        canvas.drawRoundRect(destination, radius, radius, border)
        val initial = description.trim().firstOrNull()?.toString()?.uppercase(Locale.US) ?: "P"
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GOLD
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = min(destination.width(), destination.height()) * 0.34f
            textAlign = Paint.Align.CENTER
        }
        val metrics = paint.fontMetrics
        val baseline = destination.centerY() - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(initial, destination.centerX(), baseline, paint)
    }

    private fun drawPhotoFallback(
        canvas: Canvas,
        description: String,
        destination: RectF,
        radius: Float = 6f,
        initialSize: Float = 25f,
    ) {
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PLACEHOLDER }
        canvas.drawRoundRect(destination, radius, radius, background)
        val initial = description.trim().firstOrNull()?.toString()?.uppercase(Locale.US) ?: "P"
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = FOREST_DARK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = initialSize
            textAlign = Paint.Align.CENTER
        }
        val metrics = paint.fontMetrics
        val baseline = destination.centerY() - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(initial, destination.centerX(), baseline, paint)
    }

    private fun loadThumbnail(path: String): Bitmap? = loadPhoto(path, THUMBNAIL_TARGET)

    private fun loadPhoto(path: String, target: Int): Bitmap? {
        if (path.isBlank()) return null
        return runCatching {
            val file = File(path)
            if (!file.isFile) return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= target ||
                bounds.outHeight / (sample * 2) >= target
            ) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeFile(path, options) ?: return@runCatching null
            val longest = max(decoded.width, decoded.height)
            if (longest <= target) {
                decoded
            } else {
                val ratio = target.toFloat() / longest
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

    private fun loadCoverHeroes(sections: List<BrochureSection>): List<CoverHero> {
        val selected = mutableListOf<Product>()
        for (section in sections) {
            if (selected.size >= 3) break
            val product = section.products.firstOrNull { it.imagePath.isNotBlank() } ?: continue
            selected += product
        }
        if (selected.size < 3) {
            for (section in sections) {
                for (product in section.products) {
                    if (selected.size >= 3) break
                    if (product.imagePath.isNotBlank() && selected.none { it.id == product.id }) {
                        selected += product
                    }
                }
            }
        }
        if (selected.size < 3) {
            for (section in sections) {
                for (product in section.products) {
                    if (selected.size >= 3) break
                    if (selected.none { it.id == product.id }) selected += product
                }
            }
        }
        return selected.map { product ->
            CoverHero(
                label = product.description.trim().ifBlank { "Item" },
                bitmap = loadPhoto(product.imagePath, COVER_PHOTO_TARGET),
            )
        }
    }

    private fun displayTypeface(text: String, fonts: Fonts, italic: Boolean = false): Typeface = when {
        hasThai(text) -> if (italic) fonts.regular else fonts.bold
        italic -> fonts.serifItalic
        else -> fonts.serifBold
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
        val serifBold: Typeface,
        val serifItalic: Typeface,
    )

    private data class CoverHero(val label: String, val bitmap: Bitmap?)

    private sealed interface ContentBlock {
        val height: Float
    }

    private data class SectionHeading(
        val title: String,
        val count: Int,
        val continued: Boolean,
        val photoPath: String?,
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

private fun hasThai(text: String): Boolean = text.any { it in '\u0E00'..'\u0E7F' }

private fun fitText(paint: TextPaint, text: String, maxWidth: Float) {
    val measured = paint.measureText(text)
    if (measured > maxWidth && measured > 0f) {
        paint.textSize = paint.textSize * (maxWidth / measured)
    }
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
