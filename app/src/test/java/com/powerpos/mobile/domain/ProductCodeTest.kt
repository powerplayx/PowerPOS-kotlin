package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductCodeTest {
    private val products = listOf(
        Product(id = 1, barcode = "8859828701284", description = "Storage box"),
        Product(id = 2, barcode = "CNN-AUTO-720c8f344e", description = "Auto-coded chair"),
    )

    @Test
    fun acceptsStorableProductCodes() {
        assertTrue(ProductCode.isValid("8859828701284"))
        assertTrue(ProductCode.isValid("CNN-AUTO-720c8f344e"))
        assertTrue(ProductCode.isValid("ABC.123-X"))
        assertTrue(ProductCode.isValid("  trimmed-code  "))
    }

    @Test
    fun rejectsCodesOutsideTheProductBarcodeRule() {
        assertFalse(ProductCode.isValid(""))
        assertFalse(ProductCode.isValid("   "))
        assertFalse(ProductCode.isValid(".leading-dot"))
        assertFalse(ProductCode.isValid("has space"))
        assertFalse(ProductCode.isValid("under_score"))
        assertFalse(ProductCode.isValid("x".repeat(ProductCode.MAX_LENGTH + 1)))
    }

    @Test
    fun findsAProductByTypedOrScannedCodeIgnoringCaseAndWhitespace() {
        assertEquals(1L, ProductCode.find(products, " 8859828701284 ")?.id)
        assertEquals(2L, ProductCode.find(products, "cnn-auto-720C8F344E")?.id)
        assertNull(ProductCode.find(products, ""))
        assertNull(ProductCode.find(products, "not-a-product"))
    }

    @Test
    fun summarisesLongValuesForMessages() {
        assertEquals("12345", ProductCode.summarize("12345", maxLength = 5))
        assertEquals("1234…", ProductCode.summarize("123456789", maxLength = 5))
        assertEquals("abc", ProductCode.summarize("  abc  "))
    }
}
