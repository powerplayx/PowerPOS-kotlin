package com.powerpos.mobile.ui.components

import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.CartLine
import com.powerpos.mobile.domain.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CartPanelRowsTest {
    private val product = Product(
        id = 7,
        shopId = 1,
        description = "Pad Thai",
        price1 = 89.0,
    )

    private fun rowKey(row: CartDisplayRow): String = when (row) {
        is CartDisplayRow.HeldHeader -> "header:${row.heldAt}"
        is CartDisplayRow.Line -> "line:${row.line.lineId}"
    }

    @Test fun newRowsComeFirstAndHeldGroupsAreSortedBelowThem() {
        val lines = listOf(
            CartLine(lineId = "new", product = product, qty = 1.0, orderedAt = 0L),
            CartLine(
                lineId = "late",
                product = product,
                qty = 1.0,
                orderedAt = 1L,
                heldAt = "2027-01-02 00:39:00",
            ),
            CartLine(
                lineId = "early",
                product = product,
                qty = 1.0,
                orderedAt = 2L,
                heldAt = "2027-01-01 23:00:00",
            ),
        )

        val rows = cartDisplayRows(lines)
        assertEquals(
            listOf(
                "line:new",
                "header:2027-01-01 23:00:00",
                "line:early",
                "header:2027-01-02 00:39:00",
                "line:late",
            ),
            rows.map(::rowKey),
        )
    }

    @Test fun mergedNewAdditionResolvesAboveTheHeldLogs() {
        var lines = CartEngine.add(
            emptyList(),
            product,
            emptyList(),
            qty = 2.0,
            heldAt = "2027-01-02 00:39:00",
        )
        lines = CartEngine.add(lines, product, emptyList(), qty = 2.0)
        val targetId = lines.last().lineId
        lines = CartEngine.add(lines, product, emptyList(), qty = 1.0)

        val rows = cartDisplayRows(lines)
        val index = cartRevealIndex(rows, targetId)
        assertEquals(0, index)
        assertTrue(rows.drop(index + 1).any { it is CartDisplayRow.HeldHeader })
        val row = rows[index] as CartDisplayRow.Line
        assertEquals(targetId, row.line.lineId)
        assertEquals(3.0, row.line.qty, 0.001)
        assertEquals(-1, cartRevealIndex(rows, null))
    }
}
