package com.powerpos.mobile.domain

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.Locale

data class KitchenTicketLine(
    val description: String,
    val qty: Double,
    val unit: String = "",
    val options: List<String> = emptyList(),
)

data class KitchenTicket(
    val items: List<KitchenTicketLine>,
    val label: String = "Kitchen",
    val shopName: String = "",
    val reference: String = "",
    val time: String = "",
    val note: String = "",
    val codePage: Int = 20,
    val printedAt: String = "",
)

/**
 * Builds a text-only ESC/POS kitchen ticket. Product names and add-ons are
 * sent as TIS-620 text on the selected Thai code page; no raster or image
 * command is emitted.
 */
object KitchenTicketFormatter {
    const val COLUMNS = 32
    private const val ESC = 0x1B
    private const val GS = 0x1D
    private val thai: Charset = Charset.forName("TIS-620")

    fun escPos(ticket: KitchenTicket): ByteArray {
        require(ticket.items.any { it.description.isNotBlank() }) {
            "The kitchen ticket needs at least one item."
        }
        val out = ByteArrayOutputStream()

        fun raw(vararg bytes: Int) {
            for (byte in bytes) out.write(byte)
        }

        fun text(value: String) {
            out.write(value.toByteArray(thai))
        }

        fun line(value: String = "") {
            text(value)
            out.write(0x0A)
        }

        fun centered(value: String, columns: Int = COLUMNS) {
            for (part in wrap(value, columns)) {
                val pad = ((columns - part.length).coerceAtLeast(0)) / 2
                line(" ".repeat(pad) + part)
            }
        }

        fun bold(on: Boolean) {
            raw(ESC, 0x45, if (on) 1 else 0)
        }

        fun doubleSize(on: Boolean) {
            raw(GS, 0x21, if (on) 0x11 else 0x00)
        }

        fun rule() {
            line("-".repeat(COLUMNS))
        }

        raw(ESC, 0x40) // initialize
        raw(ESC, 0x74, ticket.codePage.coerceIn(0, 255)) // select character code table
        raw(ESC, 0x61, 0) // left alignment

        val label = ticket.label.trim().ifEmpty { "Kitchen" }
        doubleSize(true)
        bold(true)
        centered("${label.uppercase(Locale.US)} ORDER", COLUMNS / 2)
        doubleSize(false)
        bold(false)

        if (ticket.shopName.isNotBlank()) centered(ticket.shopName)
        rule()

        if (ticket.reference.isNotBlank()) {
            bold(true)
            wrap("Ref ${ticket.reference}").forEach { line(it) }
            bold(false)
        }
        if (ticket.time.isNotBlank()) {
            wrap("Time ${ticket.time}").forEach { line(it) }
        }
        if (ticket.note.isNotBlank()) {
            line()
            bold(true)
            line("TABLE / NOTE")
            bold(false)
            wrap(ticket.note).forEach { line(it) }
        }

        line()
        rule()
        bold(true)
        line("ITEMS")
        bold(false)

        for (item in ticket.items) {
            val description = item.description.trim()
            if (description.isEmpty()) continue
            line()
            bold(true)
            wrap("${Money.quantity(item.qty)} x $description").forEach { line(it) }
            bold(false)
            for (option in item.options) {
                val value = option.trim()
                if (value.isEmpty()) continue
                val available = COLUMNS - 4
                wrap(value, available).forEachIndexed { index, part ->
                    line((if (index == 0) "  + " else "    ") + part)
                }
            }
            val unit = item.unit.trim()
            if (unit.isNotEmpty()) {
                wrap("($unit)", COLUMNS - 2).forEach { line("  $it") }
            }
            rule()
        }

        line()
        rule()
        if (ticket.printedAt.isNotBlank()) {
            wrap("Printed by PowerPOS · ${ticket.printedAt}").forEach { centered(it) }
        }
        raw(ESC, 0x64, 5) // feed five lines
        raw(GS, 0x56, 0x42, 0x00) // partial cut
        return out.toByteArray()
    }

    /** Wraps text to a character column width, keeping Thai combining marks with their base. */
    fun wrap(value: String, width: Int = COLUMNS): List<String> {
        require(width > 0) { "The wrap width must be positive." }
        val normalized = value.replace("\r\n", "\n").replace('\r', '\n')
        val result = mutableListOf<String>()
        for (paragraph in normalized.split('\n')) {
            val clean = paragraph.replace(Regex("\\s+"), " ").trim()
            if (clean.isEmpty()) {
                result += ""
                continue
            }
            var remaining = clean
            while (remaining.length > width) {
                var cut = remaining.lastIndexOf(' ', width)
                if (cut <= 0) cut = width
                if (cut < remaining.length && Character.isLowSurrogate(remaining[cut])) {
                    cut -= 1
                } else {
                    while (cut < remaining.length && isCombiningMark(remaining[cut])) cut += 1
                }
                if (cut <= 0) cut = width
                val part = remaining.substring(0, cut).trimEnd()
                if (part.isNotEmpty()) result += part
                remaining = remaining.substring(cut).trimStart()
            }
            if (remaining.isNotEmpty()) result += remaining
        }
        return result.ifEmpty { listOf("") }
    }

    private fun isCombiningMark(character: Char): Boolean {
        val type = Character.getType(character)
        return type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt()
    }
}
