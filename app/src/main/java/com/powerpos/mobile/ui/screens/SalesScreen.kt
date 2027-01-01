package com.powerpos.mobile.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import com.powerpos.mobile.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.EmptyState
import com.powerpos.mobile.ui.components.Pill
import com.powerpos.mobile.ui.components.StatCard
import com.powerpos.mobile.ui.theme.BrandSoft
import com.powerpos.mobile.ui.theme.Green
import com.powerpos.mobile.ui.theme.GreenSoft
import com.powerpos.mobile.ui.theme.Purple
import com.powerpos.mobile.ui.theme.PurpleSoft

@Composable
fun SalesScreen(state: AppUiState, viewModel: PosViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val currency = state.shop?.currencySymbol ?: "฿"
    var exporting by remember { mutableStateOf(false) }
    val averageToday = if (state.stats.bills > 0) Money.round2(state.stats.revenue / state.stats.bills) else 0.0

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Recent receipts", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Today's trading and every completed sale on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = {
                    if (exporting) return@OutlinedButton
                    exporting = true
                    viewModel.salesCsv { csv ->
                        exporting = false
                        if (csv != null) {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "PowerPOS sales export")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Export sales CSV")) }
                                .onFailure { viewModel.notify("No app is available to receive the CSV.") }
                        }
                    }
                },
                enabled = state.sales.isNotEmpty() && !exporting,
                shape = RoundedCornerShape(13.dp),
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (exporting) "Preparing…" else "CSV")
            }
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                StatCard(
                    label = "Today's revenue",
                    value = Money.money(state.stats.revenue, currency),
                    caption = "${state.stats.bills} completed bill${if (state.stats.bills == 1) "" else "s"}",
                    accent = Green,
                    modifier = Modifier.width(190.dp),
                )
            }
            item {
                StatCard(
                    label = "Average bill",
                    value = Money.money(averageToday, currency),
                    caption = "Based on today's sales",
                    accent = Purple,
                    modifier = Modifier.width(180.dp),
                )
            }
            item {
                StatCard(
                    label = "Held now",
                    value = "${state.stats.pendingCount}",
                    caption = "Pending bills on this shop",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(170.dp),
                )
            }
        }
        if (state.sales.isEmpty()) {
            EmptyState(
                title = "No completed sales yet",
                body = "Charge an order from the register and its receipt, add-ons included, will appear here. You can reopen any receipt, print it or share it.",
                icon = { Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                items(state.sales, key = { it.id }) { sale ->
                    Surface(
                        onClick = { viewModel.openSale(sale.id) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(13.dp),
                                color = if (sale.hasAddOns) BrandSoft else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.ReceiptLong,
                                        contentDescription = null,
                                        tint = if (sale.hasAddOns) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sale.receiptNo, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${sale.createdAt.take(16)} · ${sale.cashierName.ifBlank { "Staff" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${Money.quantity(sale.itemCount)} item${if (sale.itemCount == 1.0) "" else "s"} · ${Money.paymentLabel(sale.paymentMethod)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (sale.hasAddOns) {
                                        Spacer(Modifier.width(6.dp))
                                        Pill("Add-ons", background = GreenSoft, foreground = Green)
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                Money.money(sale.total, currency),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
