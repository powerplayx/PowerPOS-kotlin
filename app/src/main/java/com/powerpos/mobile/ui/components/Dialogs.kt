package com.powerpos.mobile.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.powerpos.mobile.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.ui.theme.Red

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (destructive) Red else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun HoldBillDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hold this bill", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    "Add a short note so the bill is easy to find in Pending bills. Add-ons stay with their lines.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 80) note = it },
                    label = { Text("Bill note (optional)") },
                    placeholder = { Text("e.g. Table 4, no rush") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${note.length}/80",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(note) }) { Text("Hold bill") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DiscountDialog(
    currency: String,
    initial: Double,
    subtotal: Double,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(if (initial > 0) Money.inputMoney(initial) else "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bill discount", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    "Subtotal ${Money.money(subtotal, currency)}. The discount is applied before service charge and VAT.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = { Text("Discount amount") },
                    prefix = { Text(currency) },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        val value = Money.parseMoney(text) ?: 0.0
                        if (value > subtotal) error = "The discount cannot be greater than the subtotal."
                        else onConfirm(value)
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.layout.Row {
                    listOf(5, 10, 20).forEach { percent ->
                        OutlinedButton(
                            onClick = { text = Money.inputMoney(Money.round2(subtotal * percent / 100.0)) },
                            modifier = Modifier.padding(end = 6.dp),
                        ) { Text("$percent%") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = Money.parseMoney(text)
                when {
                    value == null -> error = "Enter a valid amount, for example 20 or 20.50."
                    value > subtotal -> error = "The discount cannot be greater than the subtotal."
                    else -> onConfirm(value)
                }
            }) { Text("Apply discount") }
        },
        dismissButton = {
            if (initial > 0) TextButton(onClick = { onConfirm(0.0) }) { Text("Remove") }
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun QuantityDialog(
    title: String,
    initial: Double,
    unit: String,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(Money.quantity(initial).replace(",", "")) }
    var error by remember { mutableStateOf<String?>(null) }
    fun apply() {
        val value = text.trim().replace(",", "").toDoubleOrNull()
        when {
            value == null || !value.isFinite() -> error = "Enter a valid quantity."
            value <= 0 -> error = "Quantity must be greater than zero."
            value > 100000 -> error = "Quantity cannot exceed 100,000."
            else -> onConfirm(Money.round3(value))
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; error = null },
                label = { Text(if (unit.isBlank()) "Quantity" else "Quantity ($unit)") },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { apply() }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { apply() }) { Text("Set quantity") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun BarcodeDialog(
    onLookup: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add by barcode", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    "Type the barcode printed on the product or receipt. Camera scanning is not part of this rewrite; manual entry checks the same local catalogue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Barcode") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (code.isNotBlank()) onLookup(code.trim()) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onLookup(code.trim()) },
                enabled = code.isNotBlank(),
            ) { Text("Find product") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
