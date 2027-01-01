package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreSaleBillHtmlTest {
    private fun shop() = Shop(
        name = "Demo Kitchen",
        address = "128 Sukhumvit Road, Bangkok",
        phone = "+66 81 234 5678",
        currencySymbol = "฿",
        receiptFooter = "Thank you",
    )

    private fun bill(
        shop: Shop = shop(),
        priceTier: Int = 2,
        description: String = "Pad Thai",
    ): PreSaleBill {
        val product = Product(
            id = 1,
            description = description,
            unit = "plate",
            price1 = 120.0,
            price2 = 100.0,
            price3 = 0.0,
        )
        val line = CartLine(
            lineId = "line-1",
            product = product,
            qty = 2.0,
            options = listOf(OptionSnapshot(7, "Extra peanuts", 15.0)),
            orderedAt = 0L,
        )
        val totals = Totals.compute(
            subtotal = Totals.subtotal(listOf(line), priceTier),
            discount = 30.0,
            servicePercent = 10.0,
            vatPercent = 7.0,
        )
        return PreSaleBill(
            shop = shop,
            cashierName = "Nok",
            priceTier = priceTier,
            lines = listOf(line),
            totals = totals,
            createdAt = "Jan 1, 2027 · 19:30",
        )
    }

    @Test
    fun buildsCustomerCopyWithItemsTierAndEveryConfiguredTotal() {
        val html = PreSaleBillHtml.document(bill())

        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertTrue(html.contains("PowerPOS pre-sale bill"))
        assertTrue(html.contains("Demo Kitchen"))
        assertTrue(html.contains("128 Sukhumvit Road, Bangkok"))
        assertTrue(html.contains("Tel: +66 81 234 5678"))
        assertTrue(html.contains("PRE-SALE BILL"))
        assertTrue(html.contains("Customer copy · not a receipt"))
        assertTrue(html.contains("Jan 1, 2027 · 19:30"))
        assertTrue(html.contains("Nok"))
        assertTrue(html.contains("Member"))
        assertTrue(html.contains("Pad Thai"))
        assertTrue(html.contains("+ Extra peanuts +฿15.00"))
        assertTrue(html.contains("2 x ฿115.00"))
        assertTrue(html.contains("฿230.00"))
        assertTrue(html.contains("-฿30.00"))
        assertTrue(html.contains("฿20.00"))
        assertTrue(html.contains("฿15.40"))
        assertTrue(html.contains("฿235.40"))
        assertTrue(html.contains("Please pay at the counter."))
        assertTrue(html.contains("Keep this bill for your order."))

        // It is a customer bill, not a stored receipt or a completed payment.
        assertFalse(html.contains("Receipt:"))
        assertFalse(html.contains("Paid ("))
        assertFalse(html.contains("<td>Change</td>"))
        assertFalse(html.contains("Payment method"))
        assertFalse(html.contains("Thank you"))
        assertFalse(html.contains("<script"))
        assertFalse(html.contains("href="))
        assertFalse(html.contains("src=\"http"))
    }

    @Test
    fun omitsOptionalTotalsWhenTheyAreZero() {
        val product = Product(id = 1, description = "Water", price1 = 10.0)
        val line = CartLine(lineId = "line-2", product = product, qty = 1.0, orderedAt = 0L)
        val plain = PreSaleBill(
            shop = shop(),
            cashierName = "",
            priceTier = 1,
            lines = listOf(line),
            totals = Totals.compute(10.0, 0.0, 0.0, 0.0),
            createdAt = "Jan 1, 2027 · 19:31",
        )
        val html = PreSaleBillHtml.document(plain)

        assertTrue(html.contains("Walk-in"))
        assertTrue(html.contains("Staff"))
        assertTrue(html.contains("<td>Subtotal</td>"))
        assertTrue(html.contains("฿10.00"))
        assertFalse(html.contains("<td>Discount</td>"))
        assertFalse(html.contains("<td>Service charge</td>"))
        assertFalse(html.contains("<td>VAT</td>"))
    }

    @Test
    fun neverIncludesASelfOrderQrOrRelatedText() {
        val html = PreSaleBillHtml.document(bill())

        assertFalse(html.contains("SELF-ORDER"))
        assertFalse(html.contains("Scan to order"))
        assertFalse(html.contains("self-order", ignoreCase = true))
        assertFalse(html.contains("<svg"))
        assertFalse(html.contains("bill-qr"))
        assertFalse(html.contains("aria-label"))
        assertFalse(html.contains("http://"))
        assertFalse(html.contains("https://"))
    }

    @Test
    fun groupsMatchingProductAndAddOnsAndDropsOffsettingLines() {
        val product = Product(id = 1, description = "Pad Thai", unit = "plate", price1 = 100.0)
        val correction = CartLine(
            lineId = "correction",
            product = product,
            qty = -1.0,
            orderedAt = 1L,
        )
        val voided = CartLine(
            lineId = "voided",
            product = product,
            qty = 5.0,
            orderedAt = 1L,
            heldAt = "2027-01-01 23:00:00",
            voided = true,
        )
        val lines = listOf(
            CartLine(lineId = "one", product = product, qty = 1.0, orderedAt = 0L),
            correction,
            voided,
            CartLine(lineId = "two", product = product, qty = 2.0, orderedAt = 2L),
        )
        val bill = PreSaleBill(
            shop = shop(),
            cashierName = "Nok",
            priceTier = 1,
            lines = lines,
            totals = Totals.compute(200.0, 0.0, 0.0, 0.0),
            createdAt = "Jan 1, 2027 · 23:00",
        )
        val html = PreSaleBillHtml.document(bill)

        assertEquals(1, Regex("class=\"item-name\">Pad Thai").findAll(html).count())
        assertTrue(html.contains("<td class=\"qty\">2 x ฿100.00</td>"))
        assertTrue(html.contains("<td class=\"label\">Items:</td><td class=\"value\">2</td>"))
        assertFalse(html.contains("-1 x"))
        assertFalse(html.contains("5 x"))
    }

    @Test
    fun escapesShopProductAndAddOnTextAndEmbedsAnOptionalLogo() {
        val html = PreSaleBillHtml.document(
            bill(
                shop = shop().copy(
                    name = "Cafe <b>&\"Test\"",
                    address = "Line 1\nLine 2 <script>alert(1)</script>",
                    phone = "+66 <b>",
                ),
                description = "Pad <Thai> & \"special\"",
            ).copy(
                lines = bill(description = "Pad <Thai> & \"special\"").lines.map { line ->
                    line.copy(options = listOf(OptionSnapshot(9, "Extra <cheese> & \"sauce\"", 15.0)))
                },
            ),
            logoDataUri = "data:image/png;base64,AAAA",
        )

        assertTrue(html.contains("Cafe &lt;b&gt;&amp;&quot;Test&quot;"))
        assertTrue(html.contains("Line 2 &lt;script&gt;alert(1)&lt;/script&gt;"))
        assertTrue(html.contains("Line 1<br>Line 2"))
        assertTrue(html.contains("Pad &lt;Thai&gt; &amp; &quot;special&quot;"))
        assertTrue(html.contains("+ Extra &lt;cheese&gt; &amp; &quot;sauce&quot; +฿15.00"))
        assertTrue(html.contains("src=\"data:image/png;base64,AAAA\""))
        assertFalse(html.contains("<script>"))
        assertFalse(html.contains("<b>"))
        assertFalse(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;\n"))
    }

    @Test
    fun timestampIsAReadableLocalDateAndTime() {
        assertEquals(
            Regex("[A-Z][a-z]{2} \\d{1,2}, \\d{4} · \\d{2}:\\d{2}").matches(PreSaleBill.timestamp(0L)),
            true,
        )
        assertEquals("", PreSaleBill().cashierName)
        assertEquals(1, PreSaleBill().priceTier)
    }
}
