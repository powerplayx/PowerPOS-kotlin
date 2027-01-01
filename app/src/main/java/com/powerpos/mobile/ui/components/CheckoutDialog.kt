package com.powerpos.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.PreSaleBill
import com.powerpos.mobile.domain.PromptPay
import com.powerpos.mobile.domain.Shop
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.theme.BrandSoft
import com.powerpos.mobile.ui.theme.Green

/**
 * Payment sheet with order summary, cash change, local PromptPay QR and a
 * receipt note. The repository re-prices add-ons again when the sale is saved.
 */
@Composable
fun CheckoutDialog(
    state: AppUiState,
    onDismiss: () -> Unit,
    onConfirm: (method: String, paid: Double, note: String) -> Unit,
) {
    val currency = state.shop?.currencySymbol ?: "฿"
    val totals = state.cartTotals
    val billLines = CartEngine.groupedBillLines(state.cart)
    var method by remember { mutableStateOf("cash") }
    var paidText by remember { mutableStateOf(Money.inputMoney(totals.total)) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var preSaleBill by remember { mutableStateOf<PreSaleBill?>(null) }
    val paid = Money.parseMoney(paidText)
    val isCash = method == "cash"
    val difference = (paid ?: 0.0) - totals.total
    val promptPayPayload = if (method == "qr") PromptPay.buildPayload(state.shop?.promptPayId, totals.total) else null
    val methods = listOf(
        "cash" to "Cash",
        "card" to "Card",
        "qr" to "QR / PromptPay",
        "transfer" to "Bank transfer",
        "other" to "Other",
    )
    fun complete() {
        if (isCash) {
            val value = Money.parseMoney(paidText)
            if (value == null) {
                error = "Enter a valid amount received."
                return
            }
            if (value + 0.0001 < totals.total) {
                error = "The amount received is less than the total due."
                return
            }
            onConfirm(method, value, note)
        } else {
            onConfirm(method, totals.total, note)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                // Some Honor/HarmonyOS builds report no Dialog navigation-bar
                // inset even in edge-to-edge mode. Reserve the bar explicitly
                // so the action footer never sits behind the system buttons.
                .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 56.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(0.96f)
                    .heightIn(max = 760.dp),
            ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 10.dp, top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = RoundedCornerShape(14.dp), color = BrandSoft, modifier = Modifier.size(44.dp)) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Take payment", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Total due ${Money.money(totals.total, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close payment")
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                ) {
                    Text(
                        "ORDER SUMMARY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    billLines.forEach { line ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${Money.quantity(line.qty)} × ${line.product.description}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (line.options.isNotEmpty()) {
                                    Text(
                                        line.options.joinToString(" · ") { it.label(currency) },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    "${Money.money(line.unitPrice(state.tier), currency)} each",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                Money.money(line.lineTotal(state.tier), currency),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 10.dp, top = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            SummaryRow("Subtotal", Money.money(totals.subtotal, currency))
                            if (totals.discount > 0) {
                                SummaryRow("Discount", "-${Money.money(totals.discount, currency)}", labelColor = MaterialTheme.colorScheme.primary, valueColor = MaterialTheme.colorScheme.primary)
                            }
                            if (totals.serviceCharge > 0) {
                                SummaryRow("Service charge", Money.money(totals.serviceCharge, currency))
                            }
                            if (totals.vatAmount > 0) {
                                SummaryRow("VAT", Money.money(totals.vatAmount, currency))
                            }
                            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            SummaryRow("Total", Money.money(totals.total, currency), emphasized = true)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            preSaleBill = PreSaleBill(
                                shop = state.shop ?: Shop(),
                                cashierName = state.user?.fullName.orEmpty(),
                                priceTier = state.tier,
                                lines = billLines,
                                totals = totals,
                                createdAt = PreSaleBill.timestamp(),
                            )
                        },
                        enabled = state.cart.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pre-sale bill")
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("PAYMENT METHOD", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        methods.forEach { (value, label) ->
                            FilterChip(
                                selected = method == value,
                                onClick = {
                                    method = value
                                    error = null
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    if (isCash) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = paidText,
                            onValueChange = {
                                paidText = it
                                error = null
                            },
                            label = { Text("Amount received") },
                            prefix = { Text(currency) },
                            singleLine = true,
                            isError = paid != null && paid + 0.0001 < totals.total,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            when {
                                paid == null -> Text("Enter the cash received.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                difference < -0.0001 -> Text(
                                    "Short by ${Money.money(-difference, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                else -> Text(
                                    "Change ${Money.money(difference, currency)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Green,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { paidText = Money.inputMoney(totals.total); error = null }) { Text("Exact amount") }
                        }
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "The sale will be recorded as fully paid by ${Money.paymentLabel(method)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (method == "qr") {
                        Spacer(Modifier.height(10.dp))
                        if (promptPayPayload != null) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    QrCode(payload = promptPayPayload, modifier = Modifier.size(132.dp))
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("PromptPay", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            state.shop?.promptPayName?.takeIf { it.isNotBlank() } ?: "Scan to pay",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            Money.money(totals.total, currency),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            "QR is generated on this device and works offline.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                "Add a PromptPay ID in Shop settings to show a QR for this sale.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 255) note = it },
                        label = { Text("Receipt note (optional)") },
                        placeholder = { Text("e.g. Birthday order") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (error != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Cancel") }
                    Button(
                        onClick = { complete() },
                        modifier = Modifier
                            .weight(1.6f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.dp, MaterialTheme.colorScheme.primary),
                    ) { Text("Complete sale · ${Money.money(totals.total, currency)}", maxLines = 1) }
                }
            }
            }
        }
    }

    preSaleBill?.let { bill ->
        PreSaleBillDialog(bill = bill, onDismiss = { preSaleBill = null })
    }
}
