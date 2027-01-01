package com.powerpos.mobile.domain

/**
 * Self-contained HTML5 document used for the printed receipt. It is rendered by
 * the Android print framework and contains no external resources or scripts.
 */
object ReceiptHtml {
    /** Sanitized attachment name for a shared HTML receipt. */
    fun fileName(record: SaleRecord): String {
        val safe = record.receiptNo.trim()
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_', '.')
        return "PowerPOS-${safe.ifBlank { "receipt" }}.html"
    }

    fun document(record: SaleRecord, paper: ReceiptPaper, logoDataUri: String? = null): String {
        val shop = record.shop ?: Shop()
        val symbol = shop.currencySymbol.ifBlank { "฿" }
        val header = shop.receiptHeader.ifBlank { shop.name }
        val logo = logoDataUri?.takeIf { it.isNotBlank() }
        val qrSvg = PromptPay.buildPayload(shop.promptPayId, record.total)
            ?.let { payload -> runCatching { QrSvg.forContent(payload) }.getOrNull() }
        val paperClass = if (paper == ReceiptPaper.A4) "receipt-a4" else "receipt-80mm"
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
            appendLine("    @page { margin: 0; }")
            appendLine("    :root { color-scheme: light only; }")
            appendLine("    * { box-sizing: border-box; }")
            appendLine("    html, body { margin: 0; padding: 0; background: #fff; color: #000; }")
            appendLine("    body { font-family: \"Roboto Mono\", \"Noto Sans Mono\", \"Droid Sans Mono\", \"Courier New\", monospace; font-weight: 700; -webkit-print-color-adjust: exact; print-color-adjust: exact; }")
            appendLine("    .receipt { width: 100%; margin: 0 auto; }")
            appendLine("    .receipt-80mm { padding: 4mm 4mm 5mm; font-size: 11pt; line-height: 1.5; }")
            appendLine("    .receipt-a4 { padding: 15mm 16mm 18mm; font-size: 11pt; line-height: 1.5; }")
            appendLine("    .center { text-align: center; }")
            appendLine("    .shop-line, .item-name, .option, .note { overflow-wrap: anywhere; word-break: break-word; }")
            appendLine("    .receipt-logo { display: block; margin: 0 auto 2.4mm; height: auto; object-fit: contain; }")
            appendLine("    .receipt-80mm .receipt-logo { max-width: 44mm; max-height: 15mm; }")
            appendLine("    .receipt-a4 .receipt-logo { max-width: 64mm; max-height: 22mm; }")
            appendLine("    .receipt-qr { margin: 3mm auto 1mm; text-align: center; page-break-inside: avoid; }")
            appendLine("    .receipt-qr svg { display: block; width: 34mm; height: 34mm; margin: 0 auto 1mm; }")
            appendLine("    .receipt-a4 .receipt-qr svg { width: 42mm; height: 42mm; }")
            appendLine("    .qr-caption { font-size: 1em; font-weight: 700; }")
            appendLine("    .qr-account { font-size: 0.95em; overflow-wrap: anywhere; }")
            appendLine("    h1 { margin: 0 0 1mm; font-size: 1.35em; line-height: 1.25; font-weight: 700; }")
            appendLine("    header .shop-line { margin-top: 0.6mm; font-size: 1em; }")
            appendLine("    .rule { border-top: 1px dashed #000; margin: 2mm 0; }")
            appendLine("    .rule-strong { border-top: 1.2px solid #000; }")
            appendLine("    table { width: 100%; border-collapse: collapse; }")
            appendLine("    td { padding: 0; vertical-align: top; }")
            appendLine("    .meta td { padding: 0.35mm 0; }")
            appendLine("    .meta .label { width: 1%; white-space: nowrap; padding-right: 2mm; font-weight: 700; }")
            appendLine("    .items .item-name { font-weight: 700; padding-top: 1.4mm; }")
            appendLine("    .items tbody:first-child .item-name { padding-top: 0; }")
            appendLine("    .items .option { padding-left: 3mm; padding-top: 0.3mm; font-size: 0.96em; }")
            appendLine("    .items .qty { padding-left: 3mm; padding-top: 0.3mm; padding-bottom: 1mm; white-space: nowrap; }")
            appendLine("    .items .amount { width: 1%; padding-top: 0.3mm; padding-bottom: 1mm; text-align: right; white-space: nowrap; }")
            appendLine("    .totals td { padding: 0.4mm 0; }")
            appendLine("    .totals .amount { width: 1%; text-align: right; white-space: nowrap; }")
            appendLine("    .totals .grand td { font-size: 1.1em; font-weight: 700; }")
            appendLine("    .note { margin-top: 2mm; }")
            appendLine("    footer { margin-top: 1mm; font-size: 1em; }")
            appendLine("  </style>")
            appendLine("</head>")
            appendLine("<body>")
            appendLine("  <article class=\"receipt $paperClass\">")
            if (logo != null || header.isNotBlank() || shop.address.isNotBlank() || shop.phone.isNotBlank()) {
                appendLine("    <header class=\"center\">")
                if (logo != null) {
                    appendLine("      <img class=\"receipt-logo\" src=\"${escape(logo)}\" alt=\"Shop logo\">")
                }
                if (header.isNotBlank()) {
                    appendLine("      <h1 class=\"shop-line\">${multiline(header)}</h1>")
                }
                if (shop.address.isNotBlank()) {
                    appendLine("      <div class=\"shop-line\">${multiline(shop.address)}</div>")
                }
                if (shop.phone.isNotBlank()) {
                    appendLine("      <div class=\"shop-line\">Tel: ${multiline(shop.phone)}</div>")
                }
                appendLine("    </header>")
                appendLine("    <div class=\"rule\"></div>")
            }
            appendLine("    <table class=\"meta\">")
            appendLine("      <tbody>")
            appendLine("        <tr><td class=\"label\">Receipt:</td><td><strong>${multiline(record.receiptNo)}</strong></td></tr>")
            appendLine("        <tr><td class=\"label\">Date:</td><td>${multiline(record.createdAt)}</td></tr>")
            appendLine("        <tr><td class=\"label\">Cashier:</td><td>${multiline(record.cashierName.ifBlank { "Staff" })}</td></tr>")
            appendLine("        <tr><td class=\"label\">Price:</td><td>${PriceTier.label(record.priceTier)}</td></tr>")
            appendLine("      </tbody>")
            appendLine("    </table>")
            appendLine("    <div class=\"rule\"></div>")
            appendLine("    <table class=\"items\">")
            for (line in record.lines) {
                appendLine("      <tbody class=\"item\">")
                appendLine("        <tr><td colspan=\"2\" class=\"item-name\">${multiline(line.description)}</td></tr>")
                line.options.forEach { option ->
                    appendLine("        <tr><td colspan=\"2\" class=\"option\">+ ${multiline(option.label(symbol))}</td></tr>")
                }
                appendLine("        <tr><td class=\"qty\">${Money.quantity(line.qty)} x ${Money.money(line.unitPrice, symbol)}</td><td class=\"amount\">${Money.money(line.lineTotal, symbol)}</td></tr>")
                appendLine("      </tbody>")
            }
            appendLine("    </table>")
            appendLine("    <div class=\"rule\"></div>")
            appendLine("    <table class=\"totals\">")
            appendLine("      <tbody>")
            appendLine("        <tr><td>Subtotal</td><td class=\"amount\">${Money.money(record.subtotal, symbol)}</td></tr>")
            if (record.discount > 0) {
                appendLine("        <tr><td>Discount</td><td class=\"amount\">-${Money.money(record.discount, symbol)}</td></tr>")
            }
            if (record.serviceCharge > 0) {
                appendLine("        <tr><td>Service charge</td><td class=\"amount\">${Money.money(record.serviceCharge, symbol)}</td></tr>")
            }
            if (record.vatAmount > 0) {
                appendLine("        <tr><td>VAT</td><td class=\"amount\">${Money.money(record.vatAmount, symbol)}</td></tr>")
            }
            appendLine("        <tr class=\"grand\"><td>TOTAL</td><td class=\"amount\">${Money.money(record.total, symbol)}</td></tr>")
            appendLine("        <tr><td>Paid (${Money.paymentLabel(record.paymentMethod)})</td><td class=\"amount\">${Money.money(record.paid, symbol)}</td></tr>")
            if (record.change > 0) {
                appendLine("        <tr><td>Change</td><td class=\"amount\">${Money.money(record.change, symbol)}</td></tr>")
            }
            appendLine("      </tbody>")
            appendLine("    </table>")
            if (qrSvg != null) {
                appendLine("    <div class=\"receipt-qr\">")
                appendLine("      $qrSvg")
                appendLine("      <div class=\"qr-caption\">PromptPay</div>")
                if (shop.promptPayName.isNotBlank()) {
                    appendLine("      <div class=\"qr-account\">${multiline(shop.promptPayName)}</div>")
                }
                appendLine("    </div>")
            }
            if (record.note.isNotBlank()) {
                appendLine("    <div class=\"note\"><strong>Note:</strong> ${multiline(record.note)}</div>")
            }
            appendLine("    <div class=\"rule rule-strong\"></div>")
            if (shop.receiptFooter.isNotBlank()) {
                appendLine("    <footer class=\"center shop-line\">${multiline(shop.receiptFooter)}</footer>")
            }
            appendLine("  </article>")
            appendLine("</body>")
            appendLine("</html>")
        }.trimEnd()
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
