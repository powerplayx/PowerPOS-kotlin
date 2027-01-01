package com.powerpos.mobile.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.domain.BackupFolderName
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.FolderImportFolderSource
import com.powerpos.mobile.domain.FolderImportScanner
import com.powerpos.mobile.domain.FolderImportSourceFile
import com.powerpos.mobile.domain.ImageParser
import com.powerpos.mobile.domain.Product
import com.powerpos.mobile.domain.ProductBackupName
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class ImageBackupRepositoryTest {
    private class FakeStore : ImageBackupStore {
        val files = linkedMapOf<String, ByteArray>()
        override val available: Boolean = true
        override fun names(): Set<String> = files.keys.toSet()
        override fun upsert(displayName: String, mimeType: String, bytes: ByteArray): Boolean {
            files[displayName] = bytes
            return true
        }
        override fun delete(displayName: String): Int = if (files.remove(displayName) != null) 1 else 0
    }

    private lateinit var context: Context
    private lateinit var store: FakeStore
    private lateinit var repo: PosRepository
    private lateinit var shop: com.powerpos.mobile.domain.Shop
    private lateinit var admin: com.powerpos.mobile.domain.User

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        context = app
        app.deleteDatabase(PosRepository.DB_NAME)
        File(context.filesDir, "products").deleteRecursively()
        File(context.filesDir, "shop").deleteRecursively()
        File(context.filesDir, "image-backup-manifest.tsv").delete()
        store = FakeStore()
        repo = PosRepository(context, store)
        repo.initialize()
        shop = repo.getShop()!!
        admin = repo.authenticate("admin", "admin123")!!
    }

    private fun seedProduct() = repo.getProducts(shop.id).first { it.imagePath.isNotBlank() }

    private fun backupKey(product: Product): String =
        "${BackupFolderName.forCategory(product.categoryName)}/${ProductBackupName.forProduct(product)}"

    @Test
    fun demoSeedAndLogoUseImportStyleNamesAutomatically() {
        assertTrue(store.files.containsKey("shoplogo.png"))
        assertArrayEquals(File(shop.imagePath).readBytes(), store.files["shoplogo.png"])
        val product = seedProduct()
        val expectedName = ProductBackupName.forProduct(product)
        val expected = backupKey(product)
        assertTrue(store.files.containsKey(expected))
        assertArrayEquals(File(product.imagePath).readBytes(), store.files[expected])
        assertTrue(ImageParser.parse(expectedName).ok)
        assertFalse(store.files.containsKey(expectedName))
        val settings = JSONObject(store.files["shopsetting.json"]!!.decodeToString())
        assertEquals(1, settings.getInt("schema_version"))
        assertEquals("POWERPOS", settings.getJSONObject("shop").getString("code"))
        assertEquals("PowerPOS Demo Shop", settings.getJSONObject("shop").getString("name"))
        assertEquals("shoplogo.png", settings.getJSONObject("shop").getString("logo_file"))
    }

    @Test
    fun syncCopiesAllMissingWorkingImagesWithImportNamesAndCleansOldMirrors() {
        store.files.clear()
        store.files["obsolete-private-name.jpg"] = byteArrayOf(9)
        store.files["Noodles/obsolete-private-name.jpg"] = byteArrayOf(8)
        store.files["notes.txt"] = "keep".toByteArray()
        val productCount = repo.getProducts(shop.id).count { it.imagePath.isNotBlank() }

        val result = repo.syncImagesToBackup()

        assertTrue(result.available)
        assertEquals(productCount + 1, result.copied)
        assertEquals(productCount + 3, store.files.size)
        assertTrue(store.files.containsKey("shoplogo.png"))
        assertTrue(store.files.containsKey("shopsetting.json"))
        assertFalse(store.files.containsKey("obsolete-private-name.jpg"))
        assertFalse(store.files.containsKey("Noodles/obsolete-private-name.jpg"))
        assertEquals("keep", store.files["notes.txt"]?.decodeToString())
        for (product in repo.getProducts(shop.id).filter { it.imagePath.isNotBlank() }) {
            val expected = backupKey(product)
            assertTrue(expected, store.files.containsKey(expected))
            assertTrue(ImageParser.parse(ProductBackupName.forProduct(product)).ok)
        }
    }

    @Test
    fun uploadedLogoAndProductImageBackupFollowProductDetailsAndRemoval() {
        val sourceLogo = context.assets.open(ShopLogo.DEMO_ASSET_NAME).readBytes()
        val uploaded = repo.saveShop(repo.getShop()!!, logoBytes = sourceLogo)
        assertArrayEquals(File(uploaded.imagePath).readBytes(), store.files["shoplogo.png"])
        repo.saveShop(repo.getShop()!!, removeLogo = true)
        assertFalse(store.files.containsKey("shoplogo.png"))

        val sourceImage = File(seedProduct().imagePath).readBytes()
        val image = repo.saveProductImage(sourceImage, "Backup Test", "BACKUP-1")
        assertTrue(image.exists())
        assertFalse(store.files.containsKey(image.name))

        val created = repo.saveProduct(
            product = Product(
                shopId = shop.id,
                barcode = "BACKUP-1",
                description = "Backup Test",
                qty = 1.0,
                unit = "pcs",
                price1 = 1.0,
                price2 = 2.0,
                price3 = 3.0,
                imagePath = image.absolutePath,
                imageFilename = image.name,
            ),
            optionRows = emptyList(),
            isNew = true,
            allowNegativeStock = shop.allowNegativeStock,
            userId = admin.id,
        )
        val firstName = ProductBackupName.forProduct(created)
        assertEquals("BACKUP-1_Backup Test_1_pcs_1.00_2.00_3.00.jpg", firstName)
        val firstKey = backupKey(created)
        assertEquals("Uncategorised/$firstName", firstKey)
        assertArrayEquals(sourceImage, store.files[firstKey])
        assertFalse(store.files.containsKey(image.name))

        val renamed = repo.saveProduct(
            product = created.copy(description = "Backup Test Renamed", price1 = 9.5),
            optionRows = null,
            isNew = false,
            allowNegativeStock = shop.allowNegativeStock,
            userId = admin.id,
        )
        val secondName = ProductBackupName.forProduct(renamed)
        val secondKey = backupKey(renamed)
        assertEquals("BACKUP-1_Backup Test Renamed_1_pcs_9.50_2.00_3.00.jpg", secondName)
        assertTrue(store.files.containsKey(secondKey))
        assertFalse(store.files.containsKey(firstKey))

        repo.setStock(shop.id, created.id, 7.0, admin.id, "Backup test")
        val restocked = repo.getProduct(created.id)!!
        val thirdName = ProductBackupName.forProduct(restocked)
        val thirdKey = backupKey(restocked)
        assertEquals("BACKUP-1_Backup Test Renamed_7_pcs_9.50_2.00_3.00.jpg", thirdName)
        assertTrue(store.files.containsKey(thirdKey))
        assertFalse(store.files.containsKey(secondKey))

        repo.deleteProducts(shop.id, listOf(created.id))
        assertFalse(store.files.containsKey(thirdKey))
        assertFalse(image.exists())
    }

    @Test
    fun checkoutRenamesTheSoldProductBackupToItsNewStock() {
        val product = repo.getProducts(shop.id).first { it.imagePath.isNotBlank() && it.qty > 1.0 }
        val before = backupKey(product)
        assertTrue(store.files.containsKey(before))

        val cart = CartEngine.add(emptyList(), product, emptyList(), qty = 1.0)
        repo.checkout(admin.id, 1, cart, 0.0, "cash", 1_000_000.0, "")

        val sold = repo.getProduct(product.id)!!
        val after = backupKey(sold)
        assertTrue(after, store.files.containsKey(after))
        assertFalse(before, store.files.containsKey(before))
        assertEquals(product.qty - 1.0, sold.qty, 0.0)
    }

    @Test
    fun folderImportBackupUsesImportedNameAndCurrentDetails() {
        val jpeg = File(seedProduct().imagePath).readBytes()
        val filename = "885100100999_Imported Backup_7_box_12.50_13.50_14.50.jpg"
        val scan = FolderImportScanner.scan(
            "content://test/tree/backup",
            "Backup",
            listOf(
                FolderImportFolderSource(
                    "Snacks",
                    listOf(FolderImportSourceFile("f1", filename)),
                ),
            ),
        )

        val report = repo.importFolder(
            shopId = shop.id,
            scan = scan,
            selectedFolders = setOf("Snacks"),
            categoryMappings = mapOf("Snacks" to null),
            updateStock = true,
            userId = admin.id,
            readFile = { jpeg },
        )

        assertEquals(1, report.imported)
        val product = repo.getProducts(shop.id).firstOrNull { it.barcode == "885100100999" }
        assertNotNull(product)
        assertEquals(filename, ProductBackupName.forProduct(product!!))
        assertEquals("Snacks", product!!.categoryName)
        assertArrayEquals(jpeg, store.files["Snacks/$filename"])
    }

    @Test
    fun savingShopSettingsRefreshesShopSettingJson() {
        val updated = repo.saveShop(
            repo.getShop()!!.copy(
                name = "Settings Backup Shop",
                phone = "+66 80 000 0000",
                email = "backup@example.com",
                vatPercent = 7.5,
                serviceChargePercent = 10.0,
                allowNegativeStock = true,
                promptPayId = "0812345678",
                promptPayName = "QR Test",
                kitchenPrinterHosts = "10.0.0.5; 10.0.0.6",
                kitchenPrinterPort = 9101,
                kitchenPrinterLabel = "Line",
                kitchenPrinterCodePage = 21,
            ),
        )
        assertEquals("Settings Backup Shop", updated.name)

        val json = JSONObject(store.files["shopsetting.json"]!!.decodeToString()).getJSONObject("shop")
        assertEquals("Settings Backup Shop", json.getString("name"))
        assertEquals("+66 80 000 0000", json.getString("phone"))
        assertEquals("backup@example.com", json.getString("email"))
        assertEquals(7.5, json.getDouble("vat_percent"), 0.0)
        assertEquals(10.0, json.getDouble("service_charge_percent"), 0.0)
        assertTrue(json.getBoolean("allow_negative_stock"))
        assertEquals("0812345678", json.getString("promptpay_id"))
        assertEquals("QR Test", json.getString("promptpay_name"))
        val kitchen = json.getJSONObject("kitchen_printer")
        assertEquals("[\"10.0.0.5\",\"10.0.0.6\"]", kitchen.getJSONArray("hosts").toString())
        assertEquals(9101, kitchen.getInt("port"))
        assertEquals("Line", kitchen.getString("label"))
        assertEquals(21, kitchen.getInt("code_page"))
        assertEquals("shoplogo.png", json.getString("logo_file"))

        repo.saveShop(repo.getShop()!!, removeLogo = true)
        val withoutLogo = JSONObject(store.files["shopsetting.json"]!!.decodeToString()).getJSONObject("shop")
        assertEquals("", withoutLogo.getString("logo_file"))
        assertFalse(store.files.containsKey("shoplogo.png"))
    }

    @Test
    fun pngProductPhotoIsConvertedToJpegInTheBackup() {
        val png = context.assets.open(ShopLogo.DEMO_ASSET_NAME).readBytes()
        val image = repo.saveProductImage(png, "PNG Product", "PNG-1")
        val product = repo.saveProduct(
            product = Product(
                shopId = shop.id,
                barcode = "PNG-1",
                description = "PNG Product",
                qty = 2.0,
                unit = "",
                price1 = 25.0,
                imagePath = image.absolutePath,
                imageFilename = image.name,
            ),
            optionRows = emptyList(),
            isNew = true,
            allowNegativeStock = shop.allowNegativeStock,
            userId = admin.id,
        )
        val name = ProductBackupName.forProduct(product)
        assertEquals("PNG-1_PNG Product_2__25.00_0.00_0.00.jpg", name)
        val shared = store.files[backupKey(product)]!!
        assertTrue(shared.size > 3)
        assertEquals(0xFF.toByte(), shared[0])
        assertEquals(0xD8.toByte(), shared[1])
        assertEquals(0xFF.toByte(), shared[2])
    }

    @Test
    fun categoryRenameAndProductReassignmentMoveThePhotoFolderAndRemoveTheOldCopy() {
        val category = repo.saveCategory(shop.id, 0, "Folder Alpha", "#FF5A2A")
        val sourceImage = File(seedProduct().imagePath).readBytes()
        val image = repo.saveProductImage(sourceImage, "Folder Move", "FOLDER-MOVE")
        val product = repo.saveProduct(
            product = Product(
                shopId = shop.id,
                categoryId = category.id,
                barcode = "FOLDER-MOVE",
                description = "Folder Move",
                qty = 1.0,
                unit = "pcs",
                price1 = 1.0,
                imagePath = image.absolutePath,
                imageFilename = image.name,
            ),
            optionRows = emptyList(),
            isNew = true,
            allowNegativeStock = shop.allowNegativeStock,
            userId = admin.id,
        )
        val filename = "FOLDER-MOVE_Folder Move_1_pcs_1.00_0.00_0.00.jpg"
        val alpha = "Folder Alpha/$filename"
        assertEquals(filename, ProductBackupName.forProduct(product))
        assertTrue(store.files.containsKey(alpha))

        repo.saveCategory(shop.id, category.id, "Folder/Beta", "#FF5A2A")
        val beta = "Folder Beta/$filename"
        assertTrue(store.files.containsKey(beta))
        assertFalse(store.files.containsKey(alpha))

        val nextCategory = repo.saveCategory(shop.id, 0, "Folder Gamma", "#FF5A2A")
        val moved = repo.saveProduct(
            product = repo.getProduct(product.id)!!.copy(categoryId = nextCategory.id),
            optionRows = null,
            isNew = false,
            allowNegativeStock = shop.allowNegativeStock,
            userId = admin.id,
        )
        val gamma = "Folder Gamma/$filename"
        assertEquals("Folder Gamma", moved.categoryName)
        assertTrue(store.files.containsKey(gamma))
        assertFalse(store.files.containsKey(beta))
    }

    @Test
    fun categoryCascadeRemovesImportNamedProductBackups() {
        val category = repo.saveCategory(shop.id, 0, "Backup Cascade", "#FF5A2A")
        val sourceImage = File(seedProduct().imagePath).readBytes()
        val image = repo.saveProductImage(sourceImage, "Cascade Backup", "CASCADE-1")
        val product = repo.saveProduct(
            product = Product(
                shopId = shop.id,
                categoryId = category.id,
                barcode = "CASCADE-1",
                description = "Cascade Backup",
                qty = 1.0,
                unit = "pcs",
                price1 = 1.0,
                imagePath = image.absolutePath,
                imageFilename = image.name,
            ),
            optionRows = emptyList(),
            isNew = true,
            allowNegativeStock = shop.allowNegativeStock,
            userId = admin.id,
        )
        val name = ProductBackupName.forProduct(product)
        val key = "Backup Cascade/$name"
        assertEquals("CASCADE-1_Cascade Backup_1_pcs_1.00_0.00_0.00.jpg", name)
        assertTrue(store.files.containsKey(key))

        repo.deleteCategory(shop.id, category.id)

        assertFalse(store.files.containsKey(key))
        assertFalse(image.exists())
        assertEquals(null, repo.getProduct(product.id))
    }
}
