package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AddOnDomainTest {
    private val product = Product(
        id = 7,
        shopId = 1,
        description = "Pad Thai",
        price1 = 89.0,
        price2 = 95.0,
        price3 = 0.0,
    )
    private val honey = ProductOption(3, 7, "More honey", 15.0, 0)
    private val peanuts = ProductOption(1, 7, "Extra peanuts", 5.0, 1)
    private val noSugar = ProductOption(2, 7, "No sugar", 0.0, 2)

    @Test fun addOnPricesStackOnSelectedTier() {
        val options = CartEngine.snapshot(listOf(honey, peanuts))
        assertEquals(109.0, Money.round2(product.priceForTier(1) + options.sumOf { it.price }), 0.001)
        assertEquals(115.0, Money.round2(product.priceForTier(2) + options.sumOf { it.price }), 0.001)
        assertEquals(109.0, Money.round2(product.priceForTier(3) + options.sumOf { it.price }), 0.001)
    }

    @Test fun snapshotsAreSortedByIdAndCarryNameAndPrice() {
        val snapshot = CartEngine.snapshot(listOf(honey, peanuts))
        assertEquals(listOf(1L, 3L), snapshot.map { it.id })
        assertEquals("Extra peanuts", snapshot[0].name)
        assertEquals(5.0, snapshot[0].price, 0.001)
    }

    @Test fun labelsShowPriceOnlyWhenPositive() {
        assertEquals("More honey +฿15.00", OptionSnapshot(3, "More honey", 15.0).label())
        assertEquals("No sugar", OptionSnapshot(2, "No sugar", 0.0).label())
    }

    @Test fun sameCombinationStaysAsSeparateCartLines() {
        val none = CartEngine.add(emptyList(), product, emptyList())
        val withHoney = CartEngine.add(none, product, CartEngine.snapshot(listOf(honey)))
        val again = CartEngine.add(withHoney, product, CartEngine.snapshot(listOf(honey)), 2.0)
        assertEquals(3, again.size)
        assertEquals(1.0, again[0].qty, 0.001)
        assertEquals(1.0, again[1].qty, 0.001)
        assertEquals(2.0, again[2].qty, 0.001)
        assertEquals(again[1].comboKey, again[2].comboKey)
        assertNotEquals(again[1].lineId, again[2].lineId)
        // Ordered by id, so choosing [honey, peanuts] has the same key as [peanuts, honey].
        val bothA = CartEngine.add(again, product, CartEngine.snapshot(listOf(honey, peanuts)))
        val bothB = CartEngine.add(bothA, product, CartEngine.snapshot(listOf(peanuts, honey)))
        assertEquals(5, bothB.size)
        assertEquals(bothB[3].comboKey, bothB[4].comboKey)
        assertNotEquals(bothB[0].comboKey, bothB[1].comboKey)
    }

    @Test fun changingOptionsKeepsEveryLineSeparate() {
        var lines = CartEngine.add(emptyList(), product, emptyList())
        lines = CartEngine.add(lines, product, CartEngine.snapshot(listOf(honey)))
        lines = CartEngine.add(lines, product, CartEngine.snapshot(listOf(honey)), 2.0)
        val noAddOns = lines.first { it.options.isEmpty() }
        val honeyLine = lines.first { it.options.isNotEmpty() }
        val changed = CartEngine.changeOptions(lines, honeyLine.lineId, emptyList())
        assertEquals(3, changed.size)
        assertEquals(2, changed.count { it.options.isEmpty() })
        assertTrue(changed.first { it.lineId == noAddOns.lineId }.options.isEmpty())
        assertTrue(changed.first { it.lineId == honeyLine.lineId }.options.isEmpty())
        assertEquals(1.0, changed.first { it.lineId == honeyLine.lineId }.qty, 0.001)
    }

    @Test fun removingAllOptionsKeepsLineInPlace() {
        var lines = CartEngine.add(emptyList(), product, emptyList())
        lines = CartEngine.add(lines, product, CartEngine.snapshot(listOf(honey)))
        lines = CartEngine.add(lines, product, CartEngine.snapshot(listOf(peanuts)))
        val target = lines.first { it.options.firstOrNull()?.id == 3L }
        val changed = CartEngine.changeOptions(lines, target.lineId, CartEngine.snapshot(listOf(noSugar)))
        assertEquals(3, changed.size)
        assertEquals(listOf(2L), changed.first { it.lineId == target.lineId }.optionIds)
    }

    @Test fun totalsTaxServiceAndDiscountOrderMatchesOnline() {
        val totals = Totals.compute(subtotal = 109.0, discount = 9.0, servicePercent = 10.0, vatPercent = 7.0)
        assertEquals(100.0, totals.net, 0.001)
        assertEquals(10.0, totals.serviceCharge, 0.001)
        assertEquals(7.7, totals.vatAmount, 0.001)
        assertEquals(117.7, totals.total, 0.001)
    }

    @Test fun discountCannotExceedSubtotal() {
        val totals = Totals.compute(50.0, 80.0, 0.0, 0.0)
        assertEquals(50.0, totals.discount, 0.001)
        assertEquals(0.0, totals.total, 0.001)
    }

    @Test fun heldBillRefreshRejectsRemovedOptionsAndUsesLivePrice() {
        var lines = CartEngine.add(emptyList(), product, CartEngine.snapshot(listOf(honey, peanuts)))
        val refreshed = CartEngine.refreshOptionSnapshots(
            lines,
            mapOf(7L to listOf(honey.copy(price = 20.0), peanuts)),
        )
        assertEquals(25.0, refreshed.single().optionsTotal(), 0.001)
        assertEquals(114.0, refreshed.single().unitPrice(1), 0.001)
        try {
            lines = CartEngine.add(lines, product, CartEngine.snapshot(listOf(noSugar)))
            CartEngine.refreshOptionSnapshots(lines, mapOf(7L to listOf(peanuts)))
            fail("An inactive add-on must not be silently dropped.")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("no longer available"))
        }
    }

    @Test fun heldLinesAreReadOnlyExceptForMinusCorrections() {
        var lines = CartEngine.add(emptyList(), product, emptyList())
        lines = CartEngine.add(lines, product, emptyList(), heldAt = "2027-01-01 23:00:00")
        val held = lines.last()
        assertEquals("2027-01-01 23:00:00", held.heldAt)

        lines = CartEngine.setQuantity(lines, held.lineId, 5.0)
        assertEquals(1.0, lines.first { it.lineId == held.lineId }.qty, 0.001)

        lines = CartEngine.adjustHeldQuantity(lines, held.lineId, 1.0)
        assertEquals(1.0, lines.first { it.lineId == held.lineId }.qty, 0.001)
        lines = CartEngine.adjustHeldQuantity(lines, held.lineId, -1.0)
        assertEquals(0.0, lines.first { it.lineId == held.lineId }.qty, 0.001)
        lines = CartEngine.adjustHeldQuantity(lines, held.lineId, -1.0)
        assertEquals(-1.0, lines.first { it.lineId == held.lineId }.qty, 0.001)

        val normalId = lines.first().lineId
        lines = CartEngine.setQuantity(lines, normalId, 3.0)
        assertEquals(3.0, lines.first { it.lineId == normalId }.qty, 0.001)
    }

    @Test fun billGroupingCombinesMatchingLinesAndKeepsOptionVariantsApart() {
        var lines = CartEngine.add(emptyList(), product, emptyList())
        lines = CartEngine.add(lines, product, emptyList())
        lines = CartEngine.add(lines, product, CartEngine.snapshot(listOf(honey)))

        val grouped = CartEngine.groupedBillLines(lines)
        assertEquals(2, grouped.size)
        assertEquals(2.0, grouped.first { it.options.isEmpty() }.qty, 0.001)
        assertEquals(1.0, grouped.first { it.options.isNotEmpty() }.qty, 0.001)
        assertFalse(CartEngine.hasNegativeNetQty(lines))
    }

    @Test fun negativeNetQuantityIsDetectedPerGroupAndZeroGroupsAreDropped() {
        var lines = CartEngine.add(emptyList(), product, emptyList(), heldAt = "2027-01-01 23:00:00")
        lines = CartEngine.adjustHeldQuantity(lines, lines.single().lineId, -2.0)
        assertEquals(-1.0, lines.single().qty, 0.001)
        assertTrue(CartEngine.hasNegativeNetQty(lines))
        assertEquals(-1.0, CartEngine.groupedBillLines(lines).single().qty, 0.001)

        val offset = CartEngine.add(lines, product, emptyList())
        assertTrue(CartEngine.groupedBillLines(offset).isEmpty())
        assertFalse(CartEngine.hasNegativeNetQty(offset))
    }

    @Test fun selectionKeySortsAndDeduplicatesIds() {
        assertEquals("7:1,3", CartEngine.selectionKey(7, listOf(3, 1, 3)))
    }

    @Test fun snapshotExcludesInactiveOptions() {
        val snapshot = CartEngine.snapshot(listOf(honey.copy(active = false), peanuts))
        assertEquals(listOf(1L), snapshot.map { it.id })
    }

    @Test fun optionValidationTrimsChecksUniquenessAndPrices() {
        val existing = setOf(10L)
        val rows = listOf(
            OptionDraft(10, "  More honey  ", "15"),
            OptionDraft(0, "Extra peanuts", "5.005"),
            OptionDraft(0, "", ""),
        )
        val result = OptionRules.normalize(7, rows, existing)
        assertEquals(2, result.size)
        assertEquals("More honey", result[0].name)
        assertEquals(10L, result[0].id)
        assertEquals(5.01, result[1].price, 0.001)
        assertEquals(1, result[1].sortOrder)
        assertTrue(result.all { it.active })

        assertFails("unique") {
            OptionRules.normalize(7, listOf(OptionDraft(0, "More honey", "1"), OptionDraft(0, "more honey", "2")), existing)
        }
        assertFails("price") { OptionRules.normalize(7, listOf(OptionDraft(0, "Extra", "-1")), existing) }
        assertFails("at most") {
            OptionRules.normalize(7, List(21) { OptionDraft(0, "Add-on $it", "1") }, existing)
        }
        assertFails("matched") { OptionRules.normalize(7, listOf(OptionDraft(99, "Stale", "1")), existing) }
    }

    @Test fun freeAddOnsAreValid() {
        val result = OptionRules.normalize(7, listOf(OptionDraft(0, "No sugar", "0")), emptySet())
        assertEquals(0.0, result.single().price, 0.001)
        assertFalse(result.single().name.contains("+"))
    }

    private fun assertFails(fragment: String, block: () -> Unit) {
        try {
            block()
            fail("Expected validation failure containing '$fragment'")
        } catch (expected: IllegalArgumentException) {
            assertTrue("Message was '${expected.message}'", expected.message.orEmpty().contains(fragment, ignoreCase = true))
        }
    }
}
