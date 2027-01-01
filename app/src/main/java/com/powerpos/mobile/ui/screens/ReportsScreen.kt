package com.powerpos.mobile.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingCartCheckout
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.powerpos.mobile.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.ShopReport
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.Pill
import com.powerpos.mobile.ui.components.StatCard
import com.powerpos.mobile.ui.components.SummaryRow
import com.powerpos.mobile.ui.theme.Amber
import com.powerpos.mobile.ui.theme.Blue
import com.powerpos.mobile.ui.theme.Green
import com.powerpos.mobile.ui.theme.Purple
import com.powerpos.mobile.ui.theme.Red

@Composable
fun ReportsScreen(state: AppUiState, viewModel: PosViewModel, modifier: Modifier = Modifier) {
    val currency = state.shop?.currencySymbol ?: "฿"
    val report = state.report
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 4.dp),
        ) {
            Text("Shop performance", style = MaterialTheme.typography.headlineSmall)
            Text(
                "See how add-ons contribute alongside sales, payment mix and stock.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(selected = state.reportPreset == "today", onClick = viewModel::loadTodayReport, label = { Text("Today") })
            FilterChip(selected = state.reportPreset == "7days", onClick = viewModel::loadLast7Report, label = { Text("Last 7 days") })
            FilterChip(selected = state.reportPreset == "month", onClick = viewModel::loadMonthReport, label = { Text("This month") })
            if (state.reportFrom.isNotBlank()) {
                Text(
                    "${state.reportFrom} → ${state.reportTo}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        if (report == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                    Text(
                        "Calculating the report…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            StatCard(
                                label = "Revenue",
                                value = Money.money(report.total, currency),
                                caption = "${report.bills} completed bill${if (report.bills == 1) "" else "s"}",
                                accent = Green,
                                modifier = Modifier.width(186.dp),
                            )
                        }
                        item {
                            StatCard(
                                label = "Items sold",
                                value = Money.quantity(report.items),
                                caption = "Total quantity across all lines",
                                accent = Blue,
                                modifier = Modifier.width(170.dp),
                            )
                        }
                        item {
                            StatCard(
                                label = "Average bill",
                                value = Money.money(report.averageBill, currency),
                                caption = "Revenue ÷ completed bills",
                                accent = Purple,
                                modifier = Modifier.width(176.dp),
                            )
                        }
                        item {
                            StatCard(
                                label = "Items with add-ons",
                                value = Money.quantity(report.itemsWithAddOns),
                                caption = "Quantity sold with at least one add-on",
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(196.dp),
                            )
                        }
                        item {
                            StatCard(
                                label = "Add-on item revenue",
                                value = Money.money(report.revenueWithAddOns, currency),
                                caption = "Line totals incl. base price and add-ons",
                                accent = Amber,
                                modifier = Modifier.width(220.dp),
                            )
                        }
                    }
                }
                item { BreakdownCard(report, currency) }
                item { DailyCard(report, currency) }
                item { PaymentsCard(report, currency) }
                item { TopProductsCard(report, currency) }
                item { LowStockCard(report) }
            }
        }
    }
}

@Composable
private fun ReportCard(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
            } else {
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

@Composable
private fun BreakdownCard(report: ShopReport, currency: String) {
    ReportCard(
        title = "Takings breakdown",
        subtitle = "From ${report.from} to ${report.to}",
    ) {
        SummaryRow("Subtotal", Money.money(report.subtotal, currency))
        if (report.discount > 0) SummaryRow("Discounts", "-${Money.money(report.discount, currency)}")
        if (report.serviceCharge > 0) SummaryRow("Service charge", Money.money(report.serviceCharge, currency))
        if (report.vatAmount > 0) SummaryRow("VAT", Money.money(report.vatAmount, currency))
        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        SummaryRow("Total collected", Money.money(report.total, currency), emphasized = true)
    }
}

@Composable
private fun DailyCard(report: ShopReport, currency: String) {
    ReportCard(title = "Sales by day", subtitle = "Completed bill totals in the selected range") {
        if (report.days.isEmpty()) {
            Text(
                "No completed sales in this range yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val max = report.days.maxOfOrNull { it.total }?.coerceAtLeast(0.01) ?: 1.0
            report.days.forEachIndexed { index, day ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        day.day.takeLast(5),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(40.dp),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((day.total / max).toFloat().coerceIn(0.02f, 1f))
                                .height(10.dp)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(5.dp)),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        Money.money(day.total, currency),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(88.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentsCard(report: ShopReport, currency: String) {
    ReportCard(title = "Payment mix", subtitle = "How customers paid in this period") {
        if (report.payments.isEmpty()) {
            Text(
                "No payments recorded yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val max = report.payments.maxOfOrNull { it.total }?.coerceAtLeast(0.01) ?: 1.0
            report.payments.forEach { payment ->
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            Money.paymentLabel(payment.method),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${payment.bills} bill${if (payment.bills == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            Money.money(payment.total, currency),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 5.dp)
                            .height(6.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(3.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((payment.total / max).toFloat().coerceIn(0.02f, 1f))
                                .height(6.dp)
                                .background(Green, RoundedCornerShape(3.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopProductsCard(report: ShopReport, currency: String) {
    ReportCard(title = "Top products", subtitle = "Ranked by revenue; add-on badges show lines carrying a chosen option") {
        if (report.topProducts.isEmpty()) {
            Text(
                "No product sales in this range yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            report.topProducts.forEachIndexed { index, product ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(
                                if (index == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(9.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (index == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            product.description,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Qty ${Money.quantity(product.quantity)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (product.optionQuantity > 0) {
                                Spacer(Modifier.width(6.dp))
                                Pill("With add-ons", background = MaterialTheme.colorScheme.primaryContainer, foreground = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text(
                        Money.money(product.revenue, currency),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun LowStockCard(report: ShopReport) {
    ReportCard(title = "Low stock", subtitle = "Active products at or below their configured low-stock level") {
        if (report.lowStock.isEmpty()) {
            Text(
                "All active products are above their low-stock level.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            report.lowStock.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${Money.quantityWithUnit(item.quantity, item.unit)} / ${Money.quantity(item.lowStockLevel)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.quantity <= 0) Red else Amber,
                    )
                }
            }
        }
    }
}
