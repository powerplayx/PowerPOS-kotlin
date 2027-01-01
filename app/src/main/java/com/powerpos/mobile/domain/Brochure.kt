package com.powerpos.mobile.domain

/** One category in an exported product-menu brochure. */
data class BrochureSection(
    val title: String,
    val products: List<Product>,
)

/**
 * Shapes the current active catalogue for the A4 brochure: active categories
 * in their configured order, each with its active products in catalogue order.
 * Products without an active category are collected under "Uncategorised".
 */
object Brochure {
    const val FILE_NAME = "PowerPOS-Product-Menu.pdf"
    const val UNCATEGORISED = "Uncategorised"

    /**
     * Payload for the QR printed on a brochure card. It is the product's
     * scannable barcode, so the PowerPOS product scanner can add the item.
     * A blank or invalid barcode has no usable payload.
     */
    fun productQrContent(product: Product): String? {
        val code = ProductCode.normalize(product.barcode)
        return code.takeIf { ProductCode.isValid(it) }
    }

    fun sections(categories: List<Category>, products: List<Product>): List<BrochureSection> {
        val activeProducts = products.filter { it.active }
        if (activeProducts.isEmpty()) return emptyList()

        val ordered = categories.sortedWith(compareBy<Category> { it.sortOrder }.thenBy { it.id })
        val knownIds = ordered.map { it.id }.toSet()
        val byCategory = activeProducts.groupBy { it.categoryId }
        val result = ordered.mapNotNull { category ->
            val choices = byCategory[category.id].orEmpty()
            if (choices.isEmpty()) null
            else BrochureSection(category.name.ifBlank { UNCATEGORISED }, choices)
        }.toMutableList()

        val loose = activeProducts.filter { it.categoryId == null || it.categoryId !in knownIds }
        if (loose.isNotEmpty()) {
            val existing = result.indexOfFirst {
                it.title.equals(UNCATEGORISED, ignoreCase = true) ||
                    it.title.equals("Uncategorized", ignoreCase = true)
            }
            if (existing >= 0) {
                val section = result[existing]
                result[existing] = section.copy(products = section.products + loose)
            } else {
                result += BrochureSection(UNCATEGORISED, loose)
            }
        }
        return result
    }
}
