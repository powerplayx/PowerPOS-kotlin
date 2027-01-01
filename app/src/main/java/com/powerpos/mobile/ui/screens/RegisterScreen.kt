package com.powerpos.mobile.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.powerpos.mobile.ui.i18n.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.powerpos.mobile.BarcodeScannerActivity
import com.powerpos.mobile.domain.CartLine
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.ProductCode
import com.powerpos.mobile.domain.Totals
import com.powerpos.mobile.ui.AppUiState
import com.powerpos.mobile.ui.PosViewModel
import com.powerpos.mobile.ui.components.AddOnSheet
import com.powerpos.mobile.ui.components.BarcodeDialog
import com.powerpos.mobile.ui.components.CartPanel
import com.powerpos.mobile.ui.components.CheckoutDialog
import com.powerpos.mobile.ui.components.EmptyState
import com.powerpos.mobile.ui.components.Pill
import com.powerpos.mobile.ui.components.ProductImage
import com.powerpos.mobile.ui.components.stockColors
import com.powerpos.mobile.ui.theme.Brand
import com.powerpos.mobile.ui.theme.BrandSoft
import com.powerpos.mobile.ui.theme.Navy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    state: AppUiState,
    viewModel: PosViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var chooserProduct by remember { mutableStateOf<Product?>(null) }
    var editingLineId by remember { mutableStateOf<String?>(null) }
    var showBarcode by remember { mutableStateOf(false) }
    var showCart by remember { mutableStateOf(false) }
    var showCheckout by remember { mutableStateOf(false) }

    fun openProduct(product: Product) {
        if (state.activeOptions[product.id].orEmpty().isNotEmpty()) {
            editingLineId = null
            chooserProduct = product
        } else {
            viewModel.addToCart(product, emptyList(), 1.0)
        }
    }

    fun openLine(line: CartLine) {
        editingLineId = line.lineId
        chooserProduct = line.product
    }

    fun lookupProduct(raw: String): Product? {
        val code = ProductCode.normalize(raw)
        if (code.isEmpty()) return null
        val found = ProductCode.find(state.products, code)
        if (found == null) {
            viewModel.notify("No active product uses barcode \"${ProductCode.summarize(code)}\".")
        }
        return found
    }

    val scannerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        when (result.resultCode) {
            Activity.RESULT_OK -> {
                result.data?.getStringExtra(BarcodeScannerActivity.EXTRA_CODE)?.let { code ->
                    lookupProduct(code)?.let { found -> openProduct(found) }
                }
            }
            BarcodeScannerActivity.RESULT_MANUAL -> showBarcode = true
            else -> Unit
        }
    }
    fun openScanner() {
        scannerLauncher.launch(Intent(context, BarcodeScannerActivity::class.java))
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // The side cart needs vertical room for its summary and action buttons.
        // Short landscape screens (Honor X7) keep the product grid full width
        // and use the cart bottom bar/sheet instead.
        val wide = maxWidth >= 700.dp && maxHeight >= 600.dp
        val cartWidth = if (maxWidth >= 1000.dp) 400.dp else 344.dp
        if (wide) {
            Row(modifier = Modifier.fillMaxSize()) {
                RegisterContent(
                    state = state,
                    viewModel = viewModel,
                    wide = true,
                    onOpenProduct = { openProduct(it) },
                    onOpenCart = { showCart = true },
                    onBarcode = { openScanner() },
                    onLookupBarcode = { raw -> lookupProduct(raw)?.let { openProduct(it) } },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .width(cartWidth)
                        .fillMaxHeight(),
                ) {
                    CartPanel(
                        state = state,
                        viewModel = viewModel,
                        onEditAddOns = { openLine(it) },
                        onCharge = { showCheckout = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                RegisterContent(
                    state = state,
                    viewModel = viewModel,
                    wide = false,
                    onOpenProduct = { openProduct(it) },
                    onOpenCart = { showCart = true },
                    onBarcode = { openScanner() },
                    onLookupBarcode = { raw -> lookupProduct(raw)?.let { openProduct(it) } },
                    modifier = Modifier.fillMaxSize(),
                )
                AnimatedVisibility(
                    visible = state.cart.isNotEmpty(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    CartBar(state = state, onClick = { showCart = true })
                }
            }
        }
    }

    if (showCart) {
        ModalBottomSheet(
            onDismissRequest = { showCart = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            CartPanel(
                state = state,
                viewModel = viewModel,
                onEditAddOns = {
                    showCart = false
                    openLine(it)
                },
                onCharge = {
                    showCart = false
                    showCheckout = true
                },
                onDismissRequest = { showCart = false },
                sheetMode = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f),
            )
        }
    }

    if (showCheckout && state.cart.isNotEmpty()) {
        CheckoutDialog(
            state = state,
            onDismiss = { showCheckout = false },
            onConfirm = { method, paid, note ->
                showCheckout = false
                viewModel.checkout(method, paid, note)
            },
        )
    }

    if (showBarcode) {
        BarcodeDialog(
            onLookup = { code ->
                lookupProduct(code)?.let { found ->
                    showBarcode = false
                    openProduct(found)
                }
            },
            onDismiss = { showBarcode = false },
        )
    }

    val chooser = chooserProduct
    if (chooser != null) {
        val options = state.activeOptions[chooser.id].orEmpty()
        if (options.isNotEmpty()) {
            val line = editingLineId?.let { id -> state.cart.firstOrNull { it.lineId == id } }
            key(chooser.id, editingLineId) {
                AddOnSheet(
                    product = chooser,
                    options = options,
                    initialOptionIds = line?.options?.map { it.id }?.filter { id -> options.any { it.id == id } }.orEmpty(),
                    initialQty = line?.qty ?: 1.0,
                    tier = state.tier,
                    currency = state.shop?.currencySymbol ?: "฿",
                    editing = line != null,
                    qtyLocked = line?.heldAt != null,
                    onDismiss = {
                        chooserProduct = null
                        editingLineId = null
                    },
                    onConfirm = { ids, qty ->
                        val editId = editingLineId
                        chooserProduct = null
                        editingLineId = null
                        if (editId != null) viewModel.updateCartOptions(editId, ids, qty)
                        else viewModel.addToCart(chooser, ids, qty)
                    },
                )
            }
        }
    }
}

@Composable
private fun RegisterContent(
    state: AppUiState,
    viewModel: PosViewModel,
    wide: Boolean,
    onOpenProduct: (Product) -> Unit,
    onOpenCart: () -> Unit,
    onBarcode: () -> Unit,
    onLookupBarcode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currency = state.shop?.currencySymbol ?: "฿"
    val products = state.filteredProducts
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("Search, type or scan a barcode") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onLookupBarcode(state.searchQuery) }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Surface(
                onClick = onBarcode,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(54.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = "Scan barcode or QR", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item(key = "all") {
                FilterChip(
                    selected = state.categoryFilter == null,
                    onClick = { viewModel.setCategoryFilter(null) },
                    label = { Text("All · ${state.products.size}") },
                )
            }
            items(state.categories, key = { it.id }) { category ->
                FilterChip(
                    selected = state.categoryFilter == category.id,
                    onClick = { viewModel.setCategoryFilter(category.id) },
                    label = { Text(category.name) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(parseComposeColor(category.color)),
                        )
                    },
                )
            }
        }
        if (products.isEmpty()) {
            EmptyState(
                title = if (state.products.isEmpty()) "No products yet" else "No matching products",
                body = if (state.products.isEmpty()) {
                    "Add products from the Products & add-ons screen. You can set prices, stock and selectable add-ons there."
                } else {
                    "Try a different category or clear the search. Barcode entry also matches the product code."
                },
                icon = { Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 146.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = if (wide) 20.dp else 96.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                items(products, key = { it.id }) { product ->
                    ProductCard(
                        product = product,
                        optionCount = state.activeOptions[product.id]?.size ?: product.optionCount,
                        tier = state.tier,
                        currency = currency,
                        onClick = { onOpenProduct(product) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductCard(
    product: Product,
    optionCount: Int,
    tier: Int,
    currency: String,
    onClick: () -> Unit,
) {
    val (stockFg, stockBg) = stockColors(product.qty, product.lowStockLevel)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.16f),
            ) {
                ProductImage(
                    path = product.imagePath,
                    contentDescription = product.description,
                    fallbackText = product.description,
                    modifier = Modifier.fillMaxSize(),
                )
                Pill(
                    text = if (product.qty <= 0) "Out of stock" else "${Money.quantity(product.qty)} left",
                    background = stockBg,
                    foreground = stockFg,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                )
                if (optionCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = Navy.copy(alpha = 0.9f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "$optionCount add-on${if (optionCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp)) {
                Text(
                    product.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.heightIn(min = 40.dp),
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            Money.money(product.priceForTier(tier), currency),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (optionCount > 0) {
                            Text(
                                "Tap to choose",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (optionCount > 0) BrandSoft else MaterialTheme.colorScheme.primary,
                        contentColor = if (optionCount > 0) Brand else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (optionCount > 0) Icons.Outlined.Tune else Icons.Outlined.Add,
                                contentDescription = if (optionCount > 0) "Choose add-ons for ${product.description}" else "Add ${product.description}",
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartBar(state: AppUiState, onClick: () -> Unit) {
    val currency = state.shop?.currencySymbol ?: "฿"
    val total = state.cartTotals.total
    val count = Totals.itemCount(state.cart)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = RoundedCornerShape(14.dp), color = BrandSoft, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = Brand)
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("View order", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${Money.quantity(count)} item${if (count == 1.0) "" else "s"} · ${state.cart.size} line${if (state.cart.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Money.money(total, currency),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text("Tap to review", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun parseComposeColor(hex: String): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(Brand)
