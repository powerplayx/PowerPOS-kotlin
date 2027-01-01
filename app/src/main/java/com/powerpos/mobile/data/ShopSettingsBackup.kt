package com.powerpos.mobile.data

import com.powerpos.mobile.domain.KitchenPrinter
import com.powerpos.mobile.domain.Shop
import org.json.JSONArray
import org.json.JSONObject

/** Builds the user-readable `shopsetting.json` kept in Download/PowerPOS. */
object ShopSettingsBackup {
    const val SCHEMA_VERSION = 1

    fun json(shop: Shop): String {
        val kitchenPrinter = JSONObject().apply {
            put("enabled", shop.kitchenPrinterEnabled)
            put("hosts", JSONArray(KitchenPrinter.parseHosts(shop.kitchenPrinterHosts)))
            put("port", shop.kitchenPrinterPort)
            put("label", shop.kitchenPrinterLabel)
            put("code_page", shop.kitchenPrinterCodePage)
        }
        val settings = JSONObject().apply {
            put("code", shop.code)
            put("name", shop.name)
            put("address", shop.address)
            put("phone", shop.phone)
            put("email", shop.email)
            put("receipt_header", shop.receiptHeader)
            put("receipt_footer", shop.receiptFooter)
            put("currency_symbol", shop.currencySymbol)
            put("allow_negative_stock", shop.allowNegativeStock)
            put("separate_order", shop.separateOrder)
            put("vat_percent", shop.vatPercent)
            put("service_charge_percent", shop.serviceChargePercent)
            put("daily_bill_quota", shop.dailyBillQuota)
            put("promptpay_id", shop.promptPayId)
            put("promptpay_name", shop.promptPayName)
            put("logo_file", if (shop.imagePath.isNotBlank()) ImageBackup.LOGO_NAME else "")
            put("self_order_url", shop.selfOrderUrl)
            put("self_order_enabled", shop.selfOrderEnabled)
            put("kitchen_printer", kitchenPrinter)
        }
        return JSONObject().apply {
            put("schema_version", SCHEMA_VERSION)
            put("shop", settings)
        }.toString(2) + "\n"
    }
}
