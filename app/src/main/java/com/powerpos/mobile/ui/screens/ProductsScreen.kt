package com.powerpos.mobile.ui.screens

import android.content.ClipData
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.PriceTier
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.EmptyState
import com.powerpos.mobile.ui.components.Pill
import com.powerpos.mobile.ui.components.ProductImage
import com.powerpos.mobile.ui.components.SectionHeader
import com.powerpos.mobile.ui.components.stockColors
import com.powerpos.mobile.ui.i18n.LocalAppStrings
import com.powerpos.mobile.ui.theme.BrandSoft

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductsScreen(state: AppUiState, viewModel: PosViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Product?>(null) }
    var showCategories by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var exportingBrochure by remember { mutableStateOf(false) }
    val currency = state.shop?.currencySymbol ?: "฿"
    val filtered = state.products.filter {
        query.isBlank() || it.description.contains(query.trim(), ignoreCase = true) ||
            it.barcode.contains(query.trim(), ignoreCase = true) ||
            it.categoryName.contains(query.trim(), ignoreCase = true)
    }
    val addOnCount = state.activeOptions.values.sumOf { it.size }
    val canManage = state.user?.canManage == true

    fun shareBrochure(file: java.io.File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shopName = state.shop?.name?.trim().orEmpty()
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    if (shopName.isBlank()) "Product menu" else "$shopName product menu",
                )
                putExtra(Intent.EXTRA_TEXT, "Product menu · A4 PDF")
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("Product menu PDF", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(share, strings.t("Export brochure")))
        }.onFailure {
            viewModel.notify("No app is available to share the brochure.")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 4.dp),
        ) {
            SectionHeader(
                title = "Product catalogue",
                subtitle = "${state.products.size} products · $addOnCount active add-ons",
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (canManage) {
                    OutlinedButton(
                        onClick = { showImport = true },
                        shape = RoundedCornerShape(13.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Import folder")
                    }
                    OutlinedButton(
                        onClick = { showCategories = true },
                        shape = RoundedCornerShape(13.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Outlined.Category, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Categories")
                    }
                }
                OutlinedButton(
                    onClick = export@{
                        if (exportingBrochure) return@export
                        exportingBrochure = true
                        viewModel.exportBrochure { file ->
                            exportingBrochure = false
                            if (file != null) shareBrochure(file)
                        }
                    },
                    enabled = state.products.isNotEmpty() && !exportingBrochure,
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (exportingBrochure) "Preparing…" else "Export brochure")
                }
                if (canManage) {
                    Button(
                        onClick = {
                            editing = null
                            editorOpen = true
                        },
                        shape = RoundedCornerShape(13.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New product")
                    }
                }
            }
            if (!canManage) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Text(
                        "View only. An Administrator or Manager can edit products, add-ons and categories.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search name, barcode or category") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear product search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (filtered.isEmpty()) {
            EmptyState(
                title = if (state.products.isEmpty()) "Build your catalogue" else "No matching products",
                body = if (state.products.isEmpty()) {
                    "Add a product with its price and stock, then give it add-ons customers can choose at the register."
                } else {
                    "Try another search, or add a new product."
                },
                icon = { Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { product ->
                    ProductRow(
                        product = product,
                        options = state.activeOptions[product.id].orEmpty().map { it.name },
                        currency = currency,
                        onEdit = if (canManage) {
                            {
                                editing = product
                                editorOpen = true
                            }
                        } else null,
                    )
                }
            }
        }
    }

    if (editorOpen && canManage) {
        ProductEditorDialog(
            state = state,
            viewModel = viewModel,
            product = editing,
            onDismiss = { editorOpen = false },
        )
    }
    if (showCategories && canManage) {
        CategoryManagerDialog(state = state, viewModel = viewModel, onDismiss = { showCategories = false })
    }
    if (showImport && canManage) {
        FolderImportDialog(state = state, viewModel = viewModel, onDismiss = { showImport = false })
    }
}

@Composable
private fun ProductRow(
    product: Product,
    options: List<String>,
    currency: String,
    onEdit: (() -> Unit)?,
) {
    val (stockFg, stockBg) = stockColors(product.qty, product.lowStockLevel)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onEdit != null) { onEdit?.invoke() },
    ) {
        Row(
            modifier = Modifier.padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProductImage(
                path = product.imagePath,
                contentDescription = product.description,
                fallbackText = product.description,
                modifier = Modifier
                    .size(74.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    product.description,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(product.categoryName.ifBlank { "Uncategorised" }, product.barcode.ifBlank { "No barcode" }).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill(
                        if (product.qty <= 0) "Out of stock" else "${Money.quantity(product.qty)} ${product.unit} left".trim(),
                        background = stockBg,
                        foreground = stockFg,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        listOfNotNull(
                            "${PriceTier.label(1)} ${Money.money(product.price1, currency)}",
                            if (product.price2 > 0) "${PriceTier.label(2)} ${Money.money(product.price2, currency)}" else null,
                            if (product.price3 > 0) "${PriceTier.label(3)} ${Money.money(product.price3, currency)}" else null,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(8.dp), color = BrandSoft) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (options.isEmpty()) "No add-ons" else "${options.size} add-on${if (options.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (options.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            options.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            if (onEdit != null) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = "Edit ${product.description}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
