package com.powerpos.mobile.domain

import java.util.UUID

data class Shop(
    val id: Long = 0,
    val code: String = "POWERPOS",
    val name: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val receiptHeader: String = "",
    val receiptFooter: String = "",
    val currencySymbol: String = "฿",
    val allowNegativeStock: Boolean = false,
    val separateOrder: Boolean = false,
    val vatPercent: Double = 0.0,
    val serviceChargePercent: Double = 0.0,
    val dailyBillQuota: Int = 1000,
    val promptPayId: String = "",
    val promptPayName: String = "",
    val imagePath: String = "",
    val kitchenPrinterEnabled: Boolean = false,
    val kitchenPrinterHosts: String = "",
    val kitchenPrinterPort: Int = 9100,
    val kitchenPrinterLabel: String = "Kitchen",
    val kitchenPrinterCodePage: Int = 20,
)

data class User(
    val id: Long = 0,
    val username: String = "",
    val fullName: String = "",
    val role: String = "cashier",
    val priceTier: Int = 1,
) {
    val roleLabel: String
        get() = when (role.lowercase()) {
            "administrator" -> "Administrator"
            "manager" -> "Manager"
            "order" -> "Order taker"
            else -> "Cashier"
        }
    val canManage: Boolean get() = role.equals("administrator", true) || role.equals("manager", true)
    val canDiscount: Boolean get() = canManage
    val isAdmin: Boolean get() = role.equals("administrator", true)
    val initials: String
        get() {
            val words = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) return "?"
            return if (words.size == 1) words[0].take(1).uppercase()
            else (words.first().take(1) + words.last().take(1)).uppercase()
        }
}

data class Category(
    val id: Long = 0,
    val name: String = "",
    val slug: String = "",
    val color: String = "#FF5A2A",
    val sortOrder: Int = 0,
    val productCount: Int = 0,
)

data class Product(
    val id: Long = 0,
    val shopId: Long = 0,
    val categoryId: Long? = null,
    val barcode: String = "",
    val description: String = "",
    val qty: Double = 0.0,
    val unit: String = "",
    val lowStockLevel: Double = 5.0,
    val price1: Double = 0.0,
    val price2: Double = 0.0,
    val price3: Double = 0.0,
    val cost: Double = 0.0,
    val imagePath: String = "",
    val imageFilename: String = "",
    val categoryName: String = "",
    val optionCount: Int = 0,
    val active: Boolean = true,
) {
    fun priceForTier(tier: Int): Double = when (tier) {
        2 -> if (price2 > 0) price2 else price1
        3 -> if (price3 > 0) price3 else price1
        else -> price1
    }
}

data class ProductOption(
    val id: Long = 0,
    val productId: Long = 0,
    val name: String = "",
    val price: Double = 0.0,
    val sortOrder: Int = 0,
    val active: Boolean = true,
)

/** The immutable add-on snapshot stored on cart lines, held bills and sale lines. */
data class OptionSnapshot(
    val id: Long,
    val name: String,
    val price: Double,
) {
    fun label(currencySymbol: String = "฿"): String =
        if (price > 0) "$name +${Money.money(price, currencySymbol)}" else name
}

data class OptionDraft(
    val id: Long = 0,
    val name: String = "",
    val priceText: String = "",
)

data class CartLine(
    val lineId: String = UUID.randomUUID().toString(),
    val product: Product,
    val qty: Double,
    val options: List<OptionSnapshot> = emptyList(),
    val orderedAt: Long = System.currentTimeMillis(),
    val heldAt: String? = null,
    val voided: Boolean = false,
) {
    fun basePrice(tier: Int): Double = product.priceForTier(tier)
    fun optionsTotal(): Double = Money.round2(options.sumOf { it.price })
    fun unitPrice(tier: Int): Double = Money.round2(basePrice(tier) + optionsTotal())
    fun lineTotal(tier: Int): Double = Money.round2(unitPrice(tier) * qty)
    val optionIds: List<Long> get() = options.map { it.id }.sorted()
    val comboKey: String get() = "${product.id}:${optionIds.joinToString(",")}"
}

data class OrderTotals(
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val serviceCharge: Double = 0.0,
    val vatAmount: Double = 0.0,
    val total: Double = 0.0,
) {
    val net: Double get() = Money.round2(subtotal - discount)
}

/** Snapshot of the open cart printed as a customer copy before payment. */
data class PreSaleBill(
    val shop: Shop = Shop(),
    val cashierName: String = "",
    val priceTier: Int = 1,
    val lines: List<CartLine> = emptyList(),
    val totals: OrderTotals = OrderTotals(),
    val createdAt: String = "",
) {
    companion object {
        fun timestamp(nowMillis: Long = System.currentTimeMillis()): String =
            java.text.SimpleDateFormat("MMM d, yyyy · HH:mm", java.util.Locale.US)
                .format(java.util.Date(nowMillis))
    }
}

data class PendingItem(
    val productId: Long,
    val qty: Double,
    val orderedAt: Long,
    val options: List<OptionSnapshot> = emptyList(),
    val heldAt: String = "",
    val voided: Boolean = false,
)

data class PendingBill(
    val id: Long = 0,
    val runNumber: Int = 0,
    val userId: Long = 0,
    val cashierName: String = "",
    val note: String = "",
    val itemCount: Double = 0.0,
    val total: Double = 0.0,
    val priceTier: Int = 1,
    val discount: Double = 0.0,
    val createdAt: String = "",
    val orderStartedAt: String = "",
    val items: List<PendingItem> = emptyList(),
)

data class SaleLine(
    val productId: Long = 0,
    val description: String = "",
    val unit: String = "",
    val barcode: String = "",
    val qty: Double = 0.0,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    val options: List<OptionSnapshot> = emptyList(),
) {
    fun optionSummary(symbol: String = "฿"): String = options.joinToString(", ") { it.label(symbol) }
}

data class SaleRecord(
    val id: Long = 0,
    val receiptNo: String = "",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val serviceCharge: Double = 0.0,
    val serviceChargePercent: Double = 0.0,
    val vatAmount: Double = 0.0,
    val vatPercent: Double = 0.0,
    val total: Double = 0.0,
    val paid: Double = 0.0,
    val change: Double = 0.0,
    val paymentMethod: String = "cash",
    val priceTier: Int = 1,
    val note: String = "",
    val createdAt: String = "",
    val cashierName: String = "",
    val cashierId: Long = 0,
    val lines: List<SaleLine> = emptyList(),
    val shop: Shop? = null,
)

data class SaleSummary(
    val id: Long = 0,
    val receiptNo: String = "",
    val createdAt: String = "",
    val total: Double = 0.0,
    val paymentMethod: String = "cash",
    val cashierName: String = "",
    val itemCount: Double = 0.0,
    val note: String = "",
    val hasAddOns: Boolean = false,
)

data class DayStats(
    val bills: Int = 0,
    val revenue: Double = 0.0,
    val pendingCount: Int = 0,
)

data class ReportPayment(val method: String = "", val bills: Int = 0, val total: Double = 0.0)
data class ReportProduct(
    val description: String = "",
    val quantity: Double = 0.0,
    val revenue: Double = 0.0,
    val optionQuantity: Double = 0.0,
)
data class ReportCategory(
    val name: String = "",
    val quantity: Double = 0.0,
    val revenue: Double = 0.0,
)
data class ReportDay(val day: String = "", val bills: Int = 0, val total: Double = 0.0)
data class ReportLowStock(
    val description: String = "",
    val unit: String = "",
    val quantity: Double = 0.0,
    val lowStockLevel: Double = 0.0,
)

data class ShopReport(
    val from: String = "",
    val to: String = "",
    val bills: Int = 0,
    val items: Double = 0.0,
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val serviceCharge: Double = 0.0,
    val vatAmount: Double = 0.0,
    val total: Double = 0.0,
    val averageBill: Double = 0.0,
    val itemsWithAddOns: Double = 0.0,
    val revenueWithAddOns: Double = 0.0,
    val payments: List<ReportPayment> = emptyList(),
    val topProducts: List<ReportProduct> = emptyList(),
    val favoriteProducts: List<ReportProduct> = emptyList(),
    val categories: List<ReportCategory> = emptyList(),
    val days: List<ReportDay> = emptyList(),
    val lowStock: List<ReportLowStock> = emptyList(),
)

data class ProductDeleteResult(
    val productsDeleted: Int = 0,
    val imagesDeleted: Int = 0,
    val imagesKeptShared: Int = 0,
)

data class CategoryDeleteResult(
    val productsDeleted: Int = 0,
    val imagesDeleted: Int = 0,
    val imagesKeptShared: Int = 0,
)

data class ImportOutcome(
    val ok: Boolean,
    val updated: Boolean,
    val filename: String,
    val message: String,
)

data class ParsedImage(
    val ok: Boolean = false,
    val error: String = "",
    val filename: String = "",
    val barcode: String = "",
    val description: String = "",
    val qty: Double = 0.0,
    val unit: String = "",
    val price1: Double = 0.0,
    val price2: Double = 0.0,
    val price3: Double = 0.0,
)

data class PendingLineSummary(
    val name: String = "",
    val qty: Double = 0.0,
    val options: List<OptionSnapshot> = emptyList(),
)
