package com.powerpos.mobile.domain

/**
 * Pure cart rules. A product with different add-on combinations is represented
 * by separate lines, mirroring PowerPOS-online's `productId:optionIds` item key.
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
     * Adds [qty] of a product + option combination. The same combination
     * increments the existing line; a different combination creates a new line.
     */
    fun add(
        lines: List<CartLine>,
        product: Product,
        options: List<OptionSnapshot>,
        qty: Double = 1.0,
        now: Long = System.currentTimeMillis(),
    ): List<CartLine> {
        require(qty > 0 && qty <= MAX_QTY) { "Quantity must be greater than zero." }
        val cleanQty = Money.round3(qty)
        val snapshots = options.distinctBy { it.id }.sortedBy { it.id }
        val key = selectionKey(product.id, snapshots.map { it.id })
        val existing = lines.indexOfFirst { it.comboKey == key }
        if (existing >= 0) {
            val current = lines[existing]
            val combined = Money.round3(current.qty + cleanQty)
            require(combined <= MAX_QTY) { "Quantity cannot exceed ${Money.quantity(MAX_QTY)}." }
            return lines.toMutableList().also {
                it[existing] = current.copy(
                    qty = combined,
                    options = snapshots,
                    orderedAt = minOf(current.orderedAt, now),
                )
            }
        }
        require(lines.size < MAX_LINES) { "A sale can contain at most $MAX_LINES lines." }
        return lines + CartLine(product = product, qty = cleanQty, options = snapshots, orderedAt = now)
    }

    fun setQuantity(lines: List<CartLine>, lineId: String, qty: Double): List<CartLine> {
        if (qty <= 0) return remove(lines, lineId)
        require(qty <= MAX_QTY) { "Quantity cannot exceed ${Money.quantity(MAX_QTY)}." }
        return lines.map {
            if (it.lineId == lineId) it.copy(qty = Money.round3(qty)) else it
        }
    }

    fun remove(lines: List<CartLine>, lineId: String): List<CartLine> =
        lines.filterNot { it.lineId == lineId }

    /**
     * Changes one line's add-ons. If that produces the same combination as
     * another line, the quantities are merged into that line.
     */
    fun changeOptions(
        lines: List<CartLine>,
        lineId: String,
        options: List<OptionSnapshot>,
    ): List<CartLine> {
        val line = lines.firstOrNull { it.lineId == lineId } ?: return lines
        val snapshots = options.distinctBy { it.id }.sortedBy { it.id }
        val newKey = selectionKey(line.product.id, snapshots.map { it.id })
        val other = lines.firstOrNull { it.lineId != lineId && it.comboKey == newKey }
        if (other == null) {
            return lines.map { if (it.lineId == lineId) it.copy(options = snapshots) else it }
        }
        val base = lines.filterNot { it.lineId == lineId }
        val qty = Money.round3(line.qty + other.qty)
        require(qty <= MAX_QTY) { "Quantity cannot exceed ${Money.quantity(MAX_QTY)}." }
        return base.map {
            if (it.lineId == other.lineId) {
                it.copy(
                    qty = qty,
                    options = snapshots,
                    orderedAt = minOf(it.orderedAt, line.orderedAt),
                )
            } else it
        }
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
            val key = selectionKey(line.product.id, refreshed.map { it.id })
            val duplicate = result.indexOfFirst { it.comboKey == key }
            if (duplicate >= 0) {
                val previous = result[duplicate]
                result[duplicate] = previous.copy(
                    qty = Money.round3(previous.qty + line.qty),
                    options = refreshed,
                    orderedAt = minOf(previous.orderedAt, line.orderedAt),
                )
            } else {
                result += line.copy(options = refreshed)
            }
        }
        return result
    }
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
