package com.powerpos.mobile.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.domain.FolderImportFolderSource
import com.powerpos.mobile.domain.FolderImportParser
import com.powerpos.mobile.domain.FolderImportScanner
import com.powerpos.mobile.domain.FolderImportSourceFile
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.Shop
import com.powerpos.mobile.domain.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PowerPosApp::class)
class FolderImportRepositoryTest {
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
    fun importCreatesAndMapsCategoriesRepairsNamesAndReportsErrors() {
        val desserts = repo.getCategories(shop.id).first { it.name == "Desserts" }
        val existing = repo.saveProduct(
            product = Product(
                shopId = shop.id,
                categoryId = desserts.id,
                barcode = "FOLDER-UPD-1",
                description = "Folder Update Test",
                qty = 2.0,
                unit = "pack",
                price1 = 10.0,
            ),
            optionRows = emptyList(),
            isNew = true,
            allowNegativeStock = shop.allowNegativeStock,
            userId = admin.id,
        )
        val autoName = "_Auto Tea_12__100_0_0.jpg"
        val autoSourceKey = "Folder Drinks/$autoName"
        val scan = FolderImportScanner.scan(
            "content://test/tree/menu",
            "Menu",
            listOf(
                FolderImportFolderSource(
                    "Folder Drinks",
                    listOf(
                        FolderImportSourceFile("d1", autoName),
                        FolderImportSourceFile("d2", "885100100555_Folder Iced Tea_42_glass_45.00_50.00_55.00.jpg"),
                    ),
                ),
                FolderImportFolderSource(
                    "Folder Mapped",
                    listOf(FolderImportSourceFile("m1", "FOLDER-UPD-1_Folder Update Test_9_box_12.50_0_0.jpg")),
                ),
                FolderImportFolderSource(
                    "Folder Snacks",
                    listOf(
                        FolderImportSourceFile("s1", "885100100556_Folder Mango_15_plate_35.00_0_0.jpg"),
                        FolderImportSourceFile("s2", "broken.jpg"),
                        FolderImportSourceFile("s3", "885100100558_Broken Image_2_plate_5.00_0_0.jpg"),
                    ),
                ),
            ),
        )
        val bytesFor = mapOf(
            "d1" to jpeg,
            "d2" to jpeg,
            "m1" to jpeg,
            "s1" to jpeg,
            "s3" to byteArrayOf(1, 2, 3, 4),
        )

        val report = repo.importFolder(
            shopId = shop.id,
            scan = scan,
            selectedFolders = setOf("Folder Drinks", "Folder Mapped", "Folder Snacks"),
            categoryMappings = mapOf("Folder Drinks" to null, "Folder Mapped" to desserts.id, "Folder Snacks" to null),
            updateStock = true,
            userId = admin.id,
            readFile = { file -> bytesFor[file.documentId] },
        )

        assertTrue(report.globalErrors.isEmpty())
        assertEquals(3, report.imported)
        assertEquals(1, report.updated)
        assertEquals(2, report.errors)
        assertEquals(2, report.categoriesCreated)
        assertEquals(1, report.autoBarcodes)
        val drinksReport = report.folders.first { it.folder == "Folder Drinks" }
        assertTrue(drinksReport.categoryCreated)
        assertEquals("Folder Drinks", drinksReport.categoryName)
        assertEquals(2, drinksReport.imported)
        val mappedReport = report.folders.first { it.folder == "Folder Mapped" }
        assertFalse(mappedReport.categoryCreated)
        assertEquals("Desserts", mappedReport.categoryName)
        assertEquals(1, mappedReport.updated)
        val snacksReport = report.folders.first { it.folder == "Folder Snacks" }
        assertEquals(1, snacksReport.imported)
        assertEquals(2, snacksReport.errors)
        assertTrue(snacksReport.errorDetails.any { it.startsWith("broken.jpg:") })
        assertTrue(
            snacksReport.errorDetails.any {
                it.startsWith("885100100558_Broken Image_2_plate_5.00_0_0.jpg:") && it.contains("readable JPG")
            },
        )

        val products = repo.getProducts(shop.id)
        val auto = products.first { it.description == "Auto Tea" }
        assertEquals(FolderImportParser.autoBarcode(autoSourceKey, autoName), auto.barcode)
        assertEquals(12.0, auto.qty, 0.0001)
        assertEquals("", auto.unit)
        assertEquals(100.0, auto.price1, 0.0001)
        assertEquals(0.0, auto.price2, 0.0001)
        assertEquals(0.0, auto.price3, 0.0001)
        assertEquals(drinksReport.categoryId, auto.categoryId)
        assertTrue(File(auto.imagePath).exists())
        assertEquals(File(auto.imagePath).name, auto.imageFilename)

        val iced = products.first { it.barcode == "885100100555" }
        assertEquals("Folder Iced Tea", iced.description)
        assertEquals(42.0, iced.qty, 0.0001)
        assertEquals("glass", iced.unit)
        assertEquals(45.0, iced.price1, 0.0001)
        assertEquals(50.0, iced.price2, 0.0001)
        assertEquals(55.0, iced.price3, 0.0001)
        assertEquals("Folder Drinks", iced.categoryName)
        assertEquals("Folder Snacks", products.first { it.barcode == "885100100556" }.categoryName)
        assertFalse(products.any { it.barcode == "885100100558" })

        val updated = repo.getProduct(existing.id)!!
        assertEquals("Folder Update Test", updated.description)
        assertEquals(9.0, updated.qty, 0.0001)
        assertEquals("box", updated.unit)
        assertEquals(12.5, updated.price1, 0.0001)
        assertEquals(desserts.id, updated.categoryId)
        assertTrue(File(updated.imagePath).exists())

        val db = SQLiteDatabase.openDatabase(
            context.getDatabasePath(PosRepository.DB_NAME).absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY,
        )
        try {
            db.rawQuery(
                "SELECT qty_change, qty_after, note FROM stock_movements WHERE product_id = ? AND type = 'import'",
                arrayOf(updated.id.toString()),
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(7.0, cursor.getDouble(0), 0.0001)
                assertEquals(9.0, cursor.getDouble(1), 0.0001)
                assertEquals("Stock set from folder import", cursor.getString(2))
            }
            db.rawQuery(
                "SELECT COUNT(*) FROM stock_movements WHERE product_id = ? AND type = 'import' AND qty_after = 12",
                arrayOf(auto.id.toString()),
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun importCanKeepExistingStockAndReusesAnExistingCategory() {
        val drinks = repo.getCategories(shop.id).first { it.name == "Drinks" }
        val existing = repo.saveProduct(
            product = Product(
                shopId = shop.id,
                categoryId = null,
                barcode = "FOLDER-STOCK-1",
                description = "Folder Stock Test",
                qty = 4.0,
                unit = "cup",
                price1 = 20.0,
            ),
            optionRows = emptyList(),
            isNew = true,
            allowNegativeStock = shop.allowNegativeStock,
            userId = admin.id,
        )
        val filename = "FOLDER-STOCK-1_Folder Stock Test_77_glass_25.00_0_0.jpg"
        val scan = FolderImportScanner.scan(
            "content://test/tree/menu",
            "Menu",
            listOf(FolderImportFolderSource("Drinks", listOf(FolderImportSourceFile("x1", filename)))),
        )

        val keptReport = repo.importFolder(
            shopId = shop.id,
            scan = scan,
            selectedFolders = setOf("Drinks"),
            categoryMappings = mapOf("Drinks" to null),
            updateStock = false,
            userId = admin.id,
            readFile = { jpeg },
        )

        assertEquals(0, keptReport.categoriesCreated)
        assertEquals(1, keptReport.updated)
        assertEquals(drinks.id, keptReport.folders.single().categoryId)
        assertEquals(1, repo.getCategories(shop.id).count { it.name.equals("Drinks", ignoreCase = true) })
        val kept = repo.getProduct(existing.id)!!
        assertEquals(4.0, kept.qty, 0.0001)
        assertEquals("glass", kept.unit)
        assertEquals(25.0, kept.price1, 0.0001)
        assertEquals(drinks.id, kept.categoryId)
        assertTrue(File(kept.imagePath).exists())
        assertEquals(0, importMovementCount(existing.id))

        Thread.sleep(20)
        val restockedReport = repo.importFolder(
            shopId = shop.id,
            scan = scan,
            selectedFolders = setOf("Drinks"),
            categoryMappings = mapOf("Drinks" to null),
            updateStock = true,
            userId = admin.id,
            readFile = { jpeg },
        )

        assertEquals(1, restockedReport.updated)
        assertEquals(0, restockedReport.categoriesCreated)
        val restocked = repo.getProduct(existing.id)!!
        assertEquals(77.0, restocked.qty, 0.0001)
        assertNotEquals(kept.imagePath, restocked.imagePath)
        assertFalse(File(kept.imagePath).exists())
        assertTrue(File(restocked.imagePath).exists())
        assertEquals(1, importMovementCount(existing.id))
    }

    @Test
    fun negativeStockIsRejectedUnlessTheShopAllowsIt() {
        val rejectedFilename = "FOLDER-NEG-1_Negative Folder Item_-3_piece_10.00_0_0.jpg"
        val rejectedScan = FolderImportScanner.scan(
            "content://test/tree/menu",
            "Menu",
            listOf(FolderImportFolderSource("Negative Test", listOf(FolderImportSourceFile("n1", rejectedFilename)))),
        )
        val rejected = repo.importFolder(
            shopId = shop.id,
            scan = rejectedScan,
            selectedFolders = setOf("Negative Test"),
            categoryMappings = mapOf("Negative Test" to null),
            updateStock = true,
            userId = admin.id,
            readFile = { jpeg },
        )
        assertEquals(0, rejected.imported)
        assertEquals(1, rejected.errors)
        assertTrue(rejected.folders.single().errorDetails.single().contains("Stock cannot be negative"))
        assertFalse(repo.getProducts(shop.id).any { it.barcode == "FOLDER-NEG-1" })

        repo.saveShop(shop.copy(allowNegativeStock = true))
        val allowedFilename = "FOLDER-NEG-2_Negative Shop Item_-3_piece_10.00_0_0.jpg"
        val allowedScan = FolderImportScanner.scan(
            "content://test/tree/menu",
            "Menu",
            listOf(FolderImportFolderSource("Negative Allowed", listOf(FolderImportSourceFile("n2", allowedFilename)))),
        )
        val allowed = repo.importFolder(
            shopId = shop.id,
            scan = allowedScan,
            selectedFolders = setOf("Negative Allowed"),
            categoryMappings = mapOf("Negative Allowed" to null),
            updateStock = true,
            userId = admin.id,
            readFile = { jpeg },
        )
        assertEquals(1, allowed.imported)
        assertEquals(0, allowed.errors)
        val imported = repo.getProducts(shop.id).first { it.barcode == "FOLDER-NEG-2" }
        assertNotNull(imported)
        assertEquals(-3.0, imported.qty, 0.0001)
    }

    private fun importMovementCount(productId: Long): Int {
        val db = SQLiteDatabase.openDatabase(
            context.getDatabasePath(PosRepository.DB_NAME).absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY,
        )
        try {
            db.rawQuery(
                "SELECT COUNT(*) FROM stock_movements WHERE product_id = ? AND type = 'import'",
                arrayOf(productId.toString()),
            ).use { cursor ->
                return if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
        } finally {
            db.close()
        }
    }
}
