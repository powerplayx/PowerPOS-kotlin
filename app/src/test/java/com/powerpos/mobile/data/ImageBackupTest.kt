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

        override fun names(): Set<String> = files.keys.toSet()

        override fun upsert(displayName: String, mimeType: String, bytes: ByteArray): Boolean {
            if (!available) return false
            files[displayName] = bytes
            mimeTypes[displayName] = mimeType
            return true
        }

        override fun delete(displayName: String): Int {
            if (!available) return 0
            return if (files.remove(displayName) != null) 1 else 0
        }
    }

    private fun tempDirectory(): File = Files.createTempDirectory("powerpos-backup-test").toFile()

    @Test
    fun backsUpProductAndLogoUnderStableSharedNames() {
        val root = tempDirectory()
        try {
            val product = File(root, "pad-thai-885100100001-1700000000000.jpg").apply {
                writeBytes("product bytes".toByteArray())
            }
            val logo = File(root, "shop-logo-random.png").apply {
                writeBytes("logo bytes".toByteArray())
            }
            val store = FakeStore()
            val backup = ImageBackup(store)

            backup.backupProduct(product)
            backup.backupLogo(logo)

            assertArrayEquals("product bytes".toByteArray(), store.files[product.name])
            assertEquals("image/jpeg", store.mimeTypes[product.name])
            assertArrayEquals("logo bytes".toByteArray(), store.files["shoplogo.png"])
            assertEquals("image/png", store.mimeTypes["shoplogo.png"])
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun syncCopiesOnlyMissingImagesAndRefreshesTheLogo() {
        val root = tempDirectory()
        try {
            val products = File(root, "products").apply { mkdirs() }
            File(products, "existing.jpg").writeBytes("old product".toByteArray())
            File(products, "missing.jpg").writeBytes("new product".toByteArray())
            File(products, "missing.png").writeBytes("png product".toByteArray())
            val logo = File(root, "current-logo.png").apply { writeBytes("current logo".toByteArray()) }
            val store = FakeStore().apply {
                files["existing.jpg"] = "keep me".toByteArray()
                files["shoplogo.png"] = "old logo".toByteArray()
            }
            val backup = ImageBackup(store)

            val copied = backup.syncMissing(products, logo)

            assertEquals(2, copied)
            assertEquals("keep me", store.files["existing.jpg"]?.decodeToString())
            assertEquals("new product", store.files["missing.jpg"]?.decodeToString())
            assertEquals("png product", store.files["missing.png"]?.decodeToString())
            assertEquals("image/png", store.mimeTypes["missing.png"])
            assertEquals("current logo", store.files["shoplogo.png"]?.decodeToString())
            assertEquals(4, store.files.size)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun removesMirrorsWhenTheLogoOrProductIsRemoved() {
        val store = FakeStore().apply {
            files["remove-me.jpg"] = byteArrayOf(1)
            files["shoplogo.png"] = byteArrayOf(2)
        }
        val backup = ImageBackup(store)

        backup.removeProduct("remove-me.jpg")
        backup.removeLogo()

        assertFalse(store.files.containsKey("remove-me.jpg"))
        assertFalse(store.files.containsKey("shoplogo.png"))
        backup.removeProduct("")
        assertTrue(store.files.isEmpty())
    }

    @Test
    fun unavailableStorageNeverWritesAndReportsZeroCopies() {
        val root = tempDirectory()
        try {
            val products = File(root, "products").apply { mkdirs() }
            val file = File(products, "item.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val logo = File(root, "logo.png").apply { writeBytes(byteArrayOf(4, 5)) }
            val store = FakeStore(available = false)
            val backup = ImageBackup(store)

            backup.backupProduct(file)
            backup.backupLogo(logo)
            val copied = backup.syncMissing(products, logo)

            assertEquals(0, copied)
            assertFalse(backup.available)
            assertTrue(store.files.isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }
}
