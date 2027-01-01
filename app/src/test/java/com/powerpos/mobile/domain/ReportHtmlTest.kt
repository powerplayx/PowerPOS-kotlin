package com.powerpos.mobile.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportHtmlTest {
    private val shop = Shop(name = "PowerPOS Demo Shop", currencySymbol = "฿")

    private val report = ShopReport(
        from = "2027-01-01",
        to = "2027-01-31",
        bills = 3,
        items = 32.0,
        subtotal = 1875.0,
        discount = 50.0,
        serviceCharge = 25.0,
        vatAmount = 128.75,
        total = 2003.75,
        averageBill = 667.92,
        itemsWithAddOns = 2.0,
        revenueWithAddOns = 220.0,
        payments = listOf(
            ReportPayment("cash", 2, 1500.0),
            ReportPayment("card", 1, 503.75),
        ),
        topProducts = listOf(
            ReportProduct("Pad Thai", 10.0, 1000.0),
            ReportProduct("Thai Iced Tea", 8.0, 400.0),
        ),
        favoriteProducts = listOf(
            ReportProduct("Pad Thai", 10.0, 1000.0),
            ReportProduct("Thai Iced Tea", 8.0, 400.0),
            ReportProduct("Mango Cheesecake", 5.0, 250.0),
        ),
        categories = listOf(
            ReportCategory("Noodles", 10.0, 1000.0),
            ReportCategory("Drinks", 8.0, 400.0),
            ReportCategory("Desserts", 5.0, 250.0),
            ReportCategory("Groceries", 4.0, 200.0),
            ReportCategory("Bakery", 3.0, 150.0),
            ReportCategory("Snacks", 2.0, 100.0),
        ),
        days = listOf(
            ReportDay("2027-01-01", 2, 1500.0),
            ReportDay("2027-01-02", 1, 503.75),
        ),
        lowStock = listOf(ReportLowStock("Pad Thai", "plate", 2.0, 5.0)),
    )

    @Test
    fun rendersACompleteSelfContainedReportWithBothCharts() {
        val html = ReportHtml.document(report, shop)
        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertTrue(html.contains("<meta charset=\"utf-8\">"))
        assertTrue(html.contains("<meta name=\"color-scheme\" content=\"light\">"))
        assertFalse(html.contains("<script"))
        assertFalse(html.contains("http://") || html.contains("https://"))
        assertTrue(html.contains("Shop performance"))
        assertTrue(html.contains("PowerPOS Demo Shop"))
        assertTrue(html.contains("2027-01-01 → 2027-01-31"))
        assertTrue(html.contains("฿2,003.75"))
        assertTrue(html.contains(">3<"))
        assertTrue(html.contains("Favorite categories"))
        assertTrue(html.contains("<svg viewBox=\"0 0 200 200\""))
        assertTrue(html.contains("stroke-dasharray=\"31.25 68.75\""))
        assertTrue(html.contains("Noodles"))
        assertTrue(html.contains("Other"))
        assertTrue(html.contains("Favorite items"))
        assertTrue(html.contains("Pad Thai"))
        assertTrue(html.contains("style=\"width:100.00%\""))
        assertTrue(html.contains("10 sold"))
        assertTrue(html.contains("Takings breakdown"))
        assertTrue(html.contains("Payment mix"))
        assertTrue(html.contains("Low stock"))
        assertTrue(html.contains("2027-01-02"))
        assertTrue(html.contains("<h2>Day of week</h2>"))
    }

    @Test
    fun rendersWeekdaySalesForTheSelectedRangeWithTheRequestedColors() {
        val html = ReportHtml.document(
            report.copy(
                from = "2027-01-01",
                to = "2027-01-09",
                days = listOf(
                    ReportDay("2027-01-03", 1, 10.0), // Sunday
                    ReportDay("2027-01-04", 2, 20.0), // Monday
                    ReportDay("2027-01-01", 1, 25.0), // Friday
                    ReportDay("2027-01-08", 2, 60.0), // Friday, merged with the first Friday
                ),
            ),
            shop,
        )
        assertTrue(html.contains("<h2>Day of week</h2>"))
        assertTrue(html.contains("Completed sales by weekday in the selected From–To range."))
        val colors = listOf("#E53935", "#FDD835", "#F48FB1", "#43A047", "#FB8C00", "#4FC3F7", "#D81B60")
        colors.forEach { color -> assertTrue(html.contains("background:$color")) }
        assertTrue(html.contains("title=\"Sunday: ฿10.00 · 1 bill\""))
        assertTrue(html.contains("title=\"Monday: ฿20.00 · 2 bills\""))
        assertTrue(html.contains("title=\"Tuesday: ฿0.00 · 0 bills\""))
        assertTrue(html.contains("title=\"Wednesday: ฿0.00 · 0 bills\""))
        assertTrue(html.contains("title=\"Thursday: ฿0.00 · 0 bills\""))
        assertTrue(html.contains("title=\"Friday: ฿85.00 · 3 bills\""))
        assertTrue(html.contains("title=\"Saturday: ฿0.00 · 0 bills\""))
        assertTrue(html.contains("height:11.76%;background:#E53935"))
        assertTrue(html.contains("height:23.53%;background:#FDD835"))
        assertTrue(html.contains("height:100.00%;background:#4FC3F7"))
        assertTrue(html.contains("height:0.00%;background:#D81B60"))
        assertTrue(html.contains("<strong class=\"weekday-detail-total\">฿85.00</strong>"))
        assertTrue(html.contains("<span class=\"weekday-detail-bills\">3 bills</span>"))
    }

    @Test
    fun escapesShopCategoryAndProductText() {
        val html = ReportHtml.document(
            report.copy(
                categories = listOf(ReportCategory("Snacks & <b>", 1.0, 10.0)),
                favoriteProducts = listOf(ReportProduct("Pad <i>Thai & \"friends\"", 1.0, 10.0)),
            ),
            shop.copy(name = "Cafe & <b>Co</b>"),
        )
        assertTrue(html.contains("Cafe &amp; &lt;b&gt;Co&lt;/b&gt;"))
        assertTrue(html.contains("Snacks &amp; &lt;b&gt;"))
        assertTrue(html.contains("Pad &lt;i&gt;Thai &amp; &quot;friends&quot;"))
        assertFalse(html.contains("<b>Co</b>"))
        assertFalse(html.contains("<i>Thai"))
    }

    @Test
    fun emptyReportShowsEmptyStatesWithoutInvalidNumbers() {
        val html = ReportHtml.document(
            ShopReport(from = "2027-01-01", to = "2027-01-02"),
            shop,
        )
        assertTrue(html.contains("No category sales in this range yet."))
        assertTrue(html.contains("No product sales in this range yet."))
        assertTrue(html.contains("No completed sales in this range yet."))
        assertTrue(html.contains("No payments recorded yet."))
        assertTrue(html.contains("All active products are above their low-stock level."))
        assertTrue(html.contains("<h2>Day of week</h2>"))
        assertTrue(html.contains("title=\"Sunday: ฿0.00 · 0 bills\""))
        assertFalse(html.contains("NaN"))
        assertFalse(html.contains("Infinity"))
    }

    @Test
    fun usesFavoriteProductsForTheBarsAndFallsBackToRevenueRankedProducts() {
        val withFavorite = ReportHtml.document(report, shop)
        assertTrue(withFavorite.contains("Thai Iced Tea"))
        assertTrue(withFavorite.contains("Mango Cheesecake"))

        val fallback = ReportHtml.document(
            report.copy(
                favoriteProducts = emptyList(),
                topProducts = listOf(ReportProduct("Fallback item", 4.0, 80.0)),
            ),
            shop,
        )
        assertTrue(fallback.contains("Fallback item"))
    }
}
