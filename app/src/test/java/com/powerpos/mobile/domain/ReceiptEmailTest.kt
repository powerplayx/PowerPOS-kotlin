package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptEmailTest {
    private fun record(
        receiptNo: String = "POWERPOS-270101-0001",
        total: Double = 159.0,
        shop: Shop = Shop(name = "PowerPOS Demo Shop", currencySymbol = "฿"),
    ) = SaleRecord(receiptNo = receiptNo, total = total, shop = shop)

    @Test
    fun buildsSubjectBodyAndAttachmentNameForAnEmailedReceipt() {
        val message = ReceiptEmail.message(record())
        assertEquals("Receipt POWERPOS-270101-0001 · PowerPOS Demo Shop", message.subject)
        assertEquals(
            "Receipt POWERPOS-270101-0001 is attached as a PDF.\n" +
                "PowerPOS Demo Shop\n" +
                "Total: ฿159.00",
            message.body,
        )
        assertEquals("PowerPOS-POWERPOS-270101-0001.pdf", ReceiptEmail.fileName(record()))
    }

    @Test
    fun subjectAndBodyWorkWithoutAShopNameOrLogo() {
        val message = ReceiptEmail.message(record(shop = Shop(name = "  ", currencySymbol = "")))
        assertEquals("Receipt POWERPOS-270101-0001", message.subject)
        assertEquals(
            "Receipt POWERPOS-270101-0001 is attached as a PDF.\nTotal: ฿159.00",
            message.body,
        )
    }

    @Test
    fun attachmentNameIsSanitizedAndHasAFallback() {
        assertEquals(
            "PowerPOS-POWERPOS_270101_0001.pdf",
            ReceiptEmail.fileName(record(receiptNo = " POWERPOS/270101 0001:# ")),
        )
        assertEquals("PowerPOS-receipt.pdf", ReceiptEmail.fileName(record(receiptNo = "  ")))
        assertEquals("PowerPOS-receipt.pdf", ReceiptEmail.fileName(record(receiptNo = "../..")))
    }

    @Test
    fun defaultRecipientsAreTheTwoPowerplayAddressesAndParseCleanly() {
        val parsed = EmailRecipients.parse(ReceiptEmail.DEFAULT_RECIPIENTS)
        assertEquals(
            listOf("powerplayx@gmail.com", "powerplayx@outlook.com"),
            parsed.addresses,
        )
        assertTrue(parsed.invalid.isEmpty())
    }
}
