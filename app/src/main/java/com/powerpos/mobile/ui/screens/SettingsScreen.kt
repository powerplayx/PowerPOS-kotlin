package com.powerpos.mobile.ui.screens

import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.powerpos.mobile.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.powerpos.mobile.BuildConfig
import com.powerpos.mobile.data.BackupZip
import com.powerpos.mobile.data.BackupZipResult
import com.powerpos.mobile.data.ShopLogo
import com.powerpos.mobile.domain.KitchenPrinter
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.PromptPay
import com.powerpos.mobile.domain.PriceTier
import com.powerpos.mobile.domain.SelfOrderLink
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.Pill
import com.powerpos.mobile.ui.components.ShopLogoImage
import com.powerpos.mobile.ui.i18n.AppLanguage
import com.powerpos.mobile.ui.i18n.LocalAppStrings
import com.powerpos.mobile.ui.theme.BrandSoft
import com.powerpos.mobile.ui.theme.EyebrowStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
fun SettingsScreen(state: AppUiState, viewModel: PosViewModel, modifier: Modifier = Modifier) {
    val shop = state.shop
    val user = state.user
    if (shop == null || user == null) return
    val isAdmin = user.isAdmin
    var name by remember(shop.id) { mutableStateOf(shop.name) }
    var address by remember(shop.id) { mutableStateOf(shop.address) }
    var phone by remember(shop.id) { mutableStateOf(shop.phone) }
    var email by remember(shop.id) { mutableStateOf(shop.email) }
    var receiptHeader by remember(shop.id) { mutableStateOf(shop.receiptHeader) }
    var receiptFooter by remember(shop.id) { mutableStateOf(shop.receiptFooter) }
    var currency by remember(shop.id) { mutableStateOf(shop.currencySymbol) }
    var vat by remember(shop.id) { mutableStateOf(Money.quantity(shop.vatPercent).replace(",", "")) }
    var service by remember(shop.id) { mutableStateOf(Money.quantity(shop.serviceChargePercent).replace(",", "")) }
    var quota by remember(shop.id) { mutableStateOf(shop.dailyBillQuota.toString()) }
    var negativeStock by remember(shop.id) { mutableStateOf(shop.allowNegativeStock) }
    var promptPayId by remember(shop.id) { mutableStateOf(shop.promptPayId) }
    var promptPayName by remember(shop.id) { mutableStateOf(shop.promptPayName) }
    var selfOrderUrl by remember(shop.id) { mutableStateOf(shop.selfOrderUrl) }
    var selfOrderEnabled by remember(shop.id) { mutableStateOf(shop.selfOrderEnabled) }
    var selfOrderError by remember(shop.id) { mutableStateOf<String?>(null) }
    var kitchenEnabled by remember(shop.id) { mutableStateOf(shop.kitchenPrinterEnabled) }
    var kitchenHosts by remember(shop.id) { mutableStateOf(shop.kitchenPrinterHosts) }
    var kitchenPort by remember(shop.id) { mutableStateOf(shop.kitchenPrinterPort.toString()) }
    var kitchenLabel by remember(shop.id) { mutableStateOf(shop.kitchenPrinterLabel) }
    var kitchenCodePage by remember(shop.id) { mutableStateOf(shop.kitchenPrinterCodePage.toString()) }
    var logoBytes by remember(shop.id) { mutableStateOf<ByteArray?>(null) }
    var removeLogo by remember(shop.id) { mutableStateOf(false) }
    var logoBusy by remember { mutableStateOf(false) }
    var logoError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var backupBusy by remember { mutableStateOf(false) }
    var zipBusy by remember { mutableStateOf(false) }
    var zipResult by remember { mutableStateOf<BackupZipResult?>(null) }
    var zipError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                logoBusy = true
                val result = withContext(Dispatchers.IO) {
                    runCatching { readLogoBytes(context, uri) }
                }
                logoBusy = false
                result.onSuccess { bytes ->
                    if (!isReadableLogo(bytes)) {
                        logoError = "That file is not an image PowerPOS can display."
                    } else {
                        logoBytes = bytes
                        removeLogo = false
                        logoError = null
                        error = null
                    }
                }.onFailure { failure ->
                    logoError = failure.message ?: "The selected image could not be read."
                }
            }
        }
    }
    val hasLogo = logoBytes != null || (!removeLogo && shop.imagePath.isNotBlank())
    val logoPath = if (logoBytes != null || removeLogo) "" else shop.imagePath

    fun shareBackup(result: BackupZipResult) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", result.file)
            val shopName = shop.name.trim().ifEmpty { "PowerPOS" }
            val share = Intent(Intent.ACTION_SEND).apply {
                type = BackupZip.MIME_TYPE
                putExtra(Intent.EXTRA_SUBJECT, "$shopName backup")
                putExtra(Intent.EXTRA_TEXT, "PowerPOS backup · ${result.fileName}")
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("PowerPOS backup ZIP", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(share, strings.t("Share ZIP")))
        }.onFailure {
            viewModel.notify("No app is available to share the backup.")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 16.dp, bottom = 14.dp),
        ) {
            Text("Shop settings", style = MaterialTheme.typography.headlineSmall)
            Text(
                "These values drive the register, receipts and reports on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!isAdmin) {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Only an Administrator can save shop settings. You can review them here and change the theme and language on this device.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            SettingsCard(
                icon = Icons.Outlined.Language,
                title = "LANGUAGE",
                modifier = Modifier.padding(top = 14.dp),
            ) {
                Text(
                    "Interface language",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.language == AppLanguage.EN,
                        onClick = { viewModel.setLanguage(AppLanguage.EN) },
                        label = { Text("English") },
                    )
                    FilterChip(
                        selected = state.language == AppLanguage.TH,
                        onClick = { viewModel.setLanguage(AppLanguage.TH) },
                        label = { Text("ไทย") },
                    )
                }
                Text(
                    "Changes the app's buttons, labels and messages. Product, category and shop text stays as entered.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            SettingsCard(
                icon = Icons.Outlined.Storefront,
                title = "SHOP DETAILS",
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Text(
                    "Shop logo",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Wide rectangle. PNG or JPG, up to 12 MB. Saved with Shop settings.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(Modifier.height(8.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (hasLogo) {
                        ShopLogoImage(
                            path = logoPath,
                            bytes = logoBytes,
                            contentDescription = "Shop logo",
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .fillMaxWidth()
                                .aspectRatio(10f / 3f),
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .fillMaxWidth()
                                .aspectRatio(10f / 3f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Outlined.Image,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(26.dp),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "No shop logo yet",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isAdmin && !saving && !logoBusy) {
                                logoError = null
                                logoPicker.launch("image/*")
                            }
                        },
                        enabled = isAdmin && !saving && !logoBusy,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (logoBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(if (hasLogo) "Change logo" else "Upload logo")
                    }
                    if (hasLogo) {
                        TextButton(
                            onClick = {
                                logoBytes = null
                                removeLogo = true
                                logoError = null
                                error = null
                            },
                            enabled = isAdmin && !saving && !logoBusy,
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
                        }
                    }
                }
                if (logoError != null) {
                    Text(
                        logoError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                } else if (logoBytes != null) {
                    Text(
                        "New logo ready. Save settings to apply it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                } else if (removeLogo && shop.imagePath.isNotBlank()) {
                    Text(
                        "Save settings to remove the logo.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                SettingsField("Shop name", name, { name = it; error = null }, enabled = isAdmin, modifier = Modifier.fillMaxWidth())
                SettingsField("Address", address, { address = it; error = null }, enabled = isAdmin, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsField("Phone", phone, { phone = it; error = null }, enabled = isAdmin, modifier = Modifier.weight(1f))
                    SettingsField("Receipt header", receiptHeader, { receiptHeader = it; error = null }, enabled = isAdmin, modifier = Modifier.weight(1f))
                }
                SettingsField("Email", email, { email = it; error = null }, enabled = isAdmin, keyboardType = KeyboardType.Email, modifier = Modifier.fillMaxWidth())
                SettingSwitch(
                    title = "Enable self order",
                    body = "Show the self-order QR on the pre-sale bill and brochure cover. Default is off. A valid Self-order URL is required.",
                    checked = selfOrderEnabled,
                    enabled = isAdmin,
                    onChange = { selfOrderEnabled = it; selfOrderError = null; error = null },
                )
                SettingsField("Self-order URL", selfOrderUrl, { selfOrderUrl = it; selfOrderError = null; error = null }, enabled = isAdmin, keyboardType = KeyboardType.Uri, modifier = Modifier.fillMaxWidth())
                if (selfOrderError != null) {
                    Text(
                        selfOrderError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 2.dp, bottom = 3.dp),
                    )
                } else {
                    Text(
                        "Customers can scan the QR on the pre-sale bill or brochure cover to open this link when self order is enabled. Paste the customer self-order link from PowerPOS-online, for example https://your-domain/PowerPOS/self-order.php?t=...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 3.dp),
                    )
                }
                SettingsField("Receipt footer", receiptFooter, { receiptFooter = it; error = null }, enabled = isAdmin, modifier = Modifier.fillMaxWidth())
                SettingsField("Currency symbol", currency, { currency = it; error = null }, enabled = isAdmin, modifier = Modifier.fillMaxWidth())
            }

            SettingsCard(
                icon = Icons.Outlined.Folder,
                title = "IMAGE BACKUP",
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Text(
                    "Download/PowerPOS",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "The shop logo (shoplogo.png) and shop settings (shopsetting.json) stay at the top level; each product photo is saved in its category folder using the import name barcode_description_qty_unit_price1_price2_price3.jpg from current product data. Working images stay private.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (backupBusy) return@OutlinedButton
                        backupBusy = true
                        viewModel.backupImages { backupBusy = false }
                    },
                    enabled = !backupBusy,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (backupBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Backing up…")
                    } else {
                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Back up images now")
                    }
                }
            }

            SettingsCard(
                icon = Icons.Outlined.FolderZip,
                title = "ZIP BACKUP",
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Text(
                    "Creates one ZIP file in Download/PowerPOS with the database (sales, products, stock, held bills, users and settings), every product photo, the shop logo and shopsetting.json. Keep it private; the file is not encrypted.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (zipBusy) return@OutlinedButton
                        zipBusy = true
                        zipError = null
                        viewModel.backupToZip { result ->
                            zipBusy = false
                            result.onSuccess { zipResult = it }
                                .onFailure {
                                    zipError = it.message ?: "The backup ZIP could not be created."
                                }
                        }
                    },
                    enabled = !zipBusy,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (zipBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Creating ZIP…")
                    } else {
                        Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Back up to ZIP")
                    }
                }
                if (zipError != null) {
                    Text(
                        zipError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (zipResult != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                zipResult!!.fileName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${BackupZip.sizeLabel(zipResult!!.sizeBytes)} · ${zipResult!!.productImages} " +
                                    (if (zipResult!!.productImages == 1) "photo" else "photos"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 1.dp),
                            )
                            TextButton(onClick = { shareBackup(zipResult!!) }) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share ZIP")
                            }
                        }
                    }
                }
            }

            SettingsCard(
                icon = Icons.Outlined.ReceiptLong,
                title = "CHARGES, QUOTA & STOCK",
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsField("VAT %", vat, { vat = it; error = null }, enabled = isAdmin, keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                    SettingsField("Service charge %", service, { service = it; error = null }, enabled = isAdmin, keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                }
                SettingsField("Daily bill quota", quota, { quota = it; error = null }, enabled = isAdmin, keyboardType = KeyboardType.Number, modifier = Modifier.fillMaxWidth())
                Text(
                    "Discount and service charge are calculated before VAT. Add-on prices are part of the item price before all three.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                SettingSwitch(
                    title = "Allow negative stock",
                    body = "Let cashiers sell more than the recorded quantity on hand.",
                    checked = negativeStock,
                    enabled = isAdmin,
                    onChange = { negativeStock = it },
                )
            }

            SettingsCard(
                icon = Icons.Outlined.AccountBalanceWallet,
                title = "PROMPTPAY",
                modifier = Modifier.padding(top = 12.dp),
            ) {
                SettingsField(
                    "PromptPay phone, national ID or e-wallet ID",
                    promptPayId,
                    { promptPayId = it; error = null },
                    enabled = isAdmin,
                    keyboardType = KeyboardType.Phone,
                    modifier = Modifier.fillMaxWidth(),
                )
                SettingsField("Account name (shown beside QR)", promptPayName, { promptPayName = it; error = null }, enabled = isAdmin, modifier = Modifier.fillMaxWidth())
                Text(
                    "Accepted examples: 0812345678, +66 81 234 5678, a 13-digit national ID or a 15-digit e-wallet ID. The QR is built and scanned offline.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SettingsCard(
                icon = Icons.Outlined.Print,
                title = "KITCHEN PRINTER",
                modifier = Modifier.padding(top = 12.dp),
            ) {
                SettingSwitch(
                    title = "Enable kitchen printing",
                    body = "Shows a Send to kitchen button in the open order. It prints the current items and leaves the sale and stock unchanged.",
                    checked = kitchenEnabled,
                    enabled = isAdmin,
                    onChange = { kitchenEnabled = it; error = null },
                )
                SettingsField(
                    "Printer IP address(es) or hostname(s)",
                    kitchenHosts,
                    { kitchenHosts = it; error = null },
                    enabled = isAdmin,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Separate multiple printers with commas or semicolons. Repeated hosts print extra copies.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsField(
                        "Port",
                        kitchenPort,
                        { kitchenPort = it; error = null },
                        enabled = isAdmin,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    SettingsField(
                        "Thai code page",
                        kitchenCodePage,
                        { kitchenCodePage = it; error = null },
                        enabled = isAdmin,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
                SettingsField(
                    "Printer label",
                    kitchenLabel,
                    { kitchenLabel = it; error = null },
                    enabled = isAdmin,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Text-only ESC/POS over raw TCP. Page 20 is Thai character code 42 on most 80 mm printers; change it only if Thai text prints incorrectly. No logos or images are sent to the kitchen printer.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (!isAdmin || saving || state.kitchenPrinting) return@OutlinedButton
                        error = null
                        viewModel.printKitchenTest(kitchenHosts, kitchenPort, kitchenLabel, kitchenCodePage)
                    },
                    enabled = isAdmin && !saving && !state.kitchenPrinting,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (state.kitchenPrinting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Sending…")
                    } else {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Test print")
                    }
                }
            }

            SettingsCard(
                icon = Icons.Outlined.SystemUpdate,
                title = "UPDATES",
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Installed version", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val available = state.update.available
                    if (available != null && !state.update.dialogOpen) {
                        Pill(
                            if (state.update.downloadedPath != null) "Update ${available.version} downloaded" else "Update ${available.version} available",
                            background = MaterialTheme.colorScheme.primaryContainer,
                            foreground = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                SettingSwitch(
                    title = "Check GitHub at launch",
                    body = "Looks for the newest published release and offers it when it is newer than this build.",
                    checked = state.autoUpdateCheck,
                    enabled = !state.update.checking && !state.update.downloading,
                    onChange = viewModel::setAutoUpdateCheck,
                    icon = Icons.Outlined.SystemUpdate,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.update.available != null && !state.update.dialogOpen) {
                        TextButton(onClick = viewModel::reopenUpdateDialog) {
                            Text(if (state.update.downloadedPath != null) "Finish update" else "View update")
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = { viewModel.checkForUpdates(manual = true) },
                        enabled = !state.update.checking && !state.update.downloading,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (state.update.checking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Checking…")
                        } else {
                            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Check now")
                        }
                    }
                }
                if (state.update.error != null && !state.update.dialogOpen) {
                    Text(
                        state.update.error,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    "Updates come from GitHub Releases. The APK is downloaded, checked for this app and a newer build, then Android's installer asks you to confirm.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            SettingsCard(
                icon = Icons.Outlined.Person,
                title = "THIS DEVICE & ACCOUNT",
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(14.dp), color = BrandSoft, modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(user.initials, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.fullName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${user.roleLabel} · ${user.username} · default ${PriceTier.label(user.priceTier)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::logout,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sign out")
                    }
                }
                SettingSwitch(
                    title = "Dark theme",
                    body = "Saved for this device and also available from the top bar.",
                    checked = state.darkTheme,
                    enabled = true,
                    onChange = { viewModel.toggleTheme() },
                    icon = if (state.darkTheme) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                )
            }
            if (error != null) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Text(
                        error!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            Text(
                "PowerPOS Kotlin ${BuildConfig.VERSION_NAME} · offline SQLite shop",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (isAdmin) "Changes are stored only on this device." else "Read-only for ${user.roleLabel}.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = {
                        if (saving || logoBusy || !isAdmin) return@Button
                        error = null
                        try {
                            if (name.isBlank()) throw IllegalArgumentException("Shop name is required.")
                            val vatValue = vat.trim().replace(",", "").toDoubleOrNull()
                                ?: throw IllegalArgumentException("VAT must be a number between 0 and 100.")
                            val serviceValue = service.trim().replace(",", "").toDoubleOrNull()
                                ?: throw IllegalArgumentException("Service charge must be a number between 0 and 100.")
                            if (vatValue !in 0.0..100.0) throw IllegalArgumentException("VAT must be between 0 and 100.")
                            if (serviceValue !in 0.0..100.0) throw IllegalArgumentException("Service charge must be between 0 and 100.")
                            val quotaValue = quota.trim().toIntOrNull()
                                ?: throw IllegalArgumentException("Daily bill quota must be a whole number.")
                            if (quotaValue < 1) throw IllegalArgumentException("Daily bill quota must be at least 1.")
                            if (promptPayId.isNotBlank() && PromptPay.parse(promptPayId) == null) {
                                throw IllegalArgumentException("Enter a valid PromptPay phone number, 13-digit national ID or 15-digit e-wallet ID.")
                            }
                            val kitchenHostsList = KitchenPrinter.parseHosts(kitchenHosts)
                            if (KitchenPrinter.hasInvalidHost(kitchenHostsList)) {
                                throw IllegalArgumentException("Enter only printer IP addresses or hostnames, separated by commas or semicolons.")
                            }
                            val kitchenPortValue = kitchenPort.trim().toIntOrNull()
                                ?: throw IllegalArgumentException("Kitchen printer port must be a whole number between 1 and 65535.")
                            if (kitchenPortValue !in 1..65535) {
                                throw IllegalArgumentException("Kitchen printer port must be a whole number between 1 and 65535.")
                            }
                            val kitchenCodePageValue = kitchenCodePage.trim().toIntOrNull()
                                ?: throw IllegalArgumentException("Thai code page must be a whole number between 0 and 255.")
                            if (kitchenCodePageValue !in 0..255) {
                                throw IllegalArgumentException("Thai code page must be a whole number between 0 and 255.")
                            }
                            if (kitchenEnabled && kitchenHostsList.isEmpty()) {
                                throw IllegalArgumentException("Enter at least one kitchen printer IP address or hostname.")
                            }
                            if (kitchenLabel.trim().length > KitchenPrinter.MAX_LABEL_LENGTH) {
                                throw IllegalArgumentException("Printer label must be 32 characters or fewer.")
                            }
                            val selfOrderUrlValue = try {
                                SelfOrderLink.normalize(selfOrderUrl)
                            } catch (exception: IllegalArgumentException) {
                                selfOrderError = exception.message ?: "Enter a valid self-order URL."
                                throw exception
                            }
                            if (selfOrderEnabled && selfOrderUrlValue.isEmpty()) {
                                val message = "Enter the self-order URL before enabling self order."
                                selfOrderError = message
                                throw IllegalArgumentException(message)
                            }
                            saving = true
                            val update = shop.copy(
                                name = name.trim(),
                                address = address.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                receiptHeader = receiptHeader.trim(),
                                receiptFooter = receiptFooter.trim(),
                                currencySymbol = currency.trim().ifBlank { "฿" },
                                vatPercent = Money.round2(vatValue),
                                serviceChargePercent = Money.round2(serviceValue),
                                dailyBillQuota = quotaValue,
                                allowNegativeStock = negativeStock,
                                promptPayId = promptPayId.trim(),
                                promptPayName = promptPayName.trim(),
                                selfOrderUrl = selfOrderUrlValue,
                                selfOrderEnabled = selfOrderEnabled,
                                kitchenPrinterEnabled = kitchenEnabled,
                                kitchenPrinterHosts = kitchenHostsList.joinToString(", "),
                                kitchenPrinterPort = kitchenPortValue,
                                kitchenPrinterLabel = kitchenLabel.trim().ifBlank { KitchenPrinter.DEFAULT_LABEL },
                                kitchenPrinterCodePage = kitchenCodePageValue,
                            )
                            viewModel.saveShop(update, logoBytes, removeLogo) { result ->
                                saving = false
                                result.onSuccess {
                                    logoBytes = null
                                    removeLogo = false
                                    logoError = null
                                    selfOrderError = null
                                    viewModel.notify("Shop settings saved.")
                                }.onFailure {
                                    error = it.message ?: "The shop settings could not be saved."
                                }
                            }
                        } catch (exception: Exception) {
                            saving = false
                            error = exception.message ?: "Check the shop settings."
                        }
                    },
                    enabled = isAdmin && !saving && !logoBusy,
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.height(44.dp),
                ) { Text(if (saving) "Saving…" else "Save settings") }
            }
        }
    }
}

private fun readLogoBytes(context: Context, uri: Uri): ByteArray {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalArgumentException("The selected image could not be read.")
    input.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > ShopLogo.MAX_UPLOAD_BYTES) {
                throw IllegalArgumentException("Choose an image smaller than 12 MB.")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}

private fun isReadableLogo(bytes: ByteArray): Boolean {
    if (bytes.isEmpty()) return false
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    return bounds.outWidth > 0 && bounds.outHeight > 0
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(title, style = EyebrowStyle, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(7.dp))
            content()
        }
    }
}

@Composable
private fun SettingsField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.padding(vertical = 3.dp),
    )
}

@Composable
private fun SettingSwitch(
    title: String,
    body: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp).size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
