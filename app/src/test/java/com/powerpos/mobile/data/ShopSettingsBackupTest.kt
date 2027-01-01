package com.powerpos.mobile.data

import com.powerpos.mobile.PowerPosApp
import com.powerpos.mobile.domain.Shop
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PowerPosApp::class)
class ShopSettingsBackupTest {
    @Test
    fun jsonContainsAllCurrentShopSettingsInReadableForm() {
        val shop = Shop(
            code = "SHOP-1",
            name = "ร้าน \"ทดสอบ\" \\ Co",
            address = "128 Sukhumvit Road, Bangkok",
            phone = "+66 81 234 5678",
            email = "shop@example.com",
            receiptHeader = "Receipt header",
            receiptFooter = "Thank you",
            currencySymbol = "฿",
            allowNegativeStock = true,
            separateOrder = true,
            vatPercent = 7.0,
            serviceChargePercent = 10.5,
            dailyBillQuota = 250,
            promptPayId = "0812345678",
            promptPayName = "บัญชีทดสอบ",
            selfOrderUrl = "https://shop.example/PowerPOS/self-order.php?t=test-token",
            selfOrderEnabled = true,
            imagePath = "/data/user/0/app/files/shop/logo.png",
            kitchenPrinterEnabled = true,
            kitchenPrinterHosts = "10.0.0.5; 10.0.0.6, 10.0.0.5",
            kitchenPrinterPort = 9101,
            kitchenPrinterLabel = "ครัว",
            kitchenPrinterCodePage = 21,
        )

        val text = ShopSettingsBackup.json(shop)
        assertTrue(text.endsWith("\n"))
        assertTrue(text.startsWith("{\n"))

        val root = JSONObject(text)
        assertEquals(1, root.getInt("schema_version"))
        val json = root.getJSONObject("shop")
        assertEquals("SHOP-1", json.getString("code"))
        assertEquals("ร้าน \"ทดสอบ\" \\ Co", json.getString("name"))
        assertEquals("128 Sukhumvit Road, Bangkok", json.getString("address"))
        assertEquals("+66 81 234 5678", json.getString("phone"))
        assertEquals("shop@example.com", json.getString("email"))
        assertEquals("Receipt header", json.getString("receipt_header"))
        assertEquals("Thank you", json.getString("receipt_footer"))
        assertEquals("฿", json.getString("currency_symbol"))
        assertTrue(json.getBoolean("allow_negative_stock"))
        assertTrue(json.getBoolean("separate_order"))
        assertEquals(7.0, json.getDouble("vat_percent"), 0.0)
        assertEquals(10.5, json.getDouble("service_charge_percent"), 0.0)
        assertEquals(250, json.getInt("daily_bill_quota"))
        assertEquals("0812345678", json.getString("promptpay_id"))
        assertEquals("บัญชีทดสอบ", json.getString("promptpay_name"))
        assertEquals("https://shop.example/PowerPOS/self-order.php?t=test-token", json.getString("self_order_url"))
        assertTrue(json.getBoolean("self_order_enabled"))
        assertEquals("shoplogo.png", json.getString("logo_file"))

        val kitchen = json.getJSONObject("kitchen_printer")
        assertTrue(kitchen.getBoolean("enabled"))
        assertEquals(JSONArray(listOf("10.0.0.5", "10.0.0.6", "10.0.0.5")).toString(), kitchen.getJSONArray("hosts").toString())
        assertEquals(9101, kitchen.getInt("port"))
        assertEquals("ครัว", kitchen.getString("label"))
        assertEquals(21, kitchen.getInt("code_page"))

        assertFalse(json.has("image_path"))
        assertFalse(text.contains("/data/user/0/app/files/shop"))
    }

    @Test
    fun logoFileIsBlankWhenNoLogoIsConfigured() {
        val json = JSONObject(ShopSettingsBackup.json(Shop(name = "No Logo", imagePath = "")))
            .getJSONObject("shop")
        assertEquals("", json.getString("logo_file"))
        assertFalse(json.getBoolean("self_order_enabled"))
        assertFalse(json.getJSONObject("kitchen_printer").getBoolean("enabled"))
        assertEquals(0, json.getJSONObject("kitchen_printer").getJSONArray("hosts").length())
        assertEquals(9100, json.getJSONObject("kitchen_printer").getInt("port"))
    }
}
