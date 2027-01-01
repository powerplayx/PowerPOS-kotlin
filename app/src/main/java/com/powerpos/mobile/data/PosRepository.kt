package com.powerpos.mobile.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Base64
import com.powerpos.mobile.BuildConfig
import com.powerpos.mobile.domain.BackupFolderName
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.CartLine
import com.powerpos.mobile.domain.Category
import com.powerpos.mobile.domain.CategoryDeleteResult
import com.powerpos.mobile.domain.DayStats
import com.powerpos.mobile.domain.FolderImportFile
import com.powerpos.mobile.domain.FolderImportFolderReport
import com.powerpos.mobile.domain.FolderImportParsed
import com.powerpos.mobile.domain.FolderImportReport
import com.powerpos.mobile.domain.FolderImportScan
import com.powerpos.mobile.domain.ImageParser
import com.powerpos.mobile.domain.KitchenPrinter
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.OptionDraft
import com.powerpos.mobile.domain.OptionRules
import com.powerpos.mobile.domain.OptionSnapshot
import com.powerpos.mobile.domain.OrderTotals
import com.powerpos.mobile.domain.ProductCode
import com.powerpos.mobile.domain.PendingBill
import com.powerpos.mobile.domain.PendingItem
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.ProductBackupName
import com.powerpos.mobile.domain.ProductDeleteResult
import com.powerpos.mobile.domain.ProductOption
import com.powerpos.mobile.domain.PriceTier
import com.powerpos.mobile.domain.ReportDay
import com.powerpos.mobile.domain.ReportCategory
import com.powerpos.mobile.domain.ReportLowStock
import com.powerpos.mobile.domain.ReportPayment
import com.powerpos.mobile.domain.ReportProduct
import com.powerpos.mobile.domain.SaleLine
import com.powerpos.mobile.domain.SaleRecord
import com.powerpos.mobile.domain.SaleSummary
import com.powerpos.mobile.domain.Shop
import com.powerpos.mobile.domain.ShopReport
import com.powerpos.mobile.domain.Totals
import com.powerpos.mobile.domain.User
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

private const val MAX_FOLDER_IMPORT_BYTES = 12 * 1024 * 1024

private const val SHOP_COLUMNS =
    "id, code, name, address, phone, email, receipt_header, receipt_footer, currency_symbol, active, " +
        "allow_negative_stock, separate_order, vat_percent, service_charge_percent, daily_bill_quota, " +
        "promptpay_id, promptpay_name, image_path, kitchen_printer_enabled, kitchen_printer_hosts, " +
        "kitchen_printer_port, kitchen_printer_label, kitchen_printer_code_page, created_at, updated_at"

/** Current `shops` table definition; also used to rebuild legacy tables without self-order columns. */
internal fun shopsTable(name: String): String =
    "CREATE TABLE IF NOT EXISTS $name (" +
        "id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT NOT NULL UNIQUE, name TEXT NOT NULL, " +
        "address TEXT NOT NULL DEFAULT '', phone TEXT NOT NULL DEFAULT '', email TEXT NOT NULL DEFAULT '', " +
        "receipt_header TEXT NOT NULL DEFAULT '', receipt_footer TEXT NOT NULL DEFAULT '', " +
        "currency_symbol TEXT NOT NULL DEFAULT '฿', active INTEGER NOT NULL DEFAULT 1, " +
        "allow_negative_stock INTEGER NOT NULL DEFAULT 0, separate_order INTEGER NOT NULL DEFAULT 0, " +
        "vat_percent REAL NOT NULL DEFAULT 0, service_charge_percent REAL NOT NULL DEFAULT 0, " +
        "daily_bill_quota INTEGER NOT NULL DEFAULT 1000, promptpay_id TEXT NOT NULL DEFAULT '', " +
        "promptpay_name TEXT NOT NULL DEFAULT '', image_path TEXT NOT NULL DEFAULT '', " +
        "kitchen_printer_enabled INTEGER NOT NULL DEFAULT 0, kitchen_printer_hosts TEXT NOT NULL DEFAULT '', " +
        "kitchen_printer_port INTEGER NOT NULL DEFAULT 9100, kitchen_printer_label TEXT NOT NULL DEFAULT 'Kitchen', " +
        "kitchen_printer_code_page INTEGER NOT NULL DEFAULT 20, created_at TEXT NOT NULL, updated_at TEXT NOT NULL)"

/**
 * Drops the retired self-order columns from a pre-v10 database. Older SQLite
 * builds cannot DROP COLUMN, so the table is rebuilt inside a transaction with
 * foreign keys temporarily disabled. Child tables keep their rows and their
 * foreign keys still point at `shops`, and every row is checked before commit.
 */
internal fun removeSelfOrderColumns(db: SQLiteDatabase) {
    val columns = mutableSetOf<String>()
    db.rawQuery("PRAGMA table_info(shops)", null).use { cursor ->
        val nameIndex = cursor.getColumnIndexOrThrow("name")
        while (cursor.moveToNext()) columns += cursor.getString(nameIndex)
    }
    if ("self_order_url" !in columns && "self_order_enabled" !in columns) return
    check(!db.inTransaction()) { "Self-order columns must be removed outside a transaction." }
    db.setForeignKeyConstraintsEnabled(false)
    try {
        db.beginTransaction()
        try {
            db.execSQL("DROP TABLE IF EXISTS shops_v10")
            db.execSQL(shopsTable("shops_v10"))
            db.execSQL("INSERT INTO shops_v10 ($SHOP_COLUMNS) SELECT $SHOP_COLUMNS FROM shops")
            db.execSQL("DROP TABLE shops")
            db.execSQL("ALTER TABLE shops_v10 RENAME TO shops")
            db.rawQuery("PRAGMA foreign_key_check", null).use { cursor ->
                if (cursor.moveToFirst()) {
                    throw IllegalStateException(
                        "Foreign key check failed after removing self-order settings.",
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    } finally {
        db.setForeignKeyConstraintsEnabled(true)
    }
}

private const val PENDING_COUNTERS_TABLE =
    "CREATE TABLE IF NOT EXISTS pending_counters (" +
        "shop_id INTEGER NOT NULL, bill_date TEXT NOT NULL, last_number INTEGER NOT NULL DEFAULT 0, " +
        "PRIMARY KEY (shop_id, bill_date))"

/**
 * Upgrades pre-v11 held bills with a per-shop/day run number and recreates the
 * matching daily counters. Existing bills are numbered in creation order per
 * shop and local calendar day.
 */
internal fun migratePendingRunNumbers(db: SQLiteDatabase) {
    val columns = mutableSetOf<String>()
    db.rawQuery("PRAGMA table_info(pending_bills)", null).use { cursor ->
        val nameIndex = cursor.getColumnIndexOrThrow("name")
        while (cursor.moveToNext()) columns += cursor.getString(nameIndex)
    }
    if (columns.isNotEmpty() && "run_number" !in columns) {
        db.execSQL("ALTER TABLE pending_bills ADD COLUMN run_number INTEGER NOT NULL DEFAULT 0")
    }
    db.execSQL(PENDING_COUNTERS_TABLE)
    if (columns.isEmpty()) return

    val bills = mutableListOf<Triple<Long, String, Long>>()
    db.rawQuery(
        "SELECT id, shop_id, substr(created_at, 1, 10) AS bill_date FROM pending_bills " +
            "ORDER BY shop_id, bill_date, created_at, id",
        null,
    ).use { cursor ->
        while (cursor.moveToNext()) {
            bills += Triple(cursor.getLong(1), cursor.getString(2).orEmpty(), cursor.getLong(0))
        }
    }
    val counters = mutableMapOf<Pair<Long, String>, Int>()
    for ((shopId, billDate, id) in bills) {
        val key = shopId to billDate
        val next = (counters[key] ?: 0) + 1
        counters[key] = next
        db.execSQL("UPDATE pending_bills SET run_number = ? WHERE id = ?", arrayOf<Any>(next, id))
    }
    for ((key, lastNumber) in counters) {
        val values = ContentValues().apply {
            put("shop_id", key.first)
            put("bill_date", key.second)
            put("last_number", lastNumber)
        }
        db.insertWithOnConflict("pending_counters", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
}

/**
 * Offline SQLite store for PowerPOS. Schema version 11 adds the daily held-bill
 * run number and its counter; older databases are upgraded in place.
 */
class PosRepository(
    context: Context,
    imageBackupStore: ImageBackupStore = defaultImageBackupStore(context),
) {
    private val appContext = context.applicationContext
    private val helper = DbHelper(appContext)
    private val imageBackup = ImageBackup(
        imageBackupStore,
        File(appContext.filesDir, "image-backup-manifest.tsv"),
    )
    private val db: SQLiteDatabase get() = helper.writableDatabase

    // ------------------------------------------------------------- bootstrap ---

    /** Creates the demo shop, accounts and menu on first launch. Safe to repeat. */
    fun initialize() {
        var shop = getShop()
        if (shop == null) {
            val id = createShop("POWERPOS", "PowerPOS Demo Shop", "128 Sukhumvit Road, Bangkok 10110")
            shop = getShop()
            if (shop != null) {
                saveShop(
                    shop.copy(
                        vatPercent = 7.0,
                        serviceChargePercent = 0.0,
                        currencySymbol = "฿",
                        receiptHeader = "PowerPOS Demo Shop",
                        receiptFooter = "Thank you for your visit!",
                        dailyBillQuota = 1000,
                    ),
                )
                shop = getShop()
            }
        }
        shop = shop?.let { ensureDemoShopLogo(it) }
        if (countUsers() == 0) {
            createUser("admin", "admin123", "Alex Morgan", "administrator", 1)
            createUser("manager", "manager123", "Morgan Lee", "manager", 1)
            createUser("cashier", "cashier123", "Nina Cash", "cashier", 1)
        }
        shop ?: error("The demo shop could not be created.")
        if (countProducts(shop.id) == 0) {
            seedMenu(shop)
        }
        seedDemoAddOns(shop.id)
        runCatching { syncImagesToBackup() }
    }

    private fun createShop(code: String, name: String, address: String): Long {
        val now = now()
        val values = ContentValues().apply {
            put("code", code)
            put("name", name)
            put("address", address)
            put("receipt_header", name)
            put("receipt_footer", "Thank you for your visit!")
            put("currency_symbol", "฿")
            put("created_at", now)
            put("updated_at", now)
        }
        return db.insertOrThrow("shops", null, values)
    }

    fun getShop(): Shop? {
        db.rawQuery("SELECT * FROM shops ORDER BY id LIMIT 1", null).use { c ->
            return if (c.moveToFirst()) mapShop(c) else null
        }
    }

    fun saveShop(shop: Shop, logoBytes: ByteArray? = null, removeLogo: Boolean = false): Shop {
        require(!(logoBytes != null && removeLogo)) {
            "Choose a new logo or remove the current one, not both."
        }
        val kitchenHosts = KitchenPrinter.parseHosts(shop.kitchenPrinterHosts)
        require(shop.kitchenPrinterPort in 1..65535) {
            "Kitchen printer port must be a whole number between 1 and 65535."
        }
        require(shop.kitchenPrinterCodePage in 0..255) {
            "Thai code page must be a whole number between 0 and 255."
        }
        require(!KitchenPrinter.hasInvalidHost(kitchenHosts)) {
            "Enter only printer IP addresses or hostnames, separated by commas or semicolons."
        }
        if (shop.kitchenPrinterEnabled) {
            require(kitchenHosts.isNotEmpty()) {
                "Enter at least one kitchen printer IP address or hostname."
            }
        }
        val kitchenLabel = shop.kitchenPrinterLabel.trim().ifEmpty { KitchenPrinter.DEFAULT_LABEL }
        require(kitchenLabel.length <= KitchenPrinter.MAX_LABEL_LENGTH) {
            "Printer label must be 32 characters or fewer."
        }
        val existing = getShop()?.takeIf { it.id == shop.id }
            ?: throw IllegalArgumentException("This shop is not available.")
        var newLogo: File? = null
        val logoPath = when {
            logoBytes != null -> ShopLogo.save(appContext, logoBytes).also { newLogo = it }.absolutePath
            removeLogo -> ""
            else -> shop.imagePath.trim()
        }
        val values = ContentValues().apply {
            put("name", shop.name.trim())
            put("address", shop.address.trim())
            put("phone", shop.phone.trim())
            put("email", shop.email.trim())
            put("receipt_header", shop.receiptHeader.trim())
            put("receipt_footer", shop.receiptFooter.trim())
            put("currency_symbol", shop.currencySymbol.trim().ifEmpty { "฿" })
            put("allow_negative_stock", if (shop.allowNegativeStock) 1 else 0)
            put("separate_order", if (shop.separateOrder) 1 else 0)
            put("vat_percent", Money.round2(shop.vatPercent.coerceAtLeast(0.0)))
            put("service_charge_percent", Money.round2(shop.serviceChargePercent.coerceAtLeast(0.0)))
            put("daily_bill_quota", shop.dailyBillQuota.coerceAtLeast(1))
            put("promptpay_id", shop.promptPayId.trim())
            put("promptpay_name", shop.promptPayName.trim())
            put("image_path", logoPath)
            put("kitchen_printer_enabled", if (shop.kitchenPrinterEnabled) 1 else 0)
            put("kitchen_printer_hosts", kitchenHosts.joinToString(", "))
            put("kitchen_printer_port", shop.kitchenPrinterPort)
            put("kitchen_printer_label", kitchenLabel)
            put("kitchen_printer_code_page", shop.kitchenPrinterCodePage)
            put("updated_at", now())
        }
        try {
            val changed = db.update("shops", values, "id = ?", arrayOf(shop.id.toString()))
            if (changed < 1) throw IllegalArgumentException("This shop is not available.")
        } catch (exception: Exception) {
            newLogo?.delete()
            throw exception
        }
        if (existing.imagePath != logoPath) ShopLogo.delete(appContext, existing.imagePath)
        if (logoBytes != null || removeLogo || existing.imagePath != logoPath) syncLogoBackup()
        syncSettingsBackup()
        if (logoBytes != null || removeLogo) setMeta(META_DEMO_LOGO_SEEDED, "1")
        return getShop() ?: shop.copy(imagePath = logoPath)
    }

    private fun ensureDemoShopLogo(shop: Shop): Shop {
        if (metaValue(META_DEMO_LOGO_SEEDED) == "1") return shop
        if (shop.imagePath.isNotBlank() || shop.code != "POWERPOS" || shop.name != "PowerPOS Demo Shop") {
            setMeta(META_DEMO_LOGO_SEEDED, "1")
            return shop
        }
        return runCatching {
            val target = ShopLogo.installDemo(appContext)
            val values = ContentValues().apply {
                put("image_path", target.absolutePath)
                put("updated_at", now())
            }
            val changed = db.update("shops", values, "id = ?", arrayOf(shop.id.toString()))
            if (changed < 1) throw IllegalArgumentException("This shop is not available.")
            setMeta(META_DEMO_LOGO_SEEDED, "1")
            syncLogoBackup()
            syncSettingsBackup()
            getShop() ?: shop.copy(imagePath = target.absolutePath)
        }.getOrDefault(shop)
    }

    private fun metaValue(key: String): String? {
        db.rawQuery("SELECT value FROM app_meta WHERE key = ?", arrayOf(key)).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    private fun setMeta(key: String, value: String) {
        db.execSQL("INSERT OR REPLACE INTO app_meta(key, value) VALUES(?, ?)", arrayOf(key, value))
    }

    // ------------------------------------------------------------- accounts ---

    fun countUsers(): Int = scalarLong("SELECT COUNT(*) FROM users").toInt()

    fun createUser(username: String, password: String, fullName: String, role: String, tier: Int): Long {
        val now = now()
        val values = ContentValues().apply {
            put("username", username.trim())
            put("password_hash", hashPassword(password))
            put("full_name", fullName.trim())
            put("role", role)
            put("price_tier", tier.coerceIn(1, 3))
            put("created_at", now)
            put("updated_at", now)
        }
        return db.insertOrThrow("users", null, values)
    }

    fun authenticate(username: String, password: String): User? {
        db.rawQuery("SELECT * FROM users WHERE username = ? COLLATE NOCASE LIMIT 1", arrayOf(username.trim())).use { c ->
            if (!c.moveToFirst()) return null
            if (!verifyPassword(password, c.text("password_hash"))) return null
            val user = mapUser(c)
            val values = ContentValues().apply { put("last_login_at", now()) }
            db.update("users", values, "id = ?", arrayOf(user.id.toString()))
            return user
        }
    }

    fun getUser(id: Long): User? {
        db.rawQuery("SELECT * FROM users WHERE id = ?", arrayOf(id.toString())).use { c ->
            return if (c.moveToFirst()) mapUser(c) else null
        }
    }

    // ----------------------------------------------------------- categories ---

    fun getCategories(shopId: Long): List<Category> {
        val sql = "SELECT c.*, (SELECT COUNT(*) FROM products p WHERE p.category_id = c.id AND p.active = 1) AS product_count " +
            "FROM categories c WHERE c.shop_id = ? AND c.active = 1 ORDER BY c.sort_order, c.id"
        val result = mutableListOf<Category>()
        db.rawQuery(sql, arrayOf(shopId.toString())).use { c ->
            while (c.moveToNext()) result += mapCategory(c)
        }
        return result
    }

    fun getCategory(id: Long): Category? {
        db.rawQuery("SELECT * FROM categories WHERE id = ?", arrayOf(id.toString())).use { c ->
            return if (c.moveToFirst()) mapCategory(c) else null
        }
    }

    fun saveCategory(
        shopId: Long,
        categoryId: Long,
        name: String,
        color: String,
        refreshBackup: Boolean = true,
    ): Category {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Category name is required." }
        require(clean.length <= 60) { "Category names must be 60 characters or fewer." }
        val duplicateSql = if (categoryId > 0) {
            "SELECT id FROM categories WHERE shop_id = ? AND lower(name) = lower(?) AND id <> ? LIMIT 1"
        } else {
            "SELECT id FROM categories WHERE shop_id = ? AND lower(name) = lower(?) LIMIT 1"
        }
        val args = if (categoryId > 0) arrayOf(shopId.toString(), clean, categoryId.toString())
        else arrayOf(shopId.toString(), clean)
        db.rawQuery(duplicateSql, args).use { c ->
            if (c.moveToFirst()) throw IllegalArgumentException("Another category already uses this name.")
        }
        val now = now()
        val values = ContentValues().apply {
            put("name", clean)
            put("color", normalizeColor(color))
            put("updated_at", now)
        }
        val savedId = if (categoryId == 0L) {
            values.put("shop_id", shopId)
            var slug = ImageParser.slugify(clean)
            var suffix = 2
            while (categorySlugExists(shopId, slug)) {
                slug = ImageParser.slugify(clean).take(55) + "-" + suffix++
            }
            values.put("slug", slug)
            values.put("sort_order", scalarLong("SELECT COALESCE(MAX(sort_order),0)+10 FROM categories WHERE shop_id = $shopId").toInt())
            values.put("active", 1)
            values.put("created_at", now)
            db.insertOrThrow("categories", null, values)
        } else {
            val changed = db.update("categories", values, "id = ? AND shop_id = ?", arrayOf(categoryId.toString(), shopId.toString()))
            if (changed < 1) throw IllegalArgumentException("Category not found.")
            categoryId
        }
        val saved = getCategory(savedId) ?: throw IllegalStateException("The category could not be saved.")
        if (refreshBackup) refreshImageBackup()
        return saved
    }

    private fun categorySlugExists(shopId: Long, slug: String): Boolean =
        scalarLong("SELECT COUNT(*) FROM categories WHERE shop_id = $shopId AND slug = '${slug.replace("'", "''")}'") > 0

    /**
     * Permanently deletes a category, every product assigned to it, their
     * add-ons, and their stored photos when no remaining product shares a photo.
     * Completed sales and held-bill snapshots are kept as history.
     */
    fun deleteCategory(shopId: Long, categoryId: Long): CategoryDeleteResult {
        val exists = db.rawQuery(
            "SELECT 1 FROM categories WHERE id = ? AND shop_id = ? LIMIT 1",
            arrayOf(categoryId.toString(), shopId.toString()),
        ).use { it.moveToFirst() }
        if (!exists) throw IllegalArgumentException("Category not found in this shop.")

        val imagePaths = linkedSetOf<String>()
        var productsDeleted = 0
        db.beginTransaction()
        try {
            db.rawQuery(
                "SELECT image_path FROM products WHERE shop_id = ? AND category_id = ?",
                arrayOf(shopId.toString(), categoryId.toString()),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val path = cursor.getString(0)
                    if (!path.isNullOrBlank()) imagePaths += path
                }
            }
            db.delete(
                "product_options",
                "product_id IN (SELECT id FROM products WHERE shop_id = ? AND category_id = ?)",
                arrayOf(shopId.toString(), categoryId.toString()),
            )
            productsDeleted = db.delete(
                "products",
                "shop_id = ? AND category_id = ?",
                arrayOf(shopId.toString(), categoryId.toString()),
            )
            val categoriesDeleted = db.delete(
                "categories",
                "id = ? AND shop_id = ?",
                arrayOf(categoryId.toString(), shopId.toString()),
            )
            if (categoriesDeleted != 1) throw IllegalStateException("The category could not be deleted.")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        var imagesDeleted = 0
        var imagesKeptShared = 0
        for (path in imagePaths) {
            val file = File(path)
            if (!isProductImageFile(file)) continue
            if (countProductImageReferences(path) > 0) {
                imagesKeptShared++
            } else if (file.delete()) {
                imagesDeleted++
            } else {
                imagesKeptShared++
            }
        }
        refreshImageBackup()
        return CategoryDeleteResult(
            productsDeleted = productsDeleted,
            imagesDeleted = imagesDeleted,
            imagesKeptShared = imagesKeptShared,
        )
    }

    private fun isProductImageFile(file: File): Boolean {
        if (!file.isFile) return false
        val root = runCatching { File(appContext.filesDir, "products").canonicalFile }.getOrNull() ?: return false
        val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return false
        return canonical.path.startsWith(root.path + File.separator)
    }

    private fun countProductImageReferences(path: String): Long =
        db.rawQuery("SELECT COUNT(*) FROM products WHERE image_path = ?", arrayOf(path)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }

    private fun normalizeColor(color: String): String {
        val text = color.trim()
        return if (Regex("^#[0-9A-Fa-f]{6}$").matches(text)) text.uppercase(Locale.US) else "#FF5A2A"
    }

    // ------------------------------------------------------------- products ---

    fun getProducts(shopId: Long, includeInactive: Boolean = false): List<Product> {
        val sql = "SELECT p.*, c.name AS category_name, " +
            "(SELECT COUNT(*) FROM product_options po WHERE po.product_id = p.id AND po.active = 1) AS option_count " +
            "FROM products p LEFT JOIN categories c ON c.id = p.category_id " +
            "WHERE p.shop_id = ? ${if (includeInactive) "" else "AND p.active = 1"} ORDER BY p.id"
        val result = mutableListOf<Product>()
        db.rawQuery(sql, arrayOf(shopId.toString())).use { c ->
            while (c.moveToNext()) result += mapProduct(c)
        }
        return result
    }

    fun countProducts(shopId: Long): Int =
        scalarLong("SELECT COUNT(*) FROM products WHERE shop_id = $shopId AND active = 1").toInt()

    fun getProduct(id: Long): Product? {
        val sql = "SELECT p.*, c.name AS category_name, " +
            "(SELECT COUNT(*) FROM product_options po WHERE po.product_id = p.id AND po.active = 1) AS option_count " +
            "FROM products p LEFT JOIN categories c ON c.id = p.category_id WHERE p.id = ?"
        db.rawQuery(sql, arrayOf(id.toString())).use { c ->
            return if (c.moveToFirst()) mapProduct(c) else null
        }
    }

    fun getProductByBarcode(shopId: Long, barcode: String): Product? {
        if (barcode.isBlank()) return null
        val sql = "SELECT p.*, c.name AS category_name, " +
            "(SELECT COUNT(*) FROM product_options po WHERE po.product_id = p.id AND po.active = 1) AS option_count " +
            "FROM products p LEFT JOIN categories c ON c.id = p.category_id " +
            "WHERE p.shop_id = ? AND p.barcode = ? AND p.active = 1 ORDER BY p.id LIMIT 1"
        db.rawQuery(sql, arrayOf(shopId.toString(), barcode.trim())).use { c ->
            return if (c.moveToFirst()) mapProduct(c) else null
        }
    }

    /**
     * Creates or updates a product and saves its add-on rows in one transaction.
     * Removed add-ons are deactivated, never deleted, so old sales stay readable.
     */
    fun saveProduct(
        product: Product,
        optionRows: List<OptionDraft>?,
        isNew: Boolean,
        allowNegativeStock: Boolean,
        userId: Long,
    ): Product {
        val description = product.description.trim()
        val barcode = product.barcode.trim()
        val unit = product.unit.trim()
        require(description.isNotEmpty()) { "Product description is required." }
        require(description.length <= 190) { "Product descriptions must be 190 characters or fewer." }
        if (barcode.isNotEmpty()) {
            require(ProductCode.isValid(barcode)) {
                "Barcode must be 1-64 characters using letters, numbers, dots or dashes."
            }
        }
        if (!allowNegativeStock) require(product.qty >= 0) { "Stock cannot be negative for this shop." }
        require(product.price1 >= 0 && product.price2 >= 0 && product.price3 >= 0 && product.cost >= 0) {
            "Prices and cost cannot be negative."
        }
        if (barcode.isNotEmpty()) {
            val duplicateSql = if (isNew) {
                "SELECT COUNT(*) FROM products WHERE shop_id = ? AND barcode = ? AND active = 1"
            } else {
                "SELECT COUNT(*) FROM products WHERE shop_id = ? AND barcode = ? AND active = 1 AND id <> ?"
            }
            val args = if (isNew) arrayOf(product.shopId.toString(), barcode)
            else arrayOf(product.shopId.toString(), barcode, product.id.toString())
            if (db.rawQuery(duplicateSql, args).use { it.moveToFirst() && it.getInt(0) > 0 }) {
                throw IllegalArgumentException("Another product already uses this barcode.")
            }
        }
        val now = now()
        var savedId = product.id
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("shop_id", product.shopId)
                if (product.categoryId == null) putNull("category_id") else put("category_id", product.categoryId)
                put("barcode", barcode)
                put("description", description)
                put("qty", Money.round3(product.qty))
                put("unit", unit)
                put("low_stock_level", Money.round3(product.lowStockLevel.coerceAtLeast(0.0)))
                put("price1", Money.round2(product.price1))
                put("price2", Money.round2(product.price2))
                put("price3", Money.round2(product.price3))
                put("cost", Money.round2(product.cost))
                put("image_path", product.imagePath)
                put("image_filename", product.imageFilename)
                put("active", 1)
                put("updated_at", now)
            }
            if (isNew) {
                values.put("created_at", now)
                savedId = db.insertOrThrow("products", null, values)
                if (product.qty != 0.0) {
                    addMovement(product.shopId, savedId, userId, "opening", product.qty, product.qty, barcode, "Manual product", now)
                }
            } else {
                val existing = getProduct(savedId)
                    ?: throw IllegalArgumentException("Product not found.")
                val changed = db.update("products", values, "id = ? AND shop_id = ?", arrayOf(savedId.toString(), product.shopId.toString()))
                if (changed < 1) throw IllegalArgumentException("Product not found.")
                if (kotlin.math.abs(product.qty - existing.qty) > 0.0005) {
                    addMovement(
                        product.shopId, savedId, userId, "adjustment", product.qty - existing.qty,
                        product.qty, barcode, "Product editor", now,
                    )
                }
            }
            if (optionRows != null) {
                val existingIds = optionIds(savedId)
                val normalized = OptionRules.normalize(savedId, optionRows, existingIds)
                applyOptions(savedId, normalized, now)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        val saved = getProduct(savedId) ?: throw IllegalStateException("The product could not be saved.")
        refreshImageBackup()
        return saved
    }

    fun deleteProducts(shopId: Long, productIds: List<Long>): ProductDeleteResult {
        require(productIds.isNotEmpty()) { "Select at least one product." }
        val result = ProductDeleteResult()
        var deleted = 0
        var imagesDeleted = 0
        var imagesKept = 0
        db.beginTransaction()
        try {
            val now = now()
            for (id in productIds) {
                val product = getProduct(id) ?: continue
                if (product.shopId != shopId) continue
                val values = ContentValues().apply {
                    put("active", 0)
                    put("image_path", "")
                    put("image_filename", "")
                    put("updated_at", now)
                }
                db.update("products", values, "id = ?", arrayOf(id.toString()))
                if (kotlin.math.abs(product.qty) > 0.0005) {
                    addMovement(shopId, id, 1, "adjustment", -product.qty, 0.0, product.barcode, "Product deleted", now)
                }
                deleted++
                val path = product.imagePath
                if (path.isNotBlank()) {
                    val file = File(path)
                    val root = File(appContext.filesDir, "products").absolutePath
                    if (file.absolutePath.startsWith(root) && file.exists()) {
                        val references = scalarLong(
                            "SELECT COUNT(*) FROM products WHERE image_path = '${path.replace("'", "''")}' AND active = 1",
                        )
                        if (references == 0L) {
                            if (file.delete()) {
                                imagesDeleted++
                            } else {
                                imagesKept++
                            }
                        } else {
                            imagesKept++
                        }
                    }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        if (deleted == 0) throw IllegalArgumentException("No matching products were found.")
        refreshImageBackup()
        return result.copy(productsDeleted = deleted, imagesDeleted = imagesDeleted, imagesKeptShared = imagesKept)
    }

    /**
     * Copies picked image bytes into app-private storage and returns the stored
     * file name. Kept separate from the product save so previews can be shown
     * before the user commits the editor.
     */
    fun saveProductImage(bytes: ByteArray, description: String, barcode: String): File {
        require(bytes.isNotEmpty()) { "The selected image is empty." }
        val dir = File(appContext.filesDir, "products")
        if (!dir.exists() && !dir.mkdirs()) throw IllegalStateException("The product image folder could not be created.")
        val safeName = ImageParser.slugify(description) + "-" + ImageParser.slugify(barcode) +
            "-" + System.currentTimeMillis() + ".jpg"
        val target = File(dir, safeName)
        target.outputStream().use { it.write(bytes) }
        return target
    }

    // ----------------------------------------------------------- folder import ---

    fun scanFolderTree(treeUri: Uri): FolderImportScan = FolderTreeReader(appContext).scan(treeUri)

    /**
     * Imports JPGs from the selected immediate subfolders of a SAF tree. Each
     * folder maps to either an existing category id or null ("create or use the
     * folder's name"), matching PowerPOS-online's Import from Folder workflow.
     */
    fun importFolder(
        shopId: Long,
        scan: FolderImportScan,
        selectedFolders: Set<String>,
        categoryMappings: Map<String, Long?>,
        updateStock: Boolean,
        userId: Long,
        readFile: (FolderImportFile) -> ByteArray? = { file ->
            readTreeDocumentBytes(scan.treeUri, file.documentId)
        },
    ): FolderImportReport {
        val shop = getShop()?.takeIf { it.id == shopId }
            ?: throw IllegalArgumentException("The shop was not found.")
        val byName = scan.folders.associateBy { it.name }
        val globalErrors = mutableListOf<String>()
        val reports = mutableListOf<FolderImportFolderReport>()
        var importedTotal = 0
        var updatedTotal = 0
        var errorsTotal = 0
        var categoriesCreated = 0
        var autoBarcodes = 0

        for (unknown in selectedFolders.filter { it !in byName }) {
            globalErrors += "One selected folder is not part of the scanned source: $unknown."
        }
        for (folder in scan.folders.filter { it.name in selectedFolders }) {
            val resolved = try {
                resolveImportCategory(shopId, folder.name, categoryMappings[folder.name])
            } catch (exception: Exception) {
                globalErrors += "The category mapping for \"${folder.name}\" was not valid: ${exception.message ?: "unknown error"}"
                null
            } ?: continue
            val category = resolved.first
            val categoryCreated = resolved.second
            if (categoryCreated) categoriesCreated++

            var imported = 0
            var updated = 0
            var errors = 0
            var auto = 0
            val errorDetails = mutableListOf<String>()
            for (file in folder.files) {
                val parsed = file.parsed
                if (!parsed.ok) {
                    errors++
                    if (errorDetails.size < 20) errorDetails += "${file.name}: ${parsed.error ?: "Invalid filename."}"
                    continue
                }
                val outcome = try {
                    val bytes = readFile(file) ?: throw IllegalArgumentException("The image could not be opened.")
                    validateImportedJpeg(bytes)
                    val image = saveProductImage(bytes, parsed.description, parsed.barcode)
                    try {
                        importOneProduct(
                            shop = shop,
                            userId = userId,
                            categoryId = category.id,
                            parsed = parsed,
                            updateStock = updateStock,
                            image = image,
                        )
                    } catch (exception: Exception) {
                        deleteUnreferencedProductImage(image.absolutePath)
                        throw exception
                    }
                } catch (exception: Exception) {
                    errors++
                    if (errorDetails.size < 20) {
                        errorDetails += "${file.name}: ${exception.message ?: "The image could not be imported."}"
                    }
                    null
                }
                when (outcome) {
                    "imported" -> {
                        imported++
                        if (parsed.autoBarcode) auto++
                    }
                    "updated" -> {
                        updated++
                        if (parsed.autoBarcode) auto++
                    }
                }
            }
            reports += FolderImportFolderReport(
                folder = folder.name,
                categoryId = category.id,
                categoryName = category.name,
                categoryCreated = categoryCreated,
                total = folder.files.size,
                imported = imported,
                updated = updated,
                errors = errors,
                autoBarcodes = auto,
                errorDetails = errorDetails,
            )
            importedTotal += imported
            updatedTotal += updated
            errorsTotal += errors
            autoBarcodes += auto
        }

        refreshImageBackup()
        return FolderImportReport(
            folders = reports,
            imported = importedTotal,
            updated = updatedTotal,
            errors = errorsTotal,
            categoriesCreated = categoriesCreated,
            autoBarcodes = autoBarcodes,
            globalErrors = globalErrors,
        )
    }

    private fun resolveImportCategory(shopId: Long, folderName: String, mapping: Long?): Pair<Category, Boolean> {
        if (mapping != null) {
            val valid = db.rawQuery(
                "SELECT COUNT(*) FROM categories WHERE id = ? AND shop_id = ? AND active = 1",
                arrayOf(mapping.toString(), shopId.toString()),
            ).use { cursor -> cursor.moveToFirst() && cursor.getInt(0) > 0 }
            if (!valid) throw IllegalArgumentException("Category not found in this shop.")
            val category = getCategory(mapping) ?: throw IllegalArgumentException("Category not found in this shop.")
            return category to false
        }
        val slug = ImageParser.slugify(folderName)
        val categories = getCategories(shopId)
        val existing = categories.firstOrNull {
            it.slug == slug || it.name.equals(folderName.trim(), ignoreCase = true)
        }
        if (existing != null) return existing to false
        val name = folderName.trim().take(60)
        require(name.isNotEmpty()) { "The category folder name is empty." }
        val palette = listOf("#0F766E", "#2563EB", "#7C3AED", "#DB2777", "#EA580C", "#0891B2", "#65A30D", "#CA8A04")
        val created = saveCategory(shopId, 0, name, palette[categories.size % palette.size], refreshBackup = false)
        return created to true
    }

    private fun importOneProduct(
        shop: Shop,
        userId: Long,
        categoryId: Long,
        parsed: FolderImportParsed,
        updateStock: Boolean,
        image: File,
    ): String {
        var existingId = db.rawQuery(
            "SELECT id FROM products WHERE shop_id = ? AND barcode = ? AND description = ? ORDER BY active DESC, id LIMIT 1",
            arrayOf(shop.id.toString(), parsed.barcode, parsed.description),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
        if (existingId == 0L) {
            existingId = db.rawQuery(
                "SELECT id FROM products WHERE shop_id = ? AND barcode = ? ORDER BY active DESC, id LIMIT 1",
                arrayOf(shop.id.toString(), parsed.barcode),
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
        }
        val existing = if (existingId == 0L) null else getProduct(existingId)
            ?: throw IllegalArgumentException("Product not found.")
        val now = now()
        if (existing != null) {
            val newQty = if (updateStock) parsed.qty else existing.qty
            if (updateStock && parsed.qty < 0.0 && !shop.allowNegativeStock) {
                throw IllegalArgumentException("Stock cannot be negative for this shop.")
            }
            db.beginTransaction()
            try {
                val values = ContentValues().apply {
                    put("category_id", categoryId)
                    put("description", parsed.description)
                    put("qty", Money.round3(newQty))
                    put("unit", parsed.unit)
                    put("price1", parsed.price1)
                    put("price2", parsed.price2)
                    put("price3", parsed.price3)
                    put("image_path", image.absolutePath)
                    put("image_filename", image.name)
                    put("active", 1)
                    put("updated_at", now)
                }
                val changed = db.update(
                    "products", values, "id = ? AND shop_id = ?",
                    arrayOf(existing.id.toString(), shop.id.toString()),
                )
                if (changed < 1) throw IllegalArgumentException("Product not found.")
                if (updateStock && kotlin.math.abs(newQty - existing.qty) > 0.0005) {
                    addMovement(
                        shop.id, existing.id, userId, "import", newQty - existing.qty, newQty,
                        parsed.barcode, "Stock set from folder import", now,
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            if (existing.imagePath.isNotBlank() && existing.imagePath != image.absolutePath) {
                deleteUnreferencedProductImage(existing.imagePath)
            }
            return "updated"
        }

        if (parsed.qty < 0.0 && !shop.allowNegativeStock) {
            throw IllegalArgumentException("Stock cannot be negative for this shop.")
        }
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("shop_id", shop.id)
                put("category_id", categoryId)
                put("barcode", parsed.barcode)
                put("description", parsed.description)
                put("qty", parsed.qty)
                put("unit", parsed.unit)
                put("low_stock_level", 5.0)
                put("price1", parsed.price1)
                put("price2", parsed.price2)
                put("price3", parsed.price3)
                put("cost", 0.0)
                put("image_path", image.absolutePath)
                put("image_filename", image.name)
                put("active", 1)
                put("created_at", now)
                put("updated_at", now)
            }
            val id = db.insertOrThrow("products", null, values)
            addMovement(
                shop.id, id, userId, "import", parsed.qty, parsed.qty,
                parsed.barcode, "Initial stock from folder import", now,
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return "imported"
    }

    private fun readTreeDocumentBytes(treeUri: String, documentId: String): ByteArray {
        val tree = Uri.parse(treeUri)
        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, documentId)
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_FOLDER_IMPORT_BYTES) throw IllegalArgumentException("The image is larger than 12 MB.")
                output.write(buffer, 0, read)
            }
            return output.toByteArray()
        }
        throw IllegalArgumentException("The image could not be opened.")
    }

    private fun validateImportedJpeg(bytes: ByteArray) {
        require(bytes.isNotEmpty()) { "The selected image is empty." }
        require(bytes.size <= MAX_FOLDER_IMPORT_BYTES) { "The image is larger than 12 MB." }
        require(
            bytes.size >= 4 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte(),
        ) { "That file is not a readable JPG image." }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        require(options.outWidth > 0 && options.outHeight > 0) { "That file is not a readable JPG image." }
    }

    private fun deleteUnreferencedProductImage(path: String) {
        if (path.isBlank()) return
        val file = File(path)
        val root = File(appContext.filesDir, "products").absolutePath + File.separator
        if (!file.absolutePath.startsWith(root)) return
        val references = scalarLong(
            "SELECT COUNT(*) FROM products WHERE image_path = '${path.replace("'", "''")}' AND active = 1",
        )
        if (references == 0L) file.delete()
    }

    /**
     * Reconciles the shared Download/PowerPOS folder with current product data.
     * Product photos use the folder-import name
     * `barcode_description_qty_unit_price1_price2_price3.jpg` inside a folder
     * for their current category; the logo stays `shoplogo.png` and the current
     * shop settings are written to `shopsetting.json` at the backup root.
     */
    fun syncImagesToBackup(): ImageBackupSyncResult {
        val result = syncProductImages()
        syncSettingsBackup()
        return result
    }

    /**
     * Creates the full local backup: a consistent SQLite snapshot, the shop
     * settings JSON, every product photo referenced by the catalogue (including
     * inactive products), the shop logo and a manifest. The archive is written
     * to app-private cache for sharing and copied to Download/PowerPOS when the
     * shared backup folder is available. Restoring from a ZIP is not implemented.
     */
    @Synchronized
    fun createBackupZip(): BackupZipResult {
        val shop = getShop() ?: throw IllegalStateException("The shop was not found.")
        val created = Date()
        val directory = File(appContext.cacheDir, "backups")
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IllegalStateException("The backup folder could not be created.")
        }
        val fileName = uniqueBackupFileName(created, directory)
        val output = File(directory, fileName)
        val temporary = File(directory, ".$fileName.tmp")
        val snapshot = File(directory, ".snapshot-${UUID.randomUUID()}.db")
        try {
            snapshotDatabase(snapshot)
            val images = backupProductImages()
            val logoFile = ShopLogo.file(appContext, shop.imagePath)
            val logo = logoFile?.let { BackupZipAsset(BackupZip.SHOP_PREFIX + it.name, it) }
            val settings = ShopSettingsBackup.json(shop)
            val manifest = BackupZip.manifestJson(
                createdAt = created,
                appVersion = BuildConfig.VERSION_NAME,
                appVersionCode = BuildConfig.VERSION_CODE,
                schemaVersion = DB_VERSION,
                shopCode = shop.code,
                shopName = shop.name,
                products = scalarLong("SELECT COUNT(*) FROM products").toInt(),
                categories = scalarLong("SELECT COUNT(*) FROM categories").toInt(),
                sales = scalarLong("SELECT COUNT(*) FROM sales").toInt(),
                users = countUsers(),
                productImages = images.size,
                logoEntry = logo?.entryName,
            )
            BackupZip.write(
                output = temporary,
                database = snapshot,
                settingsJson = settings,
                manifestJson = manifest,
                productImages = images,
                logo = logo,
            )
            if (output.exists()) output.delete()
            if (!temporary.renameTo(output)) temporary.copyTo(output, overwrite = true)
            val saved = runCatching { imageBackup.saveBackupZip(fileName, output) }.getOrDefault(false)
            // The cache only needs to keep the latest shareable archive.
            runCatching {
                directory.listFiles()?.forEach { file ->
                    if (file != output &&
                        file.name.startsWith(BackupZip.FILE_PREFIX) &&
                        file.name.endsWith(".zip")
                    ) {
                        file.delete()
                    }
                }
            }
            return BackupZipResult(
                file = output,
                fileName = fileName,
                sizeBytes = output.length(),
                savedToBackupFolder = saved,
                productImages = images.size,
                logoIncluded = logo != null,
                schemaVersion = DB_VERSION,
            )
        } catch (exception: Exception) {
            output.delete()
            throw exception
        } finally {
            snapshot.delete()
            temporary.delete()
        }
    }

    private fun uniqueBackupFileName(created: Date, directory: File): String {
        val base = BackupZip.fileName(created).removeSuffix(".zip")
        val existing = runCatching { imageBackup.names() }.getOrDefault(emptySet())
        var sequence = 1
        while (true) {
            val candidate = if (sequence == 1) "$base.zip" else "$base-$sequence.zip"
            if (candidate !in existing && !File(directory, candidate).exists()) return candidate
            sequence++
        }
    }

    /**
     * A consistent database copy. Android 11+ (SQLite 3.27+) uses VACUUM INTO;
     * older releases copy the main file while a write transaction excludes
     * other database work.
     */
    private fun snapshotDatabase(target: File) {
        if (target.exists()) target.delete()
        val database = db
        val vacuum = runCatching { database.execSQL("VACUUM INTO ?", arrayOf(target.absolutePath)) }
        if (vacuum.isSuccess && target.isFile && target.length() > 0L) return
        target.delete()
        runCatching { database.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() } }
        database.beginTransaction()
        try {
            val source = File(database.path ?: throw IllegalStateException("The database file is unavailable."))
            source.inputStream().buffered().use { input ->
                target.outputStream().buffered().use { output -> input.copyTo(output) }
            }
        } finally {
            database.endTransaction()
        }
        if (!target.isFile || target.length() == 0L) {
            throw IllegalStateException("The database snapshot could not be created.")
        }
    }

    private fun backupProductImages(): List<BackupZipAsset> {
        val root = runCatching { File(appContext.filesDir, "products").canonicalFile }.getOrNull()
            ?: return emptyList()
        val assets = sortedMapOf<String, BackupZipAsset>()
        val seenImages = mutableSetOf<String>()
        db.rawQuery(
            "SELECT p.id, p.barcode, p.description, p.qty, p.unit, p.price1, p.price2, p.price3, " +
                "p.image_path, c.name AS category_name " +
                "FROM products p LEFT JOIN categories c ON c.id = p.category_id " +
                "WHERE p.image_path <> '' ORDER BY p.id",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val file = runCatching { File(cursor.text("image_path")).canonicalFile }.getOrNull() ?: continue
                if (!file.isFile || !file.path.startsWith(root.path + File.separator)) continue
                if (!seenImages.add(file.path)) continue
                val product = Product(
                    id = cursor.long("id"),
                    barcode = cursor.text("barcode"),
                    description = cursor.text("description"),
                    qty = cursor.dbl("qty"),
                    unit = cursor.text("unit"),
                    price1 = cursor.dbl("price1"),
                    price2 = cursor.dbl("price2"),
                    price3 = cursor.dbl("price3"),
                )
                val baseName = ProductBackupName.forProduct(product)
                val folder = BackupFolderName.forCategory(cursor.text("category_name"))
                val prefix = BackupZip.PRODUCTS_PREFIX + folder + "/"
                var entryName = prefix + baseName
                var sequence = 2
                while (entryName in assets) {
                    entryName = prefix + baseName.removeSuffix(".jpg") + "-$sequence.jpg"
                    sequence++
                }
                assets[entryName] = BackupZipAsset(entryName, file)
            }
        }
        return assets.values.toList()
    }

    private fun syncProductImages(): ImageBackupSyncResult {
        val logo = getShop()?.imagePath?.let { ShopLogo.file(appContext, it) }
        val copied = imageBackup.sync(imageBackupProducts(), logo)
        return ImageBackupSyncResult(copied = copied, available = imageBackup.available)
    }

    private fun imageBackupProducts(): List<ImageBackupProduct> {
        val shop = getShop() ?: return emptyList()
        return getProducts(shop.id).mapNotNull { product ->
            if (product.imagePath.isBlank()) return@mapNotNull null
            val file = File(product.imagePath)
            if (!isProductImageFile(file)) return@mapNotNull null
            ImageBackupProduct(
                displayName = ProductBackupName.forProduct(product),
                file = file,
                categoryName = product.categoryName,
            )
        }
    }

    private fun refreshImageBackup() {
        runCatching { syncProductImages() }
    }

    private fun syncSettingsBackup() {
        runCatching {
            val shop = getShop() ?: return@runCatching
            imageBackup.backupSettings(ShopSettingsBackup.json(shop))
        }
    }

    private fun syncLogoBackup() {
        val logo = getShop()?.imagePath?.let { ShopLogo.file(appContext, it) }
        imageBackup.backupLogo(logo)
    }

    // ---------------------------------------------------------------- add-ons ---

    fun getActiveOptions(productId: Long): List<ProductOption> {
        val result = mutableListOf<ProductOption>()
        db.rawQuery(
            "SELECT * FROM product_options WHERE product_id = ? AND active = 1 ORDER BY sort_order, id",
            arrayOf(productId.toString()),
        ).use { c -> while (c.moveToNext()) result += mapOption(c) }
        return result
    }

    fun getActiveOptionsForProducts(productIds: Collection<Long>): Map<Long, List<ProductOption>> {
        if (productIds.isEmpty()) return emptyMap()
        val ids = productIds.distinct().joinToString(",") { it.toString() }
        val result = mutableMapOf<Long, MutableList<ProductOption>>()
        db.rawQuery(
            "SELECT * FROM product_options WHERE active = 1 AND product_id IN ($ids) ORDER BY product_id, sort_order, id",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val option = mapOption(c)
                result.getOrPut(option.productId) { mutableListOf() } += option
            }
        }
        return result
    }

    /** Returns every stored row, including deactivated add-ons (used by compatibility tests/tools). */
    fun getAllOptions(productId: Long): List<ProductOption> {
        val result = mutableListOf<ProductOption>()
        db.rawQuery("SELECT * FROM product_options WHERE product_id = ? ORDER BY sort_order, id", arrayOf(productId.toString())).use { c ->
            while (c.moveToNext()) result += mapOption(c)
        }
        return result
    }

    /**
     * Saves the add-on editor for a product. Existing rows keep their id so
     * pending bills can be checked; omitted rows are set inactive.
     */
    fun saveProductOptions(productId: Long, rows: List<OptionDraft>): List<ProductOption> {
        val now = now()
        db.beginTransaction()
        try {
            val existing = optionIds(productId)
            val normalized = OptionRules.normalize(productId, rows, existing)
            applyOptions(productId, normalized, now)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return getActiveOptions(productId)
    }

    private fun optionIds(productId: Long): Set<Long> {
        val ids = mutableSetOf<Long>()
        db.rawQuery("SELECT id FROM product_options WHERE product_id = ?", arrayOf(productId.toString())).use { c ->
            while (c.moveToNext()) ids += c.getLong(0)
        }
        return ids
    }

    private fun applyOptions(productId: Long, rows: List<ProductOption>, now: String) {
        val kept = mutableSetOf<Long>()
        for (row in rows) {
            val values = ContentValues().apply {
                put("name", row.name)
                put("price", row.price)
                put("sort_order", row.sortOrder)
                put("active", 1)
                put("updated_at", now)
            }
            if (row.id > 0) {
                val changed = db.update(
                    "product_options", values, "id = ? AND product_id = ?",
                    arrayOf(row.id.toString(), productId.toString()),
                )
                if (changed < 1) throw IllegalArgumentException("One of the add-ons could not be matched. Refresh and try again.")
                kept += row.id
            } else {
                values.put("product_id", productId)
                values.put("created_at", now)
                val newId = db.insertOrThrow("product_options", null, values)
                kept += newId
            }
        }
        val existing = optionIds(productId)
        for (id in existing - kept) {
            val values = ContentValues().apply {
                put("active", 0)
                put("updated_at", now)
            }
            db.update("product_options", values, "id = ? AND product_id = ?", arrayOf(id.toString(), productId.toString()))
        }
    }

    private fun seedDemoAddOns(shopId: Long) {
        if (scalarLong("SELECT COUNT(*) FROM product_options") > 0) return
        val demo = mapOf(
            "Thai Iced Tea" to listOf("Extra shot" to 15.0, "Oat milk" to 20.0, "Less sweet" to 0.0),
            "Fresh Lime Soda" to listOf("Less sweet" to 0.0, "Extra lime" to 5.0),
            "Pad Thai" to listOf("Extra peanuts" to 10.0, "Extra shrimp" to 40.0, "No egg" to 0.0),
            "Green Curry" to listOf("Extra spicy" to 0.0, "Add rice" to 15.0),
            "Thai Basil Chicken" to listOf("Fried egg" to 15.0, "Extra spicy" to 0.0),
            "Pineapple Fried Rice" to listOf("Fried egg" to 15.0, "Extra cashews" to 20.0),
            "Grilled Pork Neck" to listOf("Extra dipping sauce" to 10.0),
            "Mango Cheesecake" to listOf("Whipped cream" to 10.0),
        )
        for ((productName, options) in demo) {
            val product = db.rawQuery(
                "SELECT id FROM products WHERE shop_id = ? AND description = ? AND active = 1 LIMIT 1",
                arrayOf(shopId.toString(), productName),
            ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
            if (product <= 0) continue
            for ((name, price) in options) {
                val values = ContentValues().apply {
                    put("product_id", product)
                    put("name", name)
                    put("price", price)
                    put("sort_order", options.indexOfFirst { it.first == name })
                    put("active", 1)
                    put("created_at", now())
                    put("updated_at", now())
                }
                db.insert("product_options", null, values)
            }
        }
    }

    // ------------------------------------------------------------ pending bills ---

    fun countPending(shopId: Long): Int =
        scalarLong("SELECT COUNT(*) FROM pending_bills WHERE shop_id = $shopId").toInt()

    /**
     * Holds the cart with add-on snapshots in `items_json`. The stored total is
     * subtotal minus discount; service charge and VAT are applied at checkout.
     */
    fun holdBill(shopId: Long, userId: Long, tier: Int, lines: List<CartLine>, discount: Double, note: String): PendingBill =
        holdBill(shopId, userId, tier, lines, discount, note, now())

    internal fun holdBill(
        shopId: Long,
        userId: Long,
        tier: Int,
        lines: List<CartLine>,
        discount: Double,
        note: String,
        heldAt: String,
    ): PendingBill {
        require(lines.isNotEmpty()) { "Add at least one product before holding." }
        val billLines = CartEngine.groupedBillLines(lines)
        require(billLines.isNotEmpty()) { "The order does not contain any remaining items after corrections." }
        require(billLines.none { it.qty < 0.0 }) { "A quantity correction is larger than the original quantity." }
        require(lines.size <= CartEngine.MAX_LINES) { "A bill can hold at most ${CartEngine.MAX_LINES} lines." }
        require(countPending(shopId) < 50) { "You have 50 pending bills. Resume or delete one first." }
        val normalizedTier = tier.coerceIn(1, 3)
        var subtotal = 0.0
        var itemCount = 0.0
        var orderStartedAt = Long.MAX_VALUE
        val items = JSONArray()
        for (line in lines) {
            if (line.qty == 0.0) continue
            val product = getProduct(line.product.id)?.takeIf { it.active }
                ?: throw IllegalArgumentException("One of the products is no longer available.")
            val options = currentSelection(product, line.optionIds)
            val priced = line.copy(product = product, options = options)
            if (!line.voided) {
                subtotal += priced.lineTotal(normalizedTier)
                itemCount += line.qty
                orderStartedAt = minOf(orderStartedAt, line.orderedAt)
            }
            items.put(
                JSONObject().apply {
                    put("line_id", line.lineId)
                    put("product_id", product.id)
                    put("qty", Money.round3(line.qty))
                    put("ordered_at", line.orderedAt)
                    put("options", optionsToJson(options))
                    put("held_at", line.heldAt.orEmpty())
                    put("voided", line.voided)
                },
            )
        }
        require(items.length() > 0) { "The bill does not contain any valid products." }
        subtotal = Money.round2(subtotal)
        val finalDiscount = Money.round2(discount.coerceIn(0.0, subtotal.coerceAtLeast(0.0)))
        val cleanNote = note.trim().take(80)
        val now = heldAt
        val orderStarted = if (orderStartedAt == Long.MAX_VALUE) now else dateTime(orderStartedAt)
        val values = ContentValues().apply {
            put("shop_id", shopId)
            put("user_id", userId)
            put("order_started_at", orderStarted)
            put("price_tier", normalizedTier)
            put("discount", finalDiscount)
            put("note", cleanNote)
            put("customer_email", "")
            put("item_count", itemCount)
            put("total", Money.round2(subtotal - finalDiscount))
            put("items_json", items.toString())
            put("created_at", now)
            put("updated_at", now)
        }
        val billDate = now.take(10)
        var id = 0L
        var sequence = 0
        db.beginTransaction()
        try {
            val current = scalarLong(
                "SELECT last_number FROM pending_counters WHERE shop_id = $shopId AND bill_date = '$billDate'",
            )
            sequence = (current + 1).toInt()
            val counter = ContentValues().apply {
                put("shop_id", shopId)
                put("bill_date", billDate)
                put("last_number", sequence)
            }
            db.insertWithOnConflict("pending_counters", null, counter, SQLiteDatabase.CONFLICT_REPLACE)
            values.put("run_number", sequence)
            id = db.insertOrThrow("pending_bills", null, values)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return PendingBill(
            id = id,
            runNumber = sequence,
            userId = userId,
            note = cleanNote,
            itemCount = Money.round3(itemCount),
            total = Money.round2(subtotal - finalDiscount),
            priceTier = normalizedTier,
            discount = finalDiscount,
            createdAt = now,
            orderStartedAt = orderStarted,
            items = parsePendingItems(items.toString()),
        )
    }

    fun getPendingBills(shopId: Long): List<PendingBill> {
        val list = mutableListOf<PendingBill>()
        db.rawQuery(
            "SELECT pb.*, u.full_name AS cashier_name FROM pending_bills pb " +
                "LEFT JOIN users u ON u.id = pb.user_id WHERE pb.shop_id = ? ORDER BY pb.created_at DESC, pb.id DESC",
            arrayOf(shopId.toString()),
        ).use { c -> while (c.moveToNext()) list += mapPending(c) }
        return list
    }

    /**
     * Removes and returns a held bill only after its products and every selected
     * add-on are confirmed active. Live add-on prices replace stored snapshots.
     */
    fun resumePending(shopId: Long, id: Long): Pair<PendingBill, List<CartLine>> {
        db.beginTransaction()
        try {
            var bill: PendingBill? = null
            db.rawQuery(
                "SELECT pb.*, u.full_name AS cashier_name FROM pending_bills pb " +
                    "LEFT JOIN users u ON u.id = pb.user_id WHERE pb.id = ? AND pb.shop_id = ?",
                arrayOf(id.toString(), shopId.toString()),
            ).use { c -> if (c.moveToFirst()) bill = mapPending(c) }
            val held = bill ?: throw IllegalArgumentException("That pending bill was not found.")
            var lines = emptyList<CartLine>()
            val activeOptions = getActiveOptionsForProducts(held.items.map { it.productId })
            for (item in held.items) {
                val product = getProduct(item.productId)?.takeIf { it.active }
                    ?: throw IllegalArgumentException("A product on this bill is no longer available. Delete the bill or add the product again.")
                for (option in item.options) {
                    val active = activeOptions[product.id].orEmpty().firstOrNull { it.id == option.id && it.active }
                        ?: throw IllegalArgumentException(
                            "An add-on on this bill is no longer available. Delete the bill or add the product again.",
                        )
                }
                val current = item.options.map { selected ->
                    val live = activeOptions[product.id].orEmpty().first { it.id == selected.id }
                    OptionSnapshot(live.id, live.name, Money.round2(live.price))
                }
                lines = CartEngine.add(
                    lines,
                    product,
                    current,
                    item.qty,
                    item.orderedAt,
                    heldAt = item.heldAt.ifBlank { held.createdAt },
                    voided = item.voided,
                )
            }
            db.delete("pending_bills", "id = ? AND shop_id = ?", arrayOf(id.toString(), shopId.toString()))
            db.setTransactionSuccessful()
            return held to lines
        } finally {
            db.endTransaction()
        }
    }

    fun deletePending(shopId: Long, id: Long) {
        val changed = db.delete("pending_bills", "id = ? AND shop_id = ?", arrayOf(id.toString(), shopId.toString()))
        if (changed < 1) throw IllegalArgumentException("That pending bill was not found.")
    }

    // --------------------------------------------------------------- checkout ---

    fun checkout(
        userId: Long,
        tier: Int,
        lines: List<CartLine>,
        discount: Double,
        method: String,
        paid: Double,
        note: String,
    ): SaleRecord {
        val shop = getShop() ?: throw IllegalArgumentException("This shop is not available.")
        require(lines.isNotEmpty()) { "Add at least one product to the order." }
        require(lines.size <= CartEngine.MAX_LINES) { "A sale can contain at most ${CartEngine.MAX_LINES} lines." }
        val normalizedTier = tier.coerceIn(1, 3)
        val today = dateOnly()
        val billsToday = scalarLong("SELECT COUNT(*) FROM sales WHERE shop_id = ${shop.id} AND substr(created_at,1,10) = '$today'")
        if (shop.dailyBillQuota > 0 && billsToday >= shop.dailyBillQuota) {
            throw IllegalArgumentException("The daily bill quota for this shop has been reached.")
        }
        val payMethod = method.trim().lowercase(Locale.US).ifEmpty { "cash" }
        require(payMethod in setOf("cash", "card", "qr", "transfer", "other")) { "Choose a valid payment method." }

        val validatedLines = mutableListOf<CartLine>()
        for (line in lines) {
            if (line.voided || line.qty == 0.0) continue
            val qty = Money.round3(line.qty)
            require(kotlin.math.abs(qty) <= CartEngine.MAX_QTY) { "Quantity cannot exceed 100,000." }
            val product = getProduct(line.product.id)?.takeIf { it.active }
                ?: throw IllegalArgumentException("One of the products is no longer available.")
            val options = currentSelection(product, line.optionIds)
            validatedLines += line.copy(product = product, qty = qty, options = options)
        }
        // New-item corrections may be negative, but each grouped sale quantity
        // must be non-negative and zero groups are dropped. Voided held items
        // stay as an audit log and are excluded by groupedBillLines.
        val pricedLines = CartEngine.groupedBillLines(validatedLines)
        require(pricedLines.none { it.qty < 0.0 }) {
            "A quantity correction is larger than the original quantity."
        }
        require(pricedLines.isNotEmpty()) {
            "The order does not contain any remaining items after corrections."
        }
        val requestedByProduct = mutableMapOf<Long, Double>()
        for (line in pricedLines) {
            val requestedTotal = Money.round3((requestedByProduct[line.product.id] ?: 0.0) + line.qty)
            if (!shop.allowNegativeStock && requestedTotal > line.product.qty + 0.0005) {
                throw IllegalArgumentException(
                    "Only ${Money.quantityWithUnit(line.product.qty, line.product.unit)} of \"${line.product.description}\" remain in stock.",
                )
            }
            requestedByProduct[line.product.id] = requestedTotal
        }
        val subtotal = Money.round2(pricedLines.sumOf { it.lineTotal(normalizedTier) })
        val finalDiscount = Money.round2(discount.coerceAtLeast(0.0))
        require(finalDiscount <= subtotal) { "The discount cannot be greater than the subtotal." }
        val totals = Totals.compute(subtotal, finalDiscount, shop.serviceChargePercent, shop.vatPercent)
        val paidCash = if (payMethod == "cash") Money.round2(paid.coerceAtLeast(0.0)) else totals.total
        require(paidCash >= totals.total) { "The amount received is less than the total due." }
        val cleanNote = note.trim().take(255)
        val now = now()
        val datePart = SimpleDateFormat("yyMMdd", Locale.US).format(Date())
        val itemsJsonLines = JSONArray()
        pricedLines.forEach { line ->
            itemsJsonLines.put(
                JSONObject().apply {
                    put("description", line.product.description)
                    put("qty", line.qty)
                    put("unit_price", line.unitPrice(normalizedTier))
                    put("line_total", line.lineTotal(normalizedTier))
                    put("options", optionsToJson(line.options))
                },
            )
        }
        var saleId = 0L
        var receiptNo = ""
        db.beginTransaction()
        try {
            val currentSequence = scalarLong(
                "SELECT last_number FROM sale_counters WHERE shop_id = ${shop.id} AND sale_date = '$today'",
            )
            val sequence = currentSequence + 1
            val counter = ContentValues().apply {
                put("shop_id", shop.id)
                put("sale_date", today)
                put("last_number", sequence)
            }
            db.insertWithOnConflict("sale_counters", null, counter, SQLiteDatabase.CONFLICT_REPLACE)
            receiptNo = receiptPrefix(shop.code) + "-" + datePart + "-" + String.format(Locale.US, "%04d", sequence)
            val saleValues = ContentValues().apply {
                put("shop_id", shop.id)
                put("user_id", userId)
                put("receipt_no", receiptNo)
                put("price_tier", normalizedTier)
                put("subtotal", totals.subtotal)
                put("discount", totals.discount)
                put("service_charge", totals.serviceCharge)
                put("vat_amount", totals.vatAmount)
                put("service_charge_percent", shop.serviceChargePercent)
                put("vat_percent", shop.vatPercent)
                put("total", totals.total)
                put("paid", paidCash)
                put("change_amount", Money.round2(paidCash - totals.total))
                put("payment_method", payMethod)
                put("status", "completed")
                put("note", cleanNote)
                put("customer_email", "")
                put("created_at", now)
            }
            saleId = db.insertOrThrow("sales", null, saleValues)
            val remainingByProduct = mutableMapOf<Long, Double>()
            for (line in pricedLines) {
                val unitPrice = line.unitPrice(normalizedTier)
                val lineTotal = line.lineTotal(normalizedTier)
                val itemValues = ContentValues().apply {
                    put("sale_id", saleId)
                    put("product_id", line.product.id)
                    put("barcode", line.product.barcode)
                    put("description", line.product.description)
                    put("unit", line.product.unit)
                    put("qty", line.qty)
                    put("unit_price", unitPrice)
                    put("line_total", lineTotal)
                    put("options_json", if (line.options.isEmpty()) "" else optionsToJson(line.options).toString())
                }
                db.insertOrThrow("sale_items", null, itemValues)
                val availableBefore = remainingByProduct.getOrPut(line.product.id) { line.product.qty }
                val newQty = Money.round3(availableBefore - line.qty)
                remainingByProduct[line.product.id] = newQty
                val update = ContentValues().apply {
                    put("qty", newQty)
                    put("updated_at", now)
                }
                db.update("products", update, "id = ?", arrayOf(line.product.id.toString()))
                addMovement(
                    shop.id,
                    line.product.id,
                    userId,
                    "sale",
                    -line.qty,
                    newQty,
                    receiptNo,
                    "Sold at ${PriceTier.label(normalizedTier)}",
                    now,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refreshImageBackup()
        val cashier = getUser(userId)
        return SaleRecord(
            id = saleId,
            receiptNo = receiptNo,
            subtotal = totals.subtotal,
            discount = totals.discount,
            serviceCharge = totals.serviceCharge,
            serviceChargePercent = shop.serviceChargePercent,
            vatAmount = totals.vatAmount,
            vatPercent = shop.vatPercent,
            total = totals.total,
            paid = paidCash,
            change = Money.round2(paidCash - totals.total),
            paymentMethod = payMethod,
            priceTier = normalizedTier,
            note = cleanNote,
            createdAt = now,
            cashierName = cashier?.fullName ?: "Staff",
            cashierId = userId,
            lines = pricedLines.map {
                SaleLine(
                    productId = it.product.id,
                    description = it.product.description,
                    unit = it.product.unit,
                    barcode = it.product.barcode,
                    qty = it.qty,
                    unitPrice = it.unitPrice(normalizedTier),
                    lineTotal = it.lineTotal(normalizedTier),
                    options = it.options,
                )
            },
            shop = shop,
        )
    }

    fun getSale(saleId: Long): SaleRecord? {
        var record: SaleRecord? = null
        db.rawQuery(
            "SELECT s.*, u.full_name AS cashier_name FROM sales s LEFT JOIN users u ON u.id = s.user_id WHERE s.id = ?",
            arrayOf(saleId.toString()),
        ).use { c ->
            if (c.moveToFirst()) {
                val shop = getShop()
                record = SaleRecord(
                    id = c.long("id"),
                    receiptNo = c.text("receipt_no"),
                    subtotal = c.dbl("subtotal"),
                    discount = c.dbl("discount"),
                    serviceCharge = c.dbl("service_charge"),
                    serviceChargePercent = c.dbl("service_charge_percent"),
                    vatAmount = c.dbl("vat_amount"),
                    vatPercent = c.dbl("vat_percent"),
                    total = c.dbl("total"),
                    paid = c.dbl("paid"),
                    change = c.dbl("change_amount"),
                    paymentMethod = c.text("payment_method"),
                    priceTier = c.dbl("price_tier").toInt(),
                    note = c.text("note"),
                    createdAt = c.text("created_at"),
                    cashierName = c.text("cashier_name"),
                    cashierId = if (c.isNull(c.getColumnIndexOrThrow("user_id"))) 0 else c.long("user_id"),
                    shop = shop,
                )
            }
        }
        val base = record ?: return null
        val lines = mutableListOf<SaleLine>()
        db.rawQuery("SELECT * FROM sale_items WHERE sale_id = ? ORDER BY id", arrayOf(saleId.toString())).use { c ->
            while (c.moveToNext()) {
                val optionsIndex = c.getColumnIndex("options_json")
                lines += SaleLine(
                    productId = if (c.isNull(c.getColumnIndexOrThrow("product_id"))) 0 else c.long("product_id"),
                    description = c.text("description"),
                    unit = c.text("unit"),
                    barcode = c.text("barcode"),
                    qty = c.dbl("qty"),
                    unitPrice = c.dbl("unit_price"),
                    lineTotal = c.dbl("line_total"),
                    options = if (optionsIndex < 0) emptyList() else optionsFromJson(c.getString(optionsIndex)),
                )
            }
        }
        return base.copy(lines = lines)
    }

    fun getRecentSales(shopId: Long, limit: Int = 50): List<SaleSummary> {
        val result = mutableListOf<SaleSummary>()
        db.rawQuery(
            "SELECT s.*, u.full_name AS cashier_name, " +
                "(SELECT COALESCE(SUM(si.qty),0) FROM sale_items si WHERE si.sale_id = s.id) AS item_count, " +
                "(SELECT COUNT(*) FROM sale_items si WHERE si.sale_id = s.id AND si.options_json IS NOT NULL AND si.options_json <> '' AND si.options_json <> '[]') AS option_lines " +
                "FROM sales s LEFT JOIN users u ON u.id = s.user_id WHERE s.shop_id = ? ORDER BY s.id DESC LIMIT ?",
            arrayOf(shopId.toString(), limit.coerceAtLeast(1).toString()),
        ).use { c ->
            while (c.moveToNext()) {
                result += SaleSummary(
                    id = c.long("id"),
                    receiptNo = c.text("receipt_no"),
                    createdAt = c.text("created_at"),
                    total = c.dbl("total"),
                    paymentMethod = c.text("payment_method"),
                    cashierName = c.text("cashier_name"),
                    itemCount = c.dbl("item_count"),
                    note = c.text("note"),
                    hasAddOns = c.getInt(c.getColumnIndexOrThrow("option_lines")) > 0,
                )
            }
        }
        return result
    }

    fun getDayStats(shopId: Long): DayStats {
        val today = dateOnly()
        var bills = 0
        var revenue = 0.0
        db.rawQuery(
            "SELECT COUNT(*), COALESCE(SUM(total),0) FROM sales WHERE shop_id = ? AND substr(created_at,1,10) = ?",
            arrayOf(shopId.toString(), today),
        ).use { c ->
            if (c.moveToFirst()) {
                bills = c.getInt(0)
                revenue = c.getDouble(1)
            }
        }
        return DayStats(bills, Money.round2(revenue), countPending(shopId))
    }

    /** Builds the CSV export (all completed sales for the shop). */
    fun salesCsv(shopId: Long): String {
        val builder = StringBuilder("receipt_no,created_at,description,qty,unit_price,line_total,add_ons,payment,total,paid,change\n")
        db.rawQuery(
            "SELECT s.receipt_no, s.created_at, si.description, si.qty, si.unit_price, si.line_total, " +
                "si.options_json, s.payment_method, s.total, s.paid, s.change_amount FROM sales s " +
                "JOIN sale_items si ON si.sale_id = s.id WHERE s.shop_id = ? ORDER BY s.id, si.id",
            arrayOf(shopId.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                val optionIndex = c.getColumnIndex("options_json")
                val labels = if (optionIndex < 0) emptyList() else optionsFromJson(c.getString(optionIndex)).map { it.name }
                builder.append(csv(c.getString(0))).append(',')
                    .append(csv(c.getString(1))).append(',')
                    .append(csv(c.getString(2))).append(',')
                    .append(c.getDouble(3)).append(',')
                    .append(c.getDouble(4)).append(',')
                    .append(c.getDouble(5)).append(',')
                    .append(csv(labels.joinToString("; "))).append(',')
                    .append(csv(c.getString(7))).append(',')
                    .append(c.getDouble(8)).append(',')
                    .append(c.getDouble(9)).append(',')
                    .append(c.getDouble(10)).append('\n')
            }
        }
        return builder.toString()
    }

    private fun csv(value: String?): String = "\"" + value.orEmpty().replace("\"", "\"\"") + "\""

    // ---------------------------------------------------------------- reports ---

    fun getReport(shopId: Long, startDate: String, endDate: String): ShopReport {
        var bills = 0
        var subtotal = 0.0
        var discount = 0.0
        var service = 0.0
        var vat = 0.0
        var total = 0.0
        db.rawQuery(
            "SELECT COUNT(*), COALESCE(SUM(subtotal),0), COALESCE(SUM(discount),0), COALESCE(SUM(service_charge),0), " +
                "COALESCE(SUM(vat_amount),0), COALESCE(SUM(total),0) FROM sales WHERE shop_id = ? " +
                "AND substr(created_at,1,10) BETWEEN ? AND ?",
            arrayOf(shopId.toString(), startDate, endDate),
        ).use { c ->
            if (c.moveToFirst()) {
                bills = c.getInt(0)
                subtotal = c.getDouble(1)
                discount = c.getDouble(2)
                service = c.getDouble(3)
                vat = c.getDouble(4)
                total = c.getDouble(5)
            }
        }
        val items = scalarDouble(
            "SELECT COALESCE(SUM(si.qty),0) FROM sale_items si JOIN sales s ON s.id = si.sale_id " +
                "WHERE s.shop_id = $shopId AND substr(s.created_at,1,10) BETWEEN ? AND ?",
            arrayOf(startDate, endDate),
        )
        val payments = mutableListOf<ReportPayment>()
        db.rawQuery(
            "SELECT payment_method, COUNT(*), COALESCE(SUM(total),0) FROM sales WHERE shop_id = ? " +
                "AND substr(created_at,1,10) BETWEEN ? AND ? GROUP BY payment_method ORDER BY SUM(total) DESC",
            arrayOf(shopId.toString(), startDate, endDate),
        ).use { c ->
            while (c.moveToNext()) payments += ReportPayment(c.getString(0), c.getInt(1), Money.round2(c.getDouble(2)))
        }
        val top = mutableListOf<ReportProduct>()
        db.rawQuery(
            "SELECT si.description, COALESCE(SUM(si.qty),0) AS qty, COALESCE(SUM(si.line_total),0) AS revenue, " +
                "COALESCE(SUM(CASE WHEN si.options_json IS NOT NULL AND si.options_json <> '' AND si.options_json <> '[]' THEN si.qty ELSE 0 END),0) AS option_qty " +
                "FROM sale_items si JOIN sales s ON s.id = si.sale_id WHERE s.shop_id = ? " +
                "AND substr(s.created_at,1,10) BETWEEN ? AND ? GROUP BY si.description ORDER BY revenue DESC, si.description LIMIT 12",
            arrayOf(shopId.toString(), startDate, endDate),
        ).use { c ->
            while (c.moveToNext()) {
                top += ReportProduct(c.getString(0), c.getDouble(1), Money.round2(c.getDouble(2)), c.getDouble(3))
            }
        }
        val favorites = mutableListOf<ReportProduct>()
        db.rawQuery(
            "SELECT si.description, COALESCE(SUM(si.qty),0) AS qty, COALESCE(SUM(si.line_total),0) AS revenue, " +
                "COALESCE(SUM(CASE WHEN si.options_json IS NOT NULL AND si.options_json <> '' AND si.options_json <> '[]' THEN si.qty ELSE 0 END),0) AS option_qty " +
                "FROM sale_items si JOIN sales s ON s.id = si.sale_id WHERE s.shop_id = ? " +
                "AND substr(s.created_at,1,10) BETWEEN ? AND ? GROUP BY si.description " +
                "ORDER BY qty DESC, revenue DESC, si.description LIMIT 10",
            arrayOf(shopId.toString(), startDate, endDate),
        ).use { c ->
            while (c.moveToNext()) {
                favorites += ReportProduct(c.getString(0), c.getDouble(1), Money.round2(c.getDouble(2)), c.getDouble(3))
            }
        }
        val categories = mutableListOf<ReportCategory>()
        db.rawQuery(
            "SELECT COALESCE(NULLIF(TRIM(c.name), ''), 'Uncategorised') AS category_name, " +
                "COALESCE(SUM(si.qty),0) AS qty, COALESCE(SUM(si.line_total),0) AS revenue " +
                "FROM sale_items si JOIN sales s ON s.id = si.sale_id " +
                "LEFT JOIN products p ON p.id = si.product_id " +
                "LEFT JOIN categories c ON c.id = p.category_id " +
                "WHERE s.shop_id = ? AND substr(s.created_at,1,10) BETWEEN ? AND ? " +
                "GROUP BY category_name ORDER BY qty DESC, revenue DESC, category_name",
            arrayOf(shopId.toString(), startDate, endDate),
        ).use { c ->
            while (c.moveToNext()) {
                categories += ReportCategory(c.getString(0), c.getDouble(1), Money.round2(c.getDouble(2)))
            }
        }
        val days = mutableListOf<ReportDay>()
        db.rawQuery(
            "SELECT substr(created_at,1,10), COUNT(*), COALESCE(SUM(total),0) FROM sales WHERE shop_id = ? " +
                "AND substr(created_at,1,10) BETWEEN ? AND ? GROUP BY substr(created_at,1,10) ORDER BY 1",
            arrayOf(shopId.toString(), startDate, endDate),
        ).use { c ->
            while (c.moveToNext()) days += ReportDay(c.getString(0), c.getInt(1), Money.round2(c.getDouble(2)))
        }
        val lowStock = mutableListOf<ReportLowStock>()
        db.rawQuery(
            "SELECT description, unit, qty, low_stock_level FROM products WHERE shop_id = ? AND active = 1 " +
                "AND qty <= low_stock_level ORDER BY qty, description LIMIT 40",
            arrayOf(shopId.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                lowStock += ReportLowStock(c.getString(0), c.getString(1), c.getDouble(2), c.getDouble(3))
            }
        }
        val roundedTotal = Money.round2(total)
        var itemsWithAddOns = 0.0
        var revenueWithAddOns = 0.0
        db.rawQuery(
            "SELECT COALESCE(SUM(si.qty),0), COALESCE(SUM(si.line_total),0) FROM sale_items si " +
                "JOIN sales s ON s.id = si.sale_id WHERE s.shop_id = ? AND substr(s.created_at,1,10) BETWEEN ? AND ? " +
                "AND si.options_json IS NOT NULL AND si.options_json <> '' AND si.options_json <> '[]'",
            arrayOf(shopId.toString(), startDate, endDate),
        ).use { c ->
            if (c.moveToFirst()) {
                itemsWithAddOns = c.getDouble(0)
                revenueWithAddOns = c.getDouble(1)
            }
        }
        return ShopReport(
            from = startDate,
            to = endDate,
            bills = bills,
            items = Money.round3(items),
            subtotal = Money.round2(subtotal),
            discount = Money.round2(discount),
            serviceCharge = Money.round2(service),
            vatAmount = Money.round2(vat),
            total = roundedTotal,
            averageBill = if (bills > 0) Money.round2(roundedTotal / bills) else 0.0,
            itemsWithAddOns = Money.round3(itemsWithAddOns),
            revenueWithAddOns = Money.round2(revenueWithAddOns),
            payments = payments,
            topProducts = top,
            favoriteProducts = favorites,
            categories = categories,
            days = days,
            lowStock = lowStock,
        )
    }

    // ------------------------------------------------------------ option helpers ---

    private fun currentSelection(product: Product, selectedIds: Collection<Long>): List<OptionSnapshot> {
        val ids = selectedIds.distinct().sorted()
        if (ids.isEmpty()) return emptyList()
        require(ids.size <= CartEngine.MAX_OPTIONS_PER_PRODUCT) {
            "Choose no more than ${CartEngine.MAX_OPTIONS_PER_PRODUCT} add-ons for one item."
        }
        val active = getActiveOptions(product.id).associateBy { it.id }
        return ids.map { id ->
            val option = active[id] ?: throw IllegalArgumentException(
                "An add-on for \"${product.description}\" is no longer available. Remove it from the order and add the item again.",
            )
            OptionSnapshot(option.id, option.name, Money.round2(option.price))
        }
    }

    private fun optionsToJson(options: List<OptionSnapshot>): JSONArray {
        val array = JSONArray()
        for (option in options) {
            array.put(
                JSONObject().apply {
                    put("id", option.id)
                    put("name", option.name)
                    put("price", Money.round2(option.price))
                },
            )
        }
        return array
    }

    /** Mirrors PowerPOS-online's tolerant snapshot decoder; unnamed rows are ignored. */
    private fun optionsFromJson(json: String?): List<OptionSnapshot> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            val result = mutableListOf<OptionSnapshot>()
            for (i in 0 until array.length()) {
                val objectValue = array.optJSONObject(i) ?: continue
                val name = objectValue.optString("name").trim()
                if (name.isEmpty()) continue
                result += OptionSnapshot(
                    id = objectValue.optLong("id", 0L),
                    name = name,
                    price = Money.round2(objectValue.optDouble("price", 0.0).let { if (it.isFinite()) it else 0.0 }),
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parsePendingItems(json: String): List<PendingItem> {
        return try {
            val array = JSONArray(json)
            val result = mutableListOf<PendingItem>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val productId = item.optLong("product_id", 0L)
                val qty = item.optDouble("qty", 0.0)
                if (productId <= 0 || !qty.isFinite() || qty == 0.0) continue
                val optionArray = item.optJSONArray("options")
                result += PendingItem(
                    productId = productId,
                    qty = Money.round3(qty),
                    orderedAt = item.optLong("ordered_at", System.currentTimeMillis()),
                    options = if (optionArray == null) emptyList() else optionsFromJson(optionArray.toString()),
                    heldAt = item.optString("held_at", ""),
                    voided = item.optBoolean("voided", false),
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --------------------------------------------------------------- seed data ---

    private fun seedMenu(shop: Shop) {
        val colors = listOf("#FF5A2A", "#B97808", "#2D62B7", "#12856F", "#C73F44", "#7B4FB0", "#9AA0A8")
        val categoryIds = mutableMapOf<String, Long>()
        var colorIndex = 0
        val adminId = getUser(1)?.id ?: 1L
        try {
            appContext.assets.open("seed.zip").use { raw ->
                ZipInputStream(raw).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val entryName = entry.name.replace('\\', '/')
                        if (!entryName.lowercase().endsWith(".jpg")) continue
                        val parts = entryName.split("/")
                        val folder = if (parts.size >= 2) parts[0] else ""
                        val display = seedCategoryName(folder)
                        val categoryId = categoryIds.getOrPut(folder) {
                            val existing = db.rawQuery(
                                "SELECT id FROM categories WHERE shop_id = ? AND lower(name) = lower(?) LIMIT 1",
                                arrayOf(shop.id.toString(), display),
                            ).use { c -> if (c.moveToFirst()) c.getLong(0) else -1L }
                            if (existing > 0) existing else saveCategory(
                                shop.id, 0, display, colors[colorIndex++ % colors.size], refreshBackup = false,
                            ).id
                        }
                        importPhoto(
                            shop = shop,
                            filename = parts.last(),
                            input = zip,
                            categoryId = categoryId,
                            updateStock = true,
                            userId = adminId,
                        )
                    }
                }
            }
        } catch (exception: Exception) {
            // The app can still open with an empty catalogue if a packaged asset is damaged.
            android.util.Log.e("PowerPOS", "Demo menu import stopped", exception)
        }
        val products = getProducts(shop.id)
        products.forEachIndexed { index, product ->
            if (product.qty <= 0) {
                setStock(shop.id, product.id, (12 + (index * 7) % 28).toDouble(), adminId, "Demo starting stock")
            }
        }
    }

    private fun seedCategoryName(folder: String): String = when (folder) {
        "1-dish" -> "Dish"
        "desserts" -> "Desserts"
        "drinks" -> "Drinks"
        "noodles" -> "Noodles"
        "rice-curry" -> "Rice & Curry"
        "specials" -> "Specials"
        "uncategorized" -> "Uncategorised"
        else -> folder.replace('-', ' ').replace('_', ' ').trim()
            .split(Regex("\\s+")).filter { it.isNotEmpty() }
            .joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
            .ifEmpty { "Items" }
    }

    private fun importPhoto(
        shop: Shop,
        filename: String,
        input: InputStream,
        categoryId: Long?,
        updateStock: Boolean,
        userId: Long,
    ) {
        val parsed = ImageParser.parse(filename)
        if (!parsed.ok) return
        val dir = File(appContext.filesDir, "products")
        if (!dir.exists()) dir.mkdirs()
        val safeName = ImageParser.slugify(parsed.description) + "-" + ImageParser.slugify(parsed.barcode) + ".jpg"
        val target = File(dir, safeName)
        target.outputStream().use { output -> input.copyTo(output) }
        var existing = db.rawQuery(
            "SELECT id FROM products WHERE shop_id = ? AND barcode = ? AND description = ? LIMIT 1",
            arrayOf(shop.id.toString(), parsed.barcode, parsed.description),
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
        if (existing == 0L) {
            existing = db.rawQuery(
                "SELECT id FROM products WHERE shop_id = ? AND barcode = ? AND active = 1 LIMIT 1",
                arrayOf(shop.id.toString(), parsed.barcode),
            ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
        }
        val now = now()
        if (existing > 0) {
            val previous = getProduct(existing)
            val values = ContentValues().apply {
                if (categoryId == null) putNull("category_id") else put("category_id", categoryId)
                put("description", parsed.description)
                put("qty", if (updateStock) parsed.qty else previous?.qty ?: parsed.qty)
                put("unit", parsed.unit)
                put("price1", parsed.price1)
                put("price2", parsed.price2)
                put("price3", parsed.price3)
                put("image_path", target.absolutePath)
                put("image_filename", target.name)
                put("active", 1)
                put("updated_at", now)
            }
            db.update("products", values, "id = ?", arrayOf(existing.toString()))
            val newQty = if (updateStock) parsed.qty else previous?.qty ?: parsed.qty
            if (previous != null && updateStock && kotlin.math.abs(newQty - previous.qty) > 0.0005) {
                addMovement(shop.id, existing, userId, "import", newQty - previous.qty, newQty, parsed.barcode, "Stock set from imported filename", now)
            }
        } else {
            val values = ContentValues().apply {
                put("shop_id", shop.id)
                if (categoryId == null) putNull("category_id") else put("category_id", categoryId)
                put("barcode", parsed.barcode)
                put("description", parsed.description)
                put("qty", parsed.qty)
                put("unit", parsed.unit)
                put("low_stock_level", 5.0)
                put("price1", parsed.price1)
                put("price2", parsed.price2)
                put("price3", parsed.price3)
                put("cost", 0.0)
                put("image_path", target.absolutePath)
                put("image_filename", target.name)
                put("active", 1)
                put("created_at", now)
                put("updated_at", now)
            }
            val id = db.insertOrThrow("products", null, values)
            addMovement(shop.id, id, userId, "import", parsed.qty, parsed.qty, parsed.barcode, "Created from imported filename", now)
        }
    }

    fun setStock(shopId: Long, productId: Long, qty: Double, userId: Long, note: String) {
        val product = getProduct(productId) ?: throw IllegalArgumentException("Product not found.")
        val next = Money.round3(qty)
        val values = ContentValues().apply {
            put("qty", next)
            put("updated_at", now())
        }
        db.update("products", values, "id = ?", arrayOf(productId.toString()))
        addMovement(shopId, productId, userId, "adjustment", next - product.qty, next, product.barcode, note, now())
        refreshImageBackup()
    }

    // ------------------------------------------------------------ low-level helpers ---

    private fun addMovement(
        shopId: Long,
        productId: Long,
        userId: Long,
        type: String,
        qtyChange: Double,
        qtyAfter: Double,
        reference: String,
        note: String,
        at: String,
    ) {
        val values = ContentValues().apply {
            put("shop_id", shopId)
            put("product_id", productId)
            put("user_id", userId)
            put("type", type)
            put("qty_change", Money.round3(qtyChange))
            put("qty_after", Money.round3(qtyAfter))
            put("reference", reference)
            put("note", note)
            put("created_at", at)
        }
        db.insert("stock_movements", null, values)
    }

    private fun scalarLong(sql: String): Long {
        db.rawQuery(sql, null).use { c -> return if (c.moveToFirst()) c.getLong(0) else 0L }
    }

    private fun scalarDouble(sql: String, args: Array<String>): Double {
        db.rawQuery(sql, args).use { c -> return if (c.moveToFirst()) c.getDouble(0) else 0.0 }
    }

    private fun receiptPrefix(code: String): String {
        var prefix = code.uppercase(Locale.US).replace(Regex("[^A-Z0-9-]"), "").take(24).trim('-')
        if (prefix.isEmpty()) prefix = "SHOP"
        return prefix
    }

    private fun mapShop(c: Cursor): Shop = Shop(
        id = c.long("id"),
        code = c.text("code"),
        name = c.text("name"),
        address = c.text("address"),
        phone = c.text("phone"),
        email = c.text("email"),
        receiptHeader = c.text("receipt_header"),
        receiptFooter = c.text("receipt_footer"),
        currencySymbol = c.text("currency_symbol"),
        allowNegativeStock = c.dbl("allow_negative_stock") != 0.0,
        separateOrder = c.dbl("separate_order") != 0.0,
        vatPercent = c.dbl("vat_percent"),
        serviceChargePercent = c.dbl("service_charge_percent"),
        dailyBillQuota = c.dbl("daily_bill_quota").toInt(),
        promptPayId = c.text("promptpay_id"),
            promptPayName = c.text("promptpay_name"),
            imagePath = c.text("image_path"),
            kitchenPrinterEnabled = c.dbl("kitchen_printer_enabled") != 0.0,
            kitchenPrinterHosts = c.text("kitchen_printer_hosts"),
            kitchenPrinterPort = c.dbl("kitchen_printer_port").toInt(),
            kitchenPrinterLabel = c.text("kitchen_printer_label"),
            kitchenPrinterCodePage = c.dbl("kitchen_printer_code_page").toInt(),
        )

    private fun mapUser(c: Cursor): User = User(
        id = c.long("id"),
        username = c.text("username"),
        fullName = c.text("full_name"),
        role = c.text("role"),
        priceTier = c.dbl("price_tier").toInt(),
    )

    private fun mapCategory(c: Cursor): Category = Category(
        id = c.long("id"),
        name = c.text("name"),
        slug = c.text("slug"),
        color = c.text("color"),
        sortOrder = c.dbl("sort_order").toInt(),
        productCount = if (c.getColumnIndex("product_count") >= 0) c.dbl("product_count").toInt() else 0,
    )

    private fun mapProduct(c: Cursor): Product {
        val categoryIndex = c.getColumnIndex("category_id")
        return Product(
            id = c.long("id"),
            shopId = c.long("shop_id"),
            categoryId = if (categoryIndex < 0 || c.isNull(categoryIndex)) null else c.getLong(categoryIndex),
            barcode = c.text("barcode"),
            description = c.text("description"),
            qty = c.dbl("qty"),
            unit = c.text("unit"),
            lowStockLevel = c.dbl("low_stock_level"),
            price1 = c.dbl("price1"),
            price2 = c.dbl("price2"),
            price3 = c.dbl("price3"),
            cost = c.dbl("cost"),
            imagePath = c.text("image_path"),
            imageFilename = c.text("image_filename"),
            categoryName = c.text("category_name"),
            optionCount = if (c.getColumnIndex("option_count") >= 0) c.dbl("option_count").toInt() else 0,
            active = if (c.getColumnIndex("active") < 0) true else c.dbl("active") != 0.0,
        )
    }

    private fun mapOption(c: Cursor): ProductOption = ProductOption(
        id = c.long("id"),
        productId = c.long("product_id"),
        name = c.text("name"),
        price = c.dbl("price"),
        sortOrder = c.dbl("sort_order").toInt(),
        active = c.dbl("active") != 0.0,
    )

    private fun mapPending(c: Cursor): PendingBill {
        val json = c.text("items_json")
        return PendingBill(
            id = c.long("id"),
            runNumber = c.long("run_number").toInt(),
            userId = c.long("user_id"),
            cashierName = c.text("cashier_name"),
            note = c.text("note"),
            itemCount = c.dbl("item_count"),
            total = c.dbl("total"),
            priceTier = c.dbl("price_tier").toInt(),
            discount = c.dbl("discount"),
            createdAt = c.text("created_at"),
            orderStartedAt = c.text("order_started_at"),
            items = parsePendingItems(json),
        )
    }

    // Cursor helpers.
    private fun Cursor.text(column: String): String {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) "" else getString(index).orEmpty()
    }

    private fun Cursor.long(column: String): Long = getLong(getColumnIndexOrThrow(column))
    private fun Cursor.dbl(column: String): Double = getDouble(getColumnIndexOrThrow(column))

    // ------------------------------------------------------------ date + crypto ---

    private fun now(): String = dateTime(System.currentTimeMillis())

    private fun dateTime(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(millis))

    private fun dateOnly(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun hashPassword(password: String): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = digest(password, salt, 12000)
        return "pbkdf2\$12000\$" + Base64.encodeToString(salt, Base64.NO_WRAP) + "\$" +
            Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    private fun verifyPassword(password: String, stored: String): Boolean {
        return try {
            val parts = stored.split("$")
            if (parts.size != 4) return false
            val iterations = parts[1].toIntOrNull() ?: return false
            val salt = Base64.decode(parts[2], Base64.NO_WRAP)
            val expected = Base64.decode(parts[3], Base64.NO_WRAP)
            val actual = digest(password, salt, iterations)
            if (actual.size != expected.size) return false
            var diff = 0
            for (i in actual.indices) diff = diff or (actual[i].toInt() xor expected[i].toInt())
            diff == 0
        } catch (_: Exception) {
            false
        }
    }

    /** Same stretching format as the Java app so existing accounts remain compatible. */
    private fun digest(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        val passwordBytes = password.toByteArray(Charsets.UTF_8)
        var data = ByteArray(salt.size + passwordBytes.size)
        System.arraycopy(salt, 0, data, 0, salt.size)
        System.arraycopy(passwordBytes, 0, data, salt.size, passwordBytes.size)
        repeat(iterations) {
            md.update(data)
            md.update(salt)
            data = md.digest()
        }
        return data
    }

    // ------------------------------------------------------------- SQLite schema ---

    private class DbHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
        override fun onConfigure(db: SQLiteDatabase) {
            super.onConfigure(db)
            db.setForeignKeyConstraintsEnabled(true)
        }

        override fun onOpen(db: SQLiteDatabase) {
            super.onOpen(db)
            if (!db.isReadOnly) removeSelfOrderColumns(db)
        }

        override fun onCreate(db: SQLiteDatabase) {
            for (statement in SCHEMA.split(";")) {
                val sql = statement.trim()
                if (sql.isNotEmpty()) db.execSQL(sql)
            }
            db.execSQL("INSERT OR IGNORE INTO app_meta (key, value) VALUES ('schema_version', '2')")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                db.execSQL("ALTER TABLE shops ADD COLUMN promptpay_id TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE shops ADD COLUMN promptpay_name TEXT NOT NULL DEFAULT ''")
            }
            if (oldVersion < 3) {
                db.execSQL("ALTER TABLE shops ADD COLUMN image_path TEXT NOT NULL DEFAULT ''")
            }
            if (oldVersion < 4) {
                db.execSQL("ALTER TABLE shops ADD COLUMN separate_order INTEGER NOT NULL DEFAULT 0")
            }
            if (oldVersion < 5) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS order_events (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, shop_id INTEGER NOT NULL, user_id INTEGER, " +
                        "product_id INTEGER, product_name TEXT NOT NULL DEFAULT '', qty REAL NOT NULL DEFAULT 0, " +
                        "action TEXT NOT NULL, order_started_at TEXT NOT NULL DEFAULT '', created_at TEXT NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_order_events_shop ON order_events(shop_id, created_at)")
            }
            if (oldVersion < 6) {
                db.execSQL(PRODUCT_OPTIONS_TABLE)
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_product_options_product ON product_options(product_id, active, sort_order)")
                val columns = mutableSetOf<String>()
                db.rawQuery("PRAGMA table_info(sale_items)", null).use { c ->
                    val nameIndex = c.getColumnIndexOrThrow("name")
                    while (c.moveToNext()) columns += c.getString(nameIndex)
                }
                if ("options_json" !in columns) {
                    db.execSQL("ALTER TABLE sale_items ADD COLUMN options_json TEXT NOT NULL DEFAULT ''")
                }
                db.execSQL("UPDATE app_meta SET value = '2' WHERE key = 'schema_version'")
            }
            if (oldVersion < 7) {
                db.execSQL("ALTER TABLE shops ADD COLUMN kitchen_printer_enabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE shops ADD COLUMN kitchen_printer_hosts TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE shops ADD COLUMN kitchen_printer_port INTEGER NOT NULL DEFAULT 9100")
                db.execSQL("ALTER TABLE shops ADD COLUMN kitchen_printer_label TEXT NOT NULL DEFAULT 'Kitchen'")
                db.execSQL("ALTER TABLE shops ADD COLUMN kitchen_printer_code_page INTEGER NOT NULL DEFAULT 20")
            }
            // Version 10 removes the self-order settings. pre-v10 tables still
            // carry the legacy columns; onOpen rebuilds `shops` without them.
            if (oldVersion < 11) {
                migratePendingRunNumbers(db)
            }
        }
    }

    companion object {
        const val DB_NAME = "powerpos.db"
        const val DB_VERSION = 11
        private const val META_DEMO_LOGO_SEEDED = "demo_shop_logo_seeded"

        private const val PRODUCT_OPTIONS_TABLE =
            "CREATE TABLE IF NOT EXISTS product_options (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, product_id INTEGER NOT NULL REFERENCES products(id) ON DELETE CASCADE, " +
                "name TEXT NOT NULL, price REAL NOT NULL DEFAULT 0, sort_order INTEGER NOT NULL DEFAULT 0, " +
                "active INTEGER NOT NULL DEFAULT 1, created_at TEXT NOT NULL, updated_at TEXT NOT NULL)"

        private val SCHEMA = """
            ${shopsTable("shops")};
            CREATE TABLE IF NOT EXISTS categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT, shop_id INTEGER NOT NULL REFERENCES shops(id) ON DELETE CASCADE,
                name TEXT NOT NULL, slug TEXT NOT NULL, color TEXT NOT NULL DEFAULT '#FF5A2A',
                sort_order INTEGER NOT NULL DEFAULT 0, active INTEGER NOT NULL DEFAULT 1,
                created_at TEXT NOT NULL, updated_at TEXT NOT NULL, UNIQUE(shop_id, slug));
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL UNIQUE, password_hash TEXT NOT NULL,
                full_name TEXT NOT NULL, role TEXT NOT NULL DEFAULT 'cashier', price_tier INTEGER NOT NULL DEFAULT 1,
                active INTEGER NOT NULL DEFAULT 1, last_login_at TEXT, created_at TEXT NOT NULL, updated_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS products (
                id INTEGER PRIMARY KEY AUTOINCREMENT, shop_id INTEGER NOT NULL REFERENCES shops(id) ON DELETE CASCADE,
                category_id INTEGER REFERENCES categories(id) ON DELETE SET NULL, barcode TEXT NOT NULL,
                description TEXT NOT NULL, qty REAL NOT NULL DEFAULT 0, unit TEXT NOT NULL DEFAULT '',
                low_stock_level REAL NOT NULL DEFAULT 5, price1 REAL NOT NULL DEFAULT 0, price2 REAL NOT NULL DEFAULT 0,
                price3 REAL NOT NULL DEFAULT 0, cost REAL NOT NULL DEFAULT 0, image_path TEXT NOT NULL DEFAULT '',
                image_filename TEXT NOT NULL DEFAULT '', active INTEGER NOT NULL DEFAULT 1,
                created_at TEXT NOT NULL, updated_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS product_options (
                id INTEGER PRIMARY KEY AUTOINCREMENT, product_id INTEGER NOT NULL REFERENCES products(id) ON DELETE CASCADE,
                name TEXT NOT NULL, price REAL NOT NULL DEFAULT 0, sort_order INTEGER NOT NULL DEFAULT 0,
                active INTEGER NOT NULL DEFAULT 1, created_at TEXT NOT NULL, updated_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS sales (
                id INTEGER PRIMARY KEY AUTOINCREMENT, shop_id INTEGER NOT NULL REFERENCES shops(id),
                user_id INTEGER REFERENCES users(id) ON DELETE SET NULL, receipt_no TEXT NOT NULL UNIQUE,
                price_tier INTEGER NOT NULL DEFAULT 1, subtotal REAL NOT NULL DEFAULT 0, discount REAL NOT NULL DEFAULT 0,
                service_charge REAL NOT NULL DEFAULT 0, vat_amount REAL NOT NULL DEFAULT 0,
                service_charge_percent REAL NOT NULL DEFAULT 0, vat_percent REAL NOT NULL DEFAULT 0,
                total REAL NOT NULL DEFAULT 0, paid REAL NOT NULL DEFAULT 0, change_amount REAL NOT NULL DEFAULT 0,
                payment_method TEXT NOT NULL DEFAULT 'cash', status TEXT NOT NULL DEFAULT 'completed',
                note TEXT NOT NULL DEFAULT '', customer_email TEXT NOT NULL DEFAULT '', created_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS sale_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT, sale_id INTEGER NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
                product_id INTEGER, barcode TEXT NOT NULL DEFAULT '', description TEXT NOT NULL DEFAULT '',
                unit TEXT NOT NULL DEFAULT '', qty REAL NOT NULL DEFAULT 0, unit_price REAL NOT NULL DEFAULT 0,
                line_total REAL NOT NULL DEFAULT 0, options_json TEXT NOT NULL DEFAULT '');
            CREATE TABLE IF NOT EXISTS stock_movements (
                id INTEGER PRIMARY KEY AUTOINCREMENT, shop_id INTEGER NOT NULL, product_id INTEGER NOT NULL,
                user_id INTEGER, type TEXT NOT NULL, qty_change REAL NOT NULL, qty_after REAL NOT NULL,
                reference TEXT NOT NULL DEFAULT '', note TEXT NOT NULL DEFAULT '', created_at TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS sale_counters (
                shop_id INTEGER NOT NULL, sale_date TEXT NOT NULL, last_number INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (shop_id, sale_date));
            CREATE TABLE IF NOT EXISTS pending_bills (
                id INTEGER PRIMARY KEY AUTOINCREMENT, run_number INTEGER NOT NULL DEFAULT 0,
                shop_id INTEGER NOT NULL REFERENCES shops(id) ON DELETE CASCADE,
                user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, order_started_at TEXT NOT NULL,
                price_tier INTEGER NOT NULL DEFAULT 1, discount REAL NOT NULL DEFAULT 0, note TEXT NOT NULL DEFAULT '',
                customer_email TEXT NOT NULL DEFAULT '', item_count REAL NOT NULL DEFAULT 0, total REAL NOT NULL DEFAULT 0,
                items_json TEXT NOT NULL, created_at TEXT NOT NULL, updated_at TEXT NOT NULL);
            ${PENDING_COUNTERS_TABLE};
            CREATE TABLE IF NOT EXISTS app_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS order_events (
                id INTEGER PRIMARY KEY AUTOINCREMENT, shop_id INTEGER NOT NULL, user_id INTEGER,
                product_id INTEGER, product_name TEXT NOT NULL DEFAULT '', qty REAL NOT NULL DEFAULT 0,
                action TEXT NOT NULL, order_started_at TEXT NOT NULL DEFAULT '', created_at TEXT NOT NULL);
            CREATE INDEX IF NOT EXISTS idx_products_shop_barcode ON products(shop_id, barcode);
            CREATE INDEX IF NOT EXISTS idx_products_shop_category ON products(shop_id, category_id);
            CREATE INDEX IF NOT EXISTS idx_sales_shop_date ON sales(shop_id, created_at);
            CREATE INDEX IF NOT EXISTS idx_sale_items_sale ON sale_items(sale_id);
            CREATE INDEX IF NOT EXISTS idx_pending_shop ON pending_bills(shop_id, created_at);
            CREATE INDEX IF NOT EXISTS idx_stock_product ON stock_movements(product_id, created_at);
            CREATE INDEX IF NOT EXISTS idx_order_events_shop ON order_events(shop_id, created_at);
            CREATE INDEX IF NOT EXISTS idx_product_options_product ON product_options(product_id, active, sort_order)
        """.trimIndent()
    }
}
