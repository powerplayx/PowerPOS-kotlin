package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptFormatterTest {
    private val shop = Shop(
        name = "PowerPOS Demo Shop",
        address = "128 Sukhumvit Road",
        phone = "020000000",
        receiptHeader = "PowerPOS Demo Shop",
        receiptFooter = "Thank you",
        currencySymbol = "฿",
        vatPercent = 7.0,
    )

    @Test fun receiptIncludesAddOnSnapshotNamesPricesAndTotals() {
        val sale = SaleRecord(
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
        val text = ReceiptFormatter.text(sale)
        assertTrue(text.contains("Pad Thai"))
        assertTrue(text.contains("Price:   Walk-in"))
        assertTrue(text.contains("+ Extra peanuts +฿10.00"))
        assertTrue(text.contains("+ No egg"))
        assertTrue(text.contains("2 x ฿99.00"))
        assertTrue(text.contains("Discount"))
        assertTrue(text.contains("VAT"))
        assertTrue(text.contains("299.60"))
        assertTrue(text.contains("Change"))
        assertTrue(text.contains("Table 4"))
        assertTrue(text.contains("Thank you"))
        assertFalse(text.contains("null"))
        assertEquals(ReceiptPaper.EIGHTY_MM, ReceiptPaper.fromKey("missing"))
        assertEquals(ReceiptPaper.A4, ReceiptPaper.fromKey("a4"))
    }

    @Test fun receiptPriceTierUsesCustomerLabel() {
        val base = SaleRecord(
            receiptNo = "X-1",
            total = 10.0,
            paid = 10.0,
            lines = listOf(SaleLine(description = "Water", qty = 1.0, unitPrice = 10.0, lineTotal = 10.0)),
        )
        assertEquals(true, ReceiptFormatter.text(base.copy(priceTier = 1)).contains("Price:   Walk-in"))
        assertEquals(true, ReceiptFormatter.text(base.copy(priceTier = 2)).contains("Price:   Member"))
        assertEquals(true, ReceiptFormatter.text(base.copy(priceTier = 3)).contains("Price:   VIP"))
    }

    @Test fun receiptFallsBackToShopNameAndBahtSymbol() {
        val text = ReceiptFormatter.text(
            SaleRecord(
                receiptNo = "X-1",
                total = 10.0,
                paid = 10.0,
                lines = listOf(SaleLine(description = "Water", qty = 1.0, unitPrice = 10.0, lineTotal = 10.0)),
                shop = Shop(name = "Corner Cafe"),
            ),
        )
        assertTrue(text.startsWith("Corner Cafe"))
        assertTrue(text.contains("฿10.00"))
    }
}
