package com.powerpos.mobile.data

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.CategoryDeleteResult
import com.powerpos.mobile.domain.OptionDraft
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.Shop
import com.powerpos.mobile.domain.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PowerPosApp::class)
class CategoryRepositoryTest {
    private lateinit var context: Context
    private lateinit var repo: PosRepository
    private lateinit var shop: Shop
    private lateinit var admin: User

    private val jpeg = Base64.decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAAgACADASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwCCiiiv1Y/NAooooAKKKKACiiigD//Z",
        Base64.DEFAULT,
    )

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        context = app
        app.deleteDatabase(PosRepository.DB_NAME)
        File(context.filesDir, "products").deleteRecursively()
        repo = PosRepository(context)
        repo.initialize()
        shop = repo.getShop()!!
        admin = repo.authenticate("admin", "admin123")!!
    }

    @Test
    fun categoriesCanBeAddedEditedAndDeletedWhenEmpty() {
        val created = repo.saveCategory(shop.id, 0, "  Seasonal  ", "#a1b2c3")
        assertEquals("Seasonal", created.name)
        assertEquals("#A1B2C3", created.color)
        assertEquals(0, created.productCount)

        val edited = repo.saveCategory(shop.id, created.id, "Seasonal Sale", "#123456")
        assertEquals(created.id, edited.id)
        assertEquals("Seasonal Sale", edited.name)
        assertEquals("#123456", edited.color)
        assertEquals(1, repo.getCategories(shop.id).count { it.id == created.id })

        assertThrows(IllegalArgumentException::class.java) {
            repo.saveCategory(shop.id, 0, "seasonal sale", "#000000")
        }
        assertThrows(IllegalArgumentException::class.java) {
            repo.saveCategory(shop.id, 0, "   ", "#000000")
        }
        assertThrows(IllegalArgumentException::class.java) {
            repo.saveCategory(shop.id, 0, "x".repeat(61), "#000000")
        }

        val deleted = repo.deleteCategory(shop.id, created.id)
        assertEquals(0, deleted.productsDeleted)
        assertEquals(0, deleted.imagesDeleted)
        assertEquals(0, deleted.imagesKeptShared)
        assertNull(repo.getCategory(created.id))
        assertTrue(repo.getCategories(shop.id).none { it.id == created.id })
        assertThrows(IllegalArgumentException::class.java) {
            repo.deleteCategory(shop.id, created.id)
        }

        val recreated = repo.saveCategory(shop.id, 0, "Seasonal Sale", "#654321")
        assertTrue(recreated.id > 0)
        assertEquals("Seasonal Sale", recreated.name)
    }

    @Test
    fun deletingCategoryRemovesProductsOptionsAndPhotosButKeepsSalesHistory() {
        val category = repo.saveCategory(shop.id, 0, "Delete Everything", "#223344")
        val firstPhoto = photo("CAT-1", "Category Photo One")
        val secondPhoto = photo("CAT-2", "Category Photo Two")
        val saleProduct = addProduct(
            categoryId = category.id,
            barcode = "CAT-1",
            description = "Category Sale Item",
            image = firstPhoto,
            options = listOf(OptionDraft(0, "Gift wrap", "2.00")),
        )
        val secondProduct = addProduct(
            categoryId = category.id,
            barcode = "CAT-2",
            description = "Category Extra Item",
            image = secondPhoto,
        )
        val retired = addProduct(
            categoryId = category.id,
            barcode = "CAT-OLD",
            description = "Retired Category Item",
            image = null,
            qty = 1.0,
        )
        assertEquals(1, repo.deleteProducts(shop.id, listOf(retired.id)).productsDeleted)
        assertNotNull(repo.getProduct(retired.id))

        val option = repo.getActiveOptions(saleProduct.id).single()
        val cart = CartEngine.add(emptyList(), saleProduct, CartEngine.snapshot(listOf(option)))
        val sale = repo.checkout(admin.id, 1, cart, 0.0, "cash", 1000.0, "Category sale")
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val reportBefore = repo.getReport(shop.id, today, today)

        val deleted = repo.deleteCategory(shop.id, category.id)
        assertEquals(CategoryDeleteResult(3, 2, 0), deleted)
        assertNull(repo.getCategory(category.id))
        assertTrue(repo.getCategories(shop.id).none { it.id == category.id })
        assertNull(repo.getProduct(saleProduct.id))
        assertNull(repo.getProduct(secondProduct.id))
        assertNull(repo.getProduct(retired.id))
        assertTrue(repo.getAllOptions(saleProduct.id).isEmpty())
        assertTrue(repo.getProducts(shop.id, includeInactive = true).none { it.categoryId == category.id })
        assertFalse(firstPhoto.exists())
        assertFalse(secondPhoto.exists())

        val recordedSale = repo.getSale(sale.id)!!
        assertEquals(sale.receiptNo, recordedSale.receiptNo)
        assertEquals(14.98, recordedSale.total, 0.001)
        assertEquals(1, recordedSale.lines.size)
        assertEquals("Category Sale Item", recordedSale.lines.single().description)
        assertEquals("Gift wrap", recordedSale.lines.single().options.single().name)
        assertEquals(1, repo.getRecentSales(shop.id).size)
        val reportAfter = repo.getReport(shop.id, today, today)
        assertEquals(reportBefore.bills, reportAfter.bills)
        assertEquals(reportBefore.total, reportAfter.total, 0.001)
        assertTrue(reportAfter.topProducts.any { it.description == "Category Sale Item" })
        assertEquals(category.name, reportBefore.categories.single().name)
        assertEquals("Uncategorised", reportAfter.categories.single().name)
        assertEquals(1.0, reportAfter.categories.single().quantity, 0.001)
    }

    @Test
    fun deletingCategoryKeepsAPhotoStillSharedWithAnotherProduct() {
        val category = repo.saveCategory(shop.id, 0, "Shared Photo Category", "#334455")
        val shared = repo.saveProductImage(jpeg, "Shared Photo", "SHARED-1")
        val inside = addProduct(
            categoryId = category.id,
            barcode = "SHARED-IN",
            description = "Shared Inside",
            image = shared,
        )
        val outside = addProduct(
            categoryId = null,
            barcode = "SHARED-OUT",
            description = "Shared Outside",
            image = shared,
        )

        val deleted = repo.deleteCategory(shop.id, category.id)
        assertEquals(1, deleted.productsDeleted)
        assertEquals(0, deleted.imagesDeleted)
        assertEquals(1, deleted.imagesKeptShared)
        assertTrue(shared.exists())
        assertNull(repo.getProduct(inside.id))
        val remaining = repo.getProduct(outside.id)!!
        assertEquals(shared.absolutePath, remaining.imagePath)
        assertTrue(File(remaining.imagePath).exists())
    }

    private fun addProduct(
        categoryId: Long?,
        barcode: String,
        description: String,
        image: File?,
        options: List<OptionDraft> = emptyList(),
        qty: Double = 10.0,
    ): Product = repo.saveProduct(
        product = Product(
            shopId = shop.id,
            categoryId = categoryId,
            barcode = barcode,
            description = description,
            qty = qty,
            unit = "pcs",
            price1 = 12.0,
            imagePath = image?.absolutePath.orEmpty(),
            imageFilename = image?.name.orEmpty(),
        ),
        optionRows = options,
        isNew = true,
        allowNegativeStock = shop.allowNegativeStock,
        userId = admin.id,
    )

    private fun photo(barcode: String, label: String): File =
        repo.saveProductImage(jpeg, label, barcode)
}
