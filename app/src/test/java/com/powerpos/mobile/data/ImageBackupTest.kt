package com.powerpos.mobile.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ImageBackupTest {
    private class FakeStore(override var available: Boolean = true) : ImageBackupStore {
        val files = linkedMapOf<String, ByteArray>()
        val mimeTypes = linkedMapOf<String, String>()
        val upserts = mutableListOf<String>()

        override fun names(): Set<String> = files.keys.toSet()

        override fun upsert(displayName: String, mimeType: String, bytes: ByteArray): Boolean {
            if (!available) return false
            files[displayName] = bytes
            mimeTypes[displayName] = mimeType
            upserts += displayName
            return true
        }

        override fun delete(displayName: String): Int {
            if (!available) return 0
            return if (files.remove(displayName) != null) 1 else 0
        }
    }

    private fun tempDirectory(): File = Files.createTempDirectory("powerpos-backup-test").toFile()

    @Test
    fun syncsImportNamesAsJpegAndSkipsUnchangedOnTheNextRun() {
        val root = tempDirectory()
        try {
            val first = File(root, "private-one.jpg").apply { writeBytes("first photo".toByteArray()) }
            val second = File(root, "private-two.png").apply { writeBytes("second photo".toByteArray()) }
            val logo = File(root, "shop-logo-random.png").apply { writeBytes("logo bytes".toByteArray()) }
            val manifest = File(root, "manifest.tsv")
            val firstShared = "885100100001_Pad Thai_1_pcs_139.00_0.00_0.00.jpg"
            val secondShared = "885100100002_Green Curry_2__149.00_0.00_0.00.jpg"
            val firstKey = "Noodles/$firstShared"
            val secondKey = "Drinks/$secondShared"
            val products = listOf(
                ImageBackupProduct(firstShared, first, "Noodles"),
                ImageBackupProduct(secondShared, second, "Drinks"),
            )
            val store = FakeStore()
            val backup = ImageBackup(store, manifest) { it.readBytes() }

            assertEquals(3, backup.sync(products, logo))
            assertArrayEquals("first photo".toByteArray(), store.files[firstKey])
            assertArrayEquals("second photo".toByteArray(), store.files[secondKey])
            assertEquals("image/jpeg", store.mimeTypes[firstKey])
            assertEquals("image/jpeg", store.mimeTypes[secondKey])
            assertArrayEquals("logo bytes".toByteArray(), store.files["shoplogo.png"])
            assertEquals("image/png", store.mimeTypes["shoplogo.png"])

            store.upserts.clear()
            val reopened = ImageBackup(store, manifest) { it.readBytes() }
            assertEquals(0, reopened.sync(products, logo))
            assertEquals(listOf("shoplogo.png"), store.upserts)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun renamedProductWritesTheNewFileAndRemovesTheOldMirror() {
        val root = tempDirectory()
        try {
            val photo = File(root, "private.jpg").apply { writeBytes("photo".toByteArray()) }
            val oldName = "CODE_Old Name_5_pcs_10.00_0.00_0.00.jpg"
            val newName = "CODE_New Name_5_pcs_10.00_0.00_0.00.jpg"
            val oldKey = "Dishes/$oldName"
            val newKey = "Dishes/$newName"
            val store = FakeStore().apply {
                files[oldKey] = "old".toByteArray()
            }
            val backup = ImageBackup(store, File(root, "manifest.tsv")) { it.readBytes() }

            assertEquals(1, backup.sync(listOf(ImageBackupProduct(newName, photo, "Dishes")), logoFile = null))

            assertFalse(store.files.containsKey(oldKey))
            assertArrayEquals("photo".toByteArray(), store.files[newKey])
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun changedSourceContentReplacesTheSameNamedMirror() {
        val root = tempDirectory()
        try {
            val photo = File(root, "private.jpg").apply { writeBytes("old photo".toByteArray()) }
            val name = "CODE_Product_1_pcs_10.00_0.00_0.00.jpg"
            val key = "Drinks/$name"
            val products = listOf(ImageBackupProduct(name, photo, "Drinks"))
            val store = FakeStore()
            val backup = ImageBackup(store, File(root, "manifest.tsv")) { it.readBytes() }

            assertEquals(1, backup.sync(products, logoFile = null))
            photo.writeBytes("new larger photo".toByteArray())
            assertEquals(1, backup.sync(products, logoFile = null))
            assertArrayEquals("new larger photo".toByteArray(), store.files[key])
            assertEquals(1, store.files.size)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun removesStaleManagedImagesOnlyAndRefreshesTheLogo() {
        val root = tempDirectory()
        try {
            val photo = File(root, "private.jpg").apply { writeBytes("photo".toByteArray()) }
            val current = "CODE_Product_1_pcs_10.00_0.00_0.00.jpg"
            val currentKey = "Dishes/$current"
            val store = FakeStore().apply {
                files["old-private-name.jpg"] = byteArrayOf(1)
                files["old-private-name.png"] = byteArrayOf(2)
                files["Snacks/old-private-name.jpg"] = byteArrayOf(3)
                files[current] = "old flat copy".toByteArray()
                files["notes.txt"] = "keep me".toByteArray()
                files["shopsetting.json"] = "settings".toByteArray()
                files["shoplogo.png"] = "old logo".toByteArray()
            }
            val backup = ImageBackup(store, File(root, "manifest.tsv")) { it.readBytes() }

            backup.sync(listOf(ImageBackupProduct(current, photo, "Dishes")), logoFile = null)

            assertFalse(store.files.containsKey("old-private-name.jpg"))
            assertFalse(store.files.containsKey("old-private-name.png"))
            assertFalse(store.files.containsKey("Snacks/old-private-name.jpg"))
            assertFalse(store.files.containsKey(current))
            assertEquals("keep me", store.files["notes.txt"]?.decodeToString())
            assertEquals("settings", store.files["shopsetting.json"]?.decodeToString())
            assertFalse(store.files.containsKey("shoplogo.png"))
            assertArrayEquals("photo".toByteArray(), store.files[currentKey])
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun logoIsUpdatedFromTheWorkingFileAndDeletedWhenRemoved() {
        val root = tempDirectory()
        try {
            val logo = File(root, "logo.png").apply { writeBytes("logo one".toByteArray()) }
            val store = FakeStore()
            val backup = ImageBackup(store, File(root, "manifest.tsv")) { it.readBytes() }

            assertEquals(1, backup.sync(emptyList(), logo))
            assertArrayEquals("logo one".toByteArray(), store.files["shoplogo.png"])

            logo.writeBytes("logo two".toByteArray())
            assertEquals(0, backup.sync(emptyList(), logo))
            assertArrayEquals("logo two".toByteArray(), store.files["shoplogo.png"])

            backup.sync(emptyList(), logoFile = null)
            assertTrue(store.files.isEmpty())
            backup.removeLogo()
            assertTrue(store.files.isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun writesTheShopSettingsJsonWithApplicationJsonMimeType() {
        val root = tempDirectory()
        try {
            val store = FakeStore()
            val backup = ImageBackup(store, File(root, "manifest.tsv")) { it.readBytes() }
            val json = "{\n  \"schema_version\": 1\n}\n"

            backup.backupSettings(json)

            assertEquals(json, store.files["shopsetting.json"]?.decodeToString())
            assertEquals("application/json", store.mimeTypes["shopsetting.json"])
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun unavailableStorageNeverWritesAndReportsZeroCopies() {
        val root = tempDirectory()
        try {
            val photo = File(root, "private.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val logo = File(root, "logo.png").apply { writeBytes(byteArrayOf(4, 5)) }
            val store = FakeStore(available = false)
            val manifest = File(root, "manifest.tsv")
            val backup = ImageBackup(store, manifest) { it.readBytes() }

            val copied = backup.sync(
                listOf(ImageBackupProduct("CODE_Product_1_pcs_10.00_0.00_0.00.jpg", photo, "Dishes")),
                logo,
            )

            assertEquals(0, copied)
            assertFalse(backup.available)
            assertTrue(store.files.isEmpty())
            assertFalse(manifest.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun sameNamedPhotoInTwoCategoriesIsSeparateAndMovingCategoryRemovesTheOldFolderCopy() {
        val root = tempDirectory()
        try {
            val photo = File(root, "private.jpg").apply { writeBytes("photo".toByteArray()) }
            val name = "CODE_Shared_1_pcs_10.00_0.00_0.00.jpg"
            val dishes = "Dishes/$name"
            val drinks = "Drinks/$name"
            val store = FakeStore()
            val backup = ImageBackup(store, File(root, "manifest.tsv")) { it.readBytes() }

            assertEquals(
                2,
                backup.sync(
                    listOf(
                        ImageBackupProduct(name, photo, "Dishes"),
                        ImageBackupProduct(name, photo, "Drinks"),
                    ),
                    logoFile = null,
                ),
            )
            assertTrue(store.files.containsKey(dishes))
            assertTrue(store.files.containsKey(drinks))

            assertEquals(0, backup.sync(listOf(ImageBackupProduct(name, photo, "Drinks")), logoFile = null))
            assertFalse(store.files.containsKey(dishes))
            assertTrue(store.files.containsKey(drinks))
            assertArrayEquals("photo".toByteArray(), store.files[drinks])
        } finally {
            root.deleteRecursively()
        }
    }
}
