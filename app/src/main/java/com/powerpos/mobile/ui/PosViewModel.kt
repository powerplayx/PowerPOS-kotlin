package com.powerpos.mobile.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.powerpos.mobile.BuildConfig
import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.data.BackupZip
import com.powerpos.mobile.data.BackupZipResult
import com.powerpos.mobile.domain.Brochure
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.CartLine
import com.powerpos.mobile.domain.Category
import com.powerpos.mobile.domain.CategoryDeleteResult
import com.powerpos.mobile.domain.DayStats
import com.powerpos.mobile.domain.FolderImportReport
import com.powerpos.mobile.domain.FolderImportScan
import com.powerpos.mobile.domain.KitchenPrintResult
import com.powerpos.mobile.domain.KitchenPrinter
import com.powerpos.mobile.domain.KitchenTicket
import com.powerpos.mobile.domain.KitchenTicketFormatter
import com.powerpos.mobile.domain.KitchenTicketLine
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.OptionDraft
import com.powerpos.mobile.domain.OptionRules
import com.powerpos.mobile.domain.OptionSnapshot
import com.powerpos.mobile.domain.OrderTotals
import com.powerpos.mobile.domain.PendingBill
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.ProductOption
import com.powerpos.mobile.domain.SaleRecord
import com.powerpos.mobile.domain.SaleSummary
import com.powerpos.mobile.domain.Shop
import com.powerpos.mobile.domain.ShopReport
import com.powerpos.mobile.domain.Totals
import com.powerpos.mobile.domain.User
import com.powerpos.mobile.update.AvailableUpdate
import com.powerpos.mobile.update.UpdateCheck
import com.powerpos.mobile.update.UpdateException
import com.powerpos.mobile.update.UpdateManager
import com.powerpos.mobile.ui.components.BrochurePdfWriter
import com.powerpos.mobile.ui.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class MainSection(val title: String) {
    REGISTER("Point of Sale"),
    PENDING("Pending bills"),
    PRODUCTS("Products & add-ons"),
    SALES("Sales"),
    REPORTS("Reports"),
    SETTINGS("Shop settings"),
}

data class UpdateUiState(
    val checking: Boolean = false,
    val available: AvailableUpdate? = null,
    val dialogOpen: Boolean = false,
    val downloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
    val downloadedPath: String? = null,
    val pendingInstallPath: String? = null,
    val error: String? = null,
    val installMessage: String? = null,
) {
    val progress: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { (downloadedBytes.toFloat() / it).coerceIn(0f, 1f) }
}

data class AppUiState(
    val loading: Boolean = true,
    val fatalError: String? = null,
    val initialized: Boolean = false,
    val darkTheme: Boolean = false,
    val language: AppLanguage = AppLanguage.EN,
    val autoUpdateCheck: Boolean = true,
    val update: UpdateUiState = UpdateUiState(),
    val user: User? = null,
    val shop: Shop? = null,
    val categories: List<Category> = emptyList(),
    val products: List<Product> = emptyList(),
    val activeOptions: Map<Long, List<ProductOption>> = emptyMap(),
    val pending: List<PendingBill> = emptyList(),
    val sales: List<SaleSummary> = emptyList(),
    val stats: DayStats = DayStats(),
    val section: MainSection = MainSection.REGISTER,
    val cart: List<CartLine> = emptyList(),
    val lastAddedLineId: String? = null,
    val lastAddNonce: Long = 0L,
    val tier: Int = 1,
    val discount: Double = 0.0,
    val activeOrderNote: String = "",
    val kitchenPrinting: Boolean = false,
    val kitchenMessage: String? = null,
    val categoryFilter: Long? = null,
    val searchQuery: String = "",
    val report: ShopReport? = null,
    val reportFrom: String = "",
    val reportTo: String = "",
    val reportPreset: String = "today",
    val reportLoading: Boolean = false,
    val receipt: SaleRecord? = null,
) {
    val cartTotals: OrderTotals
        get() = Totals.compute(
            subtotal = Totals.subtotal(cart, tier),
            discount = discount,
            servicePercent = shop?.serviceChargePercent ?: 0.0,
            vatPercent = shop?.vatPercent ?: 0.0,
        )
    val filteredProducts: List<Product>
        get() {
            val query = searchQuery.trim().lowercase(Locale.US)
            return products.filter { product ->
                (categoryFilter == null || product.categoryId == categoryFilter) &&
                    (query.isEmpty() || product.description.lowercase(Locale.US).contains(query) ||
                        product.barcode.lowercase(Locale.US).contains(query))
            }
        }
    val productNames: Map<Long, Product> get() = products.associateBy { it.id }
}

private data class LoadedData(
    val shop: Shop?,
    val categories: List<Category>,
    val products: List<Product>,
    val activeOptions: Map<Long, List<ProductOption>>,
    val pending: List<PendingBill>,
    val sales: List<SaleSummary>,
    val stats: DayStats,
)

class PosViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PowerPosApp
    private val repo = app.repository
    private val prefs = application.getSharedPreferences("powerpos", 0)

    private val _state = MutableStateFlow(
        AppUiState(
            darkTheme = prefs.getBoolean("dark_theme", false),
            language = AppLanguage.fromKey(prefs.getString("language", "en")),
            autoUpdateCheck = prefs.getBoolean("auto_update_check", true),
        ),
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 24)
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            try {
                val rememberedId = prefs.getLong("user_id", 0L)
                val loaded = withContext(Dispatchers.IO) {
                    repo.initialize()
                    loadData()
                }
                val user = withContext(Dispatchers.IO) { if (rememberedId > 0) repo.getUser(rememberedId) else null }
                _state.update {
                    it.copy(
                        loading = false,
                        initialized = true,
                        user = user,
                        tier = user?.priceTier?.coerceIn(1, 3) ?: 1,
                        shop = loaded.shop,
                        categories = loaded.categories,
                        products = loaded.products,
                        activeOptions = loaded.activeOptions,
                        pending = loaded.pending,
                        sales = loaded.sales,
                        stats = loaded.stats,
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { repo.syncImagesToBackup() }
                }
                if (_state.value.autoUpdateCheck) checkForUpdates(manual = false)
            } catch (exception: Exception) {
                _state.update { it.copy(loading = false, initialized = true, fatalError = exception.message ?: "Unknown error") }
            }
        }
    }

    private fun loadData(): LoadedData {
        val shop = repo.getShop()
        val shopId = shop?.id ?: 0L
        val products = repo.getProducts(shopId)
        val categories = repo.getCategories(shopId)
        val activeOptions = repo.getActiveOptionsForProducts(products.map { it.id })
        return LoadedData(
            shop = shop,
            categories = categories,
            products = products,
            activeOptions = activeOptions,
            pending = repo.getPendingBills(shopId),
            sales = repo.getRecentSales(shopId, 60),
            stats = repo.getDayStats(shopId),
        )
    }

    private fun refreshData() {
        viewModelScope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) { loadData() }
                _state.update { current ->
                    val productsById = loaded.products.associateBy { it.id }
                    var message: String? = null
                    val baseCart = current.cart.mapNotNull { line ->
                        productsById[line.product.id]?.let { line.copy(product = it) }
                    }
                    if (baseCart.size != current.cart.size) message = "An item in the order is no longer available and was removed."
                    val repriced = try {
                        CartEngine.refreshOptionSnapshots(baseCart, loaded.activeOptions)
                    } catch (_: IllegalArgumentException) {
                        message = "An add-on in the order changed. Remove and re-add that item to set its options again."
                        baseCart
                    }
                    if (message != null) _events.tryEmit(message)
                    current.copy(
                        shop = loaded.shop,
                        categories = loaded.categories,
                        products = loaded.products,
                        activeOptions = loaded.activeOptions,
                        pending = loaded.pending,
                        sales = loaded.sales,
                        stats = loaded.stats,
                        cart = repriced,
                        discount = current.discount.coerceIn(0.0, Totals.subtotal(repriced, current.tier)),
                        categoryFilter = current.categoryFilter?.takeIf { id -> loaded.categories.any { it.id == id } },
                    )
                }
            } catch (exception: Exception) {
                _events.tryEmit(exception.message ?: "The shop data could not be refreshed.")
            }
        }
    }

    // ------------------------------------------------------------- account/theme ---

    fun login(username: String, password: String) {
        if (username.isBlank()) {
            _events.tryEmit("Enter your username.")
            return
        }
        viewModelScope.launch {
            val user = withContext(Dispatchers.IO) { repo.authenticate(username, password) }
            if (user == null) {
                _events.tryEmit("Wrong username or password.")
                return@launch
            }
            prefs.edit().putLong("user_id", user.id).apply()
            _state.update {
                it.copy(
                    user = user,
                    tier = user.priceTier.coerceIn(1, 3),
                    section = MainSection.REGISTER,
                    cart = emptyList(),
                    discount = 0.0,
                    activeOrderNote = "",
                    kitchenMessage = null,
                    categoryFilter = null,
                    searchQuery = "",
                    receipt = null,
                )
            }
            refreshData()
        }
    }

    fun logout() {
        prefs.edit().remove("user_id").apply()
        _state.update {
            it.copy(
                user = null,
                cart = emptyList(),
                discount = 0.0,
                activeOrderNote = "",
                kitchenMessage = null,
                section = MainSection.REGISTER,
                receipt = null,
                report = null,
                reportPreset = "today",
                categoryFilter = null,
                searchQuery = "",
            )
        }
    }

    fun toggleTheme() {
        val next = !_state.value.darkTheme
        prefs.edit().putBoolean("dark_theme", next).apply()
        _state.update { it.copy(darkTheme = next) }
    }

    fun setLanguage(language: AppLanguage) {
        if (_state.value.language == language) return
        prefs.edit().putString("language", language.key).apply()
        _state.update { it.copy(language = language) }
    }

    fun toggleLanguage() {
        setLanguage(if (_state.value.language == AppLanguage.EN) AppLanguage.TH else AppLanguage.EN)
    }

    fun selectSection(section: MainSection) {
        _state.update { it.copy(section = section) }
        when (section) {
            MainSection.REPORTS -> loadReportForPreset(_state.value.reportPreset)
            MainSection.PENDING, MainSection.PRODUCTS, MainSection.SALES, MainSection.SETTINGS, MainSection.REGISTER -> Unit
        }
    }

    fun setCategoryFilter(id: Long?) = _state.update { it.copy(categoryFilter = id) }
    fun setSearchQuery(query: String) = _state.update { it.copy(searchQuery = query) }
    fun notify(message: String) { _events.tryEmit(message) }

    // -------------------------------------------------------------------- cart ---

    fun addToCart(product: Product, optionIds: Collection<Long>, qty: Double = 1.0) {
        val options = selectSnapshots(product.id, optionIds)
        if (options == null) {
            _events.tryEmit("An add-on for \"${product.description}\" is no longer available.")
            return
        }
        try {
            _state.update { current ->
                val updated = CartEngine.add(current.cart, product, options, qty)
                val targetId = CartEngine.newLineId(updated, product.id, options.map { it.id })
                current.copy(
                    cart = updated,
                    lastAddedLineId = targetId,
                    lastAddNonce = current.lastAddNonce + 1L,
                    kitchenMessage = null,
                )
            }
        } catch (exception: IllegalArgumentException) {
            _events.tryEmit(exception.message ?: "The item could not be added.")
        }
    }

    fun updateCartOptions(lineId: String, optionIds: Collection<Long>, qty: Double? = null) {
        val line = _state.value.cart.firstOrNull { it.lineId == lineId } ?: return
        val options = selectSnapshots(line.product.id, optionIds)
        if (options == null) {
            _events.tryEmit("An add-on for \"${line.product.description}\" is no longer available.")
            return
        }
        try {
            _state.update { current ->
                var changed = CartEngine.changeOptions(current.cart, lineId, options)
                if (qty != null && line.heldAt == null) {
                    val key = CartEngine.selectionKey(line.product.id, options.map { it.id })
                    val target = changed.firstOrNull { it.comboKey == key && it.heldAt == null }
                    if (target != null) {
                        // When a new line merges into another new line, replace only
                        // this line's quantity contribution.
                        val desired = if (target.lineId == lineId) qty
                        else Money.round3(target.qty - line.qty + qty)
                        changed = CartEngine.setQuantity(changed, target.lineId, desired)
                    }
                }
                current.copy(cart = changed, kitchenMessage = null)
            }
        } catch (exception: IllegalArgumentException) {
            _events.tryEmit(exception.message ?: "The add-ons could not be changed.")
        }
    }

    private fun selectSnapshots(productId: Long, optionIds: Collection<Long>): List<OptionSnapshot>? {
        val active = _state.value.activeOptions[productId].orEmpty().associateBy { it.id }
        val ids = optionIds.distinct().sorted()
        if (ids.size > CartEngine.MAX_OPTIONS_PER_PRODUCT) {
            _events.tryEmit("Choose no more than ${CartEngine.MAX_OPTIONS_PER_PRODUCT} add-ons for one item.")
            return null
        }
        if (ids.any { it !in active }) return null
        return ids.map { id ->
            val option = active.getValue(id)
            OptionSnapshot(option.id, option.name, option.price)
        }
    }

    fun setQuantity(lineId: String, qty: Double) {
        _state.update { it.copy(cart = CartEngine.setQuantity(it.cart, lineId, qty), kitchenMessage = null) }
        clampDiscount()
    }

    fun voidHeldLine(lineId: String) {
        _state.update { it.copy(cart = CartEngine.voidHeldLine(it.cart, lineId), kitchenMessage = null) }
        clampDiscount()
    }

    fun removeLine(lineId: String) {
        _state.update { it.copy(cart = CartEngine.remove(it.cart, lineId), kitchenMessage = null) }
        clampDiscount()
    }

    fun clearCart() {
        _state.update {
            it.copy(
                cart = emptyList(),
                lastAddedLineId = null,
                discount = 0.0,
                activeOrderNote = "",
                kitchenMessage = null,
            )
        }
    }

    fun setTier(tier: Int) {
        _state.update { it.copy(tier = tier.coerceIn(1, 3)) }
        clampDiscount()
    }

    fun setDiscount(amount: Double) {
        val user = _state.value.user
        if (user == null || !user.canDiscount) {
            _events.tryEmit("Your account is not allowed to apply discounts.")
            return
        }
        val subtotal = Totals.subtotal(_state.value.cart, _state.value.tier)
        _state.update { it.copy(discount = amount.coerceIn(0.0, subtotal)) }
    }

    private fun clampDiscount() {
        _state.update { current ->
            val subtotal = Totals.subtotal(current.cart, current.tier)
            current.copy(discount = current.discount.coerceIn(0.0, subtotal))
        }
    }

    // ---------------------------------------------------------------- pending/checkout ---

    fun holdCart(note: String) {
        val current = _state.value
        val user = current.user ?: return
        val shop = current.shop ?: return
        val billLines = CartEngine.groupedBillLines(current.cart)
        if (billLines.isEmpty()) {
            _events.tryEmit("The order does not contain any remaining items after corrections.")
            return
        }
        if (billLines.any { it.qty < 0.0 }) {
            _events.tryEmit("A quantity correction is larger than the original quantity.")
            return
        }
        viewModelScope.launch {
            try {
                val bill = withContext(Dispatchers.IO) {
                    repo.holdBill(shop.id, user.id, current.tier, current.cart, current.discount, note)
                }
                _state.update {
                    it.copy(cart = emptyList(), discount = 0.0, activeOrderNote = "", kitchenMessage = null)
                }
                _events.tryEmit("Bill held. Resume it from Pending bills.")
                refreshData()
            } catch (exception: Exception) {
                _events.tryEmit(exception.message ?: "The bill could not be held.")
            }
        }
    }

    fun resumePending(id: Long) {
        val current = _state.value
        val shop = current.shop ?: return
        val pendingBill = current.pending.firstOrNull { it.id == id }
        if (pendingBill != null && current.cart.size + pendingBill.items.size > CartEngine.MAX_LINES) {
            _events.tryEmit("A sale can contain at most ${CartEngine.MAX_LINES} lines.")
            return
        }
        viewModelScope.launch {
            try {
                val (bill, lines) = withContext(Dispatchers.IO) { repo.resumePending(shop.id, id) }
                _state.update {
                    if (it.cart.isEmpty()) {
                        it.copy(
                            cart = lines,
                            tier = bill.priceTier,
                            discount = bill.discount,
                            activeOrderNote = bill.note,
                            kitchenMessage = null,
                            section = MainSection.REGISTER,
                        )
                    } else {
                        it.copy(
                            cart = it.cart + lines,
                            kitchenMessage = null,
                            section = MainSection.REGISTER,
                        )
                    }
                }
                _events.tryEmit("Pending bill resumed.")
                refreshData()
            } catch (exception: Exception) {
                _events.tryEmit(exception.message ?: "The pending bill could not be resumed.")
                refreshData()
            }
        }
    }

    fun deletePending(id: Long) {
        val shop = _state.value.shop ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repo.deletePending(shop.id, id) }
                _events.tryEmit("Pending bill deleted.")
                refreshData()
            } catch (exception: Exception) {
                _events.tryEmit(exception.message ?: "The pending bill could not be deleted.")
            }
        }
    }

    fun checkout(method: String, paid: Double, note: String) {
        val current = _state.value
        val user = current.user ?: return
        if (current.cart.isEmpty()) {
            _events.tryEmit("Add at least one product to the order.")
            return
        }
        viewModelScope.launch {
            try {
                val sale = withContext(Dispatchers.IO) {
                    repo.checkout(user.id, current.tier, current.cart, current.discount, method, paid, note)
                }
                _state.update {
                    it.copy(
                        cart = emptyList(),
                        discount = 0.0,
                        activeOrderNote = "",
                        kitchenMessage = null,
                        receipt = sale,
                    )
                }
                _events.tryEmit("Sale ${sale.receiptNo} completed.")
                refreshData()
            } catch (exception: Exception) {
                _events.tryEmit(exception.message ?: "The sale could not be completed.")
            }
        }
    }

    fun openSale(id: Long) {
        viewModelScope.launch {
            try {
                val sale = withContext(Dispatchers.IO) { repo.getSale(id) }
                if (sale == null) _events.tryEmit("That sale was not found.") else _state.update { it.copy(receipt = sale) }
            } catch (exception: Exception) {
                _events.tryEmit(exception.message ?: "The sale could not be opened.")
            }
        }
    }

    fun dismissReceipt() = _state.update { it.copy(receipt = null) }

    // --------------------------------------------------------- kitchen printer ---

    /** Sends the open order to the configured kitchen printer without changing stock or sales. */
    fun printKitchen() {
        val current = _state.value
        val shop = current.shop ?: return
        if (!shop.kitchenPrinterEnabled) {
            kitchenNotice("Enable kitchen printing in Shop settings first.")
            return
        }
        if (current.cart.isEmpty()) {
            kitchenNotice("There are no items to send to the kitchen.")
            return
        }
        val hosts = KitchenPrinter.parseHosts(shop.kitchenPrinterHosts)
        if (hosts.isEmpty()) {
            kitchenNotice("Enter at least one kitchen printer IP address or hostname.")
            return
        }
        if (KitchenPrinter.hasInvalidHost(hosts)) {
            kitchenNotice("Enter only printer IP addresses or hostnames, separated by commas or semicolons.")
            return
        }
        val label = shop.kitchenPrinterLabel.trim().ifEmpty { KitchenPrinter.DEFAULT_LABEL }
        if (label.length > KitchenPrinter.MAX_LABEL_LENGTH) {
            kitchenNotice("Printer label must be 32 characters or fewer.")
            return
        }
        if (current.kitchenPrinting) {
            kitchenNotice("A kitchen ticket is already being sent.")
            return
        }
        val now = System.currentTimeMillis()
        val ticket = KitchenTicket(
            items = current.cart.map { line ->
                KitchenTicketLine(
                    description = line.product.description,
                    qty = line.qty,
                    unit = line.product.unit,
                    options = line.options.map { it.name },
                )
            },
            label = label,
            shopName = shop.name,
            reference = "K-" + SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(Date(now)),
            time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(now)),
            note = current.activeOrderNote,
            codePage = shop.kitchenPrinterCodePage,
            printedAt = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(now)),
        )
        val payload = try {
            KitchenTicketFormatter.escPos(ticket)
        } catch (exception: Exception) {
            kitchenNotice(exception.message ?: "The kitchen ticket could not be built.")
            return
        }
        sendKitchenPayload(hosts, shop.kitchenPrinterPort, payload, inline = true)
    }

    /** Tests the printer fields currently shown in Shop settings without saving them. */
    fun printKitchenTest(hostsRaw: String, portRaw: String, labelRaw: String, codePageRaw: String) {
        val current = _state.value
        val shop = current.shop ?: return
        if (current.user?.isAdmin != true) {
            _events.tryEmit("Only an Administrator can change shop settings.")
            return
        }
        val hosts = KitchenPrinter.parseHosts(hostsRaw)
        if (hosts.isEmpty()) {
            _events.tryEmit("Enter at least one kitchen printer IP address or hostname.")
            return
        }
        if (KitchenPrinter.hasInvalidHost(hosts)) {
            _events.tryEmit("Enter only printer IP addresses or hostnames, separated by commas or semicolons.")
            return
        }
        val port = portRaw.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            _events.tryEmit("Kitchen printer port must be a whole number between 1 and 65535.")
            return
        }
        val codePage = codePageRaw.trim().toIntOrNull()
        if (codePage == null || codePage !in 0..255) {
            _events.tryEmit("Thai code page must be a whole number between 0 and 255.")
            return
        }
        val label = labelRaw.trim().ifEmpty { KitchenPrinter.DEFAULT_LABEL }
        if (label.length > KitchenPrinter.MAX_LABEL_LENGTH) {
            _events.tryEmit("Printer label must be 32 characters or fewer.")
            return
        }
        if (current.kitchenPrinting) {
            _events.tryEmit("A kitchen ticket is already being sent.")
            return
        }
        val now = System.currentTimeMillis()
        val ticket = KitchenTicket(
            items = listOf(
                KitchenTicketLine(
                    description = "Test print",
                    qty = 1.0,
                    options = listOf("ทดสอบภาษาไทย"),
                ),
            ),
            label = label,
            shopName = shop.name,
            reference = "TEST",
            time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(now)),
            note = "Kitchen printer connection test",
            codePage = codePage,
            printedAt = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(now)),
        )
        val payload = try {
            KitchenTicketFormatter.escPos(ticket)
        } catch (exception: Exception) {
            _events.tryEmit(exception.message ?: "The kitchen ticket could not be built.")
            return
        }
        sendKitchenPayload(hosts, port, payload, inline = false)
    }

    private fun sendKitchenPayload(hosts: List<String>, port: Int, payload: ByteArray, inline: Boolean) {
        _state.update { it.copy(kitchenPrinting = true, kitchenMessage = if (inline) null else it.kitchenMessage) }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    KitchenPrinter.send(hosts, port, payload)
                }
                val message = kitchenPrintMessage(result)
                if (inline) {
                    kitchenNotice(message)
                } else {
                    _events.tryEmit(message)
                }
            } catch (exception: Exception) {
                val message = exception.message ?: "Kitchen print failed."
                if (inline) {
                    kitchenNotice(message)
                } else {
                    _events.tryEmit(message)
                }
            } finally {
                _state.update { it.copy(kitchenPrinting = false) }
            }
        }
    }

    private fun kitchenNotice(message: String) {
        _state.update { it.copy(kitchenMessage = message) }
    }

    private fun kitchenPrintMessage(result: KitchenPrintResult): String {
        val failed = result.failedHosts.joinToString(", ")
        return when {
            result.sent == result.total && result.failedHosts.isEmpty() ->
                "Kitchen ticket sent · ${result.sent} printer${if (result.sent == 1) "" else "s"}."
            result.sent == 0 ->
                "Kitchen print failed. Could not reach $failed."
            else ->
                "Kitchen ticket sent to ${result.sent} of ${result.total} printers. Could not reach $failed."
        }
    }

    // -------------------------------------------------------------- management ---

    fun saveProduct(
        product: Product,
        optionRows: List<OptionDraft>,
        isNew: Boolean,
        imageBytes: ByteArray?,
        onResult: (Result<Product>) -> Unit,
    ) {
        val current = _state.value
        val user = current.user
        if (user == null || !user.canManage) {
            onResult(Result.failure(IllegalArgumentException("Only an Administrator or Manager can manage products and add-ons.")))
            return
        }
        val shop = current.shop ?: return
        viewModelScope.launch {
            try {
                // Validate the add-ons before touching the product row.
                OptionRules.normalize(
                    productId = product.id,
                    rows = optionRows,
                    existingIds = current.activeOptions[product.id].orEmpty().map { it.id }.toSet(),
                )
                val saved = withContext(Dispatchers.IO) {
                    var prepared = product.copy(shopId = shop.id)
                    if (imageBytes != null) {
                        val file = repo.saveProductImage(imageBytes, prepared.description, prepared.barcode)
                        prepared = prepared.copy(imagePath = file.absolutePath, imageFilename = file.name)
                    }
                    repo.saveProduct(prepared, optionRows, isNew, shop.allowNegativeStock, user.id)
                }
                refreshData()
                onResult(Result.success(saved))
            } catch (exception: Exception) {
                onResult(Result.failure(exception))
            }
        }
    }

    fun deleteProduct(id: Long, onResult: (Result<Unit>) -> Unit) {
        if (_state.value.user?.canManage != true) {
            onResult(Result.failure(IllegalArgumentException("Only an Administrator or Manager can manage products and add-ons.")))
            return
        }
        val shop = _state.value.shop ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repo.deleteProducts(shop.id, listOf(id)) }
                refreshData()
                onResult(Result.success(Unit))
            } catch (exception: Exception) {
                onResult(Result.failure(exception))
            }
        }
    }

    fun saveCategory(categoryId: Long, name: String, color: String, onResult: (Result<Category>) -> Unit) {
        if (_state.value.user?.canManage != true) {
            onResult(Result.failure(IllegalArgumentException("Only an Administrator or Manager can manage categories.")))
            return
        }
        val shop = _state.value.shop ?: return
        viewModelScope.launch {
            try {
                val category = withContext(Dispatchers.IO) { repo.saveCategory(shop.id, categoryId, name, color) }
                refreshData()
                onResult(Result.success(category))
            } catch (exception: Exception) {
                onResult(Result.failure(exception))
            }
        }
    }

    fun deleteCategory(id: Long, onResult: (Result<CategoryDeleteResult>) -> Unit) {
        if (_state.value.user?.canManage != true) {
            onResult(Result.failure(IllegalArgumentException("Only an Administrator or Manager can manage categories.")))
            return
        }
        val shop = _state.value.shop ?: return
        viewModelScope.launch {
            try {
                val deleted = withContext(Dispatchers.IO) { repo.deleteCategory(shop.id, id) }
                refreshData()
                onResult(Result.success(deleted))
            } catch (exception: Exception) {
                onResult(Result.failure(exception))
            }
        }
    }

    fun scanFolderTree(treeUri: Uri, onResult: (Result<FolderImportScan>) -> Unit) {
        val user = _state.value.user
        if (user == null || !user.canManage) {
            onResult(Result.failure(IllegalArgumentException("Only an Administrator or Manager can import products.")))
            return
        }
        viewModelScope.launch {
            try {
                val scan = withContext(Dispatchers.IO) { repo.scanFolderTree(treeUri) }
                onResult(Result.success(scan))
            } catch (exception: Exception) {
                onResult(Result.failure(exception))
            }
        }
    }

    fun importFolder(
        scan: FolderImportScan,
        selectedFolders: Set<String>,
        categoryMappings: Map<String, Long?>,
        updateStock: Boolean,
        onResult: (Result<FolderImportReport>) -> Unit,
    ) {
        val user = _state.value.user
        if (user == null || !user.canManage) {
            onResult(Result.failure(IllegalArgumentException("Only an Administrator or Manager can import products.")))
            return
        }
        val shop = _state.value.shop
        if (shop == null) {
            onResult(Result.failure(IllegalStateException("The shop was not found.")))
            return
        }
        viewModelScope.launch {
            try {
                val report = withContext(Dispatchers.IO) {
                    repo.importFolder(
                        shopId = shop.id,
                        scan = scan,
                        selectedFolders = selectedFolders,
                        categoryMappings = categoryMappings,
                        updateStock = updateStock,
                        userId = user.id,
                    )
                }
                refreshData()
                onResult(Result.success(report))
            } catch (exception: Exception) {
                onResult(Result.failure(exception))
            }
        }
    }

    /** Copies missing working images into Download/PowerPOS and reports the result. */
    fun backupImages(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { repo.syncImagesToBackup() }
            }
            result.onSuccess { outcome ->
                val message = when {
                    !outcome.available -> "Allow storage access to save images in Download/PowerPOS."
                    outcome.copied == 0 -> "All images are already in Download/PowerPOS."
                    else -> "Images backed up to Download/PowerPOS · ${outcome.copied} new " +
                        if (outcome.copied == 1) "file." else "files."
                }
                _events.tryEmit(message)
            }.onFailure { exception ->
                _events.tryEmit(exception.message ?: "The images could not be backed up.")
            }
            onDone()
        }
    }

    /**
     * Creates a full ZIP backup (database, working product photos, logo and
     * shop settings) and copies it to Download/PowerPOS. The callback receives
     * the cache file that the Settings screen can share.
     */
    fun backupToZip(onResult: (Result<BackupZipResult>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { repo.createBackupZip() }
            }
            result.onSuccess { outcome ->
                val message = if (outcome.savedToBackupFolder) {
                    "Backup ZIP saved to Download/PowerPOS · ${BackupZip.sizeLabel(outcome.sizeBytes)}."
                } else {
                    "Backup ZIP created, but Download/PowerPOS is unavailable on this device."
                }
                _events.tryEmit(message)
            }
            onResult(result)
        }
    }

    fun saveShop(
        shop: Shop,
        logoBytes: ByteArray? = null,
        removeLogo: Boolean = false,
        onResult: (Result<Unit>) -> Unit,
    ) {
        if (_state.value.user?.isAdmin != true) {
            onResult(Result.failure(IllegalArgumentException("Only an Administrator can change shop settings.")))
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repo.saveShop(shop, logoBytes, removeLogo) }
                refreshData()
                onResult(Result.success(Unit))
            } catch (exception: Exception) {
                onResult(Result.failure(exception))
            }
        }
    }

    fun salesCsv(onResult: (String?) -> Unit) {
        val shop = _state.value.shop ?: return
        viewModelScope.launch {
            val csv = try {
                withContext(Dispatchers.IO) { repo.salesCsv(shop.id) }
            } catch (exception: Exception) {
                _events.tryEmit(exception.message ?: "The sales export could not be created.")
                null
            }
            onResult(csv)
        }
    }

    /** Writes the current catalogue to an A4 PDF brochure and returns the cache file. */
    fun exportBrochure(onDone: (File?) -> Unit) {
        val shop = _state.value.shop
        val sections = Brochure.sections(_state.value.categories, _state.value.products)
        if (shop == null || sections.isEmpty()) {
            _events.tryEmit("Add at least one product before exporting a brochure.")
            onDone(null)
            return
        }
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val output = File(File(app.cacheDir, "brochures"), Brochure.FILE_NAME)
                    output.parentFile?.mkdirs()
                    try {
                        BrochurePdfWriter(app).write(shop, sections, output)
                        output
                    } catch (exception: Exception) {
                        output.delete()
                        throw exception
                    }
                }.getOrNull()
            }
            if (file == null) {
                _events.tryEmit("The brochure could not be created.")
            }
            onDone(file)
        }
    }

    // ------------------------------------------------------------------ updates ---

    fun setAutoUpdateCheck(enabled: Boolean) {
        prefs.edit().putBoolean("auto_update_check", enabled).apply()
        _state.update { it.copy(autoUpdateCheck = enabled) }
    }

    /**
     * Checks the latest GitHub release. Manual checks report their outcome via
     * a snackbar; the automatic launch check stays silent unless an update is
     * available (then the update dialog opens).
     */
    fun checkForUpdates(manual: Boolean) {
        val current = _state.value.update
        if (current.checking || current.downloading) return
        _state.update { it.copy(update = UpdateUiState(checking = true)) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                UpdateManager.fetchLatestRelease(BuildConfig.VERSION_NAME)
            }
            when (result) {
                is UpdateCheck.Available -> {
                    _state.update {
                        it.copy(update = UpdateUiState(available = result.update, dialogOpen = true))
                    }
                }
                is UpdateCheck.UpToDate -> {
                    _state.update { it.copy(update = UpdateUiState()) }
                    if (manual) {
                        _events.tryEmit("You're on the latest version (${result.currentVersion}).")
                    }
                }
                UpdateCheck.NoRelease -> {
                    _state.update { it.copy(update = UpdateUiState()) }
                    if (manual) {
                        _events.tryEmit("No PowerPOS release has been published on GitHub yet.")
                    }
                }
                is UpdateCheck.Unavailable -> {
                    _state.update { it.copy(update = UpdateUiState(error = result.message)) }
                    if (manual) _events.tryEmit(result.message)
                }
            }
        }
    }

    fun reopenUpdateDialog() {
        val update = _state.value.update
        if (update.available != null) {
            _state.update { it.copy(update = it.update.copy(dialogOpen = true, error = null)) }
        }
    }

    fun dismissUpdateDialog() {
        val update = _state.value.update
        if (update.downloading) return
        _state.update {
            it.copy(update = it.update.copy(dialogOpen = false, error = null, installMessage = null))
        }
    }

    fun downloadUpdate() {
        val update = _state.value.update.available ?: return
        val current = _state.value.update
        if (current.checking || current.downloading) return
        val initialTotal = update.asset.size.takeIf { it > 0L }
        _state.update {
            it.copy(
                update = it.update.copy(
                    dialogOpen = true,
                    downloading = true,
                    downloadedBytes = 0L,
                    totalBytes = initialTotal,
                    downloadedPath = null,
                    pendingInstallPath = null,
                    error = null,
                    installMessage = null,
                ),
            )
        }
        viewModelScope.launch {
            var lastPercent = -1
            try {
                val file = withContext(Dispatchers.IO) {
                    UpdateManager.downloadApk(
                        update = update,
                        destinationDir = File(app.cacheDir, "updates"),
                    ) { downloaded, total ->
                        val percent = if (total != null && total > 0L) ((downloaded * 100L) / total).toInt() else -1
                        if (percent != lastPercent) {
                            lastPercent = percent
                            _state.update { state ->
                                state.copy(
                                    update = state.update.copy(
                                        downloadedBytes = downloaded,
                                        totalBytes = total ?: state.update.totalBytes,
                                    ),
                                )
                            }
                        }
                    }
                }
                withContext(Dispatchers.IO) {
                    UpdateManager.verifyDownloadedApk(
                        context = app,
                        file = file,
                        expectedPackage = BuildConfig.APPLICATION_ID,
                        installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
                    )
                }
                _state.update {
                    it.copy(
                        update = it.update.copy(
                            downloading = false,
                            downloadedBytes = file.length(),
                            totalBytes = file.length(),
                            downloadedPath = file.absolutePath,
                            error = null,
                        ),
                    )
                }
                launchInstaller(file)
            } catch (exception: UpdateException) {
                _state.update {
                    it.copy(
                        update = it.update.copy(
                            downloading = false,
                            error = exception.message ?: "The update could not be downloaded.",
                        ),
                    )
                }
            } catch (exception: Exception) {
                _state.update {
                    it.copy(
                        update = it.update.copy(
                            downloading = false,
                            error = exception.message ?: "The update could not be downloaded.",
                        ),
                    )
                }
            }
        }
    }

    /** Retry installing an APK that has already been downloaded and verified. */
    fun installDownloadedUpdate() {
        val update = _state.value.update
        if (update.downloading) return
        val path = update.downloadedPath ?: return
        launchInstaller(File(path))
    }

    /**
     * Called when the activity resumes. If the user was sent to Android's
     * "Install unknown apps" screen and has now granted permission, continue
     * to the package installer automatically. A pending path is consumed once
     * so cancelling the installer does not relaunch it in a loop.
     */
    fun onAppResumed() {
        val update = _state.value.update
        val path = update.pendingInstallPath ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            return
        }
        _state.update { it.copy(update = it.update.copy(pendingInstallPath = null)) }
        launchInstaller(File(path))
    }

    private fun launchInstaller(file: File) {
        if (!file.exists()) {
            _state.update {
                it.copy(update = it.update.copy(error = "The downloaded update file is missing. Download it again."))
            }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            _state.update {
                it.copy(
                    update = it.update.copy(
                        pendingInstallPath = file.absolutePath,
                        installMessage = "Allow PowerPOS to install updates, then return here to finish.",
                        error = null,
                    ),
                )
            }
            try {
                val settings = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${app.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(settings)
            } catch (exception: Exception) {
                _state.update {
                    it.copy(
                        update = it.update.copy(
                            pendingInstallPath = null,
                            installMessage = null,
                            error = "Allow installs for PowerPOS in Android Settings, then tap Install update.",
                        ),
                    )
                }
            }
            return
        }
        try {
            val contentUri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
            _state.update {
                it.copy(
                    update = it.update.copy(
                        pendingInstallPath = null,
                        installMessage = "Confirm the update in the Android installer.",
                        error = null,
                    ),
                )
            }
        } catch (exception: Exception) {
            _state.update {
                it.copy(
                    update = it.update.copy(
                        pendingInstallPath = null,
                        installMessage = null,
                        error = "Could not open the Android installer. Tap Install update to try again.",
                    ),
                )
            }
        }
    }

    // ------------------------------------------------------------------ reports ---

    fun loadReport(from: String, to: String) {
        val shop = _state.value.shop ?: return
        _state.update { it.copy(reportLoading = true) }
        viewModelScope.launch {
            try {
                val report = withContext(Dispatchers.IO) { repo.getReport(shop.id, from, to) }
                _state.update { it.copy(report = report, reportFrom = from, reportTo = to, reportLoading = false) }
            } catch (exception: Exception) {
                _state.update { it.copy(reportLoading = false) }
                _events.tryEmit(exception.message ?: "The report could not be loaded.")
            }
        }
    }

    fun loadCustomReport(from: String, to: String) {
        _state.update { it.copy(reportPreset = "custom") }
        loadReport(from, to)
    }

    fun loadTodayReport() {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
        _state.update { it.copy(reportPreset = "today") }
        loadReport(date, date)
    }

    fun loadLast7Report() {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val end = Calendar.getInstance()
        val start = Calendar.getInstance()
        start.add(Calendar.DAY_OF_MONTH, -6)
        _state.update { it.copy(reportPreset = "7days") }
        loadReport(format.format(start.time), format.format(end.time))
    }

    fun loadMonthReport() {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val end = Calendar.getInstance()
        val start = Calendar.getInstance()
        start.set(Calendar.DAY_OF_MONTH, 1)
        _state.update { it.copy(reportPreset = "month") }
        loadReport(format.format(start.time), format.format(end.time))
    }

    private fun loadReportForPreset(preset: String) {
        when (preset) {
            "7days" -> loadLast7Report()
            "month" -> loadMonthReport()
            "custom" -> {
                val from = _state.value.reportFrom
                val to = _state.value.reportTo
                if (from.isNotBlank() && to.isNotBlank()) loadReport(from, to) else loadTodayReport()
            }
            else -> loadTodayReport()
        }
    }
}
