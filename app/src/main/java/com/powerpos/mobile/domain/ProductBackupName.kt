package com.powerpos.mobile.domain

import java.math.BigDecimal
import java.util.Locale

/**
 * Builds the import-compatible filename used for product photos in the shared
 * Download/PowerPOS backup folder:
 * `barcode_description_qty_unit_price1_price2_price3.jpg`.
 *
 * The product's current barcode, description, stock, unit and three prices are
 * used. Underscores and characters that the folder importer or the filesystem
 * cannot use are replaced with spaces; units stay in the optional fourth field
 * (an empty unit leaves an empty field). Products without an importable
 * barcode get a stable `AUTO-<product id>` code.
 */
object ProductBackupName {
    // MediaStore may shorten names near the filesystem's 255-byte ceiling.
    const val MAX_FILENAME_BYTES = 220
    const val MAX_DESCRIPTION_CHARS = 190
    const val MAX_UNIT_CHARS = 32

    private val WHITESPACE = Regex("\\s+")
    private val IMPORT_BARCODE = Regex("^[A-Za-z0-9][A-Za-z0-9.\\-]{0,63}$")
    private val INVALID_FILENAME_CHARS = setOf('\\', '/', ':', '*', '?', '"', '<', '>', '|', '_')

    fun forProduct(product: Product): String {
        val barcode = importBarcode(product)
        val description = sanitize(product.description).ifBlank { DESCRIPTION_FALLBACK }
        val unit = sanitize(product.unit)
        val qty = formatQuantity(product.qty)
        val price1 = formatPrice(product.price1)
        val price2 = formatPrice(product.price2)
        val price3 = formatPrice(product.price3)

        // barcode + description + qty + unit + price1 + price2 + price3 + .jpg
        val fixedBytes = bytes(barcode) + bytes(qty) + bytes(price1) + bytes(price2) + bytes(price3) + 6 + 4
        val fieldBudget = (MAX_FILENAME_BYTES - fixedBytes).coerceAtLeast(8)
        val unitBudget = (fieldBudget - bytes(DESCRIPTION_FALLBACK)).coerceAtLeast(0)
        val safeUnit = truncate(unit, MAX_UNIT_CHARS, unitBudget).trim()
        val descriptionBudget = (fieldBudget - bytes(safeUnit)).coerceAtLeast(bytes(DESCRIPTION_FALLBACK))
        val safeDescription = truncate(description, MAX_DESCRIPTION_CHARS, descriptionBudget)
            .trim()
            .ifBlank { DESCRIPTION_FALLBACK }

        return listOf(barcode, safeDescription, qty, safeUnit, price1, price2, price3).joinToString("_") + ".jpg"
    }

    private fun importBarcode(product: Product): String {
        val code = product.barcode.trim()
        if (IMPORT_BARCODE.matches(code)) return code
        return if (product.id > 0) "AUTO-${product.id}" else "AUTO-IMAGE"
    }

    private fun sanitize(value: String): String {
        val builder = StringBuilder(value.length)
        for (character in value) {
            builder.append(
                when {
                    character in INVALID_FILENAME_CHARS -> ' '
                    character.code < 0x20 || character.code == 0x7F -> ' '
                    else -> character
                },
            )
        }
        return WHITESPACE.replace(builder, " ").trim()
    }

    private fun formatQuantity(value: Double): String {
        val rounded = if (value.isFinite()) Money.round3(value) else 0.0
        val plain = BigDecimal.valueOf(rounded).stripTrailingZeros().toPlainString()
        return if (plain == "-0") "0" else plain
    }

    private fun formatPrice(value: Double): String {
        val rounded = if (value.isFinite()) Money.round2(value.coerceAtLeast(0.0)) else 0.0
        return String.format(Locale.US, "%.2f", rounded)
    }

    private fun truncate(value: String, maxChars: Int, maxBytes: Int): String {
        if (maxBytes <= 0) return ""
        val result = StringBuilder()
        var chars = 0
        var usedBytes = 0
        var index = 0
        while (index < value.length) {
            val codePoint = value.codePointAt(index)
            val charCount = Character.charCount(codePoint)
            val piece = String(Character.toChars(codePoint))
            val pieceBytes = bytes(piece)
            if (chars + charCount > maxChars || usedBytes + pieceBytes > maxBytes) break
            result.appendCodePoint(codePoint)
            chars += charCount
            usedBytes += pieceBytes
            index += charCount
        }
        return result.toString()
    }

    private fun bytes(value: String): Int = value.toByteArray(Charsets.UTF_8).size

    private const val DESCRIPTION_FALLBACK = "product"
}
