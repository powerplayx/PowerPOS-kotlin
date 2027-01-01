package com.powerpos.mobile.domain

enum class ReceiptPaper(val key: String, val label: String) {
    EIGHTY_MM("80mm", "80 mm thermal"),
    A4("a4", "A4 sheet");

    companion object {
        fun fromKey(key: String?): ReceiptPaper = entries.firstOrNull { it.key == key } ?: EIGHTY_MM
    }
}

/** Plain-text receipt used for preview, sharing and copying; the printout is [ReceiptHtml]. */
object ReceiptFormatter {
    fun text(record: SaleRecord): String {
        val shop = record.shop ?: Shop()
        val symbol = shop.currencySymbol.ifBlank { "฿" }
        val sb = StringBuilder()
        val header = shop.receiptHeader.ifBlank { shop.name }
        if (header.isNotBlank()) sb.appendLine(header)
        if (shop.address.isNotBlank()) sb.appendLine(shop.address)
        if (shop.phone.isNotBlank()) sb.appendLine("Tel: ${shop.phone}")
        sb.appendLine("=".repeat(42))
        sb.appendLine("Receipt: ${record.receiptNo}")
        sb.appendLine("Date:    ${record.createdAt}")
        sb.appendLine("Cashier: ${record.cashierName.ifBlank { "Staff" }}")
        sb.appendLine("Price:   ${PriceTier.label(record.priceTier)}")
        sb.appendLine("-".repeat(42))
        for (line in record.lines) {
            sb.appendLine(line.description)
            line.options.forEach { option -> sb.appendLine("  + ${option.label(symbol)}") }
            sb.appendLine(
                "  ${Money.quantity(line.qty)} x ${Money.money(line.unitPrice, symbol)}" +
                    "   ${Money.money(line.lineTotal, symbol)}",
            )
        }
        sb.appendLine("-".repeat(42))
        sb.appendLine(row("Subtotal", Money.money(record.subtotal, symbol)))
        if (record.discount > 0) sb.appendLine(row("Discount", "-${Money.money(record.discount, symbol)}"))
        if (record.serviceCharge > 0) sb.appendLine(row("Service charge", Money.money(record.serviceCharge, symbol)))
        if (record.vatAmount > 0) sb.appendLine(row("VAT", Money.money(record.vatAmount, symbol)))
        sb.appendLine(row("TOTAL", Money.money(record.total, symbol)))
        sb.appendLine(row("Paid (${Money.paymentLabel(record.paymentMethod)})", Money.money(record.paid, symbol)))
        if (record.change > 0) sb.appendLine(row("Change", Money.money(record.change, symbol)))
        if (record.note.isNotBlank()) sb.appendLine("Note: ${record.note}")
        sb.appendLine("=".repeat(42))
        if (shop.receiptFooter.isNotBlank()) sb.appendLine(shop.receiptFooter)
        return sb.toString().trimEnd()
    }

    private fun row(label: String, value: String, width: Int = 42): String {
        val gap = (width - label.length - value.length).coerceAtLeast(1)
        return label + " ".repeat(gap) + value
    }
}
