package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UtilitiesTest {
    @Test fun roundsMoneyHalfUp() {
        assertEquals(0.13, Money.round2(0.125), 0.00001)
        assertEquals(1.24, Money.round2(1.235), 0.00001)
        assertEquals(2.346, Money.round3(2.3455), 0.00001)
    }

    @Test fun formatsMoneyAndQuantities() {
        assertEquals("฿1,234.50", Money.money(1234.5, "฿"))
        assertEquals("$1,234.50", Money.money(1234.5, "$"))
        assertEquals("฿1,234.50", Money.money(1234.5, null))
        assertEquals("1,000", Money.quantity(1000.0))
        assertEquals("1.25", Money.quantity(1.25))
        assertEquals("1.235", Money.quantity(1.23456))
        assertEquals("2 glasses", Money.quantityWithUnit(2.0, "glasses"))
    }

    @Test fun parsesMoneyFieldsAndRejectsNegatives() {
        assertEquals(1234.5, Money.parseMoney(" ฿1,234.50 ")!!, 0.0001)
        assertEquals(0.0, Money.parseMoney("")!!, 0.0001)
        assertNull(Money.parseMoney("-1"))
        assertNull(Money.parseMoney("abc"))
    }

    @Test fun photoImportParserSupportsSixAndSevenFields() {
        val withUnit = ImageParser.parse("885100100009_Thai Iced Tea_42_glass_45.00_50.00_55.00.jpg")
        assertTrue(withUnit.ok)
        assertEquals("885100100009", withUnit.barcode)
        assertEquals("Thai Iced Tea", withUnit.description)
        assertEquals("glass", withUnit.unit)
        assertEquals(42.0, withUnit.qty, 0.001)
        assertEquals(55.0, withUnit.price3, 0.001)
        val withoutUnit = ImageParser.parse("0029_29 Basil Chicken_12_139_0_0.jpg")
        assertTrue(withoutUnit.ok)
        assertEquals("", withoutUnit.unit)
        assertEquals(139.0, withoutUnit.price1, 0.001)
        assertFalse(ImageParser.parse("photo.png").ok)
        assertFalse(ImageParser.parse("only_two_fields.jpg").ok)
        assertFalse(ImageParser.parse(".hidden_1_A_2_0_0.jpg").ok)
        assertEquals("Thai Iced Tea.jpg", ImageParser.canonicalFilename("Thai Iced Tea"))
        assertEquals("thai-iced-tea", ImageParser.slugify("Thai Iced Tea"))
    }

    @Test fun promptPayPayloadHasValidCrcAndAccountRules() {
        assertEquals("29B1", PromptPay.crc16("123456789"))
        val payload = PromptPay.buildPayload("0812345678", 109.0)
        assertNotNull(payload)
        assertTrue(payload!!.startsWith("000201"))
        assertTrue(payload.contains("A000000677010111"))
        assertTrue(payload.contains("5406109.00"))
        assertTrue(payload.contains("5802TH"))
        assertTrue(payload.endsWith("6304" + PromptPay.crc16(payload.dropLast(4))))
        assertEquals("0066812345678", PromptPay.parse("081-234-5678")!!.value)
        assertEquals("0066812345678", PromptPay.parse("+66 81 234 5678")!!.value)
        assertNull(PromptPay.buildPayload("", 100.0))
        assertNull(PromptPay.buildPayload("0812345678", 0.0))
        assertNull(PromptPay.buildPayload("123", 100.0))
    }

    @Test fun rolePermissionsMatchOriginalApp() {
        val admin = User(role = "administrator", fullName = "Alex Morgan")
        val manager = User(role = "manager", fullName = "Morgan Lee")
        val cashier = User(role = "cashier", fullName = "Nina Cash")
        assertTrue(admin.isAdmin && admin.canManage && admin.canDiscount)
        assertTrue(manager.canManage)
        assertFalse(manager.isAdmin)
        assertFalse(cashier.canManage)
        assertEquals("AM", admin.initials)
        assertEquals("NC", cashier.initials)
    }
}
