package com.powerpos.mobile.domain

data class ReceiptEmailMessage(
    val subject: String,
    val body: String,
)

/** Subject, short body and attachment filename for an emailed receipt PDF. */
object ReceiptEmail {
    /** Recipients start blank so the user enters who should receive this receipt. */
    const val DEFAULT_RECIPIENTS = ""

    fun message(record: SaleRecord): ReceiptEmailMessage {
        val shop = record.shop ?: Shop()
        val shopName = shop.name.trim()
        val reference = "Receipt ${record.receiptNo}".trim()
        val subject = if (shopName.isBlank()) reference else "$reference · $shopName"
        val symbol = shop.currencySymbol.ifBlank { "฿" }
        val body = buildString {
            appendLine("$reference is attached as a PDF.")
            if (shopName.isNotBlank()) appendLine(shopName)
            append("Total: ${Money.money(record.total, symbol)}")
        }
        return ReceiptEmailMessage(subject, body)
    }

    fun fileName(record: SaleRecord): String {
        val safe = record.receiptNo.trim()
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_', '.')
        return "PowerPOS-${safe.ifBlank { "receipt" }}.pdf"
    }
}
