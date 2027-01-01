package com.powerpos.mobile.domain

/**
 * Self-contained HTML5 pre-sale bill for the open cart. It is a customer copy
 * printed before payment and is never stored as a sale. The self-order QR is
 * embedded only when Shop settings enable self order and the stored URL is a
 * valid, non-loopback http/https link. No scripts or external resources are used.
 */
object PreSaleBillHtml {
    fun document(bill: PreSaleBill, logoDataUri: String? = null): String {
        val shop = bill.shop
        val symbol = shop.currencySymbol.ifBlank { "฿" }
        val logo = logoDataUri?.takeIf { it.isNotBlank() }
        val qrContent = SelfOrderLink.qrContent(shop)
        val qrSvg = qrContent?.let { url ->
            runCatching { QrSvg.forContent(url, ariaLabel = "Self-order QR code") }.getOrNull()
        }
        val itemCount = Totals.itemCount(bill.lines)

        return buildString {
            appendLine("<!DOCTYPE html>")
            appendLine("<html lang=\"en\">")
            appendLine("<head>")
            appendLine("  <meta charset=\"utf-8\">")
            appendLine("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
            appendLine("  <meta name=\"color-scheme\" content=\"light\">")
            appendLine("  <title>PowerPOS pre-sale bill</title>")
            appendLine("  <style>")
            appendLine("    @page { margin: 0; }")
            appendLine("    :root { color-scheme: light only; }")
            appendLine("    * { box-sizing: border-box; }")
            appendLine("    html, body { margin: 0; padding: 0; background: #fff; color: #000; }")
            appendLine("    body { font-family: \"Roboto Mono\", \"Noto Sans Mono\", \"Droid Sans Mono\", \"Courier New\", monospace; -webkit-print-color-adjust: exact; print-color-adjust: exact; }")
            appendLine("    .bill { width: 100%; margin: 0 auto; padding: 4mm 5mm 6mm; font-size: 10.2pt; line-height: 1.45; }")
            appendLine("    .center { text-align: center; }")
            appendLine("    .shop-line, .item-name, .option { overflow-wrap: anywhere; word-break: break-word; }")
            appendLine("    .bill-logo { display: block; margin: 0 auto 2.4mm; height: auto; object-fit: contain; max-width: 46mm; max-height: 16mm; }")
            appendLine("    h1 { margin: 0 0 1mm; font-size: 1.35em; line-height: 1.25; font-weight: 700; }")
            appendLine("    .shop-line { margin-top: 0.6mm; font-size: 0.95em; }")
            appendLine("    .title { margin: 1.5mm 0 0; }")
            appendLine("    .title h2 { margin: 0; font-size: 1.15em; line-height: 1.3; letter-spacing: 0.06em; }")
            appendLine("    .subtitle { margin-top: 0.6mm; font-size: 0.92em; }")
            appendLine("    .rule { border-top: 1px dashed #000; margin: 2mm 0; }")
            appendLine("    .rule-strong { border-top: 1.2px solid #000; }")
            appendLine("    table { width: 100%; border-collapse: collapse; }")
            appendLine("    td { padding: 0; vertical-align: top; }")
            appendLine("    .meta td { padding: 0.35mm 0; }")
            appendLine("    .meta .label { width: 1%; white-space: nowrap; padding-right: 2mm; font-weight: 600; }")
            appendLine("    .meta .value { text-align: right; font-weight: 600; }")
            appendLine("    .items .item-name { font-weight: 600; padding-top: 1.4mm; }")
            appendLine("    .items tbody:first-child .item-name { padding-top: 0; }")
            appendLine("    .items .option { padding-left: 3mm; padding-top: 0.3mm; font-size: 0.92em; }")
            appendLine("    .items .qty { padding-left: 3mm; padding-top: 0.3mm; padding-bottom: 1mm; white-space: nowrap; }")
            appendLine("    .items .amount { width: 1%; padding-top: 0.3mm; padding-bottom: 1mm; text-align: right; white-space: nowrap; }")
            appendLine("    .totals td { padding: 0.4mm 0; }")
            appendLine("    .totals .amount { width: 1%; text-align: right; white-space: nowrap; }")
            appendLine("    .totals .grand td { font-size: 1.12em; font-weight: 700; }")
            appendLine("    .counter { margin-top: 2mm; }")
            appendLine("    .counter strong { font-size: 1.04em; }")
            appendLine("    .counter span { font-size: 0.94em; }")
            appendLine("    .bill-qr { margin: 3mm auto 1mm; text-align: center; page-break-inside: avoid; }")
            appendLine("    .bill-qr svg { display: block; width: 38mm; height: 38mm; margin: 0 auto 1.2mm; }")
            appendLine("    .bill-qr .kicker { font-size: 0.86em; font-weight: 700; letter-spacing: 0.08em; }")
            appendLine("    .bill-qr .caption { font-size: 1.02em; font-weight: 700; }")
            appendLine("    .bill-qr .hint { font-size: 0.88em; }")
            appendLine("  </style>")
            appendLine("</head>")
            appendLine("<body>")
            appendLine("  <article class=\"bill\">")
            if (logo != null || shop.name.isNotBlank() || shop.address.isNotBlank() || shop.phone.isNotBlank()) {
                appendLine("    <header class=\"center\">")
                if (logo != null) {
                    appendLine("      <img class=\"bill-logo\" src=\"${escape(logo)}\" alt=\"Shop logo\">")
                }
                if (shop.name.isNotBlank()) {
                    appendLine("      <h1 class=\"shop-line\">${multiline(shop.name)}</h1>")
                }
                if (shop.address.isNotBlank()) {
                    appendLine("      <div class=\"shop-line\">${multiline(shop.address)}</div>")
                }
                if (shop.phone.isNotBlank()) {
                    appendLine("      <div class=\"shop-line\">Tel: ${multiline(shop.phone)}</div>")
                }
                appendLine("    </header>")
            }
            appendLine("    <div class=\"title center\">")
            appendLine("      <h2>PRE-SALE BILL</h2>")
            appendLine("      <div class=\"subtitle\">Customer copy · not a receipt</div>")
            appendLine("    </div>")
            appendLine("    <div class=\"rule\"></div>")
            appendLine("    <table class=\"meta\">")
            appendLine("      <tbody>")
            appendLine("        <tr><td class=\"label\">Date:</td><td class=\"value\">${multiline(bill.createdAt)}</td></tr>")
            appendLine("        <tr><td class=\"label\">Served by:</td><td class=\"value\">${multiline(bill.cashierName.ifBlank { "Staff" })}</td></tr>")
            appendLine("        <tr><td class=\"label\">Price:</td><td class=\"value\">${PriceTier.label(bill.priceTier)}</td></tr>")
            appendLine("        <tr><td class=\"label\">Items:</td><td class=\"value\">${Money.quantity(itemCount)}</td></tr>")
            appendLine("      </tbody>")
            appendLine("    </table>")
            appendLine("    <div class=\"rule\"></div>")
            appendLine("    <table class=\"items\">")
            for (line in bill.lines) {
                appendLine("      <tbody class=\"item\">")
                appendLine("        <tr><td colspan=\"2\" class=\"item-name\">${multiline(line.product.description)}</td></tr>")
                line.options.forEach { option ->
                    appendLine("        <tr><td colspan=\"2\" class=\"option\">+ ${multiline(option.label(symbol))}</td></tr>")
                }
                appendLine("        <tr><td class=\"qty\">${Money.quantity(line.qty)} x ${Money.money(line.unitPrice(bill.priceTier), symbol)}</td><td class=\"amount\">${Money.money(line.lineTotal(bill.priceTier), symbol)}</td></tr>")
                appendLine("      </tbody>")
            }
            appendLine("    </table>")
            appendLine("    <div class=\"rule\"></div>")
            appendLine("    <table class=\"totals\">")
            appendLine("      <tbody>")
            appendLine("        <tr><td>Subtotal</td><td class=\"amount\">${Money.money(bill.totals.subtotal, symbol)}</td></tr>")
            if (bill.totals.discount > 0) {
                appendLine("        <tr><td>Discount</td><td class=\"amount\">-${Money.money(bill.totals.discount, symbol)}</td></tr>")
            }
            if (bill.totals.serviceCharge > 0) {
                appendLine("        <tr><td>Service charge</td><td class=\"amount\">${Money.money(bill.totals.serviceCharge, symbol)}</td></tr>")
            }
            if (bill.totals.vatAmount > 0) {
                appendLine("        <tr><td>VAT</td><td class=\"amount\">${Money.money(bill.totals.vatAmount, symbol)}</td></tr>")
            }
            appendLine("        <tr class=\"grand\"><td>TOTAL</td><td class=\"amount\">${Money.money(bill.totals.total, symbol)}</td></tr>")
            appendLine("      </tbody>")
            appendLine("    </table>")
            appendLine("    <div class=\"rule\"></div>")
            appendLine("    <div class=\"counter center\">")
            appendLine("      <strong>Please pay at the counter.</strong><br>")
            appendLine("      <span>Keep this bill for your order.</span>")
            appendLine("    </div>")
            if (qrSvg != null) {
                appendLine("    <div class=\"rule\"></div>")
                appendLine("    <div class=\"bill-qr\">")
                appendLine("      <div class=\"kicker\">SELF-ORDER</div>")
                appendLine("      $qrSvg")
                appendLine("      <div class=\"caption\">Scan to order</div>")
                appendLine("      <div class=\"hint\">Scan with your phone camera to open the menu and send your order.</div>")
                appendLine("    </div>")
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
