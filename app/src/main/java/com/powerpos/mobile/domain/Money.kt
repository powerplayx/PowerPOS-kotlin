package com.powerpos.mobile.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** Money and quantity helpers. Prices are rounded half-up at each boundary. */
object Money {
    fun round2(value: Double): Double =
        BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun round3(value: Double): Double =
        BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP).toDouble()

    fun money(value: Double, symbol: String?): String {
        val prefix = if (symbol.isNullOrEmpty()) "฿" else symbol
        return prefix + String.format(Locale.US, "%,.2f", value)
    }

    fun plainMoney(value: Double): String = String.format(Locale.US, "%,.2f", value)

    fun inputMoney(value: Double): String = String.format(Locale.US, "%.2f", value)

    fun quantity(value: Double): String {
        if (kotlin.math.abs(value - kotlin.math.round(value)) < 0.0005) {
            return String.format(Locale.US, "%,.0f", value)
        }
        var text = String.format(Locale.US, "%,.3f", value)
        while (text.endsWith("0")) text = text.dropLast(1)
        if (text.endsWith(".")) text = text.dropLast(1)
        return text
    }

    fun quantityWithUnit(value: Double, unit: String?): String {
        val text = quantity(value)
        return if (unit.isNullOrBlank()) text else "$text ${unit.trim()}"
    }

    /** Parses a non-negative money field. An empty field means zero. */
    fun parseMoney(text: String?): Double? {
        if (text == null) return null
        val clean = text.trim().replace(",", "").replace("฿", "").replace(" ", "")
        if (clean.isEmpty()) return 0.0
        val value = clean.toDoubleOrNull() ?: return null
        if (value.isNaN() || value.isInfinite() || value < 0) return null
        return round2(value)
    }

    fun paymentLabel(method: String?): String = when (method?.lowercase()) {
        "card" -> "Card"
        "qr" -> "QR / transfer"
        "transfer" -> "Bank transfer"
        "other" -> "Other"
        else -> "Cash"
    }
}

object Totals {
    fun compute(
        subtotal: Double,
        discount: Double,
        servicePercent: Double,
        vatPercent: Double,
    ): OrderTotals {
        val cleanSubtotal = Money.round2(kotlin.math.max(0.0, subtotal))
        val cleanDiscount = Money.round2(kotlin.math.min(kotlin.math.max(0.0, discount), cleanSubtotal))
        val net = Money.round2(cleanSubtotal - cleanDiscount)
        val service = Money.round2(net * kotlin.math.max(0.0, servicePercent) / 100.0)
        val vat = Money.round2((net + service) * kotlin.math.max(0.0, vatPercent) / 100.0)
        val total = Money.round2(net + service + vat)
        return OrderTotals(cleanSubtotal, cleanDiscount, service, vat, total)
    }

    fun subtotal(lines: List<CartLine>, tier: Int): Double =
        Money.round2(lines.filterNot { it.voided }.sumOf { it.lineTotal(tier) }).coerceAtLeast(0.0)

    fun itemCount(lines: List<CartLine>): Double = Money.round3(lines.filterNot { it.voided }.sumOf { it.qty })
}
