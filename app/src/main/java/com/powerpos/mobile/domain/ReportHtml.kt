package com.powerpos.mobile.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Builds the shop report as a self-contained HTML document. It has no scripts,
 * network resources or external fonts, so the in-app WebView can render it
 * with JavaScript and network loading disabled.
 */
object ReportHtml {
    private val chartColors = listOf("#FF5A2A", "#2D62B7", "#12856F", "#7C5CD6", "#B97808", "#C73F44")
    private const val otherColor = "#C7C1B5"
    private const val maxSlices = 5
    private val weekdayShortLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    private val weekdayFullLabels = listOf(
        "Sunday",
        "Monday",
        "Tuesday",
        "Wednesday",
        "Thursday",
        "Friday",
        "Saturday",
    )
    private val weekdayColors = listOf(
        "#E53935",
        "#FDD835",
        "#F48FB1",
        "#43A047",
        "#FB8C00",
        "#4FC3F7",
        "#D81B60",
    )

    fun document(report: ShopReport, shop: Shop?): String {
        val symbol = shop?.currencySymbol?.ifBlank { "฿" } ?: "฿"
        val shopName = shop?.name?.trim().orEmpty().ifBlank { "PowerPOS" }
        val slices = categorySlices(report.categories)
        val totalQuantity = slices.sumOf { it.quantity }
        val favoriteItems = report.favoriteProducts
            .ifEmpty { report.topProducts }
            .filter { it.quantity > 0.0 }
            .take(10)
        val maxItemQuantity = favoriteItems.maxOfOrNull { it.quantity }?.coerceAtLeast(0.0001) ?: 1.0
        val dailyMax = report.days.maxOfOrNull { it.total }?.coerceAtLeast(0.01) ?: 1.0
        val paymentMax = report.payments.maxOfOrNull { it.total }?.coerceAtLeast(0.01) ?: 1.0
        val weekdays = weekdaySales(report.days)
        val weekdayMax = weekdays.maxOfOrNull { it.total }?.coerceAtLeast(0.01) ?: 1.0

        fun money(value: Double): String = escape(Money.money(value, symbol))
        fun quantity(value: Double): String = escape(Money.quantity(value))

        return buildString {
            appendLine("<!DOCTYPE html>")
            appendLine("<html lang=\"en\">")
            appendLine("<head>")
            appendLine("  <meta charset=\"utf-8\">")
            appendLine("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
            appendLine("  <meta name=\"color-scheme\" content=\"light\">")
            appendLine("  <title>PowerPOS report</title>")
            appendLine("  <style>")
            appendLine(STYLE)
            appendLine("  </style>")
            appendLine("</head>")
            appendLine("<body>")
            appendLine("<main class=\"report\">")
            appendLine("  <header class=\"head\">")
            appendLine("    <div class=\"eyebrow\">POWERPOS REPORT</div>")
            appendLine("    <h1>Shop performance</h1>")
            appendLine("    <p class=\"shop\">${escape(shopName)} · Completed sales only</p>")
            appendLine("    <span class=\"period\">${escape(report.from)} → ${escape(report.to)}</span>")
            appendLine("  </header>")

            appendLine("  <section>")
            appendLine("    <div class=\"section-head\"><h2>Favorite categories</h2><p>Ring chart of the categories with the most items sold in the selected period.</p></div>")
            if (slices.isEmpty() || totalQuantity <= 0.0) {
                appendLine("    <div class=\"panel\"><div class=\"empty\">No category sales in this range yet.</div></div>")
            } else {
                appendLine("    <div class=\"panel ring-layout\">")
                appendLine("      <div class=\"donut\">")
                appendLine("        <svg viewBox=\"0 0 200 200\" role=\"img\" aria-label=\"Favorite categories by quantity sold\">")
                appendLine("          <circle cx=\"100\" cy=\"100\" r=\"72\" fill=\"none\" stroke=\"#EDE7DE\" stroke-width=\"24\"/>")
                var offset = 0.0
                slices.forEach { slice ->
                    val percent = slice.quantity / totalQuantity * 100.0
                    appendLine(
                        "          <circle cx=\"100\" cy=\"100\" r=\"72\" fill=\"none\" stroke=\"${slice.color}\" " +
                            "stroke-width=\"24\" pathLength=\"100\" stroke-dasharray=\"${decimal(percent)} ${decimal(100.0 - percent)}\" " +
                            "stroke-dashoffset=\"${decimal(-offset)}\" transform=\"rotate(-90 100 100)\"/>",
                    )
                    offset += percent
                }
                appendLine("        </svg>")
                appendLine("        <div class=\"donut-center\"><span class=\"donut-label\">Items sold</span>" +
                    "<strong class=\"donut-value\">${quantity(totalQuantity)}</strong>" +
                    "<span class=\"donut-sub\">by category</span></div>")
                appendLine("      </div>")
                appendLine("      <div class=\"legend\">")
                slices.forEach { slice ->
                    val percent = slice.quantity / totalQuantity * 100.0
                    appendLine(
                        "        <div class=\"legend-row\">" +
                            "<span class=\"dot\" style=\"background:${slice.color}\"></span>" +
                            "<span class=\"legend-name\">${escape(slice.name)}</span>" +
                            "<span class=\"legend-value\"><strong>${quantity(slice.quantity)}</strong> sold · " +
                            "${decimal(percent)}% · ${money(slice.revenue)}</span></div>",
                    )
                }
                appendLine("      </div>")
                appendLine("    </div>")
            }
            appendLine("  </section>")

            appendLine("  <section>")
            appendLine("    <div class=\"section-head\"><h2>Favorite items</h2><p>Bar chart of the top 10 products by quantity sold in the selected period.</p></div>")
            appendLine("    <div class=\"panel\">")
            if (favoriteItems.isEmpty()) {
                appendLine("      <div class=\"empty\">No product sales in this range yet.</div>")
            } else {
                appendLine("      <div class=\"bar-list\">")
                favoriteItems.forEach { item ->
                    val width = (item.quantity / maxItemQuantity * 100.0).coerceIn(0.0, 100.0)
                    appendLine(
                        "        <div class=\"bar-row\">" +
                            "<div class=\"bar-top\"><span class=\"bar-name\">${escape(item.description)}</span>" +
                            "<span class=\"bar-meta\">${quantity(item.quantity)} sold · ${money(item.revenue)}</span></div>" +
                            "<div class=\"track\"><div class=\"fill\" style=\"width:${decimal(width)}%\"></div></div></div>",
                    )
                }
                appendLine("      </div>")
            }
            appendLine("    </div>")
            appendLine("  </section>")

            appendLine("  <section>")
            appendLine("    <div class=\"section-head\"><h2>Shop summary</h2><p>Sales, quantity and add-on contribution for the selected dates.</p></div>")
            appendLine("    <div class=\"cards\">")
            appendCard("Revenue", money(report.total), "Completed sales", "#12856F")
            appendCard("Bills", report.bills.toString(), "Receipts issued", "#FF5A2A")
            appendCard("Items sold", quantity(report.items), "Quantity across all lines", "#2D62B7")
            appendCard("Average bill", money(report.averageBill), "Revenue ÷ completed bills", "#7C5CD6")
            appendCard("Items with add-ons", quantity(report.itemsWithAddOns), "Quantity sold with at least one add-on", "#B97808")
            appendCard("Add-on item revenue", money(report.revenueWithAddOns), "Line totals including add-ons", "#C73F44")
            appendLine("    </div>")
            appendLine("  </section>")

            appendLine("  <section>")
            appendLine("    <div class=\"section-head\"><h2>Takings breakdown</h2><p>Completed sales in the selected range.</p></div>")
            appendLine("    <div class=\"panel\">")
            appendLine("      <div class=\"kv\"><span>Subtotal</span><strong>${money(report.subtotal)}</strong></div>")
            if (report.discount > 0.0) {
                appendLine("      <div class=\"kv\"><span>Discounts</span><strong>-${money(report.discount)}</strong></div>")
            }
            if (report.serviceCharge > 0.0) {
                appendLine("      <div class=\"kv\"><span>Service charge</span><strong>${money(report.serviceCharge)}</strong></div>")
            }
            if (report.vatAmount > 0.0) {
                appendLine("      <div class=\"kv\"><span>VAT</span><strong>${money(report.vatAmount)}</strong></div>")
            }
            appendLine("      <div class=\"kv total\"><span>Total collected</span><strong>${money(report.total)}</strong></div>")
            appendLine("    </div>")
            appendLine("  </section>")

            appendLine("  <section>")
            appendLine("    <div class=\"section-head\"><h2>Sales by day</h2><p>Completed bill totals in the selected range.</p></div>")
            appendLine("    <div class=\"panel\">")
            if (report.days.isEmpty()) {
                appendLine("      <div class=\"empty\">No completed sales in this range yet.</div>")
            } else {
                report.days.forEach { day ->
                    val width = (day.total / dailyMax * 100.0).coerceIn(0.0, 100.0)
                    appendLine(
                        "      <div class=\"mini-row\"><span class=\"mini-label\">${escape(day.day)}</span>" +
                            "<div class=\"track\"><div class=\"fill\" style=\"width:${decimal(width)}%\"></div></div>" +
                            "<span class=\"mini-value\">${money(day.total)}</span></div>",
                    )
                }
            }
            appendLine("    </div>")
            appendLine("  </section>")

            appendLine("  <section>")
            appendLine("    <div class=\"section-head\"><h2>Day of week</h2><p>Completed sales by weekday in the selected From–To range.</p></div>")
            appendLine("    <div class=\"panel\">")
            appendLine("      <div class=\"weekday-values\" aria-hidden=\"true\">")
            weekdays.forEach { sale ->
                appendLine("        <span class=\"weekday-value\">${escape(chartMoney(sale.total, symbol))}</span>")
            }
            appendLine("      </div>")
            appendLine("      <div class=\"weekday-plot-row\">")
            weekdays.forEach { sale ->
                val height = (sale.total / weekdayMax * 100.0).coerceIn(0.0, 100.0)
                val bills = "${sale.bills} ${if (sale.bills == 1) "bill" else "bills"}"
                appendLine(
                    "        <div class=\"weekday-plot\"><div class=\"weekday-bar\" role=\"img\" " +
                        "aria-label=\"${escape(sale.fullLabel)}: ${money(sale.total)} · $bills\" " +
                        "title=\"${escape(sale.fullLabel)}: ${money(sale.total)} · $bills\" " +
                        "style=\"height:${decimal(height)}%;background:${sale.color}\"></div></div>",
                )
            }
            appendLine("      </div>")
            appendLine("      <div class=\"weekday-names\">")
            weekdays.forEach { sale ->
                appendLine(
                    "        <span class=\"weekday-name\"><i class=\"weekday-dot\" " +
                        "style=\"background:${sale.color}\"></i>${escape(sale.shortLabel)}</span>",
                )
            }
            appendLine("      </div>")
            appendLine("      <div class=\"weekday-details\">")
            weekdays.forEach { sale ->
                val bills = "${sale.bills} ${if (sale.bills == 1) "bill" else "bills"}"
                appendLine(
                    "        <div class=\"weekday-detail\"><span class=\"weekday-dot\" " +
                        "style=\"background:${sale.color}\"></span>" +
                        "<span class=\"weekday-detail-name\">${escape(sale.fullLabel)}</span>" +
                        "<strong class=\"weekday-detail-total\">${money(sale.total)}</strong>" +
                        "<span class=\"weekday-detail-bills\">$bills</span></div>",
                )
            }
            appendLine("      </div>")
            appendLine("    </div>")
            appendLine("  </section>")

            appendLine("  <section>")
            appendLine("    <div class=\"section-head\"><h2>Payment mix</h2><p>How customers paid in this period.</p></div>")
            appendLine("    <div class=\"panel\">")
            if (report.payments.isEmpty()) {
                appendLine("      <div class=\"empty\">No payments recorded yet.</div>")
            } else {
                report.payments.forEach { payment ->
                    val width = (payment.total / paymentMax * 100.0).coerceIn(0.0, 100.0)
                    appendLine(
                        "      <div class=\"pay-item\"><div class=\"pay-top\">" +
                            "<span class=\"pay-label\">${escape(Money.paymentLabel(payment.method))}</span>" +
                            "<span class=\"pay-bills\">${payment.bills} bill${if (payment.bills == 1) "" else "s"}</span>" +
                            "<span class=\"pay-amount\">${money(payment.total)}</span></div>" +
                            "<div class=\"track\"><div class=\"fill\" style=\"width:${decimal(width)}%\"></div></div></div>",
                    )
                }
            }
            appendLine("    </div>")
            appendLine("  </section>")

            appendLine("  <section>")
            appendLine("    <div class=\"section-head\"><h2>Low stock</h2><p>Current active products at or below their low-stock level.</p></div>")
            appendLine("    <div class=\"panel\">")
            if (report.lowStock.isEmpty()) {
                appendLine("      <div class=\"empty\">All active products are above their low-stock level.</div>")
            } else {
                report.lowStock.forEach { item ->
                    appendLine(
                        "      <div class=\"low-row\"><span>${escape(item.description)}</span>" +
                            "<span class=\"low-qty\">${quantity(item.quantity)} ${escape(item.unit)} / " +
                            "${quantity(item.lowStockLevel)}</span></div>",
                    )
                }
            }
            appendLine("    </div>")
            appendLine("  </section>")
            appendLine("  <p class=\"footer\">Generated locally by PowerPOS · All amounts in ${escape(symbol)}</p>")
            appendLine("</main>")
            appendLine("</body>")
            appendLine("</html>")
        }.trimEnd()
    }

    private fun StringBuilder.appendCard(label: String, value: String, hint: String, color: String) {
        appendLine(
            "      <div class=\"card\"><div class=\"card-label\"><span class=\"dot\" style=\"background:$color\"></span>" +
                "$label</div><div class=\"card-value\">$value</div><div class=\"card-hint\">$hint</div></div>",
        )
    }

    private fun categorySlices(categories: List<ReportCategory>): List<CategorySlice> {
        val sorted = categories
            .filter { it.quantity > 0.0 }
            .sortedWith(
                compareByDescending<ReportCategory> { it.quantity }
                    .thenByDescending { it.revenue }
                    .thenBy { it.name },
            )
        if (sorted.isEmpty()) return emptyList()
        val slices = sorted.take(maxSlices).mapIndexed { index, category ->
            CategorySlice(category.name, category.quantity, category.revenue, chartColors[index % chartColors.size])
        }.toMutableList()
        val rest = sorted.drop(maxSlices)
        if (rest.isNotEmpty()) {
            slices += CategorySlice(
                name = "Other",
                quantity = rest.sumOf { it.quantity },
                revenue = rest.sumOf { it.revenue },
                color = otherColor,
            )
        }
        return slices
    }

    private fun weekdaySales(days: List<ReportDay>): List<WeekdaySale> {
        val bills = IntArray(7)
        val totals = DoubleArray(7)
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        for (day in days) {
            val date = runCatching { parser.parse(day.day) }.getOrNull() ?: continue
            calendar.time = date
            val index = calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
            if (index !in 0..6) continue
            bills[index] += day.bills
            totals[index] += day.total
        }
        return weekdayShortLabels.indices.map { index ->
            WeekdaySale(
                shortLabel = weekdayShortLabels[index],
                fullLabel = weekdayFullLabels[index],
                color = weekdayColors[index],
                bills = bills[index],
                total = totals[index],
            )
        }
    }

    private fun chartMoney(value: Double, symbol: String): String = when {
        value >= 1_000_000 -> String.format(Locale.US, "%s%.2fM", symbol, value / 1_000_000.0)
        value >= 10_000 -> String.format(Locale.US, "%s%.1fK", symbol, value / 1_000.0)
        else -> Money.money(value, symbol)
    }

    private fun decimal(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun escape(value: String): String {
        val result = StringBuilder(value.length)
        for (character in value) {
            when (character) {
                '&' -> result.append("&amp;")
                '<' -> result.append("&lt;")
                '>' -> result.append("&gt;")
                '"' -> result.append("&quot;")
                '\'' -> result.append("&#39;")
                else -> result.append(character)
            }
        }
        return result.toString()
    }

    private data class CategorySlice(
        val name: String,
        val quantity: Double,
        val revenue: Double,
        val color: String,
    )

    private data class WeekdaySale(
        val shortLabel: String,
        val fullLabel: String,
        val color: String,
        val bills: Int,
        val total: Double,
    )

    private val STYLE = """
        :root { color-scheme: light only; }
        * { box-sizing: border-box; }
        html, body { margin: 0; padding: 0; background: #F5F3EE; color: #17212B; }
        body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Noto Sans Thai", Tahoma, sans-serif; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
        .report { max-width: 1040px; margin: 0 auto; padding: 14px 14px 28px; }
        .head { padding: 18px 18px 16px; background: #FFFFFF; border: 1px solid #E7E3DA; border-radius: 18px; }
        .eyebrow { color: #BB3410; font-size: 10px; font-weight: 700; letter-spacing: 1.2px; }
        h1 { margin: 4px 0 2px; font-size: 25px; line-height: 1.15; letter-spacing: -.2px; }
        .shop { margin: 0; color: #5E6A76; font-size: 12.5px; }
        .period { display: inline-block; margin-top: 10px; padding: 5px 9px; border-radius: 999px; background: #FFF1EB; color: #9F2D0D; font-size: 11.5px; font-weight: 700; }
        section { margin-top: 18px; }
        .section-head { margin: 0 0 8px; }
        h2 { margin: 0; font-size: 16px; line-height: 1.25; }
        .section-head p { margin: 3px 0 0; color: #7D8894; font-size: 10.5px; line-height: 1.35; }
        .cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(142px, 1fr)); gap: 10px; }
        .card { min-width: 0; padding: 12px 12px 11px; background: #FFFFFF; border: 1px solid #E7E3DA; border-radius: 14px; }
        .card-label { display: flex; align-items: center; gap: 6px; color: #6F7B88; font-size: 10.5px; }
        .dot { display: inline-block; flex: 0 0 auto; width: 8px; height: 8px; border-radius: 50%; }
        .card-value { margin-top: 5px; font-size: 20px; line-height: 1.1; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
        .card-hint { margin-top: 5px; color: #8A949F; font-size: 9.5px; line-height: 1.25; }
        .panel { padding: 14px; background: #FFFFFF; border: 1px solid #E7E3DA; border-radius: 16px; }
        .ring-layout { display: grid; grid-template-columns: 190px minmax(0, 1fr); gap: 18px; align-items: center; min-width: 0; }
        .ring-layout > * { min-width: 0; }
        .donut { position: relative; width: 180px; height: 180px; margin: 0 auto; }
        .donut svg { display: block; width: 100%; height: 100%; }
        .donut-center { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; }
        .donut-label { color: #7D8894; font-size: 9px; font-weight: 700; letter-spacing: .4px; text-transform: uppercase; }
        .donut-value { margin: 1px 0; font-size: 24px; line-height: 1.1; font-weight: 700; }
        .donut-sub { color: #8A949F; font-size: 9px; }
        .legend { display: flex; flex-direction: column; min-width: 0; }
        .legend-row { display: grid; grid-template-columns: 12px minmax(0, 1fr) auto; gap: 8px; align-items: center; padding: 6px 0; border-bottom: 1px solid #F0ECE4; font-size: 11.5px; }
        .legend-row:last-child { border-bottom: 0; }
        .legend-name { overflow-wrap: anywhere; }
        .legend-value { color: #5D6975; text-align: right; white-space: normal; overflow-wrap: anywhere; font-size: 10.5px; }
        .legend-value strong { color: #17212B; }
        .bar-list { display: flex; flex-direction: column; gap: 11px; }
        .bar-row { min-width: 0; }
        .bar-top { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 2px 10px; align-items: baseline; margin-bottom: 4px; }
        .bar-name { flex: 1 1 150px; min-width: 0; font-size: 12px; font-weight: 600; overflow-wrap: anywhere; }
        .bar-meta { flex: 0 1 auto; color: #6F7B88; font-size: 10px; white-space: normal; }
        .track { height: 11px; overflow: hidden; border-radius: 999px; background: #F1EDE5; }
        .fill { height: 100%; border-radius: inherit; background: linear-gradient(90deg, #FF7A52, #FF5A2A); }
        .mini-row { display: grid; grid-template-columns: 84px minmax(0, 1fr) 92px; gap: 9px; align-items: center; padding: 5px 0; font-size: 10.5px; }
        .mini-label { color: #5E6A76; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
        .mini-value { text-align: right; white-space: nowrap; font-variant-numeric: tabular-nums; }
        .weekday-values, .weekday-plot-row, .weekday-names { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 8px; text-align: center; }
        .weekday-values { min-height: 24px; align-items: end; }
        .weekday-value { color: #5D6975; font-size: 9px; font-weight: 600; line-height: 1.15; white-space: nowrap; font-variant-numeric: tabular-nums; }
        .weekday-plot-row { align-items: end; border-bottom: 1px solid #E7E3DA; }
        .weekday-plot { display: flex; align-items: flex-end; justify-content: center; height: 150px; min-width: 0; }
        .weekday-bar { width: 64%; max-width: 44px; min-height: 2px; border: 1px solid rgba(23, 33, 43, .10); border-radius: 8px 8px 3px 3px; }
        .weekday-names { margin-top: 7px; }
        .weekday-name { display: flex; align-items: center; justify-content: center; gap: 4px; min-width: 0; font-size: 11px; font-weight: 700; }
        .weekday-dot { display: inline-block; flex: 0 0 auto; width: 7px; height: 7px; border-radius: 50%; }
        .weekday-details { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 2px 16px; margin-top: 12px; padding-top: 9px; border-top: 1px solid #F0ECE4; }
        .weekday-detail { display: grid; grid-template-columns: 9px minmax(0, 1fr) auto; gap: 2px 7px; align-items: baseline; padding: 4px 0; border-bottom: 1px solid #F7F3EC; font-size: 10.5px; }
        .weekday-detail:last-child { border-bottom: 0; }
        .weekday-detail > .weekday-dot { align-self: center; }
        .weekday-detail-name { color: #5E6A76; }
        .weekday-detail-total { text-align: right; white-space: nowrap; font-variant-numeric: tabular-nums; }
        .weekday-detail-bills { grid-column: 2 / 4; color: #8A949F; font-size: 9.5px; }
        .kv { display: flex; justify-content: space-between; gap: 18px; align-items: baseline; padding: 5px 0; border-bottom: 1px solid #F0ECE4; font-size: 11.5px; }
        .kv:last-child { border-bottom: 0; }
        .kv span { color: #6F7B88; }
        .kv strong { white-space: nowrap; }
        .kv.total { margin-top: 2px; padding-top: 8px; border-top: 2px solid #E7E3DA; border-bottom: 0; font-size: 12.5px; }
        .pay-item { padding: 5px 0; }
        .pay-top { display: grid; grid-template-columns: minmax(0, 1fr) 62px 92px; gap: 9px; align-items: baseline; margin-bottom: 4px; font-size: 11px; }
        .pay-label { overflow-wrap: anywhere; }
        .pay-bills { color: #7D8894; font-size: 10px; text-align: right; }
        .pay-amount { text-align: right; font-weight: 600; white-space: nowrap; }
        .pay-item .track { height: 6px; }
        .low-row { display: flex; justify-content: space-between; gap: 12px; padding: 5px 0; border-bottom: 1px solid #F0ECE4; font-size: 11.5px; }
        .low-row:last-child { border-bottom: 0; }
        .low-qty { color: #B97808; font-weight: 600; white-space: nowrap; }
        .empty { padding: 14px 8px; color: #7D8894; font-size: 11.5px; text-align: center; }
        .footer { margin: 20px 0 0; color: #8A949F; font-size: 9.5px; text-align: center; }
        @media (max-width: 700px) {
          .report { padding: 10px 10px 22px; }
          .head { padding: 15px; border-radius: 15px; }
          h1 { font-size: 22px; }
          .cards { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
          .card { padding: 10px; border-radius: 12px; }
          .card-value { font-size: 18px; }
          .ring-layout { grid-template-columns: 1fr; gap: 8px; }
          .donut { width: 168px; height: 168px; }
          .legend-row { grid-template-columns: 12px minmax(0, 1fr); row-gap: 2px; }
          .legend-value { grid-column: 2; text-align: left; white-space: normal; }
          .panel { padding: 12px; border-radius: 14px; }
          .mini-row { grid-template-columns: 76px minmax(0, 1fr) 82px; gap: 6px; font-size: 10px; }
          .weekday-values, .weekday-plot-row, .weekday-names { gap: 4px; }
          .weekday-values { min-height: 20px; }
          .weekday-value { font-size: 8px; }
          .weekday-plot { height: 124px; }
          .weekday-name { font-size: 10px; gap: 3px; }
          .weekday-details { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 2px 10px; }
          .pay-top { grid-template-columns: minmax(0, 1fr) 54px 82px; gap: 6px; }
        }
        @media (max-width: 520px) {
          .weekday-values { display: none; }
        }
    """.trimIndent()
}
