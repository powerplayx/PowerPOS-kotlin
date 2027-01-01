package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class FolderImportTest {
    @Test
    fun normalFolderFilenameUsesTheExistingFormat() {
        val parsed = FolderImportParser.parse(
            "885100100009_Thai Iced Tea_42_glass_45.00_50.00_55.00.jpg",
            "Drinks/885100100009_Thai Iced Tea_42_glass_45.00_50.00_55.00.jpg",
        )

        assertTrue(parsed.ok)
        assertEquals("885100100009", parsed.barcode)
        assertEquals("Thai Iced Tea", parsed.description)
        assertEquals(42.0, parsed.qty, 0.0001)
        assertEquals("glass", parsed.unit)
        assertEquals(45.0, parsed.price1, 0.0001)
        assertEquals(50.0, parsed.price2, 0.0001)
        assertEquals(55.0, parsed.price3, 0.0001)
        assertFalse(parsed.autoBarcode)
        assertFalse(parsed.repaired)
    }

    @Test
    fun missingBarcodeGetsTheStableOnlineCompatibleAutoBarcode() {
        val filename = "_Missing Barcode_12__100_0_0.jpg"
        val sourceKey = "Drinks/$filename"
        val parsed = FolderImportParser.parse(filename, sourceKey)
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("$sourceKey|$filename".toByteArray(Charsets.UTF_8))
        val expectedSuffix = buildString {
            for (index in 0 until 5) append("%02x".format(digest[index].toInt() and 0xFF))
        }

        assertTrue(parsed.ok)
        assertTrue(parsed.autoBarcode)
        assertTrue(parsed.repaired)
        assertEquals("CNN-AUTO-$expectedSuffix", parsed.barcode)
        assertEquals(19, parsed.barcode.length)
        assertEquals("Missing Barcode", parsed.description)
        assertEquals(12.0, parsed.qty, 0.0001)
        assertEquals("", parsed.unit)
        assertEquals(100.0, parsed.price1, 0.0001)
        assertEquals(parsed.barcode, FolderImportParser.parse(filename, sourceKey).barcode)
        assertNotEquals(parsed.barcode, FolderImportParser.parse(filename, "Desserts/$filename").barcode)
    }

    @Test
    fun extraUnderscorePartsBeforePricesAreRepairedIntoTheUnit() {
        val parsed = FolderImportParser.parse(
            "885100100011_Import Tea_6_extra_long_leaf_tea_12.50_0_0.jpg",
            "Drinks/885100100011_Import Tea_6_extra_long_leaf_tea_12.50_0_0.jpg",
        )

        assertTrue(parsed.ok)
        assertTrue(parsed.repaired)
        assertFalse(parsed.autoBarcode)
        assertEquals("885100100011", parsed.barcode)
        assertEquals("Import Tea", parsed.description)
        assertEquals(6.0, parsed.qty, 0.0001)
        assertEquals("extra long leaf tea", parsed.unit)
        assertEquals(12.5, parsed.price1, 0.0001)
        assertEquals(0.0, parsed.price2, 0.0001)
        assertEquals(0.0, parsed.price3, 0.0001)
    }

    @Test
    fun invalidFolderFilenamesReportProblems() {
        assertFalse(FolderImportParser.parse("photo.png").ok)
        assertFalse(FolderImportParser.parse("123_Tea_1_10_0.jpg").ok)
        assertTrue(FolderImportParser.parse("123_Tea_abc_10_0_0.jpg").error!!.contains("Quantity"))
        assertTrue(FolderImportParser.parse("123_Tea_1_-1_0_0.jpg").error!!.contains("Walk-in"))
        assertTrue(FolderImportParser.parse("123_Tea_1_10_-1_0.jpg").error!!.contains("Member"))
        assertTrue(FolderImportParser.parse("123_Tea_1_10_0_-1.jpg").error!!.contains("VIP"))
        assertTrue(FolderImportParser.parse("b@d_Tea_1_10_0_0.jpg").error!!.contains("barcode"))
        assertTrue(FolderImportParser.parse("123_Tea_1_extra_long_leaf_tea_12.50_0_0.jpg").ok)
    }

    @Test
    fun scanGroupsImmediateSubfoldersAndCountsRepairs() {
        val sources = listOf(
            FolderImportFolderSource(
                name = "Drinks",
                files = listOf(
                    FolderImportSourceFile("d2", "2_B Tea_1_10_0_0.jpg"),
                    FolderImportSourceFile("d1", "1_A Tea_1_10_0_0.jpg"),
                    FolderImportSourceFile("d3", "_Auto Tea_4__100_0_0.jpg"),
                    FolderImportSourceFile("d4", "bad-name.jpg"),
                    FolderImportSourceFile("d5", "notes.txt"),
                ),
            ),
            FolderImportFolderSource(
                name = "Desserts",
                files = listOf(FolderImportSourceFile("e1", "broken.jpg")),
            ),
            FolderImportFolderSource(name = "Empty", files = listOf(FolderImportSourceFile("f1", "readme.txt"))),
            FolderImportFolderSource(
                name = ".hidden",
                files = listOf(FolderImportSourceFile("h1", "1_Hidden_1_10_0_0.jpg")),
            ),
        )

        val scan = FolderImportScanner.scan("content://test/tree/menu", "Menu", sources)

        assertEquals("content://test/tree/menu", scan.treeUri)
        assertEquals("Menu", scan.treeName)
        assertEquals(listOf("Desserts", "Drinks"), scan.folders.map { it.name })
        assertEquals(5, scan.totalImages)
        assertEquals(3, scan.readyImages)
        val drinks = scan.folders.first { it.name == "Drinks" }
        assertEquals("drinks", drinks.slug)
        assertEquals(listOf("1_A Tea_1_10_0_0.jpg", "2_B Tea_1_10_0_0.jpg", "_Auto Tea_4__100_0_0.jpg", "bad-name.jpg"), drinks.files.map { it.name })
        assertEquals(4, drinks.total)
        assertEquals(3, drinks.ready)
        assertEquals(1, drinks.autoBarcodes)
        assertEquals(1, drinks.repaired)
        assertEquals(1, drinks.errors)
        val desserts = scan.folders.first { it.name == "Desserts" }
        assertEquals(0, desserts.ready)
        assertEquals(1, desserts.errors)
    }
}
