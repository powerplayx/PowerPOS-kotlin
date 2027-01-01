package com.powerpos.mobile.domain

/**
 * Rules for product barcode/QR values shared by the register, camera scanner
 * and product editor. Scanned QR payloads use the same product-code lookup as
 * a typed or encoded barcode.
 */
object ProductCode {
    const val MAX_LENGTH = 64

    fun normalize(value: String): String = value.trim()

    /** Whether [value] can be stored on a product (a blank value is handled by the editor). */
    fun isValid(value: String): Boolean {
        val code = normalize(value)
        return code.length in 1..MAX_LENGTH &&
            code.firstOrNull()?.isLetterOrDigit() == true &&
            code.all { it.isLetterOrDigit() || it == '.' || it == '-' }
    }

    /** Finds the active product whose barcode matches a typed or scanned value. */
    fun find(products: List<Product>, raw: String): Product? {
        val code = normalize(raw)
        if (code.isEmpty()) return null
        return products.firstOrNull { it.barcode.equals(code, ignoreCase = true) }
    }

    /** Keeps a scanner result readable inside a snackbar. */
    fun summarize(raw: String, maxLength: Int = MAX_LENGTH): String {
        require(maxLength > 1) { "maxLength must be greater than one." }
        val code = normalize(raw)
        return if (code.length <= maxLength) code else code.take(maxLength - 1) + "…"
    }
}
