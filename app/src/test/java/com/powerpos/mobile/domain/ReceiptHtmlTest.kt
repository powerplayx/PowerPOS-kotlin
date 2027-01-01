package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptHtmlTest {
    private val shop = Shop(
        name = "PowerPOS Demo Shop",
        address = "128 Sukhumvit Road",
        phone = "020000000",
        receiptHeader = "PowerPOS Demo Shop",
        receiptFooter = "Thank you",
        currencySymbol = "฿",
        vatPercent = 7.0,
    )

    private val sale = SaleRecord(
        receiptNo = "POWERPOS-270101-0001",
        subtotal = 287.0,
        discount = 7.0,
        vatAmount = 19.6,
        total = 299.6,
        paid = 300.0,
        change = 0.4,
        paymentMethod = "cash",
        priceTier = 1,
        note = "Table 4",
        createdAt = "2027-01-01 10:00:00",
        cashierName = "Alex Morgan",
        lines = listOf(
            SaleLine(
                description = "Pad Thai",
                qty = 2.0,
                unitPrice = 99.0,
                lineTotal = 198.0,
                options = listOf(OptionSnapshot(1, "Extra peanuts", 10.0), OptionSnapshot(3, "No egg", 0.0)),
            ),
            SaleLine(description = "Thai Iced Tea", qty = 1.0, unitPrice = 89.0, lineTotal = 89.0),
        ),
        shop = shop,
    )

    @Test fun documentIsHtml5WithReceiptDataAnd80mmLayout() {
        val html = ReceiptHtml.document(sale, ReceiptPaper.EIGHTY_MM)
        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertTrue(html.contains("<meta charset=\"utf-8\">"))
        assertTrue(html.contains("class=\"receipt receipt-80mm\""))
        assertTrue(html.contains("POWERPOS-270101-0001"))
        assertTrue(html.contains("Pad Thai"))
        assertTrue(html.contains("<tr><td class=\"label\">Price:</td><td>Walk-in</td></tr>"))
        assertTrue(html.contains("+ Extra peanuts +฿10.00"))
        assertTrue(html.contains("+ No egg"))
        assertTrue(html.contains("2 x ฿99.00"))
        assertTrue(html.contains("Discount"))
        assertTrue(html.contains("VAT"))
        assertTrue(html.contains("299.60"))
        assertTrue(html.contains("Change"))
        assertTrue(html.contains("Table 4"))
        assertTrue(html.contains("Thank you"))
        assertFalse(html.contains("null"))
        assertFalse(html.contains("class=\"receipt-qr\""))
    }

    @Test fun htmlReceiptPriceTierUsesCustomerLabel() {
        val base = SaleRecord(
            receiptNo = "X-1",
            total = 10.0,
            paid = 10.0,
            lines = listOf(SaleLine(description = "Water", qty = 1.0, unitPrice = 10.0, lineTotal = 10.0)),
        )
        assertTrue(ReceiptHtml.document(base.copy(priceTier = 1), ReceiptPaper.EIGHTY_MM).contains("Price:</td><td>Walk-in</td>"))
        assertTrue(ReceiptHtml.document(base.copy(priceTier = 2), ReceiptPaper.EIGHTY_MM).contains("Price:</td><td>Member</td>"))
        assertTrue(ReceiptHtml.document(base.copy(priceTier = 3), ReceiptPaper.EIGHTY_MM).contains("Price:</td><td>VIP</td>"))
    }

    @Test fun a4LayoutUsesA4Class() {
        val html = ReceiptHtml.document(sale, ReceiptPaper.A4)
        assertTrue(html.contains("class=\"receipt receipt-a4\""))
    }

    @Test fun receiptPrintStylesUseHeavyBlackTextAtReadableSizes() {
        val html80 = ReceiptHtml.document(sale, ReceiptPaper.EIGHTY_MM)
        val htmlA4 = ReceiptHtml.document(sale, ReceiptPaper.A4)

        assertTrue(html80.contains("html, body { margin: 0; padding: 0; background: #fff; color: #000; }"))
        assertTrue(html80.contains("font-weight: 700; -webkit-print-color-adjust: exact; print-color-adjust: exact;"))
        assertTrue(html80.contains(".receipt-80mm { padding: 4mm 4mm 5mm; font-size: 11pt; line-height: 1.5; }"))
        assertTrue(htmlA4.contains(".receipt-a4 { padding: 15mm 16mm 18mm; font-size: 11pt; line-height: 1.5; }"))
        assertTrue(html80.contains(".meta .label { width: 1%; white-space: nowrap; padding-right: 2mm; font-weight: 700; }"))
        assertTrue(html80.contains(".items .item-name { font-weight: 700; padding-top: 1.4mm; }"))
        assertTrue(html80.contains(".items .option { padding-left: 3mm; padding-top: 0.3mm; font-size: 0.96em; }"))
        assertTrue(html80.contains(".totals .grand td { font-size: 1.1em; font-weight: 700; }"))
        assertTrue(html80.contains("footer { margin-top: 1mm; font-size: 1em; }"))
        assertTrue(html80.contains(".qr-caption { font-size: 1em; font-weight: 700; }"))
        assertTrue(html80.contains(".qr-account { font-size: 0.95em; overflow-wrap: anywhere; }"))
        assertFalse(html80.contains("font-weight: 600"))
    }

    @Test fun shopLogoIsEmbeddedInTheReceiptHeader() {
        val logo = "data:image/png;base64,AAAA"
        val html = ReceiptHtml.document(sale, ReceiptPaper.EIGHTY_MM, logo)
        assertTrue(html.contains("<img class=\"receipt-logo\" src=\"$logo\" alt=\"Shop logo\">"))
        assertTrue(html.contains(".receipt-80mm .receipt-logo { max-width: 44mm; max-height: 15mm; }"))
        assertTrue(html.contains(".receipt-a4 .receipt-logo { max-width: 64mm; max-height: 22mm; }"))
        assertTrue(html.indexOf("<img class=\"receipt-logo\"") < html.indexOf("<h1 class=\"shop-line\""))
        assertFalse(ReceiptHtml.document(sale, ReceiptPaper.EIGHTY_MM).contains("<img class=\"receipt-logo\""))
    }

    @Test fun promptPayQrAppearsAfterTheTotalsWhenPromptPayIsConfigured() {
        val qrShop = shop.copy(promptPayId = "0812345678", promptPayName = "PowerPOS Demo Shop")
        val html = ReceiptHtml.document(sale.copy(shop = qrShop), ReceiptPaper.EIGHTY_MM)
        assertTrue(html.contains("class=\"receipt-qr\""))
        assertTrue(html.contains("<svg class=\"receipt-qr-code\""))
        assertTrue(html.contains("<div class=\"qr-caption\">PromptPay</div>"))
        assertTrue(html.contains("<div class=\"qr-account\">PowerPOS Demo Shop</div>"))
        assertTrue(html.contains(".receipt-qr svg { display: block; width: 34mm; height: 34mm;"))
        assertTrue(html.indexOf("class=\"receipt-qr\"") > html.indexOf("class=\"totals\""))
        assertTrue(html.indexOf("class=\"receipt-qr\"") < html.indexOf("<strong>Note:</strong>"))
    }

    @Test fun qrIsOmittedWithoutAValidPromptPayAccountOrPositiveTotal() {
        val zeroTotal = sale.copy(total = 0.0, shop = shop.copy(promptPayId = "0812345678"))
        assertFalse(ReceiptHtml.document(zeroTotal, ReceiptPaper.EIGHTY_MM).contains("class=\"receipt-qr\""))
        val invalidAccount = sale.copy(shop = shop.copy(promptPayId = "not-a-promptpay-id"))
        assertFalse(ReceiptHtml.document(invalidAccount, ReceiptPaper.EIGHTY_MM).contains("class=\"receipt-qr\""))
    }

    @Test fun promptPayAccountNameIsEscapedInTheQrBlock() {
        val qrShop = shop.copy(promptPayId = "0812345678", promptPayName = "Cafe & <b>")
        val html = ReceiptHtml.document(sale.copy(shop = qrShop), ReceiptPaper.A4)
        assertTrue(html.contains("<div class=\"qr-account\">Cafe &amp; &lt;b&gt;</div>"))
        assertTrue(html.contains("class=\"receipt receipt-a4\""))
    }

    @Test fun userSuppliedTextIsEscapedAndLineBreaksArePreserved() {
        val unsafeShop = Shop(
            name = "Shop & <b>Co</b>",
            address = "<script>alert('x')</script>",
            receiptFooter = "Line 1\nLine 2 & bye",
            currencySymbol = "฿",
        )
        val record = SaleRecord(
            receiptNo = "R-1",
            total = 10.0,
            paid = 10.0,
            note = "No <onion> & \"extra\"",
            createdAt = "2027-01-01",
            cashierName = "A & B",
            lines = listOf(SaleLine(description = "Tea <large> & \"sweet\"", qty = 1.0, unitPrice = 10.0, lineTotal = 10.0)),
            shop = unsafeShop,
        )
        val html = ReceiptHtml.document(record, ReceiptPaper.EIGHTY_MM)
        assertTrue(html.contains("Shop &amp; &lt;b&gt;Co&lt;/b&gt;"))
        assertTrue(html.contains("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;"))
        assertTrue(html.contains("No &lt;onion&gt; &amp; &quot;extra&quot;"))
        assertTrue(html.contains("Tea &lt;large&gt; &amp; &quot;sweet&quot;"))
        assertTrue(html.contains("A &amp; B"))
        assertTrue(html.contains("Line 1<br>Line 2 &amp; bye"))
        assertFalse(html.contains("<script>"))
    }

    @Test fun optionalRowsFollowTheSaleTotals() {
        val minimal = SaleRecord(
            receiptNo = "R-2",
            subtotal = 10.0,
            total = 10.0,
            paid = 10.0,
            lines = listOf(SaleLine(description = "Water", qty = 1.0, unitPrice = 10.0, lineTotal = 10.0)),
            shop = Shop(name = "Corner Cafe"),
        )
        val html = ReceiptHtml.document(minimal, ReceiptPaper.EIGHTY_MM)
        assertTrue(html.contains("Corner Cafe"))
        assertTrue(html.contains("฿10.00"))
        assertFalse(html.contains("Discount"))
        assertFalse(html.contains("Service charge"))
        assertFalse(html.contains("VAT"))
        assertFalse(html.contains(">Change<"))
        assertFalse(html.contains("Note:"))
    }

    @Test fun htmlShareFileNameIsSanitizedAndUsesTheReceiptNumber() {
        assertEquals("PowerPOS-POWERPOS-270101-0001.html", ReceiptHtml.fileName(sale))
        assertEquals("PowerPOS-A_B_C.html", ReceiptHtml.fileName(sale.copy(receiptNo = " A/B C.. ")))
        assertEquals("PowerPOS-receipt.html", ReceiptHtml.fileName(sale.copy(receiptNo = "   ")))
    }
}
