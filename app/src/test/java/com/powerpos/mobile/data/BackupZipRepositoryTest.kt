package com.powerpos.mobile.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.powerpos.mobile.BuildConfig
import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.domain.BackupFolderName
import com.powerpos.mobile.domain.CartEngine
import com.powerpos.mobile.domain.ProductBackupName
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PowerPosApp::class)
class BackupZipRepositoryTest {
    private class FakeStore(override var available: Boolean = true) : ImageBackupStore {
        val files = linkedMapOf<String, ByteArray>()
        val mimeTypes = linkedMapOf<String, String>()

        override fun names(): Set<String> = files.keys.toSet()

        override fun upsert(displayName: String, mimeType: String, bytes: ByteArray): Boolean {
            if (!available) return false
            files[displayName] = bytes
            mimeTypes[displayName] = mimeType
            return true
        }

        override fun upsertFile(displayName: String, mimeType: String, source: File): Boolean {
            if (!available || !source.isFile) return false
            files[displayName] = source.readBytes()
            mimeTypes[displayName] = mimeType
            return true
        }

        override fun delete(displayName: String): Int {
            if (!available) return 0
            return if (files.remove(displayName) != null) {
                mimeTypes.remove(displayName)
                1
            } else {
                0
            }
        }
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
        File(context.cacheDir, "backups").deleteRecursively()
        store = FakeStore()
        repo = PosRepository(context, store)
        repo.initialize()
        shop = repo.getShop()!!
        admin = repo.authenticate("admin", "admin123")!!
    }

    private fun expectedProductEntries(): Map<String, File> {
        val root = File(context.filesDir, "products").canonicalFile
        val result = sortedMapOf<String, File>()
        val seenImages = mutableSetOf<String>()
        for (product in repo.getProducts(shop.id, includeInactive = true).sortedBy { it.id }) {
            if (product.imagePath.isBlank()) continue
            val file = runCatching { File(product.imagePath).canonicalFile }.getOrNull() ?: continue
            if (!file.isFile || !file.path.startsWith(root.path + File.separator)) continue
            if (!seenImages.add(file.path)) continue
            val baseName = ProductBackupName.forProduct(product)
            val prefix = "products/" + BackupFolderName.forCategory(product.categoryName) + "/"
            var entry = prefix + baseName
            var sequence = 2
            while (entry in result) {
                entry = prefix + baseName.removeSuffix(".jpg") + "-$sequence.jpg"
                sequence++
            }
            result[entry] = file
        }
        return result
    }

    @Test
    fun createsCompleteZipWithDatabaseSettingsPhotosLogoAndManifest() {
        val padThai = repo.getProducts(shop.id).first { it.description == "Pad Thai" }
        val cart = CartEngine.add(emptyList(), padThai, emptyList(), qty = 1.0)
        val sale = repo.checkout(admin.id, 1, cart, 0.0, "cash", 1_000.0, "zip backup")

        val result = repo.createBackupZip()
        val work = Files.createTempDirectory("powerpos-zip-repository-test").toFile()
        try {
            assertTrue(result.fileName.matches(Regex("PowerPOS-backup-\\d{8}-\\d{6}(-\\d+)?\\.zip")))
            assertTrue(result.savedToBackupFolder)
            assertTrue(result.logoIncluded)
            assertEquals(PosRepository.DB_VERSION, result.schemaVersion)
            assertTrue(result.file.isFile)
            assertEquals(result.file.length(), result.sizeBytes)
            assertEquals("application/zip", store.mimeTypes[result.fileName])
            assertArrayEquals(result.file.readBytes(), store.files[result.fileName])
            assertZipHeader(result.file)

            val productFiles = expectedProductEntries()
            assertEquals(productFiles.size, result.productImages)
            val logo = ShopLogo.file(context, shop.imagePath)
            assertNotNull(logo)
            val expectedLogoEntry = "shop/${logo!!.name}"

            val extractedDb = File(work, "powerpos.db")
            ZipFile(result.file).use { zip ->
                val entries = zip.entries().asSequence().toList()
                val names = entries.map { it.name }
                assertEquals(names.size, names.toSet().size)
                assertEquals(
                    setOf(
                        BackupZip.MANIFEST_NAME,
                        BackupZip.DATABASE_NAME,
                        BackupZip.SETTINGS_NAME,
                        expectedLogoEntry,
                    ) + productFiles.keys,
                    names.toSet(),
                )
                assertEquals(productFiles.keys, names.filter { it.startsWith("products/") }.toSet())
                for ((entry, file) in productFiles) {
                    assertArrayEquals(
                        file.readBytes(),
                        zip.getInputStream(zip.getEntry(entry)).use { it.readBytes() },
                    )
                }
                assertArrayEquals(
                    logo.readBytes(),
                    zip.getInputStream(zip.getEntry(expectedLogoEntry)).use { it.readBytes() },
                )

                val settingsText = zip.getInputStream(zip.getEntry(BackupZip.SETTINGS_NAME))
                    .use { it.readBytes().toString(Charsets.UTF_8) }
                assertEquals(ShopSettingsBackup.json(shop), settingsText)
                val settingsShop = JSONObject(settingsText).getJSONObject("shop")
                assertFalse(settingsShop.has("self_order_url"))
                assertFalse(settingsShop.has("self_order_enabled"))

                val manifest = JSONObject(
                    zip.getInputStream(zip.getEntry(BackupZip.MANIFEST_NAME))
                        .use { it.readBytes().toString(Charsets.UTF_8) },
                )
                assertEquals("powerpos-backup", manifest.getString("format"))
                assertEquals(1, manifest.getInt("format_version"))
                assertTrue(manifest.getString("created_at").matches(Regex("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z")))
                assertEquals(BuildConfig.VERSION_NAME, manifest.getString("app_version"))
                assertEquals(BuildConfig.VERSION_CODE, manifest.getInt("app_version_code"))
                assertEquals(PosRepository.DB_VERSION, manifest.getInt("schema_version"))
                assertEquals(shop.code, manifest.getJSONObject("shop").getString("code"))
                assertEquals(shop.name, manifest.getJSONObject("shop").getString("name"))
                val counts = manifest.getJSONObject("counts")
                assertEquals(repo.getProducts(shop.id, includeInactive = true).size, counts.getInt("products"))
                assertEquals(repo.getCategories(shop.id).size, counts.getInt("categories"))
                assertEquals(1, counts.getInt("sales"))
                assertEquals(repo.countUsers(), counts.getInt("users"))
                assertEquals(productFiles.size, counts.getInt("product_images"))
                val files = manifest.getJSONObject("files")
                assertEquals("powerpos.db", files.getString("database"))
                assertEquals("shopsetting.json", files.getString("settings"))
                assertEquals("products/", files.getString("products"))
                assertEquals(expectedLogoEntry, files.getString("logo"))

                zip.getInputStream(zip.getEntry(BackupZip.DATABASE_NAME)).use { input ->
                    extractedDb.outputStream().use { output -> input.copyTo(output) }
                }
            }

            assertTrue(extractedDb.isFile)
            val snapshot = SQLiteDatabase.openDatabase(
                extractedDb.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            ) ?: error("The extracted database could not be opened.")
            try {
                snapshot.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals("ok", cursor.getString(0))
                }
                snapshot.rawQuery("PRAGMA user_version", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(PosRepository.DB_VERSION, cursor.getInt(0))
                }
                snapshot.rawQuery("SELECT COUNT(*) FROM sales", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(1, cursor.getInt(0))
                }
                snapshot.rawQuery("SELECT total FROM sales LIMIT 1", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(sale.total, cursor.getDouble(0), 0.001)
                }
                snapshot.rawQuery(
                    "SELECT COUNT(*) FROM products WHERE image_path <> ''",
                    null,
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(productFiles.size, cursor.getInt(0))
                }
                snapshot.rawQuery("SELECT qty FROM products WHERE id = ?", arrayOf(padThai.id.toString())).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(repo.getProduct(padThai.id)!!.qty, cursor.getDouble(0), 0.001)
                }
                val shopColumns = mutableSetOf<String>()
                snapshot.rawQuery("PRAGMA table_info(shops)", null).use { cursor ->
                    val nameIndex = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) shopColumns += cursor.getString(nameIndex)
                }
                assertFalse("self_order_url" in shopColumns)
                assertFalse("self_order_enabled" in shopColumns)
            } finally {
                snapshot.close()
            }
        } finally {
            work.deleteRecursively()
        }
    }

    @Test
    fun createsUniqueFilesAndKeepsEarlierBackupsInTheSharedFolder() {
        val first = repo.createBackupZip()
        val second = repo.createBackupZip()

        assertFalse(first.fileName == second.fileName)
        assertTrue(store.files.containsKey(first.fileName))
        assertTrue(store.files.containsKey(second.fileName))
        assertFalse(first.file.exists())
        assertTrue(second.file.isFile)
        assertEquals("application/zip", store.mimeTypes[first.fileName])
        assertEquals("application/zip", store.mimeTypes[second.fileName])
    }

    @Test
    fun productPhotoEntriesUseUtf8NamesFromCurrentProductData() {
        val original = repo.getProducts(shop.id).first { it.imagePath.isNotBlank() }
        val originalFile = File(original.imagePath)
        val multilingual = "ข้าวผัด 宫保鸡丁 كباب Привет ラーメン 🍜"
        val updated = repo.saveProduct(
            original.copy(description = multilingual),
            optionRows = null,
            isNew = false,
            allowNegativeStock = true,
            userId = admin.id,
        )
        val result = repo.createBackupZip()
        val entryName = "products/" + BackupFolderName.forCategory(updated.categoryName) + "/" +
            ProductBackupName.forProduct(updated)
        try {
            ZipFile(result.file, Charsets.UTF_8).use { zip ->
                val entry = zip.getEntry(entryName)
                assertNotNull("The UTF-8 product-data filename is missing from the backup.", entry)
                assertTrue(entry.name.contains(multilingual))
                assertArrayEquals(
                    originalFile.readBytes(),
                    zip.getInputStream(entry).use { it.readBytes() },
                )
                val productEntries = zip.entries().asSequence().map { it.name }.filter { it.startsWith("products/") }.toList()
                assertEquals(productEntries.size, productEntries.toSet().size)
            }
        } finally {
            result.file.delete()
        }
    }

    @Test
    fun groupsProductPhotosIntoCategoryFoldersWithAnUncategorisedFolder() {
        val products = repo.getProducts(shop.id, includeInactive = true)
        val distinct = products
            .filter { it.imagePath.isNotBlank() }
            .distinctBy { File(it.imagePath).canonicalPath }
        val categorised = distinct.first { it.categoryName.isNotBlank() }
        val other = distinct.first { it.id != categorised.id }
        val moved = repo.saveProduct(
            other.copy(categoryId = null),
            optionRows = null,
            isNew = false,
            allowNegativeStock = true,
            userId = admin.id,
        )
        val result = repo.createBackupZip()
        try {
            ZipFile(result.file, Charsets.UTF_8).use { zip ->
                val names = zip.entries().asSequence().map { it.name }
                    .filter { it.startsWith("products/") }
                    .toList()
                val expectedCategorised = "products/" +
                    BackupFolderName.forCategory(categorised.categoryName) + "/" +
                    ProductBackupName.forProduct(categorised)
                val expectedUncategorised = "products/Uncategorised/" + ProductBackupName.forProduct(moved)
                assertTrue("Missing category-folder photo: $expectedCategorised", expectedCategorised in names)
                assertTrue("Missing Uncategorised-folder photo: $expectedUncategorised", expectedUncategorised in names)
                val folders = names.map { it.split("/") }.filter { it.size == 3 }.map { it[1] }.toSet()
                assertTrue("Expected multiple category folders, got $folders", folders.size > 1)
                assertTrue("Uncategorised folder is missing: $folders", "Uncategorised" in folders)
                assertTrue(
                    "Product files remain directly under products/: " +
                        names.filter { it.split("/").size == 2 }.take(3),
                    names.none { it.split("/").size == 2 },
                )
            }
        } finally {
            result.file.delete()
        }
    }

    @Test
    fun keepsShareableCacheCopyWhenTheSharedFolderIsUnavailable() {
        store.available = false

        val result = repo.createBackupZip()

        assertFalse(result.savedToBackupFolder)
        assertTrue(result.file.isFile)
        assertZipHeader(result.file)
        assertNull(store.files[result.fileName])
    }

    private fun assertZipHeader(file: File) {
        val header = ByteArray(2)
        file.inputStream().use { assertEquals(2, it.read(header)) }
        assertArrayEquals(byteArrayOf(0x50, 0x4B), header)
    }
}
