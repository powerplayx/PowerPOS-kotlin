package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptHtmlTest {
    private val shop = Shop(
        name = "PowerPOS Demo Shop",
        receiptHeader = "PowerPOS Demo Shop",
        address = "128 Sukhumvit Road",
        phone = "020000000",
        receiptFooter = "Thank you",
        currencySymbol = "฿",
        vatPercent = 7.0,
    )

    private val sale = SaleRecord(
        receiptNo = "POWERPOS-270101-0001",
        subtotal = 287.0,
        discount = 7.0,
        vatAmount = 19.6,
        vatPercent = 7.0,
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
                unit = "plate",
                barcode = "885100100001",
                qty = 2.0,
                unitPrice = 99.0,
                lineTotal = 198.0,
                options = listOf(OptionSnapshot(1, "Extra peanuts", 10.0), OptionSnapshot(3, "No egg", 0.0)),
            ),
            SaleLine(
                description = "Thai Iced Tea",
                unit = "glass",
                barcode = "885100100002",
                qty = 1.0,
                unitPrice = 89.0,
                lineTotal = 89.0,
            ),
        ),
        shop = shop,
    )

    @Test fun thermalReceiptFollowsPowerPosOnlineLayoutAndContent() {
        val html = ReceiptHtml.document(sale, ReceiptPaper.EIGHTY_MM)

        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertTrue(html.contains("<meta charset=\"utf-8\">"))
        assertTrue(html.contains("class=\"receipt receipt-80mm\""))
        assertTrue(html.contains("<h1>PowerPOS Demo Shop</h1>"))
        assertTrue(html.contains("<p>128 Sukhumvit Road</p>"))
        assertTrue(html.contains("<p>020000000</p>"))
        assertFalse(html.contains("<p>PowerPOS Demo Shop</p>"))

        assertTrue(html.contains("<span>Receipt</span><strong>POWERPOS-270101-0001</strong>"))
        assertTrue(html.contains("<span>Date</span><strong>Jan 1, 2027 · 10:00</strong>"))
        assertTrue(html.contains("<span>Served by</span><strong>Alex Morgan</strong>"))
        assertTrue(html.contains("<span>Payment</span><strong>Cash</strong>"))
        assertTrue(html.contains("<span>Price level</span><strong>Walk-in</strong>"))

        assertTrue(html.contains("<div class=\"receipt-item-name\">Pad Thai</div>"))
        assertTrue(html.contains("<div class=\"receipt-item-qty\">2 plate × ฿99.00</div>"))
        assertTrue(html.contains("<div class=\"receipt-item-option\">Extra peanuts +฿10.00</div>"))
        assertTrue(html.contains("<div class=\"receipt-item-option\">No egg</div>"))
        assertTrue(html.contains("<div class=\"receipt-item-total\">฿198.00</div>"))
        assertTrue(html.contains("<div class=\"receipt-item-name\">Thai Iced Tea</div>"))
        assertTrue(html.contains("<div class=\"receipt-item-qty\">1 glass × ฿89.00</div>"))
        assertTrue(html.contains("<div class=\"receipt-item-total\">฿89.00</div>"))

        assertTrue(html.contains("<span>Subtotal</span><strong>฿287.00</strong>"))
        assertTrue(html.contains("<span>Discount</span><strong>−฿7.00</strong>"))
        assertTrue(html.contains("<span>VAT (7.00%)</span><strong>฿19.60</strong>"))
        assertTrue(html.contains("<div class=\"receipt-grand\"><span>Total</span><strong>฿299.60</strong></div>"))
        assertTrue(html.contains("<span>Paid</span><strong>฿300.00</strong>"))
        assertTrue(html.contains("<span>Change</span><strong>฿0.40</strong>"))
        assertTrue(html.contains("<span>Note</span><strong>Table 4</strong>"))
        assertTrue(html.contains("<strong>Thank you</strong>"))
        assertTrue(html.contains("<p>Items: 3 · Powered by PowerPOS</p>"))

        assertFalse(html.contains("<script"))
        assertFalse(html.contains("href="))
        assertFalse(html.contains("src=\"http"))
        assertFalse(html.contains("class=\"receipt-qr\""))
    }

    @Test fun distinctReceiptHeaderIsShownOnceAndServiceChargeUsesStoredPercent() {
        val record = sale.copy(
            shop = shop.copy(receiptHeader = "Fresh Thai kitchen · Sukhumvit"),
            serviceCharge = 28.0,
            serviceChargePercent = 10.0,
        )
        val html = ReceiptHtml.document(record, ReceiptPaper.EIGHTY_MM)

        assertTrue(html.contains("<p>Fresh Thai kitchen · Sukhumvit</p>"))
        assertTrue(html.contains("<span>Service charge (10.00%)</span><strong>฿28.00</strong>"))
    }

    @Test fun a4LayoutUsesTheOnlineInvoiceStructure() {
        val html = ReceiptHtml.document(sale, ReceiptPaper.A4)

        assertTrue(html.contains("class=\"receipt receipt-a4\""))
        assertTrue(html.contains("<span class=\"a4-document-type\">Invoice / Receipt</span>"))
        assertTrue(html.contains("<strong class=\"a4-number\">POWERPOS-270101-0001</strong>"))
        assertTrue(html.contains("<dt>Date</dt><dd>Jan 1, 2027 · 10:00</dd>"))
        assertTrue(html.contains("<dt>Served by</dt><dd>Alex Morgan</dd>"))
        assertTrue(html.contains("<dt>Payment</dt><dd>Cash</dd>"))
        assertTrue(html.contains("<dt>Price level</dt><dd>Walk-in</dd>"))
        assertTrue(html.contains("<thead><tr><th>Description</th><th>Qty</th><th>Unit price</th><th>Amount</th></tr></thead>"))
        assertTrue(html.contains("<strong>Pad Thai</strong>"))
        assertTrue(html.contains("<small>885100100001</small>"))
        assertTrue(html.contains("<div class=\"a4-item-option\">Extra peanuts +฿10.00</div>"))
        assertTrue(html.contains("<td>2 plate</td>"))
        assertTrue(html.contains("<td>฿99.00</td>"))
        assertTrue(html.contains("<td class=\"is-amount\">฿198.00</td>"))
        assertTrue(html.contains("<p><strong>Note</strong><br>Table 4</p>"))
        assertTrue(html.contains("<p class=\"a4-thanks\">Thank you</p>"))
        assertTrue(html.contains("<span>VAT (7.00%)</span><strong>฿19.60</strong>"))
        assertTrue(html.contains("<div class=\"a4-grand\"><span>Total</span><strong>฿299.60</strong></div>"))
        assertTrue(html.contains("<span>Paid</span><strong>฿300.00</strong>"))
        assertTrue(html.contains("<span>Change</span><strong>฿0.40</strong>"))
        assertTrue(html.contains("<span>Items: 3</span>"))
        assertTrue(html.contains("<span>Powered by PowerPOS</span>"))
    }

    @Test fun receiptPrintStylesUseHeavyBlackTextAtReadableSizes() {
        val html80 = ReceiptHtml.document(sale, ReceiptPaper.EIGHTY_MM)
        val htmlA4 = ReceiptHtml.document(sale, ReceiptPaper.A4)

        assertTrue(html80.contains("html, body { margin: 0; padding: 0; background: #fff; color: #000; }"))
        assertTrue(html80.contains("font-weight: 700; -webkit-print-color-adjust: exact; print-color-adjust: exact;"))
        assertTrue(html80.contains(".receipt-80mm { padding: 4mm 4mm 5mm; font-size: 11pt; line-height: 1.25; }"))
        assertTrue(htmlA4.contains(".receipt-a4 { padding: 12mm 13mm 14mm; font-size: 11pt; line-height: 1.25; }"))
        assertTrue(html80.contains(".receipt-item-option { margin-top: 0.3mm; padding-left: 3mm; font-size: 0.94em; overflow-wrap: anywhere; }"))
        assertTrue(html80.contains(".receipt-grand strong { font-size: 1.45em; font-weight: 800; text-align: right; white-space: nowrap; }"))
        assertTrue(html80.contains(".qr-caption { font-size: 1em; font-weight: 800; }"))
        assertTrue(html80.contains(".qr-account { font-size: 0.95em; overflow-wrap: anywhere; }"))
        assertTrue(htmlA4.contains("@media (max-width: 720px)"))
        assertTrue(htmlA4.contains(".a4-head { display: block; }"))
        assertTrue(htmlA4.contains(".a4-document { flex: none; min-width: 0; margin-top: 3mm; text-align: left; }"))
        assertFalse(html80.contains("font-weight: 600"))
        assertFalse(html80.contains("font-weight: 400"))
        assertFalse(html80.contains("color: #6"))
        assertFalse(html80.contains("color: #8"))
        assertFalse(html80.contains("color: #9"))
    }

    @Test fun htmlReceiptPriceTierUsesCustomerLabel() {
        val base = SaleRecord(
            receiptNo = "X-1",
            total = 10.0,
            paid = 10.0,
            lines = listOf(SaleLine(description = "Water", qty = 1.0, unitPrice = 10.0, lineTotal = 10.0)),
        )
        assertTrue(ReceiptHtml.document(base.copy(priceTier = 1), ReceiptPaper.EIGHTY_MM).contains("<span>Price level</span><strong>Walk-in</strong>"))
        assertTrue(ReceiptHtml.document(base.copy(priceTier = 2), ReceiptPaper.EIGHTY_MM).contains("<span>Price level</span><strong>Member</strong>"))
        assertTrue(ReceiptHtml.document(base.copy(priceTier = 3), ReceiptPaper.EIGHTY_MM).contains("<span>Price level</span><strong>VIP</strong>"))
    }

    @Test fun shopLogoIsEmbeddedInTheReceiptHeader() {
        val logo = "data:image/png;base64,AAAA"
        val html = ReceiptHtml.document(sale, ReceiptPaper.EIGHTY_MM, logo)
        assertTrue(html.contains("<img class=\"receipt-logo\" src=\"$logo\" alt=\"Shop logo\">"))
        assertTrue(html.contains(".receipt-80mm .receipt-logo { display: block; width: 80%; max-width: 80%; height: auto; max-height: 28mm;"))
        assertTrue(html.indexOf("<img class=\"receipt-logo\"") < html.indexOf("<h1>PowerPOS Demo Shop</h1>"))
        assertFalse(ReceiptHtml.document(sale, ReceiptPaper.EIGHTY_MM).contains("<img class=\"receipt-logo\""))

        val a4 = ReceiptHtml.document(sale, ReceiptPaper.A4, logo)
        assertTrue(a4.contains("<img class=\"a4-logo\" src=\"$logo\" alt=\"Shop logo\">"))
        assertTrue(a4.contains(".a4-logo { display: block; width: auto; max-width: 50mm; max-height: 19mm;"))
        assertTrue(a4.indexOf("<img class=\"a4-logo\"") < a4.indexOf("<h1>PowerPOS Demo Shop</h1>"))
    }

    @Test fun promptPayQrAppearsAfterThePaymentRowsWhenConfigured() {
        val qrShop = shop.copy(promptPayId = "0812345678", promptPayName = "PowerPOS Demo Shop")
        val html = ReceiptHtml.document(sale.copy(shop = qrShop), ReceiptPaper.EIGHTY_MM)
        assertTrue(html.contains("class=\"receipt-qr\""))
        assertTrue(html.contains("<svg class=\"receipt-qr-code\""))
        assertTrue(html.contains("<div class=\"qr-caption\">PromptPay</div>"))
        assertTrue(html.contains("<div class=\"qr-account\">PowerPOS Demo Shop</div>"))
        assertTrue(html.contains(".receipt-qr svg { display: block; width: 34mm; height: 34mm;"))
        assertTrue(html.indexOf("class=\"receipt-qr\"") > html.indexOf("class=\"receipt-payment\""))
        assertTrue(html.indexOf("class=\"receipt-qr\"") < html.indexOf("<footer class=\"receipt-footer\">"))

        val a4 = ReceiptHtml.document(sale.copy(shop = qrShop), ReceiptPaper.A4)
        assertTrue(a4.contains("class=\"receipt-qr\""))
        assertTrue(a4.contains(".receipt-a4 .receipt-qr svg { width: 42mm; height: 42mm; }"))
        assertTrue(a4.indexOf("class=\"receipt-qr\"") > a4.indexOf("class=\"a4-bottom\""))
        assertTrue(a4.indexOf("class=\"receipt-qr\"") < a4.indexOf("<footer class=\"a4-footer\">"))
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

    @Test fun optionalRowsFollowTheSaleTotalsAndOnlineDefaultsApply() {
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
        assertTrue(html.contains("<span>Paid</span><strong>฿10.00</strong>"))
        assertTrue(html.contains("<span>Change</span><strong>฿0.00</strong>"))
        assertTrue(html.contains("<strong>Thank you for shopping with us.</strong>"))
        assertTrue(html.contains("<p>Items: 1 · Powered by PowerPOS</p>"))
        assertFalse(html.contains("Discount"))
        assertFalse(html.contains("Service charge"))
        assertFalse(html.contains("VAT"))
        assertFalse(html.contains("Note"))
    }

    @Test fun datesWithoutTimeKeepTheOnlineFallbackAndMissingCashierUsesTeamMember() {
        val record = sale.copy(createdAt = "Jan 1, 2027", cashierName = "", note = "")
        val html = ReceiptHtml.document(record, ReceiptPaper.EIGHTY_MM)
        assertTrue(html.contains("<span>Date</span><strong>Jan 1, 2027</strong>"))
        assertTrue(html.contains("<span>Served by</span><strong>Team member</strong>"))
        assertFalse(html.contains("Note"))
    }

    @Test fun htmlShareFileNameIsSanitizedAndUsesTheReceiptNumber() {
        assertEquals("PowerPOS-POWERPOS-270101-0001.html", ReceiptHtml.fileName(sale))
        assertEquals("PowerPOS-A_B_C.html", ReceiptHtml.fileName(sale.copy(receiptNo = " A/B C.. ")))
        assertEquals("PowerPOS-receipt.html", ReceiptHtml.fileName(sale.copy(receiptNo = "   ")))
    }
}
