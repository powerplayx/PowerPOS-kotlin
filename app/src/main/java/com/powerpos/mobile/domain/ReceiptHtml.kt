package com.powerpos.mobile.domain

import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Self-contained HTML5 document used for the printed receipt. It follows the
 * PowerPOS-online receipt page: a compact 80 mm receipt and an A4
 * Invoice / Receipt layout. The receipt is rendered by the Android print
 * framework and contains no external resources or scripts.
 */
object ReceiptHtml {
    private const val DEFAULT_FOOTER = "Thank you for shopping with us."

    private val CSS = """
        @page { margin: 0; }
        :root { color-scheme: light only; }
        * { box-sizing: border-box; }
        html, body { margin: 0; padding: 0; background: #fff; color: #000; }
        body { font-family: "Inter", "Roboto", "Noto Sans Thai", "Noto Sans", "Droid Sans", sans-serif; font-weight: 700; -webkit-print-color-adjust: exact; print-color-adjust: exact; }
        .receipt { width: 100%; margin: 0 auto; color: #000; }
        .receipt-80mm { padding: 4mm 4mm 5mm; font-size: 11pt; line-height: 1.25; }
        .receipt-a4 { padding: 12mm 13mm 14mm; font-size: 11pt; line-height: 1.25; }
        .receipt-brand { text-align: center; margin-bottom: 4mm; }
        .receipt-80mm .receipt-logo { display: block; width: 80%; max-width: 80%; height: auto; max-height: 28mm; margin: 0 auto 2.5mm; object-fit: contain; }
        .receipt-brand h1 { margin: 0; font-size: 1.45em; line-height: 1.2; font-weight: 800; overflow-wrap: anywhere; }
        .receipt-brand p { margin: 0.7mm 0 0; line-height: 1.35; overflow-wrap: anywhere; }
        .receipt-meta { margin: 3mm 0; padding: 2mm 0; border-top: 1.2px solid #000; border-bottom: 1.2px solid #000; }
        .receipt-meta-row { display: flex; justify-content: space-between; gap: 3mm; padding: 0.35mm 0; }
        .receipt-meta-row span { white-space: nowrap; }
        .receipt-meta-row strong { text-align: right; overflow-wrap: anywhere; }
        .receipt-items { display: flex; flex-direction: column; gap: 2.2mm; }
        .receipt-item { display: flex; justify-content: space-between; align-items: flex-start; gap: 3mm; }
        .receipt-item-main { flex: 1; min-width: 0; }
        .receipt-item-name { font-weight: 800; overflow-wrap: anywhere; }
        .receipt-item-qty { margin-top: 0.4mm; font-size: 0.96em; overflow-wrap: anywhere; }
        .receipt-item-option { margin-top: 0.3mm; padding-left: 3mm; font-size: 0.94em; overflow-wrap: anywhere; }
        .receipt-item-total { font-weight: 800; text-align: right; white-space: nowrap; }
        .receipt-totals { display: grid; gap: 0.9mm; margin-top: 3mm; padding-top: 2mm; border-top: 1.2px solid #000; }
        .receipt-total-row { display: flex; justify-content: space-between; gap: 3mm; }
        .receipt-total-row strong { text-align: right; white-space: nowrap; }
        .receipt-grand { display: flex; justify-content: space-between; align-items: baseline; gap: 3mm; margin-top: 1mm; padding-top: 1.5mm; border-top: 1.6px solid #000; }
        .receipt-grand span { font-size: 1.1em; font-weight: 800; }
        .receipt-grand strong { font-size: 1.45em; font-weight: 800; text-align: right; white-space: nowrap; }
        .receipt-payment { display: grid; gap: 0.9mm; margin-top: 2mm; padding-top: 1.5mm; border-top: 1.2px solid #000; }
        .receipt-payment div { display: flex; justify-content: space-between; align-items: flex-start; gap: 3mm; }
        .receipt-payment strong { text-align: right; overflow-wrap: anywhere; }
        .receipt-footer { margin-top: 3.5mm; padding-top: 2mm; border-top: 1.2px solid #000; text-align: center; }
        .receipt-footer strong { display: block; font-weight: 800; overflow-wrap: anywhere; }
        .receipt-footer p { margin: 0.8mm 0 0; overflow-wrap: anywhere; }
        .receipt-qr { margin: 3mm auto 1mm; text-align: center; page-break-inside: avoid; }
        .receipt-qr svg { display: block; width: 34mm; height: 34mm; margin: 0 auto 1mm; }
        .receipt-a4 .receipt-qr svg { width: 42mm; height: 42mm; }
        .qr-caption { font-size: 1em; font-weight: 800; }
        .qr-account { font-size: 0.95em; overflow-wrap: anywhere; }
        .a4-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 7mm; }
        .a4-shop { flex: 1; min-width: 0; }
        .a4-logo { display: block; width: auto; max-width: 50mm; max-height: 19mm; height: auto; margin-bottom: 3mm; object-fit: contain; }
        .a4-shop h1 { margin: 0; font-size: 1.7em; line-height: 1.15; font-weight: 800; overflow-wrap: anywhere; }
        .a4-shop p { margin: 0.7mm 0 0; font-size: 0.94em; line-height: 1.4; overflow-wrap: anywhere; }
        .a4-document { flex: 0 0 62mm; text-align: right; }
        .a4-document-type { display: block; font-size: 0.85em; font-weight: 800; letter-spacing: 0.08em; text-transform: uppercase; }
        .a4-number { display: block; margin-top: 1mm; font-size: 1.2em; font-weight: 800; overflow-wrap: anywhere; }
        .a4-document dl { display: grid; gap: 0.7mm; margin: 3mm 0 0; padding-top: 2.5mm; border-top: 1px solid #000; }
        .a4-document dl > div { display: flex; justify-content: flex-end; gap: 2.5mm; font-size: 0.88em; }
        .a4-document dt { white-space: nowrap; }
        .a4-document dd { margin: 0; text-align: right; font-weight: 800; overflow-wrap: anywhere; }
        .a4-divider { height: 1.5px; margin: 4mm 0 3mm; background: #000; }
        .a4-items { width: 100%; border-collapse: collapse; font-size: 0.93em; }
        .a4-items th { padding: 1.6mm 1.2mm; border-bottom: 1.2px solid #000; font-size: 0.78em; font-weight: 800; letter-spacing: 0.05em; text-align: left; text-transform: uppercase; }
        .a4-items th:nth-child(2), .a4-items th:nth-child(3), .a4-items th:nth-child(4), .a4-items td:nth-child(2), .a4-items td:nth-child(3), .a4-items td:nth-child(4) { text-align: right; }
        .a4-items td { padding: 1.8mm 1.2mm; border-bottom: 1px solid #000; vertical-align: top; }
        .a4-items td strong { display: block; font-size: 1.03em; font-weight: 800; overflow-wrap: anywhere; }
        .a4-items td small { display: block; margin-top: 0.4mm; font-size: 0.78em; overflow-wrap: anywhere; }
        .a4-items .is-amount { white-space: nowrap; font-weight: 800; }
        .a4-item-option { margin-top: 0.4mm; font-size: 0.88em; overflow-wrap: anywhere; }
        .a4-bottom { display: flex; justify-content: space-between; align-items: flex-start; gap: 7mm; margin-top: 4mm; }
        .a4-notes { flex: 1; min-width: 0; font-size: 0.9em; line-height: 1.5; }
        .a4-notes p { margin: 0 0 2mm; overflow-wrap: anywhere; }
        .a4-thanks { font-weight: 800; }
        .a4-totals { flex: 0 0 62mm; font-size: 0.95em; }
        .a4-totals > div { display: flex; justify-content: space-between; gap: 3mm; padding: 0.7mm 0; }
        .a4-totals strong { text-align: right; white-space: nowrap; }
        .a4-grand { margin: 1mm 0; padding: 1.6mm 0; border-top: 1.5px solid #000; border-bottom: 1px solid #000; font-size: 1.1em; font-weight: 800; }
        .a4-grand strong { font-size: 1.55em; }
        .a4-footer { display: flex; justify-content: space-between; gap: 3mm; margin-top: 5mm; padding-top: 2mm; border-top: 1px solid #000; font-size: 0.82em; }
        @media (max-width: 720px) {
            .receipt-a4 { padding: 5mm 4mm 6mm; font-size: 9.5pt; }
            .a4-head { display: block; }
            .a4-document { flex: none; min-width: 0; margin-top: 3mm; text-align: left; }
            .a4-document dl { margin-top: 2mm; }
            .a4-document dl > div { justify-content: flex-start; }
            .a4-document dt { min-width: 20mm; }
            .a4-divider { margin: 3mm 0; }
            .a4-items { font-size: 0.86em; }
            .a4-items th { padding: 1mm 0.5mm; font-size: 0.72em; letter-spacing: 0; white-space: normal; }
            .a4-items td { padding: 1.2mm 0.5mm; }
            .a4-bottom { display: block; }
            .a4-notes { font-size: 0.9em; }
            .a4-totals { flex: none; margin-top: 3mm; }
            .a4-footer { flex-direction: column; gap: 1mm; }
        }
    """.trimIndent()

    /** Sanitized attachment name for a shared HTML receipt. */
    fun fileName(record: SaleRecord): String {
        val safe = record.receiptNo.trim()
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_', '.')
        return "PowerPOS-${safe.ifBlank { "receipt" }}.html"
    }

    fun document(record: SaleRecord, paper: ReceiptPaper, logoDataUri: String? = null): String {
        val shop = record.shop ?: Shop()
        val logo = logoDataUri?.takeIf { it.isNotBlank() }
        val title = "PowerPOS receipt ${record.receiptNo}".trim()

        return buildString {
            appendLine("<!DOCTYPE html>")
            appendLine("<html lang=\"en\">")
            appendLine("<head>")
            appendLine("  <meta charset=\"utf-8\">")
            appendLine("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
            appendLine("  <meta name=\"color-scheme\" content=\"light\">")
            appendLine("  <title>${escape(title)}</title>")
            appendLine("  <style>")
            appendLine(CSS)
            appendLine("  </style>")
            appendLine("</head>")
            appendLine("<body>")
            if (paper == ReceiptPaper.A4) {
                appendA4Invoice(record, shop, logo)
            } else {
                appendThermalReceipt(record, shop, logo)
            }
            appendLine("</body>")
            appendLine("</html>")
        }.trimEnd()
    }

    private fun StringBuilder.appendThermalReceipt(record: SaleRecord, shop: Shop, logo: String?) {
        appendLine("  <article class=\"receipt receipt-80mm\">")
        appendLine("    <header class=\"receipt-brand\">")
        if (logo != null) {
            appendLine("      <img class=\"receipt-logo\" src=\"${escape(logo)}\" alt=\"Shop logo\">")
        }
        if (shop.name.isNotBlank()) {
            appendLine("      <h1>${multiline(shop.name)}</h1>")
        }
        appendShopHeaderLines(shop)
        appendLine("    </header>")
        appendMeta(record)
        appendItems(record, shop)
        appendTotals(record, shop)
        appendPayment(record)
        appendPromptPayQr(record, shop)
        appendLine("    <footer class=\"receipt-footer\">")
        appendLine("      <strong>${multiline(receiptFooter(shop))}</strong>")
        appendLine("      <p>Items: ${escape(Money.quantity(record.lines.sumOf { it.qty }))} · Powered by PowerPOS</p>")
        appendLine("    </footer>")
        appendLine("  </article>")
    }

    private fun StringBuilder.appendA4Invoice(record: SaleRecord, shop: Shop, logo: String?) {
        val symbol = shop.currencySymbol.ifBlank { "฿" }
        appendLine("  <article class=\"receipt receipt-a4\">")
        appendLine("    <header class=\"a4-head\">")
        appendLine("      <div class=\"a4-shop\">")
        if (logo != null) {
            appendLine("        <img class=\"a4-logo\" src=\"${escape(logo)}\" alt=\"Shop logo\">")
        }
        if (shop.name.isNotBlank()) {
            appendLine("        <h1>${multiline(shop.name)}</h1>")
        }
        appendShopHeaderLines(shop)
        appendLine("      </div>")
        appendLine("      <div class=\"a4-document\">")
        appendLine("        <span class=\"a4-document-type\">Invoice / Receipt</span>")
        appendLine("        <strong class=\"a4-number\">${multiline(record.receiptNo)}</strong>")
        appendLine("        <dl>")
        appendA4DocumentRow("Date", receiptDate(record.createdAt))
        appendA4DocumentRow("Served by", record.cashierName.ifBlank { "Team member" })
        appendA4DocumentRow("Payment", Money.paymentLabel(record.paymentMethod))
        appendA4DocumentRow("Price level", PriceTier.label(record.priceTier))
        appendLine("        </dl>")
        appendLine("      </div>")
        appendLine("    </header>")
        appendLine("    <div class=\"a4-divider\"></div>")
        appendLine("    <table class=\"a4-items\">")
        appendLine("      <thead><tr><th>Description</th><th>Qty</th><th>Unit price</th><th>Amount</th></tr></thead>")
        appendLine("      <tbody>")
        for (line in record.lines) {
            appendLine("        <tr>")
            appendLine("          <td><strong>${multiline(line.description)}</strong>")
            if (line.barcode.isNotBlank()) {
                appendLine("            <small>${escape(line.barcode)}</small>")
            }
            line.options.forEach { option ->
                appendLine("            <div class=\"a4-item-option\">${multiline(option.label(symbol))}</div>")
            }
            appendLine("          </td>")
            appendLine("          <td>${escape(Money.quantityWithUnit(line.qty, line.unit))}</td>")
            appendLine("          <td>${escape(Money.money(line.unitPrice, symbol))}</td>")
            appendLine("          <td class=\"is-amount\">${escape(Money.money(line.lineTotal, symbol))}</td>")
            appendLine("        </tr>")
        }
        appendLine("      </tbody>")
        appendLine("    </table>")
        appendLine("    <div class=\"a4-bottom\">")
        appendLine("      <div class=\"a4-notes\">")
        if (record.note.isNotBlank()) {
            appendLine("        <p><strong>Note</strong><br>${multiline(record.note)}</p>")
        }
        appendLine("        <p class=\"a4-thanks\">${multiline(receiptFooter(shop))}</p>")
        appendLine("      </div>")
        appendLine("      <div class=\"a4-totals\">")
        appendA4TotalRow("Subtotal", Money.money(record.subtotal, symbol))
        if (record.discount > 0) {
            appendA4TotalRow("Discount", "−${Money.money(record.discount, symbol)}")
        }
        if (record.serviceCharge > 0) {
            appendA4TotalRow("Service charge (${percent(record.serviceChargePercent)}%)", Money.money(record.serviceCharge, symbol))
        }
        if (record.vatAmount > 0) {
            appendA4TotalRow("VAT (${percent(record.vatPercent)}%)", Money.money(record.vatAmount, symbol))
        }
        appendLine("        <div class=\"a4-grand\"><span>Total</span><strong>${escape(Money.money(record.total, symbol))}</strong></div>")
        appendA4TotalRow("Paid", Money.money(record.paid, symbol))
        appendA4TotalRow("Change", Money.money(record.change, symbol))
        appendLine("      </div>")
        appendLine("    </div>")
        appendPromptPayQr(record, shop)
        appendLine("    <footer class=\"a4-footer\">")
        appendLine("      <span>Items: ${escape(Money.quantity(record.lines.sumOf { it.qty }))}</span>")
        appendLine("      <span>Powered by PowerPOS</span>")
        appendLine("    </footer>")
        appendLine("  </article>")
    }

    private fun StringBuilder.appendShopHeaderLines(shop: Shop) {
        val header = shop.receiptHeader.trim()
        if (header.isNotBlank() && header != shop.name.trim()) {
            appendLine("      <p>${multiline(header)}</p>")
        }
        if (shop.address.isNotBlank()) {
            appendLine("      <p>${multiline(shop.address)}</p>")
        }
        if (shop.phone.isNotBlank()) {
            appendLine("      <p>${multiline(shop.phone)}</p>")
        }
    }

    private fun StringBuilder.appendMeta(record: SaleRecord) {
        appendLine("    <section class=\"receipt-meta\">")
        appendMetaRow("Receipt", record.receiptNo)
        appendMetaRow("Date", receiptDate(record.createdAt))
        appendMetaRow("Served by", record.cashierName.ifBlank { "Team member" })
        appendMetaRow("Payment", Money.paymentLabel(record.paymentMethod))
        appendMetaRow("Price level", PriceTier.label(record.priceTier))
        appendLine("    </section>")
    }

    private fun StringBuilder.appendMetaRow(label: String, value: String) {
        appendLine("      <div class=\"receipt-meta-row\"><span>${escape(label)}</span><strong>${multiline(value)}</strong></div>")
    }

    private fun StringBuilder.appendA4DocumentRow(label: String, value: String) {
        appendLine("          <div><dt>${escape(label)}</dt><dd>${multiline(value)}</dd></div>")
    }

    private fun StringBuilder.appendItems(record: SaleRecord, shop: Shop) {
        val symbol = shop.currencySymbol.ifBlank { "฿" }
        appendLine("    <section class=\"receipt-items\">")
        for (line in record.lines) {
            appendLine("      <div class=\"receipt-item\">")
            appendLine("        <div class=\"receipt-item-main\">")
            appendLine("          <div class=\"receipt-item-name\">${multiline(line.description)}</div>")
            appendLine("          <div class=\"receipt-item-qty\">${escape(Money.quantityWithUnit(line.qty, line.unit))} × ${escape(Money.money(line.unitPrice, symbol))}</div>")
            line.options.forEach { option ->
                appendLine("          <div class=\"receipt-item-option\">${multiline(option.label(symbol))}</div>")
            }
            appendLine("        </div>")
            appendLine("        <div class=\"receipt-item-total\">${escape(Money.money(line.lineTotal, symbol))}</div>")
            appendLine("      </div>")
        }
        appendLine("    </section>")
    }

    private fun StringBuilder.appendTotals(record: SaleRecord, shop: Shop) {
        val symbol = shop.currencySymbol.ifBlank { "฿" }
        appendLine("    <section class=\"receipt-totals\">")
        appendTotalRow("Subtotal", Money.money(record.subtotal, symbol))
        if (record.discount > 0) {
            appendTotalRow("Discount", "−${Money.money(record.discount, symbol)}")
        }
        if (record.serviceCharge > 0) {
            appendTotalRow("Service charge (${percent(record.serviceChargePercent)}%)", Money.money(record.serviceCharge, symbol))
        }
        if (record.vatAmount > 0) {
            appendTotalRow("VAT (${percent(record.vatPercent)}%)", Money.money(record.vatAmount, symbol))
        }
        appendLine("      <div class=\"receipt-grand\"><span>Total</span><strong>${escape(Money.money(record.total, symbol))}</strong></div>")
        appendLine("    </section>")
    }

    private fun StringBuilder.appendTotalRow(label: String, amount: String) {
        appendLine("      <div class=\"receipt-total-row\"><span>${escape(label)}</span><strong>${escape(amount)}</strong></div>")
    }

    private fun StringBuilder.appendA4TotalRow(label: String, amount: String) {
        appendLine("        <div><span>${escape(label)}</span><strong>${escape(amount)}</strong></div>")
    }

    private fun StringBuilder.appendPayment(record: SaleRecord) {
        val symbol = (record.shop?.currencySymbol ?: "฿").ifBlank { "฿" }
        appendLine("    <section class=\"receipt-payment\">")
        appendLine("      <div><span>Paid</span><strong>${escape(Money.money(record.paid, symbol))}</strong></div>")
        appendLine("      <div><span>Change</span><strong>${escape(Money.money(record.change, symbol))}</strong></div>")
        if (record.note.isNotBlank()) {
            appendLine("      <div><span>Note</span><strong>${multiline(record.note)}</strong></div>")
        }
        appendLine("    </section>")
    }

    private fun StringBuilder.appendPromptPayQr(record: SaleRecord, shop: Shop) {
        val svg = PromptPay.buildPayload(shop.promptPayId, record.total)
            ?.let { payload -> runCatching { QrSvg.forContent(payload) }.getOrNull() }
            ?: return
        appendLine("    <div class=\"receipt-qr\">")
        appendLine("      $svg")
        appendLine("      <div class=\"qr-caption\">PromptPay</div>")
        if (shop.promptPayName.isNotBlank()) {
            appendLine("      <div class=\"qr-account\">${multiline(shop.promptPayName)}</div>")
        }
        appendLine("    </div>")
    }

    private fun receiptFooter(shop: Shop): String =
        shop.receiptFooter.trim().ifBlank { DEFAULT_FOOTER }

    private fun percent(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun receiptDate(value: String): String {
        val clean = value.trim()
        if (clean.isEmpty()) return ""
        for (pattern in listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd HH:mm")) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(clean)
            }.getOrNull()
            if (parsed != null) {
                return SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.US).format(parsed)
            }
        }
        return clean
    }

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

    private fun multiline(value: String): String = escape(value)
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace("\n", "<br>")
}
