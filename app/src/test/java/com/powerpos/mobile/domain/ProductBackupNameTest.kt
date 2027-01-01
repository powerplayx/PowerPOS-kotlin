package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductBackupNameTest {
    private fun product(
        id: Long = 42,
        barcode: String = "885100100001",
        description: String = "ผัดไทยกุ้งสด",
        qty: Double = 12.0,
        unit: String = "จาน",
        price1: Double = 139.0,
        price2: Double = 149.5,
        price3: Double = 0.0,
    ) = Product(
        id = id,
        barcode = barcode,
        description = description,
        qty = qty,
        unit = unit,
        price1 = price1,
        price2 = price2,
        price3 = price3,
    )

    @Test
    fun buildsImportFilenameFromCurrentProductInfo() {
        val name = ProductBackupName.forProduct(product())
        assertEquals("885100100001_ผัดไทยกุ้งสด_12_จาน_139.00_149.50_0.00.jpg", name)

        val parsed = ImageParser.parse(name)
        assertTrue(parsed.error, parsed.ok)
        assertEquals("885100100001", parsed.barcode)
        assertEquals("ผัดไทยกุ้งสด", parsed.description)
        assertEquals(12.0, parsed.qty, 0.0)
        assertEquals("จาน", parsed.unit)
        assertEquals(139.0, parsed.price1, 0.0)
        assertEquals(149.5, parsed.price2, 0.0)
        assertEquals(0.0, parsed.price3, 0.0)
    }

    @Test
    fun blankUnitUsesAnEmptyOptionalFieldAndFractionalValuesRoundTrip() {
        val name = ProductBackupName.forProduct(
            product(
                description = "Pad Thai",
                qty = 1.25,
                unit = "",
                price1 = 139.5,
                price2 = 0.0,
                price3 = 0.0,
            ),
        )
        assertEquals("885100100001_Pad Thai_1.25__139.50_0.00_0.00.jpg", name)
        val parsed = ImageParser.parse(name)
        assertTrue(parsed.error, parsed.ok)
        assertEquals("", parsed.unit)
        assertEquals(1.25, parsed.qty, 0.0)
        assertEquals(139.5, parsed.price1, 0.0)
    }

    @Test
    fun sanitizesSeparatorsAndFilenameCharacters() {
        val name = ProductBackupName.forProduct(
            product(
                description = "Pad_Thai / Special: 2*",
                unit = "pcs/box_1",
            ),
        )
        assertEquals("885100100001_Pad Thai Special 2_12_pcs box 1_139.00_149.50_0.00.jpg", name)
        val parsed = ImageParser.parse(name)
        assertTrue(parsed.error, parsed.ok)
        assertEquals("Pad Thai Special 2", parsed.description)
        assertEquals("pcs box 1", parsed.unit)
    }

    @Test
    fun blankOrNonImportableBarcodeGetsAStableAutoCode() {
        assertEquals(
            "AUTO-42_Pad Thai_12__139.00_0.00_0.00.jpg",
            ProductBackupName.forProduct(product(barcode = "", description = "Pad Thai", unit = "", price2 = 0.0)),
        )
        assertEquals(
            "AUTO-42_Pad Thai_12__139.00_0.00_0.00.jpg",
            ProductBackupName.forProduct(product(barcode = "รหัส-42", description = "Pad Thai", unit = "", price2 = 0.0)),
        )
        assertEquals(
            "AUTO-IMAGE_Pad Thai_12__139.00_0.00_0.00.jpg",
            ProductBackupName.forProduct(product(id = 0, barcode = "", description = "Pad Thai", unit = "", price2 = 0.0)),
        )
    }

    @Test
    fun longThaiNamesAreTruncatedToImportAndFilesystemLimits() {
        val name = ProductBackupName.forProduct(
            product(
                barcode = "885100100001",
                description = "ข้าว".repeat(70),
                unit = "กระสอบ".repeat(8),
                qty = 1234.5,
            ),
        )
        assertTrue(name.toByteArray(Charsets.UTF_8).size <= ProductBackupName.MAX_FILENAME_BYTES)
        val parsed = ImageParser.parse(name)
        assertTrue(parsed.error, parsed.ok)
        assertTrue(parsed.description.length <= ProductBackupName.MAX_DESCRIPTION_CHARS)
        assertTrue(parsed.unit.length <= ProductBackupName.MAX_UNIT_CHARS)
        assertEquals("885100100001", parsed.barcode)
        assertEquals(1234.5, parsed.qty, 0.0)
        assertFalse(parsed.description.contains('_'))
    }
}
