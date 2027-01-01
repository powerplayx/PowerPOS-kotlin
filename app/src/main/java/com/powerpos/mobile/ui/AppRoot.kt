package com.powerpos.mobile.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import com.powerpos.mobile.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.powerpos.mobile.BuildConfig
import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.PriceTier
import com.powerpos.mobile.ui.components.ReceiptDialog
import com.powerpos.mobile.ui.components.ShopLogoImage
import com.powerpos.mobile.ui.components.UpdateDialog
import com.powerpos.mobile.ui.i18n.AppLanguage
import com.powerpos.mobile.ui.i18n.LocalAppStrings
import com.powerpos.mobile.ui.screens.LoginScreen
import com.powerpos.mobile.ui.screens.PendingBillsScreen
import com.powerpos.mobile.ui.screens.ProductsScreen
import com.powerpos.mobile.ui.screens.RegisterScreen
import com.powerpos.mobile.ui.screens.ReportsScreen
import com.powerpos.mobile.ui.screens.SalesScreen
import com.powerpos.mobile.ui.screens.SettingsScreen
import com.powerpos.mobile.ui.theme.Brand
import com.powerpos.mobile.ui.theme.BrandSoft
import com.powerpos.mobile.ui.theme.Navy
import kotlinx.coroutines.launch

@Composable
fun AppRoot(viewModel: PosViewModel, state: AppUiState) {
    val context = LocalContext.current
    val app = context.applicationContext as? PowerPosApp
    val snackbarHostState = remember { SnackbarHostState() }
    var crashReport by remember { mutableStateOf(app?.readLastCrash()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalAppStrings.current

    LaunchedEffect(viewModel, state.language) {
        viewModel.events.collect { message -> snackbarHostState.showSnackbar(strings.t(message)) }
    }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onAppResumed()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when {
            state.loading -> LoadingScreen()
            state.fatalError != null -> FatalScreen(state.fatalError)
            state.user == null -> LoginScreen(
                darkTheme = state.darkTheme,
                viewModel = viewModel,
                onToggleTheme = viewModel::toggleTheme,
                onToggleLanguage = viewModel::toggleLanguage,
                logoPath = state.shop?.imagePath.orEmpty(),
                shopName = state.shop?.name ?: "PowerPOS",
            )
            else -> MainScreen(state = state, viewModel = viewModel)
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    bottom = if (state.user != null && state.section == MainSection.REGISTER && state.cart.isNotEmpty()) 84.dp else 12.dp,
                ),
        )
    }

    state.receipt?.let { sale ->
        ReceiptDialog(record = sale, onDismiss = viewModel::dismissReceipt)
    }

    if (state.update.dialogOpen && state.update.available != null) {
        UpdateDialog(
            update = state.update,
            onDismiss = viewModel::dismissUpdateDialog,
            onDownload = viewModel::downloadUpdate,
            onInstall = viewModel::installDownloadedUpdate,
        )
    }

    crashReport?.let { report ->
        AlertDialog(
            onDismissRequest = {
                app?.clearLastCrash()
                crashReport = null
            },
            title = { Text("PowerPOS closed unexpectedly", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "The previous run stopped. This report helps identify the cause.\n\n${report.take(2400)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "PowerPOS Kotlin crash report")
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, "Share crash report")) }
                    app?.clearLastCrash()
                    crashReport = null
                }) { Text("Share") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("PowerPOS crash", report))
                        android.widget.Toast.makeText(context, strings.t("Crash report copied."), android.widget.Toast.LENGTH_SHORT).show()
                    }) { Text("Copy") }
                    TextButton(onClick = {
                        app?.clearLastCrash()
                        crashReport = null
                    }) { Text("Dismiss") }
                }
            },
        )
    }
}

@Composable
private fun LoadingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(shape = RoundedCornerShape(22.dp), color = Brand, modifier = Modifier.size(74.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("PowerPOS", color = Color.White, style = MaterialTheme.typography.headlineMedium)
        Text("Preparing your offline shop…", color = Color(0xFFABC0D0), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(22.dp))
        CircularProgressIndicator(color = Brand, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
    }
}

@Composable
private fun FatalScreen(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(shape = RoundedCornerShape(22.dp), color = Brand, modifier = Modifier.size(66.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("PowerPOS could not start", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            color = Color(0xFFFFB5A0),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun MainScreen(state: AppUiState, viewModel: PosViewModel) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(enabled = state.section != MainSection.REGISTER) {
        viewModel.selectSection(MainSection.REGISTER)
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            PosDrawer(
                state = state,
                viewModel = viewModel,
                onClose = { scope.launch { drawerState.close() } },
            )
        },
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                MainTopBar(
                    state = state,
                    viewModel = viewModel,
                    onMenu = { scope.launch { if (drawerState.isClosed) drawerState.open() else drawerState.close() } },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when (state.section) {
                    MainSection.REGISTER -> RegisterScreen(state, viewModel, Modifier.fillMaxSize())
                    MainSection.PENDING -> PendingBillsScreen(state, viewModel, Modifier.fillMaxSize())
                    MainSection.PRODUCTS -> ProductsScreen(state, viewModel, Modifier.fillMaxSize())
                    MainSection.SALES -> SalesScreen(state, viewModel, Modifier.fillMaxSize())
                    MainSection.REPORTS -> ReportsScreen(state, viewModel, Modifier.fillMaxSize())
                    MainSection.SETTINGS -> SettingsScreen(state, viewModel, Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun MainTopBar(state: AppUiState, viewModel: PosViewModel, onMenu: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(64.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onMenu) {
                Icon(Icons.Outlined.Menu, contentDescription = "Open navigation menu")
            }
            Column(modifier = Modifier.weight(1f).padding(start = 2.dp)) {
                Text(
                    (state.shop?.name ?: "PowerPOS").uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    state.section.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.section == MainSection.REGISTER) {
                Surface(
                    onClick = { viewModel.selectSection(MainSection.SALES) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            Money.money(state.stats.revenue, state.shop?.currencySymbol ?: "฿"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "${state.stats.bills} bill${if (state.stats.bills == 1) "" else "s"} today",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            IconButton(onClick = { viewModel.selectSection(MainSection.PENDING) }) {
                BadgedBox(
                    badge = {
                        if (state.stats.pendingCount > 0) {
                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                Text(if (state.stats.pendingCount > 99) "99+" else state.stats.pendingCount.toString())
                            }
                        }
                    },
                ) {
                    Icon(Icons.Outlined.PauseCircleOutline, contentDescription = "Pending bills")
                }
            }
            Surface(
                onClick = viewModel::toggleLanguage,
                shape = CircleShape,
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                Text(
                    if (state.language == AppLanguage.EN) "TH" else "EN",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                )
            }
            IconButton(onClick = viewModel::toggleTheme) {
                Icon(
                    if (state.darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = if (state.darkTheme) "Switch to light theme" else "Switch to dark theme",
                )
            }
        }
    }
}

private data class NavEntry(val section: MainSection, val icon: ImageVector)

@Composable
private fun PosDrawer(state: AppUiState, viewModel: PosViewModel, onClose: () -> Unit) {
    val logoPath = state.shop?.imagePath.orEmpty()
    val shopName = state.shop?.name ?: "PowerPOS"
    val entries = listOf(
        NavEntry(MainSection.REGISTER, Icons.Outlined.PointOfSale),
        NavEntry(MainSection.PENDING, Icons.Outlined.PauseCircleOutline),
        NavEntry(MainSection.PRODUCTS, Icons.Outlined.Inventory2),
        NavEntry(MainSection.SALES, Icons.Outlined.ReceiptLong),
        NavEntry(MainSection.REPORTS, Icons.Outlined.BarChart),
        NavEntry(MainSection.SETTINGS, Icons.Outlined.Settings),
    )
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.width(312.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .padding(vertical = 8.dp),
        ) {
            if (logoPath.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ShopLogoImage(
                        path = logoPath,
                        contentDescription = "$shopName logo",
                        modifier = Modifier
                            .width(210.dp)
                            .aspectRatio(10f / 3f),
                        cornerRadius = 18.dp,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Brand, modifier = Modifier.size(46.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column {
                        Text("PowerPOS", style = MaterialTheme.typography.titleLarge)
                        Text(
                            state.shop?.name ?: "Offline point of sale",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Keep the account and sign-out controls visible; let the six
            // navigation items use the remaining height and scroll if needed
            // (short landscape screens such as the Honor X7).
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
            ) {
                entries.forEach { entry ->
                    val pending = entry.section == MainSection.PENDING && state.stats.pendingCount > 0
                    NavigationDrawerItem(
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.section.title, modifier = Modifier.weight(1f))
                                if (pending) {
                                    Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                        Text(
                                            if (state.stats.pendingCount > 99) "99+" else state.stats.pendingCount.toString(),
                                        )
                                    }
                                }
                            }
                        },
                        selected = state.section == entry.section,
                        onClick = {
                            viewModel.selectSection(entry.section)
                            onClose()
                        },
                        icon = { Icon(entry.icon, contentDescription = null) },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.padding(vertical = 1.dp),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(BrandSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        state.user?.initials ?: "?",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.user?.fullName.orEmpty(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${state.user?.roleLabel ?: "Cashier"} · ${PriceTier.label(state.tier)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = {
                    onClose()
                    viewModel.logout()
                }) {
                    Icon(Icons.Outlined.Logout, contentDescription = "Sign out", tint = MaterialTheme.colorScheme.error)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 8.dp),
            ) {
                Text(
                    "Kotlin rewrite · ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Add-ons, cart, bills and sale history are stored locally in SQLite.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
