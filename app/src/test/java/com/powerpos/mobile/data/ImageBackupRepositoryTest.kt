package com.powerpos.mobile.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.domain.Product
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        store = FakeStore()
        repo = PosRepository(context, store)
        repo.initialize()
        shop = repo.getShop()!!
        admin = repo.authenticate("admin", "admin123")!!
    }

    @Test
    fun demoSeedAndLogoAreMirroredAutomatically() {
        assertTrue(store.files.containsKey("shoplogo.png"))
        assertArrayEquals(File(shop.imagePath).readBytes(), store.files["shoplogo.png"])
        val product = repo.getProducts(shop.id).first { it.imagePath.isNotBlank() }
        assertTrue(store.files.containsKey(product.imageFilename))
        assertArrayEquals(File(product.imagePath).readBytes(), store.files[product.imageFilename])
    }

    @Test
    fun syncCopiesAllMissingWorkingImages() {
        store.files.clear()
        val productCount = File(context.filesDir, "products").listFiles()!!.count { it.isFile }

        val result = repo.syncImagesToBackup()

        assertTrue(result.available)
        assertEquals(productCount + 1, result.copied)
        assertEquals(productCount + 1, store.files.size)
        assertTrue(store.files.containsKey("shoplogo.png"))
        assertTrue(store.files.keys.any { it != "shoplogo.png" })
    }

    @Test
    fun uploadedLogoAndProductImageBackupFollowReplacementsAndRemoval() {
        val sourceLogo = context.assets.open(ShopLogo.DEMO_ASSET_NAME).readBytes()
        val uploaded = repo.saveShop(repo.getShop()!!, logoBytes = sourceLogo)
        assertArrayEquals(File(uploaded.imagePath).readBytes(), store.files["shoplogo.png"])
        val replaced = repo.saveShop(repo.getShop()!!, logoBytes = sourceLogo)
        assertArrayEquals(File(replaced.imagePath).readBytes(), store.files["shoplogo.png"])
        repo.saveShop(repo.getShop()!!, removeLogo = true)
        assertFalse(store.files.containsKey("shoplogo.png"))

        val sourceImage = File(repo.getProducts(shop.id).first { it.imagePath.isNotBlank() }.imagePath).readBytes()
        val image = repo.saveProductImage(sourceImage, "Backup Test", "BACKUP-1")
        assertTrue(store.files.containsKey(image.name))
        assertArrayEquals(sourceImage, store.files[image.name])
        val product = repo.saveProduct(
            product = Product(
                shopId = shop.id,
                barcode = "BACKUP-1",
                description = "Backup Test",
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
        repo.deleteProducts(shop.id, listOf(product.id))
        assertFalse(store.files.containsKey(image.name))
        assertFalse(image.exists())
    }

    @Test
    fun categoryCascadeRemovesMirroredProductImages() {
        val category = repo.saveCategory(shop.id, 0, "Backup Cascade", "#FF5A2A")
        val sourceImage = File(repo.getProducts(shop.id).first { it.imagePath.isNotBlank() }.imagePath).readBytes()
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
        assertTrue(store.files.containsKey(image.name))

        repo.deleteCategory(shop.id, category.id)

        assertFalse(store.files.containsKey(image.name))
        assertFalse(image.exists())
        assertEquals(null, repo.getProduct(product.id))
    }
}
