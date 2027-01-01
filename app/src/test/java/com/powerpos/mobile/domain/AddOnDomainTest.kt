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

    @Test fun sameCombinationMergesForNewAddsButNotForHeldLogs() {
        val none = CartEngine.add(emptyList(), product, emptyList())
        val withHoney = CartEngine.add(none, product, CartEngine.snapshot(listOf(honey)))
        val again = CartEngine.add(withHoney, product, CartEngine.snapshot(listOf(honey)), 2.0)
        assertEquals(2, again.size)
        assertEquals(1.0, again[0].qty, 0.001)
        assertEquals(3.0, again.first { it.options.isNotEmpty() }.qty, 0.001)
        assertEquals(withHoney.last().lineId, again.last().lineId)
        assertNotEquals(again[0].comboKey, again[1].comboKey)
        // Ordered by id, so choosing [honey, peanuts] has the same key as [peanuts, honey].
        val bothA = CartEngine.add(again, product, CartEngine.snapshot(listOf(honey, peanuts)))
        val bothB = CartEngine.add(bothA, product, CartEngine.snapshot(listOf(peanuts, honey)))
        assertEquals(3, bothB.size)
        assertEquals(2.0, bothB.last().qty, 0.001)
        // Held items are restored logs, so they append separately even when they match.
        val held = CartEngine.add(bothB, product, emptyList(), heldAt = "2027-01-01 23:00:00")
        val heldAgain = CartEngine.add(
            held,
            product,
            emptyList(),
            qty = 2.0,
            heldAt = "2027-01-01 23:00:00",
        )
        assertEquals(5, heldAgain.size)
        assertEquals(heldAgain[3].comboKey, heldAgain[4].comboKey)
        assertEquals(1.0, heldAgain[3].qty, 0.001)
        assertEquals(2.0, heldAgain[4].qty, 0.001)
        assertNotEquals(heldAgain[3].lineId, heldAgain[4].lineId)
    }

    @Test fun repeatedAddsTargetTheMergedNewLineNotAHeldCopy() {
        var lines = CartEngine.add(
            emptyList(),
            product,
            emptyList(),
            qty = 2.0,
            heldAt = "2027-01-01 23:00:00",
        )
        lines = CartEngine.add(lines, product, emptyList(), qty = 2.0)
        val newLine = lines.single { it.heldAt == null }
        assertEquals(newLine.lineId, CartEngine.newLineId(lines, product.id, emptyList()))
        assertNotEquals(lines.first().lineId, newLine.lineId)

        lines = CartEngine.add(lines, product, emptyList(), qty = 1.0)
        assertEquals(newLine.lineId, CartEngine.newLineId(lines, product.id, emptyList()))
        assertEquals(3.0, lines.last().qty, 0.001)
    }

    @Test fun changingNewOptionsMergesIntoTheMatchingNewLine() {
        var lines = CartEngine.add(emptyList(), product, emptyList())
        lines = CartEngine.add(lines, product, CartEngine.snapshot(listOf(honey)))
        lines = CartEngine.add(lines, product, CartEngine.snapshot(listOf(honey)), 2.0)
        assertEquals(2, lines.size)
        assertEquals(3.0, lines.last().qty, 0.001)
        val noAddOns = lines.first { it.options.isEmpty() }
        val honeyLine = lines.first { it.options.isNotEmpty() }
        val changed = CartEngine.changeOptions(lines, honeyLine.lineId, emptyList())
        assertEquals(1, changed.size)
        assertEquals(noAddOns.lineId, changed.single().lineId)
        assertTrue(changed.single().options.isEmpty())
        assertEquals(4.0, changed.single().qty, 0.001)

        lines = CartEngine.add(changed, product, CartEngine.snapshot(listOf(noSugar)))
        val noSugarLine = lines.last()
        val merged = CartEngine.changeOptions(lines, noSugarLine.lineId, emptyList())
        assertEquals(1, merged.size)
        assertEquals(5.0, merged.single().qty, 0.001)
    }

    @Test fun changingToUniqueOptionsKeepsLineInPlace() {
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

    @Test fun heldLinesAreReadOnlyAndVoidedAsAuditLogs() {
        var lines = CartEngine.add(emptyList(), product, emptyList())
        lines = CartEngine.add(lines, product, emptyList(), heldAt = "2027-01-01 23:00:00")
        val normalId = lines.first().lineId
        val held = lines.last()
        assertEquals("2027-01-01 23:00:00", held.heldAt)
        lines = CartEngine.add(lines, product, emptyList(), qty = 2.0, heldAt = held.heldAt)
        lines = CartEngine.add(lines, product, emptyList())
        assertEquals(3, lines.size)
        assertEquals(2.0, lines.first { it.lineId == normalId }.qty, 0.001)
        assertEquals(2, lines.count { it.heldAt == held.heldAt })

        lines = CartEngine.setQuantity(lines, held.lineId, 5.0)
        lines = CartEngine.setQuantity(lines, held.lineId, -1.0)
        lines = CartEngine.changeOptions(lines, held.lineId, CartEngine.snapshot(listOf(honey)))
        lines = CartEngine.remove(lines, held.lineId)
        assertEquals(held, lines.first { it.lineId == held.lineId })
        assertEquals(3, lines.size)

        val voided = CartEngine.voidHeldLine(lines, held.lineId)
        val voidedHeld = voided.first { it.lineId == held.lineId }
        assertTrue(voidedHeld.voided)
        assertEquals(held.qty, voidedHeld.qty, 0.001)
        assertEquals(voided, CartEngine.voidHeldLine(voided, held.lineId))
        assertEquals(voided, CartEngine.voidHeldLine(voided, normalId))
        assertEquals(voided, CartEngine.remove(voided, held.lineId))

        var edited = CartEngine.setQuantity(voided, normalId, 0.0)
        assertTrue(edited.any { it.lineId == normalId && it.qty == 0.0 })
        edited = CartEngine.setQuantity(edited, normalId, -2.0)
        assertEquals(-2.0, edited.first { it.lineId == normalId }.qty, 0.001)
        val removed = CartEngine.remove(edited, normalId)
        assertFalse(removed.any { it.lineId == normalId })
        assertEquals(2, removed.size)
    }

    @Test fun billGroupingCombinesMatchingHeldAndNewLinesAndKeepsOptionsApart() {
        var lines = CartEngine.add(emptyList(), product, emptyList(), qty = 2.0)
        lines = CartEngine.add(lines, product, emptyList(), heldAt = "2027-01-01 23:00:00")
        lines = CartEngine.add(
            lines,
            product,
            CartEngine.snapshot(listOf(honey)),
            heldAt = "2027-01-01 23:00:00",
        )
        lines = CartEngine.add(lines, product, emptyList(), qty = 2.0, heldAt = "2027-01-01 23:00:00")

        val grouped = CartEngine.groupedBillLines(lines)
        assertEquals(2, grouped.size)
        assertEquals(5.0, grouped.first { it.options.isEmpty() }.qty, 0.001)
        assertEquals(1.0, grouped.first { it.options.isNotEmpty() }.qty, 0.001)
        assertFalse(CartEngine.hasNegativeNetQty(lines))
    }

    @Test fun negativeNewQuantitiesAreDetectedAndZeroGroupsAreDropped() {
        var lines = CartEngine.add(emptyList(), product, emptyList())
        lines = CartEngine.setQuantity(lines, lines.single().lineId, -2.0)
        assertEquals(-2.0, lines.single().qty, 0.001)
        assertTrue(CartEngine.hasNegativeNetQty(lines))
        assertEquals(-2.0, CartEngine.groupedBillLines(lines).single().qty, 0.001)
        assertEquals(0.0, Totals.subtotal(lines, 1), 0.001)

        val offset = CartEngine.add(lines, product, emptyList(), qty = 2.0)
        assertEquals(1, offset.size)
        assertEquals(0.0, offset.single().qty, 0.001)
        assertTrue(CartEngine.groupedBillLines(offset).isEmpty())
        assertFalse(CartEngine.hasNegativeNetQty(offset))

        val zero = CartEngine.setQuantity(offset, offset.single().lineId, 0.0)
        assertEquals(1, zero.size)
        assertTrue(CartEngine.groupedBillLines(zero).isEmpty())
    }

    @Test fun voidedHeldLinesRemainAsLogsButAreExcludedFromTotalsAndGroups() {
        var lines = CartEngine.add(
            emptyList(),
            product,
            emptyList(),
            qty = 2.0,
            heldAt = "2027-01-01 23:00:00",
        )
        lines = CartEngine.add(lines, product, emptyList(), qty = 1.0, heldAt = "2027-01-01 23:05:00")
        val voidId = lines.first().lineId
        lines = CartEngine.voidHeldLine(lines, voidId)

        assertEquals(2, lines.size)
        assertTrue(lines.any { it.lineId == voidId && it.voided && it.qty == 2.0 })
        assertEquals(product.price1, Totals.subtotal(lines, 1), 0.001)
        assertEquals(1.0, Totals.itemCount(lines), 0.001)
        assertEquals(1.0, CartEngine.groupedBillLines(lines).single().qty, 0.001)
        assertFalse(CartEngine.hasNegativeNetQty(lines))
        assertEquals(2, CartEngine.remove(lines, voidId).size)

        val offset = CartEngine.add(lines, product, emptyList(), heldAt = "2027-01-01 23:10:00", qty = -1.0)
        assertTrue(CartEngine.groupedBillLines(offset).isEmpty())
        assertFalse(CartEngine.hasNegativeNetQty(offset))
    }

    @Test fun refreshMergesDuplicateNewLinesAndKeepsHeldCopiesSeparate() {
        val base = CartEngine.add(emptyList(), product, CartEngine.snapshot(listOf(honey)))
        val duplicate = base.single().copy(lineId = "duplicate-new", qty = 2.0)
        var lines = base + duplicate
        lines = CartEngine.add(
            lines,
            product,
            CartEngine.snapshot(listOf(honey)),
            qty = 3.0,
            heldAt = "2027-01-01 23:00:00",
        )

        val refreshed = CartEngine.refreshOptionSnapshots(
            lines,
            mapOf(7L to listOf(honey.copy(price = 20.0), peanuts)),
        )
        assertEquals(2, refreshed.size)
        val newLine = refreshed.first { it.heldAt == null }
        assertEquals(3.0, newLine.qty, 0.001)
        assertEquals(20.0, newLine.optionsTotal(), 0.001)
        val heldLine = refreshed.first { it.heldAt != null }
        assertEquals("2027-01-01 23:00:00", heldLine.heldAt)
        assertEquals(3.0, heldLine.qty, 0.001)
        assertEquals(20.0, heldLine.optionsTotal(), 0.001)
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
