package com.powerpos.mobile.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.powerpos.mobile.BarcodeScannerActivity
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.OptionDraft
import com.powerpos.mobile.domain.OptionRules
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.ProductCode
import com.powerpos.mobile.domain.PriceTier
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.ConfirmDialog
import com.powerpos.mobile.ui.components.Pill
import com.powerpos.mobile.ui.components.ProductImage
import com.powerpos.mobile.ui.theme.BrandSoft
import com.powerpos.mobile.ui.theme.EyebrowStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Product editor with the add-on rows that correspond to PowerPOS-online's
 * product-edit screen. Existing option rows keep their ids on save; rows the
 * user removes are deactivated so pending bills can be validated.
 */
@Composable
fun ProductEditorDialog(
    state: AppUiState,
    viewModel: PosViewModel,
    product: Product?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shop = state.shop
    val currency = shop?.currencySymbol ?: "฿"
    val isNew = product == null
    val existingOptions = state.activeOptions[product?.id].orEmpty()
    val existingIds = existingOptions.map { it.id }.toSet()
    val optionRows = remember(product?.id) {
        mutableStateListOf<OptionDraft>().also { list ->
            list.addAll(existingOptions.map { OptionDraft(it.id, it.name, Money.inputMoney(it.price)) })
        }
    }

    var description by remember(product?.id) { mutableStateOf(product?.description.orEmpty()) }
    var barcode by remember(product?.id) { mutableStateOf(product?.barcode.orEmpty()) }
    var unit by remember(product?.id) { mutableStateOf(product?.unit.orEmpty()) }
    var categoryId by remember(product?.id) { mutableStateOf(product?.categoryId) }
    var stock by remember(product?.id) { mutableStateOf(Money.quantity(product?.qty ?: 0.0).replace(",", "")) }
    var lowStock by remember(product?.id) { mutableStateOf(Money.quantity(product?.lowStockLevel ?: 5.0).replace(",", "")) }
    var price1 by remember(product?.id) { mutableStateOf(Money.inputMoney(product?.price1 ?: 0.0)) }
    var price2 by remember(product?.id) { mutableStateOf(Money.inputMoney(product?.price2 ?: 0.0)) }
    var price3 by remember(product?.id) { mutableStateOf(Money.inputMoney(product?.price3 ?: 0.0)) }
    var cost by remember(product?.id) { mutableStateOf(Money.inputMoney(product?.cost ?: 0.0)) }
    var imageBytes by remember(product?.id) { mutableStateOf<ByteArray?>(null) }
    var removeImage by remember(product?.id) { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                when {
                    bytes == null -> error = "The selected image could not be read."
                    bytes.size > 12 * 1024 * 1024 -> error = "Choose an image smaller than 12 MB."
                    else -> {
                        val decoded = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                        if (decoded == null) error = "That file is not an image PowerPOS can display."
                        else {
                            imageBytes = bytes
                            removeImage = false
                            error = null
                        }
                    }
                }
            }
        }
    }
    val scanLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val code = ProductCode.normalize(
                result.data?.getStringExtra(BarcodeScannerActivity.EXTRA_CODE).orEmpty(),
            )
            if (ProductCode.isValid(code)) {
                barcode = code
                error = null
            } else {
                error = "Barcode must be 1-64 characters using letters, numbers, dots or dashes."
            }
        }
    }
    val previewBitmap: ImageBitmap? = remember(imageBytes) {
        imageBytes?.let { bytes -> runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull() }
    }
    val selectedCategoryName = state.categories.firstOrNull { it.id == categoryId }?.name ?: "Uncategorised"

    fun parseField(label: String, text: String): Double {
        val value = text.trim().replace(",", "").toDoubleOrNull()
        if (value == null || !value.isFinite()) throw IllegalArgumentException("$label must be a number.")
        return value
    }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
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
                    .widthIn(max = 820.dp)
                    .fillMaxWidth(0.97f)
                    .heightIn(max = 830.dp),
            ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = RoundedCornerShape(14.dp), color = BrandSoft, modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (isNew) Icons.Outlined.Inventory2 else Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isNew) "Add product" else "Edit product", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (isNew) "Create an item and the add-ons customers can choose."
                            else "Update prices, stock, photo and add-on choices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { if (!saving) onDismiss() }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close product editor")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(top = 10.dp, bottom = 12.dp),
                ) {
                    Text("BASICS", style = EyebrowStyle, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it; error = null },
                        label = { Text("Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = barcode,
                            onValueChange = { barcode = it; error = null },
                            label = { Text("Barcode") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        scanLauncher.launch(Intent(context, BarcodeScannerActivity::class.java))
                                    },
                                ) {
                                    Icon(
                                        Icons.Outlined.QrCodeScanner,
                                        contentDescription = "Scan barcode or QR",
                                    )
                                }
                            },
                            modifier = Modifier.weight(1.25f),
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it; error = null },
                            label = { Text("Unit") },
                            placeholder = { Text("plate") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(3.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { categoryMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        ) {
                            Icon(Icons.Outlined.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(selectedCategoryName, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = categoryMenu,
                            onDismissRequest = { categoryMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Uncategorised") },
                                onClick = { categoryId = null; categoryMenu = false },
                            )
                            state.categories.forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(category.name) },
                                    onClick = { categoryId = category.id; categoryMenu = false },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("PRICING & STOCK", style = EyebrowStyle, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Stock qty", stock, { stock = it; error = null }, Modifier.weight(1f))
                        NumberField("Low-stock level", lowStock, { lowStock = it; error = null }, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(PriceTier.label(1), price1, { price1 = it; error = null }, Modifier.weight(1f))
                        NumberField(PriceTier.label(2), price2, { price2 = it; error = null }, Modifier.weight(1f))
                        NumberField(PriceTier.label(3), price3, { price3 = it; error = null }, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Cost", cost, { cost = it; error = null }, Modifier.weight(1f))
                        Spacer(Modifier.weight(1f))
                    }
                    Text(
                        "${PriceTier.label(2)} and ${PriceTier.label(3)} fall back to ${PriceTier.label(1)} when set to 0.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 3.dp),
                    )

                    Spacer(Modifier.height(14.dp))
                    Text("PHOTO", style = EyebrowStyle, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(146.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            previewBitmap != null -> Image(
                                bitmap = previewBitmap,
                                contentDescription = "New product photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            product != null && !removeImage && product.imagePath.isNotBlank() -> ProductImage(
                                path = product.imagePath,
                                contentDescription = product.description,
                                fallbackText = description,
                                modifier = Modifier.fillMaxSize(),
                            )
                            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Outlined.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "No product photo",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { imagePicker.launch("image/*") },
                            shape = RoundedCornerShape(12.dp),
                        ) { Text(if (imageBytes != null || (product?.imagePath?.isNotBlank() == true && !removeImage)) "Change photo" else "Choose photo") }
                        if (imageBytes != null || (product?.imagePath?.isNotBlank() == true && !removeImage)) {
                            TextButton(onClick = {
                                imageBytes = null
                                removeImage = true
                            }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (imageBytes != null) "New photo" else if (removeImage) "Will be removed" else if (product?.imagePath?.isNotBlank() == true) "Saved photo" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ADD-ON OPTIONS", style = EyebrowStyle, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        Pill("${optionRows.size}/${CartEngine.MAX_OPTIONS_PER_PRODUCT}")
                    }
                    Text(
                        "Customers can tick any number of these when they add the item. Prices are added together and to the selected tier price.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Spacer(Modifier.height(7.dp))
                    if (optionRows.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "No add-on options yet. Add choices such as \"Extra shot\" or \"No sugar\" with an extra price.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    } else {
                        optionRows.forEachIndexed { index, row ->
                            key(index, row.id) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    OutlinedTextField(
                                        value = row.name,
                                        onValueChange = { value ->
                                            if (value.length <= 80) {
                                                optionRows[index] = row.copy(name = value)
                                                error = null
                                            }
                                        },
                                        label = { Text("Add-on name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.45f),
                                    )
                                    OutlinedTextField(
                                        value = row.priceText,
                                        onValueChange = { value ->
                                            optionRows[index] = row.copy(priceText = value)
                                            error = null
                                        },
                                        label = { Text("Extra") },
                                        prefix = { Text(currency) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(0.75f),
                                    )
                                    IconButton(
                                        onClick = {
                                            optionRows.removeAt(index)
                                            error = null
                                        },
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Remove add-on ${row.name.ifBlank { index + 1 }}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (optionRows.size < CartEngine.MAX_OPTIONS_PER_PRODUCT) {
                                optionRows.add(OptionDraft(0, "", "0.00"))
                            } else {
                                viewModel.notify("A product can have at most ${CartEngine.MAX_OPTIONS_PER_PRODUCT} add-ons.")
                            }
                        },
                        enabled = optionRows.size < CartEngine.MAX_OPTIONS_PER_PRODUCT,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Add add-on")
                    }
                    if (product != null) {
                        Text(
                            "Removing an add-on stops offering it at the register. Existing receipts keep its name and price, and held bills using it will ask to be rebuilt.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    if (error != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                        ) {
                            Text(
                                error!!,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (product != null) {
                        TextButton(
                            onClick = { confirmDelete = true },
                            enabled = !saving,
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Delete")
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { if (!saving) onDismiss() }, enabled = !saving) { Text("Cancel") }
                    Spacer(Modifier.width(5.dp))
                    Button(
                        onClick = {
                            if (saving || shop == null) return@Button
                            error = null
                            try {
                                val qty = parseField("Stock quantity", stock)
                                val low = parseField("Low-stock level", lowStock)
                                val p1 = parseField(PriceTier.label(1), price1)
                                val p2 = parseField(PriceTier.label(2), price2)
                                val p3 = parseField(PriceTier.label(3), price3)
                                val productCost = parseField("Cost", cost)
                                if (low < 0) throw IllegalArgumentException("Low-stock level cannot be negative.")
                                if (p1 < 0 || p2 < 0 || p3 < 0 || productCost < 0) throw IllegalArgumentException("Prices and cost cannot be negative.")
                                if (description.isBlank()) throw IllegalArgumentException("Product description is required.")
                                if (!shop.allowNegativeStock && qty < 0) throw IllegalArgumentException("Stock cannot be negative for this shop.")
                                val rows = optionRows.toList()
                                OptionRules.normalize(product?.id ?: 0, rows, existingIds)
                                val resolvedPath = if (removeImage) "" else product?.imagePath.orEmpty()
                                val update = Product(
                                    id = product?.id ?: 0,
                                    shopId = shop.id,
                                    categoryId = categoryId,
                                    barcode = barcode.trim(),
                                    description = description.trim(),
                                    qty = qty,
                                    unit = unit.trim(),
                                    lowStockLevel = low,
                                    price1 = p1,
                                    price2 = p2,
                                    price3 = p3,
                                    cost = productCost,
                                    imagePath = resolvedPath,
                                    imageFilename = if (resolvedPath.isEmpty()) "" else product?.imageFilename.orEmpty(),
                                    active = true,
                                )
                                saving = true
                                viewModel.saveProduct(update, rows, isNew, imageBytes) { result ->
                                    saving = false
                                    result.onSuccess {
                                        viewModel.notify(if (isNew) "Product added." else "Product updated.")
                                        onDismiss()
                                    }.onFailure {
                                        error = it.message ?: "The product could not be saved."
                                    }
                                }
                            } catch (exception: Exception) {
                                error = exception.message ?: "Check the product details."
                            }
                        },
                        enabled = !saving && shop != null,
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.height(44.dp),
                    ) {
                        Text(
                            when {
                                saving -> "Saving…"
                                isNew -> "Add product"
                                else -> "Save changes"
                            },
                        )
                    }
                }
            }
            }
        }
    }

    if (confirmDelete && product != null) {
        ConfirmDialog(
            title = "Delete \"${product.description}\"?",
            message = "The product and its add-ons disappear from the register. Held bills or reports that reference it keep their stored names, and the sale history is not changed.",
            confirmLabel = "Delete product",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                saving = true
                viewModel.deleteProduct(product.id) { result ->
                    saving = false
                    result.onSuccess {
                        viewModel.notify("Product deleted.")
                        onDismiss()
                    }.onFailure { error = it.message ?: "The product could not be deleted." }
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}
