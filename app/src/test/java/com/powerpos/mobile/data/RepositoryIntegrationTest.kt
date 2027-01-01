package com.powerpos.mobile.data

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.Money
import com.powerpos.mobile.domain.OptionDraft
import com.powerpos.mobile.domain.OptionSnapshot
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.ProductOption
import com.powerpos.mobile.domain.ReceiptHtml
import com.powerpos.mobile.domain.ReceiptPaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exercises the real SQLite schema and the add-on lifecycle through hold,
 * resume, deactivation, checkout and reporting. Runs on Robolectric so it can
 * be repeated without a connected tablet.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PowerPosApp::class)
class RepositoryIntegrationTest {
    @Test
    fun addOnsSurviveTheFullOfflineSaleLifecycle() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        val context: Context = app
        app.deleteDatabase(PosRepository.DB_NAME)
        File(context.filesDir, "products").deleteRecursively()
        File(context.filesDir, "shop").deleteRecursively()
        val repo = PosRepository(context)
        repo.initialize()

        // --- demo data and auth ---
        val shop = repo.getShop()
        assertNotNull(shop)
        shop!!
        assertEquals("PowerPOS Demo Shop", shop.name)
        assertEquals(7.0, shop.vatPercent, 0.0001)
        assertEquals(3, repo.countUsers())
        assertNotNull(repo.authenticate("admin", "admin123"))
        assertNotNull(repo.authenticate("manager", "manager123"))
        assertNotNull(repo.authenticate("cashier", "cashier123"))
        assertNull(repo.authenticate("admin", "wrong"))
        assertTrue(repo.getProducts(shop.id).size >= 20)
        assertTrue(repo.getCategories(shop.id).isNotEmpty())

        val padThai = repo.getProducts(shop.id).first { it.description == "Pad Thai" }
        assertEquals(3, padThai.optionCount)
        val initialOptions = repo.getActiveOptions(padThai.id)
        assertEquals(listOf("Extra peanuts", "Extra shrimp", "No egg"), initialOptions.map { it.name })
        val peanuts = initialOptions.first { it.name == "Extra peanuts" }
        val noEgg = initialOptions.first { it.name == "No egg" }
        val extraShrimp = initialOptions.first { it.name == "Extra shrimp" }
        assertEquals(10.0, peanuts.price, 0.001)
        assertEquals(0.0, noEgg.price, 0.001)
        val selection = CartEngine.snapshot(listOf(peanuts, noEgg))
        assertEquals(listOf(peanuts.id, noEgg.id).sorted(), selection.map { it.id })

        // --- two combinations of the same product are two lines, pricing stacks on tier ---
        var cart = CartEngine.add(emptyList(), padThai, emptyList())
        cart = CartEngine.add(cart, padThai, selection, qty = 2.0)
        assertEquals(2, cart.size)
        assertEquals(287.0, CartEngine.let { Money.round2(cart.sumOf { it.lineTotal(1) }) }, 0.001)
        assertEquals(99.0, cart.first { it.options.isNotEmpty() }.unitPrice(1), 0.001)

        // --- hold and resume keep the exact option snapshots ---
        val admin = repo.authenticate("admin", "admin123")!!
        val held = repo.holdBill(shop.id, admin.id, 1, cart, 7.0, "Table 4")
        assertEquals("Table 4", held.note)
        assertEquals(280.0, held.total, 0.001)
        assertEquals(1, repo.countPending(shop.id))
        val pending = repo.getPendingBills(shop.id).single()
        assertEquals(listOf(peanuts.id, noEgg.id).sorted(), pending.items.first { it.options.isNotEmpty() }.options.map { it.id })
        val (resumedBill, resumedCart) = repo.resumePending(shop.id, pending.id)
        assertEquals("Table 4", resumedBill.note)
        assertEquals(2, resumedCart.size)
        assertTrue(resumedCart.all { it.heldAt == held.createdAt })
        assertEquals(7.0, resumedBill.discount, 0.001)
        assertEquals(287.0, CartEngine.let { Money.round2(resumedCart.sumOf { it.lineTotal(1) }) }, 0.001)
        assertEquals(0, repo.countPending(shop.id))

        // --- hold another bill that uses No egg, then deactivate that option ---
        val risky = repo.holdBill(
            shop.id, admin.id, 1,
            CartEngine.add(emptyList(), padThai, selection), 0.0, "Risky option",
        )
        val updatedRows = listOf(
            OptionDraft(peanuts.id, "Extra peanuts", "12.50"),
            OptionDraft(extraShrimp.id, "Extra shrimp", "40.00"),
            OptionDraft(0, "Extra tofu", "15.00"),
        )
        val updatedOptions = repo.saveProductOptions(padThai.id, updatedRows)
        assertEquals(listOf("Extra peanuts", "Extra shrimp", "Extra tofu"), updatedOptions.map { it.name })
        assertEquals(12.5, updatedOptions.first().price, 0.001)
        assertEquals(peanuts.id, updatedOptions.first().id)
        val allOptionRows = repo.getAllOptions(padThai.id)
        assertTrue("Removed add-on rows are deactivated, not deleted", allOptionRows.any { it.id == noEgg.id && !it.active })
        assertFalse(repo.getActiveOptions(padThai.id).any { it.id == noEgg.id })

        // Resuming the old bill must fail and must leave the bill in place.
        assertThrows(IllegalArgumentException::class.java) { repo.resumePending(shop.id, risky.id) }
        assertEquals(1, repo.countPending(shop.id))
        assertThrows(IllegalArgumentException::class.java) {
            repo.resumePending(shop.id, 999_999L)
        }
        repo.deletePending(shop.id, risky.id)
        assertEquals(0, repo.countPending(shop.id))

        // Stale option snapshots are rejected at checkout too.
        val staleCart = CartEngine.add(emptyList(), padThai, listOf(OptionSnapshot(noEgg.id, "No egg", 0.0)))
        assertThrows(IllegalArgumentException::class.java) {
            repo.checkout(admin.id, 1, staleCart, 0.0, "cash", 1_000_000.0, "")
        }
        assertEquals(0, repo.getRecentSales(shop.id).size)

        // --- checkout: fresh add-on price and tax are recalculated server-side (local DB) ---
        val freshPeanuts = repo.getActiveOptions(padThai.id).first { it.name == "Extra peanuts" }
        val tofu = repo.getActiveOptions(padThai.id).first { it.name == "Extra tofu" }
        var saleCart = CartEngine.add(emptyList(), padThai, CartEngine.snapshot(listOf(freshPeanuts)), qty = 2.0)
        // Same product, different add-on combination: a separate line.
        saleCart = CartEngine.add(saleCart, padThai, emptyList(), qty = 1.0)
        // A line offering a stale price snapshot is refreshed to the live add-on price.
        saleCart = saleCart.map { line ->
            if (line.options.isNotEmpty()) line.copy(options = line.options.map { it.copy(price = 0.01) }) else line
        }
        val stockBefore = repo.getProduct(padThai.id)!!.qty
        val sale = repo.checkout(admin.id, 1, saleCart, 7.0, "cash", 310.0, "Table 4")
        assertEquals("POWERPOS-" + SimpleDateFormat("yyMMdd", Locale.US).format(Date()) + "-0001", sale.receiptNo)
        // (89 + 12.50) * 2 + 89 = 292.00; less 7 discount = 285; VAT 7% = 19.95; total 304.95.
        assertEquals(292.0, sale.subtotal, 0.001)
        assertEquals(7.0, sale.discount, 0.001)
        assertEquals(19.95, sale.vatAmount, 0.001)
        assertEquals(7.0, sale.vatPercent, 0.001)
        assertEquals(304.95, sale.total, 0.001)
        assertEquals(5.05, sale.change, 0.001)
        assertEquals(2, sale.lines.size)
        assertEquals(101.5, sale.lines.first { it.options.isNotEmpty() }.unitPrice, 0.001)
        assertEquals(listOf(freshPeanuts.id), sale.lines.first { it.options.isNotEmpty() }.options.map { it.id })
        assertEquals(stockBefore - 3.0, repo.getProduct(padThai.id)!!.qty, 0.001)
        assertNull("Tofu was not selected and must not leak onto the snapshot", sale.lines.flatMap { it.options }.firstOrNull { it.id == tofu.id })

        val loaded = repo.getSale(sale.id)!!
        assertEquals(sale.receiptNo, loaded.receiptNo)
        assertEquals(sale.serviceChargePercent, loaded.serviceChargePercent, 0.001)
        assertEquals(sale.vatPercent, loaded.vatPercent, 0.001)
        assertEquals(2, loaded.lines.size)
        assertEquals("Extra peanuts", loaded.lines.first { it.options.isNotEmpty() }.options.single().name)
        val one = repo.getSale(sale.id)
        assertEquals(1, one!!.lines.count { it.options.isEmpty() })
        assertEquals(1, repo.getSale(sale.id)!!.lines.count { it.options.isNotEmpty() })

        val receipt = ReceiptHtml.document(loaded, ReceiptPaper.EIGHTY_MM)
        assertTrue(receipt.contains("Extra peanuts +฿12.50"))
        assertTrue(receipt.contains("304.95"))
        assertTrue(receipt.contains("Table 4"))

        val recent = repo.getRecentSales(shop.id)
        assertEquals(1, recent.size)
        assertEquals(true, recent.single().hasAddOns)
        assertEquals(3.0, recent.single().itemCount, 0.001)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val report = repo.getReport(shop.id, today, today)
        assertEquals(1, report.bills)
        assertEquals(304.95, report.total, 0.001)
        assertEquals(2.0, report.itemsWithAddOns, 0.001)
        assertEquals(203.0, report.revenueWithAddOns, 0.001)
        assertEquals(3.0, report.items, 0.001)
        assertEquals(1, report.payments.count { it.method == "cash" })
        assertTrue(report.topProducts.any { it.description == "Pad Thai" && it.optionQuantity == 2.0 })
        assertEquals("Pad Thai", report.favoriteProducts.first().description)
        assertEquals(3.0, report.favoriteProducts.first().quantity, 0.001)
        val padThaiCategory = repo.getProduct(padThai.id)!!.categoryName.ifBlank { "Uncategorised" }
        assertEquals(listOf(padThaiCategory), report.categories.map { it.name })
        assertEquals(3.0, report.categories.single().quantity, 0.001)
        assertEquals(292.0, report.categories.single().revenue, 0.001)
        assertTrue(report.lowStock.isNotEmpty())

        val csv = repo.salesCsv(shop.id)
        assertTrue(csv.startsWith("receipt_no,"))
        assertTrue(csv.contains("Extra peanuts"))
        assertTrue(csv.contains(sale.receiptNo))
        assertEquals(1, repo.getDayStats(shop.id).bills)
        assertEquals(304.95, repo.getDayStats(shop.id).revenue, 0.001)

        // --- product + add-on editor create/update, and category deletion ---
        val category = repo.saveCategory(shop.id, 0, "Test drinks", "#123456")
        val product = repo.saveProduct(
            Product(
                shopId = shop.id,
                categoryId = category.id,
                barcode = "TEST-1001",
                description = "Kotlin Soda",
                qty = 8.0,
                unit = "glass",
                lowStockLevel = 2.0,
                price1 = 50.0,
                price2 = 55.0,
                price3 = 60.0,
                cost = 10.0,
            ),
            listOf(OptionDraft(0, "Extra lime", "5.00"), OptionDraft(0, "No ice", "0")),
            isNew = true,
            allowNegativeStock = false,
            userId = admin.id,
        )
        assertTrue(product.id > 0)
        assertEquals(2, product.optionCount)
        assertEquals(category.id, product.categoryId)
        assertNotNull(repo.getProductByBarcode(shop.id, "TEST-1001"))
        val sodaOptions = repo.getActiveOptions(product.id)
        assertThrows(IllegalArgumentException::class.java) {
            repo.saveProductOptions(product.id, listOf(OptionDraft(0, "extra lime", "1"), OptionDraft(0, "Extra lime", "2")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            repo.saveProduct(product.copy(id = 0, barcode = "TEST-1001"), emptyList(), isNew = true, allowNegativeStock = false, userId = admin.id)
        }
        val editedOptions = repo.saveProductOptions(
            product.id,
            listOf(OptionDraft(sodaOptions[0].id, "Extra lime", "6.00")),
        )
        assertEquals(sodaOptions[0].id, editedOptions.single().id)
        assertEquals(6.0, editedOptions.single().price, 0.001)
        assertTrue(repo.getAllOptions(product.id).any { it.id == sodaOptions[1].id && !it.active })
        val deleted = repo.deleteCategory(shop.id, category.id)
        assertEquals(1, deleted.productsDeleted)
        assertNull(repo.getCategory(category.id))
        assertNull(repo.getProduct(product.id))
        assertTrue(repo.getAllOptions(product.id).isEmpty())
        assertFalse(repo.getProducts(shop.id, includeInactive = true).any { it.id == product.id })
    }

    @Test
    fun demoLogoSeedsOnceAndUploadedLogosPersist() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        app.deleteDatabase(PosRepository.DB_NAME)
        File(app.filesDir, "products").deleteRecursively()
        File(app.filesDir, "shop").deleteRecursively()
        val repo = PosRepository(app)
        repo.initialize()

        val seeded = repo.getShop()!!
        val seededFile = File(seeded.imagePath)
        assertTrue(seededFile.isFile)
        val seededBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(seededFile.absolutePath, seededBounds)
        assertEquals(1200, seededBounds.outWidth)
        assertEquals(360, seededBounds.outHeight)
        assertTrue(seededBounds.outWidth > seededBounds.outHeight * 2)
        assertTrue(ShopLogo.dataUri(app, seeded.imagePath)!!.startsWith("data:image/png;base64,"))

        // Removing the demo logo must not make initialize() seed it again.
        val removed = repo.saveShop(seeded, removeLogo = true)
        assertTrue(removed.imagePath.isBlank())
        assertFalse(seededFile.exists())
        repo.initialize()
        assertTrue(repo.getShop()!!.imagePath.isBlank())

        // Uploading replaces the logo and removes the previous app-private file.
        val source = app.assets.open("demo_shop_logo.png").readBytes()
        val uploaded = repo.saveShop(repo.getShop()!!, logoBytes = source)
        val uploadedFile = File(uploaded.imagePath)
        assertTrue(uploadedFile.isFile)
        assertEquals(uploaded.imagePath, repo.getShop()!!.imagePath)
        val uploadedBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(uploadedFile.absolutePath, uploadedBounds)
        assertEquals(1200, uploadedBounds.outWidth)
        assertEquals(360, uploadedBounds.outHeight)

        val replaced = repo.saveShop(repo.getShop()!!, logoBytes = source)
        assertFalse(uploadedFile.exists())
        assertTrue(File(replaced.imagePath).isFile)

        val outside = File(app.filesDir, "outside-logo.png").apply { writeBytes(source) }
        assertNull(ShopLogo.dataUri(app, outside.absolutePath))
    }

    @Test
    fun pendingBillsUsePerDayRunNumbersAndKeepIncreasingAfterDelete() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        app.deleteDatabase(PosRepository.DB_NAME)
        File(app.filesDir, "products").deleteRecursively()
        File(app.filesDir, "shop").deleteRecursively()
        val repo = PosRepository(app)
        repo.initialize()

        val shop = repo.getShop()!!
        val admin = repo.authenticate("admin", "admin123")!!
        val padThai = repo.getProducts(shop.id).first { it.description == "Pad Thai" }
        val cart = CartEngine.add(emptyList(), padThai, emptyList())

        val first = repo.holdBill(shop.id, admin.id, 1, cart, 0.0, "Table 4", "2027-01-01 09:00:00")
        assertEquals(1, first.runNumber)
        assertEquals("Table 4", first.note)

        val second = repo.holdBill(shop.id, admin.id, 1, cart, 0.0, "   ", "2027-01-01 10:00:00")
        assertEquals(2, second.runNumber)
        assertEquals("", second.note)

        // Resuming or deleting bills must not lower the next run number for the day.
        repo.resumePending(shop.id, first.id)
        repo.deletePending(shop.id, second.id)
        val third = repo.holdBill(shop.id, admin.id, 1, cart, 0.0, "", "2027-01-01 11:00:00")
        assertEquals(3, third.runNumber)
        assertEquals("", third.note)

        val nextDay = repo.holdBill(shop.id, admin.id, 1, cart, 0.0, "Next day", "2027-01-02 08:00:00")
        assertEquals(1, nextDay.runNumber)
        assertEquals("Next day", nextDay.note)

        val pending = repo.getPendingBills(shop.id)
        assertEquals(listOf(1, 3), pending.map { it.runNumber }.sorted())
        assertEquals("", pending.first { it.runNumber == 3 }.note)
    }

    @Test
    fun newItemsMergeAndHeldVoidLogsSurviveHoldAndResume() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        app.deleteDatabase(PosRepository.DB_NAME)
        File(app.filesDir, "products").deleteRecursively()
        File(app.filesDir, "shop").deleteRecursively()
        val repo = PosRepository(app)
        repo.initialize()

        val shop = repo.getShop()!!
        val admin = repo.authenticate("admin", "admin123")!!
        val padThai = repo.getProducts(shop.id).first { it.description == "Pad Thai" }
        val heldAt = "2027-01-01 23:00:00"
        val voidedAt = "2027-01-01 23:05:00"
        val reholdAt = "2027-01-01 23:20:00"

        var cart = CartEngine.add(emptyList(), padThai, emptyList(), qty = 2.0)
        cart = CartEngine.add(cart, padThai, emptyList(), qty = 1.0)
        assertEquals(1, cart.size)
        assertEquals(3.0, cart.single().qty, 0.001)
        cart = CartEngine.add(cart, padThai, emptyList(), qty = 2.0, heldAt = heldAt)
        cart = CartEngine.add(cart, padThai, emptyList(), qty = 2.0, heldAt = heldAt)
        cart = CartEngine.add(cart, padThai, emptyList(), qty = 5.0, heldAt = voidedAt)
        assertEquals(4, cart.size)
        cart = CartEngine.voidHeldLine(cart, cart.last().lineId)
        cart = CartEngine.setQuantity(cart, cart.first { it.heldAt == null }.lineId, -1.0)
        assertEquals(3.0, CartEngine.groupedBillLines(cart).single().qty, 0.001)

        val held = repo.holdBill(shop.id, admin.id, 1, cart, 0.0, "Audit", reholdAt)
        assertEquals(3.0, held.itemCount, 0.001)
        assertEquals(3.0 * padThai.price1, held.total, 0.001)
        assertEquals(4, held.items.size)
        val negativeItem = held.items.single { it.qty == -1.0 }
        assertEquals("", negativeItem.heldAt)
        assertFalse(negativeItem.voided)
        val retained = held.items.filter { it.heldAt == heldAt }
        assertEquals(2, retained.size)
        assertTrue(retained.all { it.qty == 2.0 && !it.voided })
        val voidItem = held.items.single { it.voided }
        assertTrue(voidItem.voided)
        assertEquals(5.0, voidItem.qty, 0.001)
        assertEquals(voidedAt, voidItem.heldAt)

        val (_, resumed) = repo.resumePending(shop.id, held.id)
        assertEquals(4, resumed.size)
        assertTrue(resumed.all { it.heldAt != null })
        assertEquals(3.0, CartEngine.groupedBillLines(resumed).single().qty, 0.001)
        val resumedCorrection = resumed.single { it.qty == -1.0 }
        assertEquals(reholdAt, resumedCorrection.heldAt)
        assertFalse(resumedCorrection.voided)
        assertEquals(2, resumed.count { it.heldAt == heldAt && it.qty == 2.0 && !it.voided })
        val resumedVoid = resumed.single { it.voided }
        assertEquals(5.0, resumedVoid.qty, 0.001)
        assertEquals(voidedAt, resumedVoid.heldAt)
        assertEquals(0, repo.countPending(shop.id))

        // Holding again retains the original separators instead of moving old logs.
        val reheld = repo.holdBill(shop.id, admin.id, 1, resumed, 0.0, "", "2027-01-02 00:00:00")
        assertEquals(3.0, reheld.itemCount, 0.001)
        assertEquals(4, reheld.items.size)
        val (_, reResumed) = repo.resumePending(shop.id, reheld.id)
        assertEquals(4, reResumed.size)
        assertEquals(2, reResumed.count { it.heldAt == heldAt && it.qty == 2.0 && !it.voided })
        assertEquals(reholdAt, reResumed.single { it.qty == -1.0 }.heldAt)
        assertEquals(voidedAt, reResumed.single { it.voided }.heldAt)
        assertTrue(reResumed.none { it.heldAt == "2027-01-02 00:00:00" })
    }

    @Test
    fun holdRejectsNegativeOrEmptyGroupedBills() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        app.deleteDatabase(PosRepository.DB_NAME)
        File(app.filesDir, "products").deleteRecursively()
        File(app.filesDir, "shop").deleteRecursively()
        val repo = PosRepository(app)
        repo.initialize()

        val shop = repo.getShop()!!
        val admin = repo.authenticate("admin", "admin123")!!
        val padThai = repo.getProducts(shop.id).first { it.description == "Pad Thai" }
        var negative = CartEngine.add(emptyList(), padThai, emptyList())
        negative = CartEngine.add(
            negative,
            padThai,
            emptyList(),
            heldAt = "2027-01-01 23:00:00",
        )
        negative = CartEngine.setQuantity(
            negative,
            negative.first { it.heldAt == null }.lineId,
            -3.0,
        )
        val negativeError = assertThrows(IllegalArgumentException::class.java) {
            repo.holdBill(shop.id, admin.id, 1, negative, 0.0, "")
        }
        assertTrue(negativeError.message!!.contains("quantity correction"))
        assertEquals(0, repo.countPending(shop.id))

        var empty = CartEngine.add(emptyList(), padThai, emptyList())
        empty = CartEngine.setQuantity(empty, empty.single().lineId, 0.0)
        val emptyError = assertThrows(IllegalArgumentException::class.java) {
            repo.holdBill(shop.id, admin.id, 1, empty, 0.0, "")
        }
        assertTrue(emptyError.message!!.contains("remaining items"))

        var voidOnly = CartEngine.add(
            emptyList(),
            padThai,
            emptyList(),
            heldAt = "2027-01-01 23:05:00",
        )
        voidOnly = CartEngine.voidHeldLine(voidOnly, voidOnly.single().lineId)
        val voidError = assertThrows(IllegalArgumentException::class.java) {
            repo.holdBill(shop.id, admin.id, 1, voidOnly, 0.0, "")
        }
        assertTrue(voidError.message!!.contains("remaining items"))
        assertEquals(0, repo.countPending(shop.id))

        val valid = CartEngine.add(emptyList(), padThai, emptyList())
        val bill = repo.holdBill(shop.id, admin.id, 1, valid, 0.0, "")
        assertEquals(1, bill.runNumber)
    }

    @Test
    fun checkoutGroupsMatchingLinesAndRejectsNegativeNetCorrections() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        app.deleteDatabase(PosRepository.DB_NAME)
        File(app.filesDir, "products").deleteRecursively()
        File(app.filesDir, "shop").deleteRecursively()
        val repo = PosRepository(app)
        repo.initialize()

        val shop = repo.getShop()!!
        val admin = repo.authenticate("admin", "admin123")!!
        val padThai = repo.getProducts(shop.id).first { it.description == "Pad Thai" }
        var lines = CartEngine.add(emptyList(), padThai, emptyList())
        lines = CartEngine.add(lines, padThai, emptyList(), qty = 2.0)
        assertEquals(1, lines.size)
        lines = CartEngine.setQuantity(lines, lines.single().lineId, -1.0)
        lines = CartEngine.add(lines, padThai, emptyList(), qty = 2.0, heldAt = "2027-01-01 23:00:00")
        lines = CartEngine.add(lines, padThai, emptyList(), qty = 1.0, heldAt = "2027-01-01 23:05:00")
        lines = CartEngine.add(lines, padThai, emptyList(), qty = 5.0, heldAt = "2027-01-01 23:10:00")
        lines = CartEngine.voidHeldLine(lines, lines.last().lineId)
        assertEquals(4, lines.size)
        assertEquals(-1.0, lines.first { it.heldAt == null }.qty, 0.001)
        assertEquals(2.0, CartEngine.groupedBillLines(lines).single().qty, 0.001)

        val stockBefore = repo.getProduct(padThai.id)!!.qty
        val sale = repo.checkout(admin.id, 1, lines, 0.0, "cash", 10_000.0, "")
        assertEquals(1, sale.lines.size)
        assertEquals(2.0, sale.lines.single().qty, 0.001)
        assertEquals(2.0 * padThai.price1, sale.subtotal, 0.001)
        assertEquals(stockBefore - 2.0, repo.getProduct(padThai.id)!!.qty, 0.001)

        var negative = CartEngine.add(emptyList(), padThai, emptyList())
        negative = CartEngine.setQuantity(negative, negative.single().lineId, -2.0)
        negative = CartEngine.add(negative, padThai, emptyList(), heldAt = "2027-01-01 23:15:00")
        assertEquals(-1.0, CartEngine.groupedBillLines(negative).single().qty, 0.001)
        val salesBefore = repo.getRecentSales(shop.id).size
        val error = assertThrows(IllegalArgumentException::class.java) {
            repo.checkout(admin.id, 1, negative, 0.0, "cash", 10_000.0, "")
        }
        assertTrue(error.message!!.contains("quantity correction"))
        assertEquals(salesBefore, repo.getRecentSales(shop.id).size)
        assertEquals(stockBefore - 2.0, repo.getProduct(padThai.id)!!.qty, 0.001)

        var zero = CartEngine.add(emptyList(), padThai, emptyList())
        zero = CartEngine.add(zero, padThai, emptyList(), heldAt = "2027-01-01 23:20:00")
        zero = CartEngine.setQuantity(zero, zero.first { it.heldAt == null }.lineId, -1.0)
        zero = CartEngine.add(zero, padThai, emptyList(), qty = 4.0, heldAt = "2027-01-01 23:25:00")
        zero = CartEngine.voidHeldLine(zero, zero.last().lineId)
        assertTrue(CartEngine.groupedBillLines(zero).isEmpty())
        val emptyError = assertThrows(IllegalArgumentException::class.java) {
            repo.checkout(admin.id, 1, zero, 0.0, "cash", 10_000.0, "")
        }
        assertTrue(emptyError.message!!.contains("remaining items"))
        assertEquals(salesBefore, repo.getRecentSales(shop.id).size)
    }
}
