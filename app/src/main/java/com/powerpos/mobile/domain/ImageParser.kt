package com.powerpos.mobile.domain

import java.util.Locale
import java.util.regex.Pattern

/** PHP-compatible product photo filename parser. */
object ImageParser {
    private val EXTENSION = Pattern.compile("^(.+)\\.(jpe?g)$", Pattern.CASE_INSENSITIVE)
    private val BARCODE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9.\\-]{0,63}$")
    private val WHITESPACE = Pattern.compile("\\s+")
    private val INVALID_FILENAME = charArrayOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')

    fun parse(filename: String?): ParsedImage {
        if (filename.isNullOrEmpty()) return ParsedImage(error = "The filename is empty.", filename = filename.orEmpty())
        var cleaned = filename.trim().replace('\\', '/')
        cleaned = cleaned.substringAfterLast('/')
        if (cleaned.isEmpty() || cleaned.startsWith('.')) {
            return ParsedImage(error = "The filename is empty or starts with a dot.", filename = filename)
        }
        val extension = EXTENSION.matcher(cleaned)
        if (!extension.matches()) {
            return ParsedImage(error = "Only .jpg or .jpeg files are accepted.", filename = filename)
        }
        val baseName = extension.group(1)!!.trim()
        val parts = baseName.split("_")
        if (parts.size != 6 && parts.size != 7) {
            return ParsedImage(
                error = "Use barcode_description_qty_[unit_]price1_price2_price3.jpg (6 or 7 fields).",
                filename = filename,
            )
        }
        val barcode = parts[0].trim()
        val description = WHITESPACE.matcher(parts[1]).replaceAll(" ").trim()
        val unit: String
        val priceTexts: List<String>
        if (parts.size == 6) {
            unit = ""
            priceTexts = parts.subList(3, 6)
        } else {
            unit = parts[3].trim()
            priceTexts = parts.subList(4, 7)
        }
        if (!BARCODE.matcher(barcode).matches()) {
            return ParsedImage(error = "The barcode must be 1-64 letters, numbers, dots or dashes.", filename = filename)
        }
        if (description.isEmpty()) return ParsedImage(error = "The description part of the filename is empty.", filename = filename)
        if (description.length > 190) return ParsedImage(error = "The description is longer than 190 characters.", filename = filename)
        if (unit.length > 32) return ParsedImage(error = "The unit part must be 32 characters or fewer.", filename = filename)
        val qty = parts[2].trim().replace(",", "").replace(" ", "").toDoubleOrNull()
            ?: return ParsedImage(error = "Quantity must be a number.", filename = filename)
        if (qty < -99999999.0 || qty > 99999999.0) return ParsedImage(error = "Quantity is out of range.", filename = filename)
        val prices = priceTexts.map { raw ->
            parsePrice(raw) ?: return ParsedImage(error = "Prices must be non-negative numbers.", filename = filename)
        }
        return ParsedImage(
            ok = true,
            filename = filename,
            barcode = barcode,
            description = description,
            qty = Money.round3(qty),
            unit = unit,
            price1 = prices[0],
            price2 = prices[1],
            price3 = prices[2],
        )
    }

    private fun parsePrice(raw: String): Double? {
        val value = raw.trim().replace(",", "").replace(" ", "").toDoubleOrNull() ?: return null
        if (!value.isFinite() || value < 0 || value > 99999999.99) return null
        return Money.round2(value)
    }

    fun canonicalFilename(description: String?): String {
        var safe = description.orEmpty().trim()
        for (c in INVALID_FILENAME) safe = safe.replace(c, ' ')
        safe = WHITESPACE.matcher(safe).replaceAll(" ").trim().trimEnd('.')
        if (safe.isEmpty()) safe = "product"
        if (safe.length > 120) safe = safe.take(120).trim()
        return "$safe.jpg"
    }

    fun slugify(value: String?): String {
        val input = value.orEmpty().trim().lowercase(Locale.US)
        if (input.isEmpty()) return "item"
        val builder = StringBuilder()
        var dash = false
        for (c in input) {
            if (c.isLetterOrDigit()) {
                builder.append(c)
                dash = false
            } else if (!dash && builder.isNotEmpty()) {
                builder.append('-')
                dash = true
            }
        }
        var slug = builder.toString().trim('-')
        if (slug.isEmpty()) slug = "item"
        if (slug.length > 60) slug = slug.take(60)
        return slug
    }
}
