package com.powerpos.mobile.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.CartLine
import com.powerpos.mobile.domain.Category
import com.powerpos.mobile.domain.DayStats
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
import java.util.Locale

enum class MainSection(val title: String) {
    REGISTER("Point of Sale"),
    PENDING("Pending bills"),
    PRODUCTS("Products & add-ons"),
    SALES("Sales"),
    REPORTS("Reports"),
    SETTINGS("Shop settings"),
}

data class AppUiState(
    val loading: Boolean = true,
    val fatalError: String? = null,
    val initialized: Boolean = false,
    val darkTheme: Boolean = false,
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
    val tier: Int = 1,
    val discount: Double = 0.0,
    val activeOrderNote: String = "",
    val categoryFilter: Long? = null,
    val searchQuery: String = "",
    val report: ShopReport? = null,
    val reportFrom: String = "",
    val reportTo: String = "",
    val reportPreset: String = "today",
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

    private val _state = MutableStateFlow(AppUiState(darkTheme = prefs.getBoolean("dark_theme", false)))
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
            _state.update { it.copy(cart = CartEngine.add(it.cart, product, options, qty)) }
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
                if (qty != null) {
                    val key = CartEngine.selectionKey(line.product.id, options.map { it.id })
                    val target = changed.firstOrNull { it.comboKey == key }
                    if (target != null) {
                        // When the edited line merges into another line, keep the other
                        // line's quantity and replace only this line's contribution.
                        val desired = if (target.lineId == lineId) qty
                        else Money.round3(target.qty - line.qty + qty)
                        changed = CartEngine.setQuantity(changed, target.lineId, desired)
                    }
                }
                current.copy(cart = changed)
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
        _state.update { it.copy(cart = CartEngine.setQuantity(it.cart, lineId, qty)) }
        clampDiscount()
    }

    fun removeLine(lineId: String) {
        _state.update { it.copy(cart = CartEngine.remove(it.cart, lineId)) }
        clampDiscount()
    }

    fun clearCart() {
        _state.update { it.copy(cart = emptyList(), discount = 0.0, activeOrderNote = "") }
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
        viewModelScope.launch {
            try {
                val bill = withContext(Dispatchers.IO) {
                    repo.holdBill(shop.id, user.id, current.tier, current.cart, current.discount, note)
                }
                _state.update {
                    it.copy(cart = emptyList(), discount = 0.0, activeOrderNote = "")
                }
                _events.tryEmit("Bill held. Resume it from Pending bills.")
                refreshData()
            } catch (exception: Exception) {
                _events.tryEmit(exception.message ?: "The bill could not be held.")
            }
        }
    }

    fun resumePending(id: Long) {
        val shop = _state.value.shop ?: return
        viewModelScope.launch {
            try {
                val (bill, lines) = withContext(Dispatchers.IO) { repo.resumePending(shop.id, id) }
                _state.update {
                    it.copy(
                        cart = lines,
                        tier = bill.priceTier,
                        discount = bill.discount,
                        activeOrderNote = bill.note,
                        section = MainSection.REGISTER,
                    )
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

    fun deleteCategory(id: Long, onResult: (Result<Int>) -> Unit) {
        if (_state.value.user?.canManage != true) {
            onResult(Result.failure(IllegalArgumentException("Only an Administrator or Manager can manage categories.")))
            return
        }
        val shop = _state.value.shop ?: return
        viewModelScope.launch {
            try {
                val moved = withContext(Dispatchers.IO) { repo.deleteCategory(shop.id, id) }
                refreshData()
                onResult(Result.success(moved))
            } catch (exception: Exception) {
                onResult(Result.failure(exception))
            }
        }
    }

    fun saveShop(shop: Shop, onResult: (Result<Unit>) -> Unit) {
        if (_state.value.user?.isAdmin != true) {
            onResult(Result.failure(IllegalArgumentException("Only an Administrator can change shop settings.")))
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repo.saveShop(shop) }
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

    // ------------------------------------------------------------------ reports ---

    fun loadReport(from: String, to: String) {
        val shop = _state.value.shop ?: return
        viewModelScope.launch {
            try {
                val report = withContext(Dispatchers.IO) { repo.getReport(shop.id, from, to) }
                _state.update { it.copy(report = report, reportFrom = from, reportTo = to) }
            } catch (exception: Exception) {
                _events.tryEmit(exception.message ?: "The report could not be loaded.")
            }
        }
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
            else -> loadTodayReport()
        }
    }
}
