package com.powerpos.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import com.powerpos.mobile.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.CartLine
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.PriceTier
import com.powerpos.mobile.domain.Totals
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.theme.BrandDark
import com.powerpos.mobile.ui.theme.BrandSoft

/**
 * The current order. Used both as a fixed tablet panel and inside the phone
 * cart sheet, so the add-on-aware line rendering stays identical everywhere.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CartPanel(
    state: AppUiState,
    viewModel: PosViewModel,
    onEditAddOns: (CartLine) -> Unit,
    onCharge: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissRequest: (() -> Unit)? = null,
    sheetMode: Boolean = false,
) {
    val currency = state.shop?.currencySymbol ?: "฿"
    val totals = state.cartTotals
    var showHold by remember { mutableStateOf(false) }
    var showDiscount by remember { mutableStateOf(false) }
    var showClear by remember { mutableStateOf(false) }
    var quantityLine by remember { mutableStateOf<CartLine?>(null) }
    var cartMessage by remember(state.cart) { mutableStateOf<String?>(null) }
    val itemCount = Totals.itemCount(state.cart)
    val canDiscount = state.user?.canDiscount == true
    val hasNegativeNetQty = CartEngine.hasNegativeNetQty(state.cart)
    val billLines = CartEngine.groupedBillLines(state.cart)
    val rows = cartDisplayRows(state.cart)
    val sheetScrollState = rememberScrollState()
    val listState = rememberLazyListState()
    val revealRequester = remember { BringIntoViewRequester() }
    val decreaseLine: (CartLine) -> Unit = { line ->
        if (line.heldAt == null && line.qty > -CartEngine.MAX_QTY) {
            viewModel.setQuantity(line.lineId, line.qty - 1.0)
        }
    }
    val increaseLine: (CartLine) -> Unit = { line ->
        if (line.heldAt == null && line.qty < CartEngine.MAX_QTY) {
            viewModel.setQuantity(line.lineId, line.qty + 1.0)
        }
    }
    val voidHeldLine: (CartLine) -> Unit = { line -> viewModel.voidHeldLine(line.lineId) }

    LaunchedEffect(state.lastAddNonce, state.lastAddedLineId, sheetMode) {
        val targetId = state.lastAddedLineId ?: return@LaunchedEffect
        if (state.lastAddNonce == 0L) return@LaunchedEffect
        val targetIndex = cartRevealIndex(rows, targetId)
        if (targetIndex < 0) return@LaunchedEffect
        withFrameNanos { }
        if (sheetMode) {
            while (sheetScrollState.maxValue == 0) withFrameNanos { }
            revealRequester.bringIntoView()
        } else {
            while (listState.layoutInfo.totalItemsCount < rows.size) withFrameNanos { }
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo.firstOrNull { it.index == targetIndex }
            val fullyVisible = visible != null &&
                visible.offset >= 0 &&
                visible.offset + visible.size <= layout.viewportEndOffset
            if (!fullyVisible) listState.animateScrollToItem(targetIndex)
        }
    }

    Column(modifier = if (sheetMode) modifier.verticalScroll(sheetScrollState) else modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Current order", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (state.cart.isEmpty()) "Nothing added yet" else "${Money.quantity(itemCount)} item${if (itemCount == 1.0) "" else "s"} · ${state.cart.size} line${if (state.cart.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Pill(PriceTier.label(state.tier))
            if (state.cart.isNotEmpty()) {
                TextButton(onClick = { showClear = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) {
                    Text("Clear", color = BrandDark)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            (1..3).forEach { priceTier ->
                FilterChip(
                    selected = state.tier == priceTier,
                    onClick = { viewModel.setTier(priceTier) },
                    label = { Text(PriceTier.label(priceTier), style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (state.activeOrderNote.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BrandSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.EventNote, contentDescription = null, tint = BrandDark, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        state.activeOrderNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (state.cart.isEmpty()) {
            EmptyState(
                title = "Start the order",
                body = "Tap a product to add it. New items merge by product and add-ons; held bills stay as read-only logs.",
                icon = { Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                compact = true,
                modifier = if (sheetMode) Modifier.fillMaxWidth() else Modifier.weight(1f),
            )
        } else {
            if (sheetMode) {
                // A short landscape sheet has no room for an inner weighted list;
                // lay the lines out inside the sheet's single scroll container.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rows.forEach { row ->
                        when (row) {
                            is CartDisplayRow.HeldHeader -> HeldBillHeader(row.heldAt)
                            is CartDisplayRow.Line -> {
                                val line = row.line
                                CartLineCard(
                                    line = line,
                                    state = state,
                                    currency = currency,
                                    modifier = if (line.lineId == state.lastAddedLineId) {
                                        Modifier.bringIntoViewRequester(revealRequester)
                                    } else {
                                        Modifier
                                    },
                                    onEditAddOns = { onEditAddOns(line) },
                                    onQuantityTap = { quantityLine = line },
                                    onDecrease = { decreaseLine(line) },
                                    onIncrease = { increaseLine(line) },
                                    onRemove = { viewModel.removeLine(line.lineId) },
                                    onVoidHeld = { voidHeldLine(line) },
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        rows,
                        key = { index, row ->
                            when (row) {
                                is CartDisplayRow.HeldHeader -> "held-header-$index"
                                is CartDisplayRow.Line -> row.line.lineId
                            }
                        },
                    ) { _, row ->
                        when (row) {
                            is CartDisplayRow.HeldHeader -> HeldBillHeader(row.heldAt)
                            is CartDisplayRow.Line -> {
                                val line = row.line
                                CartLineCard(
                                    line = line,
                                    state = state,
                                    currency = currency,
                                    modifier = if (line.lineId == state.lastAddedLineId) {
                                        Modifier.bringIntoViewRequester(revealRequester)
                                    } else {
                                        Modifier
                                    },
                                    onEditAddOns = { onEditAddOns(line) },
                                    onQuantityTap = { quantityLine = line },
                                    onDecrease = { decreaseLine(line) },
                                    onIncrease = { increaseLine(line) },
                                    onRemove = { viewModel.removeLine(line.lineId) },
                                    onVoidHeld = { voidHeldLine(line) },
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 14.dp),
            ) {
                SummaryRow("Subtotal", Money.money(totals.subtotal, currency))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Discount",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (totals.discount > 0) {
                        Text(
                            "-${Money.money(totals.discount, currency)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandDark,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    TextButton(
                        onClick = { showDiscount = true },
                        enabled = canDiscount && state.cart.isNotEmpty(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(
                            when {
                                !canDiscount -> "Manager only"
                                totals.discount > 0 -> "Edit"
                                else -> "Add discount"
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                if ((state.shop?.serviceChargePercent ?: 0.0) > 0) {
                    SummaryRow(
                        "Service charge (${Money.quantity(state.shop?.serviceChargePercent ?: 0.0)}%)",
                        Money.money(totals.serviceCharge, currency),
                    )
                }
                if ((state.shop?.vatPercent ?: 0.0) > 0) {
                    SummaryRow(
                        "VAT (${Money.quantity(state.shop?.vatPercent ?: 0.0)}%)",
                        Money.money(totals.vatAmount, currency),
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 7.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                SummaryRow("Total", Money.money(totals.total, currency), emphasized = true)
                cartMessage?.let { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (state.shop?.kitchenPrinterEnabled == true) {
                    OutlinedButton(
                        onClick = { viewModel.printKitchen() },
                        enabled = state.cart.isNotEmpty() && !state.kitchenPrinting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (state.kitchenPrinting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Sending…")
                        } else {
                            Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send to kitchen")
                        }
                    }
                    state.kitchenMessage?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            when {
                                hasNegativeNetQty -> cartMessage =
                                    "A quantity correction is larger than the original quantity."
                                billLines.isEmpty() -> cartMessage =
                                    "The order does not contain any remaining items after corrections."
                                else -> {
                                    cartMessage = null
                                    showHold = true
                                }
                            }
                        },
                        enabled = state.cart.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.PauseCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Hold")
                    }
                    Button(
                        onClick = {
                            when {
                                hasNegativeNetQty -> cartMessage =
                                    "A quantity correction is larger than the original quantity."
                                billLines.isEmpty() -> cartMessage =
                                    "The order does not contain any remaining items after corrections."
                                else -> {
                                    cartMessage = null
                                    onCharge()
                                }
                            }
                        },
                        enabled = state.cart.isNotEmpty(),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Charge ${Money.money(totals.total, currency)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (onDismissRequest != null) {
                    TextButton(
                        onClick = onDismissRequest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                    ) { Text("Order more") }
                }
            }
        }
    }

    if (showHold) {
        HoldBillDialog(
            onConfirm = { note ->
                showHold = false
                viewModel.holdCart(note)
            },
            onDismiss = { showHold = false },
        )
    }
    if (showDiscount) {
        DiscountDialog(
            currency = currency,
            initial = state.discount,
            subtotal = totals.subtotal,
            onConfirm = {
                showDiscount = false
                viewModel.setDiscount(it)
            },
            onDismiss = { showDiscount = false },
        )
    }
    if (showClear) {
        ConfirmDialog(
            title = "Clear this order?",
            message = "Every line, including its add-ons, will be removed. Held bills are not affected.",
            confirmLabel = "Clear order",
            destructive = true,
            onConfirm = {
                showClear = false
                viewModel.clearCart()
            },
            onDismiss = { showClear = false },
        )
    }
    quantityLine?.let { line ->
        QuantityDialog(
            title = line.product.description,
            initial = line.qty,
            unit = line.product.unit,
            onConfirm = {
                viewModel.setQuantity(line.lineId, it)
                quantityLine = null
            },
            onDismiss = { quantityLine = null },
        )
    }
}

internal sealed interface CartDisplayRow {
    data class HeldHeader(val heldAt: String) : CartDisplayRow
    data class Line(val line: CartLine) : CartDisplayRow
}

internal fun cartRevealIndex(rows: List<CartDisplayRow>, lineId: String?): Int {
    if (lineId == null) return -1
    return rows.indexOfFirst { it is CartDisplayRow.Line && it.line.lineId == lineId }
}

internal fun cartDisplayRows(lines: List<CartLine>): List<CartDisplayRow> {
    val rows = mutableListOf<CartDisplayRow>()
    // New input stays above the hold separator so the last added row is directly
    // above the hold date/time, with the fixed held logs following underneath.
    lines.filter { it.heldAt == null }.forEach { rows += CartDisplayRow.Line(it) }
    val heldGroups = lines
        .filter { it.heldAt != null }
        .groupBy { it.heldAt!! }
        .toSortedMap()
    for ((heldAt, heldLines) in heldGroups) {
        rows += CartDisplayRow.HeldHeader(heldAt)
        heldLines.forEach { rows += CartDisplayRow.Line(it) }
    }
    return rows
}

@Composable
private fun HeldBillHeader(heldAt: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            "Held bill · $heldAt",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun CartLineCard(
    line: CartLine,
    state: AppUiState,
    currency: String,
    onEditAddOns: () -> Unit,
    onQuantityTap: () -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onRemove: () -> Unit,
    onVoidHeld: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canEditAddOns = (state.activeOptions[line.product.id]?.isNotEmpty() == true) || line.options.isNotEmpty()
    val held = line.heldAt != null
    val voided = line.voided
    val negative = line.qty < 0.0 && !voided
    val strike = if (voided) TextDecoration.LineThrough else TextDecoration.None
    val amountColor = when {
        voided -> MaterialTheme.colorScheme.error
        negative -> MaterialTheme.colorScheme.error
        else -> Color.Unspecified
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (negative) {
            lerp(MaterialTheme.colorScheme.surfaceVariant, Color(0xFFFF6B6B), 0.24f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        border = BorderStroke(
            1.dp,
            if (negative) Color(0xFFE57373) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(10.dp)) {
            ProductImage(
                path = line.product.imagePath,
                contentDescription = line.product.description,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp)),
                fallbackText = line.product.description,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            line.product.description,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = strike,
                            color = if (voided) MaterialTheme.colorScheme.error else Color.Unspecified,
                        )
                        if (line.options.isNotEmpty()) {
                            Text(
                                line.options.joinToString("\n") { "• ${it.label(currency)}" },
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                                color = if (voided) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                textDecoration = strike,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        } else if (!held && canEditAddOns) {
                            Text(
                                "No add-ons selected",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            Money.money(line.lineTotal(state.tier), currency),
                            style = MaterialTheme.typography.titleMedium,
                            color = amountColor,
                            textDecoration = strike,
                        )
                        Text(
                            "${Money.money(line.unitPrice(state.tier), currency)} each",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (voided) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = strike,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (held) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(start = 9.dp)
                                        .size(14.dp),
                                )
                                Text(
                                    Money.quantity(line.qty),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = amountColor,
                                    textDecoration = strike,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onDecrease,
                                    enabled = line.qty > -CartEngine.MAX_QTY,
                                    modifier = Modifier.size(34.dp),
                                ) { Icon(Icons.Outlined.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(16.dp)) }
                                Text(
                                    Money.quantity(line.qty),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (negative) MaterialTheme.colorScheme.error else Color.Unspecified,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(onClick = onQuantityTap)
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                )
                                IconButton(
                                    onClick = onIncrease,
                                    enabled = line.qty < CartEngine.MAX_QTY,
                                    modifier = Modifier.size(34.dp),
                                ) { Icon(Icons.Outlined.Add, contentDescription = "Increase quantity", modifier = Modifier.size(16.dp)) }
                            }
                        }
                    }
                    if (!held && canEditAddOns) {
                        TextButton(
                            onClick = onEditAddOns,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add-ons", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (held) {
                        if (!voided) {
                            IconButton(
                                onClick = onVoidHeld,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Void held item ${line.product.description}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    } else {
                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier.size(34.dp),
                        ) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove ${line.product.description}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp)) }
                    }
                }
            }
        }
    }
}
