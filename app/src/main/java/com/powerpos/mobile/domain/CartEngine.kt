package com.powerpos.mobile.domain

/**
 * Pure cart rules. New (unheld) additions of the same product + add-ons merge
 * into one editable line. Items restored from a held bill stay one-to-one,
 * immutable, and keep their hold-date/time groups.
 */
object CartEngine {
    const val MAX_LINES = 100
    const val MAX_OPTIONS_PER_PRODUCT = 20
    const val MAX_OPTION_PRICE = 99_999_999.99
    const val MAX_QTY = 100_000.0

    fun selectionKey(productId: Long, optionIds: Collection<Long>): String =
        "$productId:${optionIds.distinct().sorted().joinToString(",")}"

    /** The editable new row that [add] would update for this product + option set. */
    fun newLineId(
        lines: List<CartLine>,
        productId: Long,
        optionIds: Collection<Long>,
    ): String? {
        val key = selectionKey(productId, optionIds)
        return lines.firstOrNull {
            it.heldAt == null && !it.voided && it.comboKey == key
        }?.lineId
    }

    /** Snapshots only active options and always sorts them by id for a stable key. */
    fun snapshot(options: List<ProductOption>): List<OptionSnapshot> =
        options.filter { it.active && it.id > 0 }
            .distinctBy { it.id }
            .sortedBy { it.id }
            .map { OptionSnapshot(it.id, it.name, Money.round2(it.price)) }

    /**
     * Adds [qty]. New lines merge with an existing unheld line of the same
     * combination. [heldAt] marks a line restored from a held bill, which is
     * always appended separately and may be voided without being removed.
     */
    fun add(
        lines: List<CartLine>,
        product: Product,
        options: List<OptionSnapshot>,
        qty: Double = 1.0,
        now: Long = System.currentTimeMillis(),
        heldAt: String? = null,
        voided: Boolean = false,
    ): List<CartLine> {
        val cleanQty = Money.round3(qty)
        require(cleanQty in -MAX_QTY..MAX_QTY) { "Quantity cannot exceed 100,000." }
        require(if (heldAt != null) cleanQty != 0.0 else cleanQty > 0) { "Quantity must be greater than zero." }
        val snapshots = options.distinctBy { it.id }.sortedBy { it.id }
        val key = selectionKey(product.id, snapshots.map { it.id })
        if (heldAt == null && !voided) {
            val existing = lines.indexOfFirst { it.heldAt == null && !it.voided && it.comboKey == key }
            if (existing >= 0) {
                val current = lines[existing]
                val combined = Money.round3(current.qty + cleanQty)
                require(combined in -MAX_QTY..MAX_QTY) { "Quantity cannot exceed ${Money.quantity(MAX_QTY)}." }
                return lines.toMutableList().also {
                    it[existing] = current.copy(
                        product = product,
                        qty = combined,
                        options = snapshots,
                        orderedAt = minOf(current.orderedAt, now),
                    )
                }
            }
        }
        require(lines.size < MAX_LINES) { "A sale can contain at most $MAX_LINES lines." }
        return lines + CartLine(
            product = product,
            qty = cleanQty,
            options = snapshots,
            orderedAt = now,
            heldAt = heldAt,
            voided = voided,
        )
    }

    fun setQuantity(lines: List<CartLine>, lineId: String, qty: Double): List<CartLine> {
        val line = lines.firstOrNull { it.lineId == lineId } ?: return lines
        // Held lines are immutable; corrections use new items.
        if (line.heldAt != null) return lines
        require(qty.isFinite() && qty in -MAX_QTY..MAX_QTY) { "Quantity cannot exceed ${Money.quantity(MAX_QTY)}." }
        return lines.map {
            if (it.lineId == lineId) it.copy(qty = Money.round3(qty)) else it
        }
    }

    /** Marks a held line as voided; the struck-through line stays as an audit log. */
    fun voidHeldLine(lines: List<CartLine>, lineId: String): List<CartLine> {
        val line = lines.firstOrNull { it.lineId == lineId } ?: return lines
        if (line.heldAt == null || line.voided) return lines
        return lines.map { if (it.lineId == lineId) it.copy(voided = true) else it }
    }

    fun remove(lines: List<CartLine>, lineId: String): List<CartLine> =
        lines.filterNot { it.lineId == lineId && it.heldAt == null }

    /** Changes a new line's add-ons, merging only with another unheld line. */
    fun changeOptions(
        lines: List<CartLine>,
        lineId: String,
        options: List<OptionSnapshot>,
    ): List<CartLine> {
        val line = lines.firstOrNull { it.lineId == lineId } ?: return lines
        if (line.heldAt != null) return lines
        val snapshots = options.distinctBy { it.id }.sortedBy { it.id }
        val newKey = selectionKey(line.product.id, snapshots.map { it.id })
        val other = lines.firstOrNull {
            it.lineId != lineId && it.heldAt == null && !it.voided && it.comboKey == newKey
        }
        if (other == null) {
            return lines.map { if (it.lineId == lineId) it.copy(options = snapshots) else it }
        }
        val base = lines.filterNot { it.lineId == lineId }
        val qty = Money.round3(line.qty + other.qty)
        require(qty in -MAX_QTY..MAX_QTY) { "Quantity cannot exceed ${Money.quantity(MAX_QTY)}." }
        return base.map {
            if (it.lineId == other.lineId) {
                it.copy(qty = qty, options = snapshots, orderedAt = minOf(it.orderedAt, line.orderedAt))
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
            val refreshed = if (line.options.isEmpty()) emptyList() else {
                val active = activeOptionsByProduct[line.product.id].orEmpty().associateBy { it.id }
                line.options.map { selected ->
                    val live = active[selected.id]
                        ?: throw IllegalArgumentException(
                            "An add-on for \"${line.product.description}\" is no longer available. " +
                                "Remove the item and add it again.",
                        )
                    OptionSnapshot(live.id, live.name, Money.round2(live.price))
                }
            }
            val updated = line.copy(options = refreshed)
            if (updated.heldAt != null || updated.voided) {
                result += updated
                continue
            }
            val duplicate = result.indexOfFirst {
                it.heldAt == null && !it.voided && it.comboKey == updated.comboKey
            }
            if (duplicate >= 0) {
                val previous = result[duplicate]
                val total = Money.round3(previous.qty + updated.qty)
                require(total in -MAX_QTY..MAX_QTY) { "Quantity cannot exceed ${Money.quantity(MAX_QTY)}." }
                result[duplicate] = previous.copy(
                    qty = total,
                    options = refreshed,
                    orderedAt = minOf(previous.orderedAt, updated.orderedAt),
                )
            } else {
                result += updated
            }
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
            if (line.voided) continue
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
