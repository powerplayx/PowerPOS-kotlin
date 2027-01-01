package com.powerpos.mobile.domain

/**
 * Pure cart rules. Every add is its own cart line; only the final sale bill
 * groups identical product + add-on combinations.
 */
object CartEngine {
    const val MAX_LINES = 100
    const val MAX_OPTIONS_PER_PRODUCT = 20
    const val MAX_OPTION_PRICE = 99_999_999.99
    const val MAX_QTY = 100_000.0

    fun selectionKey(productId: Long, optionIds: Collection<Long>): String =
        "$productId:${optionIds.distinct().sorted().joinToString(",")}"

    /** Snapshots only active options and always sorts them by id for a stable key. */
    fun snapshot(options: List<ProductOption>): List<OptionSnapshot> =
        options.filter { it.active && it.id > 0 }
            .distinctBy { it.id }
            .sortedBy { it.id }
            .map { OptionSnapshot(it.id, it.name, Money.round2(it.price)) }

    /**
     * Adds [qty] as a new cart line. Identical combinations stay separate until
     * the final bill is grouped. [heldAt] marks a line restored from a held bill.
     */
    fun add(
        lines: List<CartLine>,
        product: Product,
        options: List<OptionSnapshot>,
        qty: Double = 1.0,
        now: Long = System.currentTimeMillis(),
        heldAt: String? = null,
    ): List<CartLine> {
        val cleanQty = Money.round3(qty)
        require(cleanQty in -MAX_QTY..MAX_QTY) { "Quantity cannot exceed 100,000." }
        require(if (heldAt != null) cleanQty != 0.0 else cleanQty > 0) { "Quantity must be greater than zero." }
        val snapshots = options.distinctBy { it.id }.sortedBy { it.id }
        require(lines.size < MAX_LINES) { "A sale can contain at most $MAX_LINES lines." }
        return lines + CartLine(
            product = product,
            qty = cleanQty,
            options = snapshots,
            orderedAt = now,
            heldAt = heldAt,
        )
    }

    fun setQuantity(lines: List<CartLine>, lineId: String, qty: Double): List<CartLine> {
        val line = lines.firstOrNull { it.lineId == lineId } ?: return lines
        // Held lines are read-only for quantity except for the minus correction.
        if (line.heldAt != null) return lines
        if (qty <= 0) return remove(lines, lineId)
        require(qty <= MAX_QTY) { "Quantity cannot exceed ${Money.quantity(MAX_QTY)}." }
        return lines.map {
            if (it.lineId == lineId) it.copy(qty = Money.round3(qty)) else it
        }
    }

    /**
     * Decreases a held line one step at a time. It may pass below zero so the
     * cashier can create a correction line; checkout validates net groups.
     */
    fun adjustHeldQuantity(lines: List<CartLine>, lineId: String, delta: Double): List<CartLine> {
        val line = lines.firstOrNull { it.lineId == lineId } ?: return lines
        if (line.heldAt == null || delta >= 0.0) return lines
        val next = Money.round3(line.qty + delta)
        require(next >= -MAX_QTY) { "Quantity cannot exceed ${Money.quantity(MAX_QTY)}." }
        return lines.map { if (it.lineId == lineId) it.copy(qty = next) else it }
    }

    fun remove(lines: List<CartLine>, lineId: String): List<CartLine> =
        lines.filterNot { it.lineId == lineId }

    /** Changes one line's add-ons without merging it into another cart line. */
    fun changeOptions(
        lines: List<CartLine>,
        lineId: String,
        options: List<OptionSnapshot>,
    ): List<CartLine> {
        val line = lines.firstOrNull { it.lineId == lineId } ?: return lines
        val snapshots = options.distinctBy { it.id }.sortedBy { it.id }
        return lines.map { if (it.lineId == lineId) it.copy(options = snapshots) else it }
    }

    fun clear(): List<CartLine> = emptyList()

    /** Re-applies current option prices after validating held bills. */
    fun refreshOptionSnapshots(
        lines: List<CartLine>,
        activeOptionsByProduct: Map<Long, List<ProductOption>>,
    ): List<CartLine> {
        val result = mutableListOf<CartLine>()
        for (line in lines) {
            if (line.options.isEmpty()) {
                result += line
                continue
            }
            val active = activeOptionsByProduct[line.product.id].orEmpty().associateBy { it.id }
            val refreshed = line.options.map { selected ->
                val live = active[selected.id]
                    ?: throw IllegalArgumentException(
                        "An add-on for \"${line.product.description}\" is no longer available. " +
                            "Remove the item and add it again.",
                    )
                OptionSnapshot(live.id, live.name, Money.round2(live.price))
            }
            result += line.copy(options = refreshed)
        }
        return result
    }

    /**
     * Groups identical product + add-on combinations for the payment summary,
     * pre-sale bill and completed sale. Cart lines remain separate. Zero groups
     * are dropped; negative groups remain for validation.
     */
    fun groupedBillLines(lines: List<CartLine>): List<CartLine> {
        val grouped = linkedMapOf<String, CartLine>()
        for (line in lines) {
            val existing = grouped[line.comboKey]
            grouped[line.comboKey] = if (existing == null) {
                line.copy(qty = Money.round3(line.qty))
            } else {
                existing.copy(qty = Money.round3(existing.qty + line.qty))
            }
        }
        return grouped.values.filter { kotlin.math.abs(it.qty) > 0.0005 }
    }

    fun hasNegativeNetQty(lines: List<CartLine>): Boolean =
        groupedBillLines(lines).any { it.qty < 0.0 }
}

/** Validation shared by the product editor and repository. */
object OptionRules {
    fun normalize(
        productId: Long,
        rows: List<OptionDraft>,
        existingIds: Set<Long>,
    ): List<ProductOption> {
        require(rows.size <= CartEngine.MAX_OPTIONS_PER_PRODUCT) {
            "A product can have at most ${CartEngine.MAX_OPTIONS_PER_PRODUCT} add-ons."
        }
        val seenNames = mutableSetOf<String>()
        val seenIds = mutableSetOf<Long>()
        val result = mutableListOf<ProductOption>()
        rows.forEachIndexed { index, row ->
            val name = row.name.trim()
            val rawPrice = row.priceText.trim()
            if (row.id <= 0 && name.isEmpty() && rawPrice.isEmpty()) return@forEachIndexed
            require(name.isNotEmpty()) { "Every add-on needs a name." }
            require(name.length <= 80) { "Add-on names must be 80 characters or fewer." }
            val nameKey = name.lowercase()
            require(seenNames.add(nameKey)) { "Add-on names must be unique on a product: \"$name\"." }
            val price = rawPrice.toDoubleOrNull()
                ?: throw IllegalArgumentException("The price for add-on \"$name\" must be a number.")
            require(price.isFinite() && price >= 0 && price <= CartEngine.MAX_OPTION_PRICE) {
                "The price for add-on \"$name\" must be zero or more."
            }
            if (row.id > 0) {
                require(row.id in existingIds) { "One of the add-ons could not be matched. Refresh and try again." }
                require(seenIds.add(row.id)) { "One of the add-ons could not be matched. Refresh and try again." }
            }
            result += ProductOption(
                id = if (row.id > 0) row.id else 0,
                productId = productId,
                name = name,
                price = Money.round2(price),
                sortOrder = index,
                active = true,
            )
        }
        return result
    }
}
