package com.powerpos.mobile.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone
import java.util.zip.ZipFile

class BackupZipTest {
    private fun tempDirectory(): File = Files.createTempDirectory("powerpos-zip-test").toFile()

    @Test
    fun namesTheArchiveFromTheLocalTimeAndFormatsSizes() {
        val calendar = GregorianCalendar(TimeZone.getTimeZone("Asia/Bangkok")).apply {
            set(2027, Calendar.JANUARY, 1, 17, 24, 59)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(
            "PowerPOS-backup-20270101-172459.zip",
            BackupZip.fileName(calendar.time, TimeZone.getTimeZone("Asia/Bangkok")),
        )
        assertEquals("2027-01-01T10:24:59Z", BackupZip.utcTimestamp(calendar.time))
        assertEquals("0 B", BackupZip.sizeLabel(0))
        assertEquals("1023 B", BackupZip.sizeLabel(1023))
        assertEquals("1.0 KB", BackupZip.sizeLabel(1024))
        assertEquals("1.5 KB", BackupZip.sizeLabel(1536))
        assertEquals("5.0 MB", BackupZip.sizeLabel(5L * 1024 * 1024))
        assertEquals("0 B", BackupZip.sizeLabel(-10))
    }

    @Test
    fun writesDatabaseSettingsPhotosLogoAndManifestIntoOneArchive() {
        val root = tempDirectory()
        try {
            val database = File(root, "snapshot.db").apply { writeBytes(byteArrayOf(0x53, 0x51, 0x4C, 0x69)) }
            val photoOne = File(root, "photo one.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val photoTwo = File(root, "photo-two.jpg").apply { writeBytes(byteArrayOf(5, 6, 7)) }
            val logo = File(root, "shop-logo.png").apply { writeBytes(byteArrayOf(8, 9)) }
            val output = File(root, "backup.zip")
            val manifest = "{\n  \"format\": \"powerpos-backup\"\n}\n"
            val settings = "{\"shop\":{\"name\":\"ร้านทดสอบ\"}}"

            BackupZip.write(
                output = output,
                database = database,
                settingsJson = settings,
                manifestJson = manifest,
                productImages = listOf(
                    BackupZipAsset("products/photo-two.jpg", photoTwo),
                    BackupZipAsset("products/photo one.jpg", photoOne),
                ),
                logo = BackupZipAsset("shop/shop-logo.png", logo),
            )

            assertTrue(output.isFile)
            assertTrue(output.length() > 0L)
            ZipFile(output).use { zip ->
                val names = zip.entries().asSequence().map { it.name }.toSet()
                assertEquals(
                    setOf(
                        "manifest.json",
                        "powerpos.db",
                        "shopsetting.json",
                        "products/photo one.jpg",
                        "products/photo-two.jpg",
                        "shop/shop-logo.png",
                    ),
                    names,
                )
                assertEquals(
                    manifest,
                    zip.getInputStream(zip.getEntry("manifest.json")).use { it.readBytes().toString(Charsets.UTF_8) },
                )
                assertArrayEquals(
                    database.readBytes(),
                    zip.getInputStream(zip.getEntry("powerpos.db")).use { it.readBytes() },
                )
                assertEquals(
                    settings,
                    zip.getInputStream(zip.getEntry("shopsetting.json")).use { it.readBytes().toString(Charsets.UTF_8) },
                )
                assertArrayEquals(
                    photoOne.readBytes(),
                    zip.getInputStream(zip.getEntry("products/photo one.jpg")).use { it.readBytes() },
                )
                assertArrayEquals(
                    photoTwo.readBytes(),
                    zip.getInputStream(zip.getEntry("products/photo-two.jpg")).use { it.readBytes() },
                )
                assertArrayEquals(
                    logo.readBytes(),
                    zip.getInputStream(zip.getEntry("shop/shop-logo.png")).use { it.readBytes() },
                )
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun writesPhotoNamesAsUtf8ForEveryLanguageAndSetsTheZipUtf8Flag() {
        val root = tempDirectory()
        try {
            val database = File(root, "snapshot.db").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val photo = File(root, "photo.jpg").apply { writeBytes(byteArrayOf(4, 5, 6, 7)) }
            val entryName = "products/จาน/885100100001_ข้าวผัด 宫保鸡丁 كباب Привет ラーメン 🍜_1_จาน_139.00_0.00_0.00.jpg"
            val output = File(root, "backup.zip")

            BackupZip.write(
                output = output,
                database = database,
                settingsJson = "{}",
                manifestJson = "{}",
                productImages = listOf(BackupZipAsset(entryName, photo)),
                logo = null,
            )

            ZipFile(output, Charsets.UTF_8).use { zip ->
                val entry = zip.getEntry(entryName)
                assertTrue("The UTF-8 entry name was not preserved.", entry != null)
                assertEquals(entryName, entry.name)
                assertArrayEquals(photo.readBytes(), zip.getInputStream(entry).use { it.readBytes() })
                val productNames = zip.entries().asSequence().map { it.name }.filter { it.startsWith("products/") }.toList()
                assertEquals(listOf(entryName), productNames)
            }

            val raw = output.readBytes()
            val firstEntryFlags = (raw[6].toInt() and 0xFF) or ((raw[7].toInt() and 0xFF) shl 8)
            assertEquals(0x0800, firstEntryFlags and 0x0800)
            val archiveText = String(raw, Charsets.UTF_8)
            assertTrue(archiveText.contains(entryName))
            assertTrue(archiveText.contains("ข้าวผัด"))
            assertTrue(archiveText.contains("🍜"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun failsInsteadOfWritingAnIncompleteArchive() {
        val root = tempDirectory()
        try {
            val output = File(root, "backup.zip")
            assertThrows(IllegalArgumentException::class.java) {
                BackupZip.write(
                    output = output,
                    database = File(root, "missing.db"),
                    settingsJson = "{}",
                    manifestJson = "{}",
                    productImages = emptyList(),
                    logo = null,
                )
            }
            assertFalse(output.exists())

            val database = File(root, "snapshot.db").apply { writeBytes(byteArrayOf(1)) }
            assertThrows(IllegalArgumentException::class.java) {
                BackupZip.write(
                    output = output,
                    database = database,
                    settingsJson = "{}",
                    manifestJson = "{}",
                    productImages = listOf(BackupZipAsset("products/missing.jpg", File(root, "missing.jpg"))),
                    logo = null,
                )
            }
            assertThrows(IllegalArgumentException::class.java) {
                BackupZip.write(
                    output = File(root, "unsafe.zip"),
                    database = database,
                    settingsJson = "{}",
                    manifestJson = "{}",
                    productImages = listOf(BackupZipAsset("products/../escape.jpg", database)),
                    logo = null,
                )
            }
        } finally {
            root.deleteRecursively()
        }
    }
}
