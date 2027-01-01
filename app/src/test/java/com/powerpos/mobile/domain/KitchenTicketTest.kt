package com.powerpos.mobile.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class KitchenTicketTest {
    private val thaiCharset = Charset.forName("TIS-620")
    private val ticket = KitchenTicket(
        items = listOf(
            KitchenTicketLine(
                description = "Pad Thai",
                qty = 2.0,
                unit = "plate",
                options = listOf("Extra peanuts", "No egg"),
            ),
            KitchenTicketLine(description = "ข้าวผัด", qty = 1.5),
        ),
        label = "Kitchen",
        shopName = "PowerPOS Demo Shop",
        reference = "K-270101-120000",
        time = "2027-01-01 12:00:00",
        note = "Table 4 - no chili",
        codePage = 20,
        printedAt = "12:00:00",
    )

    @Test
    fun buildsTextOnlyEscPosTicketWithItemsOptionsAndThaiText() {
        val bytes = KitchenTicketFormatter.escPos(ticket)
        val text = String(bytes, thaiCharset)
        assertTrue(text.contains("KITCHEN ORDER"))
        assertTrue(text.contains("PowerPOS Demo Shop"))
        assertTrue(text.contains("Ref K-270101-120000"))
        assertTrue(text.contains("Time 2027-01-01 12:00:00"))
        assertTrue(text.contains("TABLE / NOTE"))
        assertTrue(text.contains("Table 4 - no chili"))
        assertTrue(text.contains("ITEMS"))
        assertTrue(text.contains("2 x Pad Thai"))
        assertTrue(text.contains("  + Extra peanuts"))
        assertTrue(text.contains("  + No egg"))
        assertTrue(text.contains("  (plate)"))
        assertTrue(text.contains("1.5 x ข้าวผัด"))
        assertTrue(text.contains("Printed by PowerPOS"))

        assertTrue(contains(bytes, "ข้าวผัด".toByteArray(thaiCharset)))
        assertTrue(contains(bytes, byteArrayOf(0x1B, 0x40)))
        assertTrue(contains(bytes, byteArrayOf(0x1B, 0x74, 20)))
        assertTrue(contains(bytes, byteArrayOf(0x1D, 0x21, 0x11)))
        assertTrue(contains(bytes, byteArrayOf(0x1B, 0x64, 5)))
        assertTrue(contains(bytes, byteArrayOf(0x1D, 0x56, 0x42, 0x00)))
        assertFalse("Kitchen ticket must not contain ESC/POS raster data", contains(bytes, byteArrayOf(0x1D, 0x76, 0x30, 0x00)))
        assertFalse("Kitchen ticket must not contain an image command", contains(bytes, byteArrayOf(0x1B, 0x2A, 0x21)))
    }

    @Test
    fun usesTheConfiguredLabelAndCodePage() {
        val custom = KitchenTicketFormatter.escPos(ticket.copy(label = "Grill", codePage = 96))
        val text = String(custom, thaiCharset)
        assertTrue(text.contains("GRILL ORDER"))
        assertTrue(contains(custom, byteArrayOf(0x1B, 0x74, 96)))
    }

    @Test
    fun ticketWithoutItemsIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            KitchenTicketFormatter.escPos(ticket.copy(items = emptyList()))
        }
    }

    @Test
    fun wrapsToTheColumnWidthWithoutLosingText() {
        val wrapped = KitchenTicketFormatter.wrap("one two three four five six seven", 10)
        assertTrue(wrapped.all { it.length <= 10 })
        assertTrue(wrapped.joinToString(" ").contains("one two three four five six seven"))

        val longWord = "A".repeat(25)
        val hardWrapped = KitchenTicketFormatter.wrap(longWord, 8)
        assertTrue(hardWrapped.all { it.length <= 8 })
        assertTrue(hardWrapped.joinToString("") == longWord)
    }

    @Test
    fun thaiCombiningMarksStayWithTheirBaseCharacter() {
        val value = "ที่".repeat(12)
        val lines = KitchenTicketFormatter.wrap(value, 5)
        assertTrue(lines.joinToString("") == value)
        assertTrue(lines.none { line -> line.isNotEmpty() && isCombiningMark(line[0]) })
    }

    private fun isCombiningMark(character: Char): Boolean {
        val type = Character.getType(character)
        return type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt()
    }

    private fun contains(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty()) return true
        for (start in 0..haystack.size - needle.size) {
            var matched = true
            for (index in needle.indices) {
                if (haystack[start + index] != needle[index]) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }
}
