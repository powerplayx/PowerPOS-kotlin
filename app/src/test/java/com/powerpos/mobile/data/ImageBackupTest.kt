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
            val products = listOf(
                ImageBackupProduct(firstShared, first),
                ImageBackupProduct(secondShared, second),
            )
            val store = FakeStore()
            val backup = ImageBackup(store, manifest) { it.readBytes() }

            assertEquals(3, backup.sync(products, logo))
            assertArrayEquals("first photo".toByteArray(), store.files[firstShared])
            assertArrayEquals("second photo".toByteArray(), store.files[secondShared])
            assertEquals("image/jpeg", store.mimeTypes[firstShared])
            assertEquals("image/jpeg", store.mimeTypes[secondShared])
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
            val store = FakeStore().apply {
                files[oldName] = "old".toByteArray()
            }
            val backup = ImageBackup(store, File(root, "manifest.tsv")) { it.readBytes() }

            assertEquals(1, backup.sync(listOf(ImageBackupProduct(newName, photo)), logoFile = null))

            assertFalse(store.files.containsKey(oldName))
            assertArrayEquals("photo".toByteArray(), store.files[newName])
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
            val products = listOf(ImageBackupProduct(name, photo))
            val store = FakeStore()
            val backup = ImageBackup(store, File(root, "manifest.tsv")) { it.readBytes() }

            assertEquals(1, backup.sync(products, logoFile = null))
            photo.writeBytes("new larger photo".toByteArray())
            assertEquals(1, backup.sync(products, logoFile = null))
            assertArrayEquals("new larger photo".toByteArray(), store.files[name])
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
            val store = FakeStore().apply {
                files["old-private-name.jpg"] = byteArrayOf(1)
                files["old-private-name.png"] = byteArrayOf(2)
                files["notes.txt"] = "keep me".toByteArray()
                files["shoplogo.png"] = "old logo".toByteArray()
            }
            val backup = ImageBackup(store, File(root, "manifest.tsv")) { it.readBytes() }

            backup.sync(listOf(ImageBackupProduct(current, photo)), logoFile = null)

            assertFalse(store.files.containsKey("old-private-name.jpg"))
            assertFalse(store.files.containsKey("old-private-name.png"))
            assertEquals("keep me", store.files["notes.txt"]?.decodeToString())
            assertFalse(store.files.containsKey("shoplogo.png"))
            assertArrayEquals("photo".toByteArray(), store.files[current])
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
                listOf(ImageBackupProduct("CODE_Product_1_pcs_10.00_0.00_0.00.jpg", photo)),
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
}
