package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrochureTest {
    @Test
    fun groupsActiveProductsByCategoryOrderAndProductOrder() {
        val categories = listOf(
            Category(id = 2, name = "Drinks", sortOrder = 20),
            Category(id = 1, name = "Dish", sortOrder = 10),
            Category(id = 3, name = "Empty", sortOrder = 5),
        )
        val products = listOf(
            product(10, "Pad Thai", categoryId = 1),
            product(11, "Hidden dish", categoryId = 1, active = false),
            product(12, "Green curry", categoryId = 1),
            product(13, "Thai tea", categoryId = 2),
        )

        val sections = Brochure.sections(categories, products)

        assertEquals(listOf("Dish", "Drinks"), sections.map { it.title })
        assertEquals(listOf("Pad Thai", "Green curry"), sections[0].products.map { it.description })
        assertEquals(listOf("Thai tea"), sections[1].products.map { it.description })
    }

    @Test
    fun putsProductsWithoutAnActiveCategoryLastAndMergesExistingUncategorisedSection() {
        val categories = listOf(
            Category(id = 1, name = "Dish", sortOrder = 10),
            Category(id = 2, name = "Uncategorised", sortOrder = 20),
        )
        val products = listOf(
            product(1, "Pad Thai", categoryId = 1),
            product(2, "Loose item"),
            product(3, "Lost item", categoryId = 99),
            product(4, "In the Uncategorised category", categoryId = 2),
        )

        val sections = Brochure.sections(categories, products)

        assertEquals(listOf("Dish", "Uncategorised"), sections.map { it.title })
        assertEquals(
            listOf("In the Uncategorised category", "Loose item", "Lost item"),
            sections[1].products.map { it.description },
        )
    }

    @Test
    fun addsAnUncategorisedSectionWhenNoSuchCategoryExists() {
        val sections = Brochure.sections(
            categories = listOf(Category(id = 1, name = "Dish", sortOrder = 10)),
            products = listOf(product(1, "Pad Thai", categoryId = 1), product(2, "Loose item")),
        )

        assertEquals(listOf("Dish", "Uncategorised"), sections.map { it.title })
        assertEquals(listOf("Loose item"), sections.last().products.map { it.description })
    }

    @Test
    fun emptyOrInactiveCataloguesProduceNoSections() {
        assertTrue(Brochure.sections(emptyList(), emptyList()).isEmpty())
        assertTrue(
            Brochure.sections(
                categories = listOf(Category(id = 1, name = "Dish")),
                products = listOf(product(1, "Hidden", categoryId = 1, active = false)),
            ).isEmpty(),
        )
    }

    @Test
    fun productQrContentIsTheTrimmedScannableBarcode() {
        assertEquals("8850001234567", Brochure.productQrContent(product(1, "Pad Thai", barcode = " 8850001234567 ")))
        assertEquals("0029", Brochure.productQrContent(product(2, "Thai tea", barcode = "0029")))
    }

    @Test
    fun productQrContentIsOmittedForBlankOrInvalidBarcodes() {
        assertNull(Brochure.productQrContent(product(1, "Blank barcode", barcode = "")))
        assertNull(Brochure.productQrContent(product(2, "Spaces", barcode = "   ")))
        assertNull(Brochure.productQrContent(product(3, "URL", barcode = "https://example.com/item")))
        assertNull(Brochure.productQrContent(product(4, "Leading punctuation", barcode = "-0029")))
        assertNull(Brochure.productQrContent(product(5, "Too long", barcode = "A".repeat(ProductCode.MAX_LENGTH + 1))))
    }

    private fun product(
        id: Long,
        description: String,
        categoryId: Long? = null,
        active: Boolean = true,
        barcode: String = "",
    ) = Product(
        id = id,
        shopId = 1,
        categoryId = categoryId,
        barcode = barcode,
        description = description,
        active = active,
    )
}
