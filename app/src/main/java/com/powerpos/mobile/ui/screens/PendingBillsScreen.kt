package com.powerpos.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import com.powerpos.mobile.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.PendingBill
import com.powerpos.mobile.domain.PriceTier
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.ConfirmDialog
import com.powerpos.mobile.ui.components.EmptyState
import com.powerpos.mobile.ui.components.Pill
import com.powerpos.mobile.ui.theme.BrandSoft
import com.powerpos.mobile.ui.theme.Green
import com.powerpos.mobile.ui.theme.GreenSoft

@Composable
fun PendingBillsScreen(state: AppUiState, viewModel: PosViewModel, modifier: Modifier = Modifier) {
    val currency = state.shop?.currencySymbol ?: "฿"
    var toDelete by remember { mutableStateOf<PendingBill?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Held bills", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Resume a bill to bring it back to the register with its add-ons intact.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Pill(
                "${state.pending.size} held",
                background = if (state.pending.isEmpty()) MaterialTheme.colorScheme.surfaceVariant else BrandSoft,
                foreground = if (state.pending.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = GreenSoft,
            contentColor = Green,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.padding(top = 1.dp).size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    "Resuming checks that every product and selected add-on is still active. A bill with a removed add-on stays here so you can inspect and delete it.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (state.pending.isEmpty()) {
            EmptyState(
                title = "No held bills",
                body = "Open an order on the register and choose Hold. Add a short note to identify the customer, or leave it blank to use the day's auto run number. Add-ons travel with each line.",
                icon = { Icon(Icons.Outlined.PauseCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.pending, key = { it.id }) { bill ->
                    PendingCard(
                        bill = bill,
                        currency = currency,
                        productNames = state.productNames.mapValues { it.value.description },
                        onResume = { viewModel.resumePending(bill.id) },
                        onDelete = { toDelete = bill },
                    )
                }
            }
        }
    }

    toDelete?.let { bill ->
        ConfirmDialog(
            title = "Delete held bill #${bill.displayNumber()}?",
            message = "The held items and their add-ons will be discarded. Completed sales are not affected.",
            confirmLabel = "Delete bill",
            destructive = true,
            onConfirm = {
                toDelete = null
                viewModel.deletePending(bill.id)
            },
            onDismiss = { toDelete = null },
        )
    }
}

@Composable
private fun PendingCard(
    bill: PendingBill,
    currency: String,
    productNames: Map<Long, String>,
    onResume: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill("Bill #${bill.displayNumber()}")
                Spacer(Modifier.width(8.dp))
                Pill(
                    PriceTier.label(bill.priceTier),
                    background = MaterialTheme.colorScheme.surfaceVariant,
                    foreground = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    bill.createdAt.take(16),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (bill.note.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BrandSoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.EventNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            bill.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "${Money.quantity(bill.itemCount)} item${if (bill.itemCount == 1.0) "" else "s"} · held by ${bill.cashierName.ifBlank { "Staff" }}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            bill.items.take(5).forEach { item ->
                val name = productNames[item.productId] ?: "Product #${item.productId}"
                val voided = item.voided
                val negative = item.qty < 0.0 && !voided
                val strike = if (voided) TextDecoration.LineThrough else TextDecoration.None
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (negative) {
                        lerp(MaterialTheme.colorScheme.surface, Color(0xFFFF6B6B), 0.24f)
                    } else {
                        Color.Transparent
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            Money.quantity(item.qty),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            textDecoration = strike,
                            color = when {
                                voided -> MaterialTheme.colorScheme.onSurfaceVariant
                                negative -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.width(38.dp),
                        )
                        Column {
                            Text(
                                name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = strike,
                                color = if (voided) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                            )
                            if (item.options.isNotEmpty()) {
                                Text(
                                    item.options.joinToString(" · ") { it.label(currency) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (voided) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                    textDecoration = strike,
                                )
                            }
                        }
                    }
                }
            }
            if (bill.items.size > 5) {
                Text(
                    "+ ${bill.items.size - 5} more line${if (bill.items.size - 5 == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 9.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        Money.money(bill.total, currency),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        if (bill.discount > 0) "After ${Money.money(bill.discount, currency)} discount · before service/VAT" else "Before service charge and VAT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(3.dp))
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Resume")
                }
            }
        }
    }
}

private fun PendingBill.displayNumber(): Long = if (runNumber > 0) runNumber.toLong() else id
