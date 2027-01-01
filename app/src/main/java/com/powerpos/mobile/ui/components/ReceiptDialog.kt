package com.powerpos.mobile.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.powerpos.mobile.ui.i18n.Text
import com.powerpos.mobile.ui.i18n.LocalAppStrings
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.powerpos.mobile.domain.EmailRecipients
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.PromptPay
import com.powerpos.mobile.domain.ReceiptEmail
import com.powerpos.mobile.domain.ReceiptFormatter
import com.powerpos.mobile.domain.ReceiptPaper
import com.powerpos.mobile.domain.SaleRecord
import com.powerpos.mobile.ui.theme.Green
import com.powerpos.mobile.ui.theme.GreenSoft
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sale-complete receipt with paper choice, HTML/text preview, copy, share, email PDF and Android print/PDF. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiptDialog(
    record: SaleRecord,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("powerpos", Context.MODE_PRIVATE) }
    var paper by remember { mutableStateOf(ReceiptPaper.fromKey(prefs.getString("receipt_paper", "80mm"))) }
    var htmlPreview by remember { mutableStateOf(prefs.getBoolean("receipt_preview_html", true)) }
    val currency = record.shop?.currencySymbol ?: "฿"
    val text = remember(record, paper) { ReceiptFormatter.text(record) }
    val logoPath = record.shop?.imagePath.orEmpty()
    val promptPayPayload = remember(record.shop?.promptPayId, record.total) {
        PromptPay.buildPayload(record.shop?.promptPayId, record.total)
    }
    val strings = LocalAppStrings.current

    var emailOpen by remember { mutableStateOf(false) }
    var emailInput by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var emailBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun toast(message: String) = Toast.makeText(context, strings.t(message), Toast.LENGTH_SHORT).show()

    fun launchEmail(addresses: List<String>, pdf: File) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdf)
            val message = ReceiptEmail.message(record)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_EMAIL, addresses.toTypedArray())
                putExtra(Intent.EXTRA_SUBJECT, message.subject)
                putExtra(Intent.EXTRA_TEXT, message.body)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("Receipt PDF", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val mailto = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
            val mailPackage = runCatching {
                context.packageManager
                    .resolveActivity(mailto, PackageManager.MATCH_DEFAULT_ONLY)
                    ?.activityInfo
                    ?.packageName
                    ?.takeUnless { it == "android" || it == context.packageName }
            }.getOrNull()
            if (mailPackage != null) {
                try {
                    context.startActivity(Intent(send).setPackage(mailPackage))
                    return
                } catch (_: Exception) {
                    // Fall back to the share sheet if this app cannot open the PDF.
                }
            }
            context.startActivity(Intent.createChooser(send, strings.t("Email receipt")))
        } catch (exception: Exception) {
            toast("No email app is available to send the receipt.")
        }
    }

    fun submitEmail() {
        if (emailBusy) return
        val parsed = EmailRecipients.parse(emailInput)
        val invalid = parsed.invalid.firstOrNull()
        when {
            invalid != null -> emailError = "Enter a valid email address: $invalid"
            parsed.addresses.isEmpty() -> emailError = "Enter at least one email address."
            else -> {
                emailOpen = false
                emailError = null
                emailBusy = true
                val addresses = parsed.addresses
                val directory = File(context.cacheDir, "receipts").apply { mkdirs() }
                val pdf = File(directory, ReceiptEmail.fileName(record))
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching { ReceiptPdfWriter(context).write(record, paper, pdf) }
                    }
                    emailBusy = false
                    if (result.isSuccess) {
                        launchEmail(addresses, pdf)
                    } else {
                        pdf.delete()
                        toast("The receipt PDF could not be created.")
                    }
                }
            }
        }
    }

    val printer = remember(context, strings) {
        ReceiptHtmlPrinter(context) { message -> toast(message) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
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
                    .heightIn(max = 780.dp),
            ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = CircleShape, color = GreenSoft, modifier = Modifier.size(46.dp)) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Green)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sale complete", style = MaterialTheme.typography.titleLarge)
                        Text(
                            record.receiptNo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            Money.money(record.total, currency),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            if (record.change > 0) "Change ${Money.money(record.change, currency)}" else Money.paymentLabel(record.paymentMethod),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close receipt")
                    }
                }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Paper", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ReceiptPaper.entries.forEach { option ->
                        FilterChip(
                            selected = paper == option,
                            onClick = {
                                paper = option
                                prefs.edit().putString("receipt_paper", option.key).apply()
                            },
                            label = { Text(option.label) },
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    FilterChip(
                        selected = htmlPreview,
                        onClick = {
                            htmlPreview = !htmlPreview
                            prefs.edit().putBoolean("receipt_preview_html", htmlPreview).apply()
                        },
                        label = { Text("HTML preview") },
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp),
                ) {
                    if (htmlPreview) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = androidx.compose.ui.graphics.Color.White,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            ReceiptHtmlPreview(
                                record = record,
                                paper = paper,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp)),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = androidx.compose.ui.graphics.Color.White,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (logoPath.isNotBlank()) {
                                        ShopLogoImage(
                                            path = logoPath,
                                            contentDescription = "Shop logo",
                                            modifier = Modifier
                                                .align(Alignment.CenterHorizontally)
                                                .padding(top = 12.dp)
                                                .widthIn(max = 240.dp)
                                                .fillMaxWidth(0.7f)
                                                .aspectRatio(10f / 3f),
                                            cornerRadius = 12.dp,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    Text(
                                        text = text,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = if (paper == ReceiptPaper.A4) 11.sp else 10.2.sp,
                                        lineHeight = if (paper == ReceiptPaper.A4) 16.sp else 14.5.sp,
                                        color = androidx.compose.ui.graphics.Color(0xFF16202A),
                                        modifier = Modifier
                                            .horizontalScroll(rememberScrollState())
                                            .padding(14.dp),
                                    )
                                    if (promptPayPayload != null) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            QrCode(payload = promptPayPayload, modifier = Modifier.size(126.dp))
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "PromptPay",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            val accountName = record.shop?.promptPayName.orEmpty()
                                            if (accountName.isNotBlank()) {
                                                Text(
                                                    accountName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Receipt ${record.receiptNo}")
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Share receipt")) }
                                .onFailure { toast("No app available to share the receipt.") }
                        }) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("PowerPOS receipt", text))
                            toast("Receipt copied.")
                        }) { Text("Copy text") }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            emailError = null
                            emailOpen = true
                        },
                        enabled = !emailBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (emailBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Preparing…", maxLines = 1)
                        } else {
                            Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Email PDF", maxLines = 1)
                        }
                    }
                    Button(
                        onClick = {
                            printer.print(record, paper)
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print / PDF")
                    }
                }
            }
            }
        }
    }

    if (emailOpen) {
        Dialog(
            onDismissRequest = { if (!emailBusy) emailOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        Text("Email receipt", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = {
                                emailInput = it
                                emailError = null
                            },
                            label = { Text("To") },
                            placeholder = { Text("name@example.com, second@example.com") },
                            supportingText = {
                                Text(
                                    emailError ?: "PDF attached · opens your email app · " +
                                        "separate emails with ; or ,",
                                )
                            },
                            isError = emailError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            maxLines = 4,
                            enabled = !emailBusy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = { emailOpen = false },
                                enabled = !emailBusy,
                            ) { Text("Cancel") }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { submitEmail() }) { Text("Create PDF") }
                        }
                    }
                }
            }
        }
    }
}
