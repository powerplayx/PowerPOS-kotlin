package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SelfOrderLinkTest {
    @Test
    fun shopQrContentRequiresTheSwitchAndAValidLink() {
        val link = "https://shop.example/PowerPOS/self-order.php?t=abc123"
        assertNull(SelfOrderLink.qrContent(Shop(selfOrderUrl = link)))
        assertNull(SelfOrderLink.qrContent(Shop(selfOrderEnabled = false, selfOrderUrl = link)))
        assertEquals(
            link,
            SelfOrderLink.qrContent(Shop(selfOrderEnabled = true, selfOrderUrl = "  $link  ")),
        )
        assertNull(SelfOrderLink.qrContent(Shop(selfOrderEnabled = true)))
        assertNull(SelfOrderLink.qrContent(Shop(selfOrderEnabled = true, selfOrderUrl = "   ")))
        assertNull(SelfOrderLink.qrContent(Shop(selfOrderEnabled = true, selfOrderUrl = "shop.example/order")))
        assertNull(SelfOrderLink.qrContent(Shop(selfOrderEnabled = true, selfOrderUrl = "ftp://shop.example/order")))
        assertNull(
            SelfOrderLink.qrContent(
                Shop(selfOrderEnabled = true, selfOrderUrl = "http://127.0.0.1:8090/PowerPOS/self-order.php?t=abc"),
            ),
        )
    }

    @Test
    fun acceptsBlankAndFullHttpOrHttpsLinksIncludingLanAddressesAndTokens() {
        assertNull(SelfOrderLink.validate(""))
        assertNull(SelfOrderLink.validate("   "))
        assertEquals("", SelfOrderLink.normalize(""))
        assertNull(SelfOrderLink.qrContent("   "))

        val https = "https://shop.example/PowerPOS/self-order.php?t=abc123&table=8"
        assertNull(SelfOrderLink.validate("  $https  "))
        assertEquals(https, SelfOrderLink.normalize("  $https  "))
        assertEquals(https, SelfOrderLink.qrContent("  $https  "))

        val lan = "http://192.0.2.10/PowerPOS/self-order.php?t=ABC"
        assertNull(SelfOrderLink.validate(lan))

        val uppercase = "HTTPS://Shop.Example/order?token=xyz"
        assertNull(SelfOrderLink.validate(uppercase))
        assertEquals(uppercase, SelfOrderLink.normalize(uppercase))
    }

    @Test
    fun rejectsIncompleteOrUnsupportedLinks() {
        assertEquals(SelfOrderLinkError.INVALID, SelfOrderLink.validate("shop.example/order"))
        assertEquals(SelfOrderLinkError.INVALID, SelfOrderLink.validate("ftp://shop.example/order"))
        assertEquals(SelfOrderLinkError.INVALID, SelfOrderLink.validate("javascript:alert(1)"))
        assertEquals(SelfOrderLinkError.INVALID, SelfOrderLink.validate("https://"))
        assertEquals(SelfOrderLinkError.INVALID, SelfOrderLink.validate("https://shop.example/a path"))
        assertEquals(SelfOrderLinkError.INVALID, SelfOrderLink.validate("https://user:pass@shop.example/order"))
        assertEquals(
            SelfOrderLinkError.TOO_LONG,
            SelfOrderLink.validate("https://shop.example/" + "x".repeat(493)),
        )
        assertNull(SelfOrderLink.qrContent("support@example.com"))
        assertThrows(IllegalArgumentException::class.java) {
            SelfOrderLink.normalize("ftp://shop.example/order")
        }
    }

    @Test
    fun rejectsLoopbackLinksThatPhonesCannotReach() {
        for (link in listOf(
            "http://localhost:8090/PowerPOS/self-order.php?t=abc",
            "http://127.0.0.1:8090/PowerPOS/self-order.php?t=abc",
            "http://[::1]:8090/PowerPOS/self-order.php?t=abc",
        )) {
            assertEquals(SelfOrderLinkError.LOCAL_ONLY, SelfOrderLink.validate(link))
            assertNull(SelfOrderLink.qrContent(link))
        }
    }
}
