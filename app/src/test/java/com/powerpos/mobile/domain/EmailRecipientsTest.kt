package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailRecipientsTest {
    @Test
    fun parsesCommaAndSemicolonSeparatedRecipients() {
        val parsed = EmailRecipients.parse(" customer@example.com ;second@example.com, third@example.co.th ; ")
        assertEquals(
            listOf("customer@example.com", "second@example.com", "third@example.co.th"),
            parsed.addresses,
        )
        assertTrue(parsed.invalid.isEmpty())
    }

    @Test
    fun trimsWhitespaceRemovesDuplicatesAndAcceptsNewLines() {
        val parsed = EmailRecipients.parse("A@Example.com; a@example.com,\n b@example.com , A@example.com")
        assertEquals(listOf("A@Example.com", "b@example.com"), parsed.addresses)
        assertTrue(parsed.invalid.isEmpty())
    }

    @Test
    fun reportsInvalidAddressesWhileKeepingValidOnes() {
        val parsed = EmailRecipients.parse(
            "good@example.com, not-an-email; bad@localhost, also bad@example.com",
        )
        assertEquals(listOf("good@example.com"), parsed.addresses)
        assertEquals(
            listOf("not-an-email", "bad@localhost", "also bad@example.com"),
            parsed.invalid,
        )
    }

    @Test
    fun emptyAndSeparatorOnlyInputHasNoRecipients() {
        val parsed = EmailRecipients.parse("  , ; \n ;  ")
        assertTrue(parsed.addresses.isEmpty())
        assertTrue(parsed.invalid.isEmpty())
    }

    @Test
    fun acceptsCommonAddressShapes() {
        assertTrue(EmailRecipients.isValid("a@b.co"))
        assertTrue(EmailRecipients.isValid("first.last+tag@sub.example.co.th"))
        assertTrue(EmailRecipients.isValid("user_name-1@example.io"))
        assertTrue(EmailRecipients.isValid("A@EXAMPLE.COM"))
        assertTrue(EmailRecipients.isValid("  user@example.com  "))
    }

    @Test
    fun rejectsMalformedAddresses() {
        assertFalse(EmailRecipients.isValid("a@b"))
        assertFalse(EmailRecipients.isValid("a@b.c"))
        assertFalse(EmailRecipients.isValid("@example.com"))
        assertFalse(EmailRecipients.isValid("a@"))
        assertFalse(EmailRecipients.isValid("a..b@example.com"))
        assertFalse(EmailRecipients.isValid(".a@example.com"))
        assertFalse(EmailRecipients.isValid("a.@example.com"))
        assertFalse(EmailRecipients.isValid("a@example..com"))
        assertFalse(EmailRecipients.isValid("a@-example.com"))
        assertFalse(EmailRecipients.isValid("a@example-.com"))
        assertFalse(EmailRecipients.isValid("a b@example.com"))
        assertFalse(EmailRecipients.isValid("a@example.com, b@example.com"))
    }

    @Test
    fun rejectsOverlongLocalPartAndAddress() {
        assertTrue(EmailRecipients.isValid("a".repeat(64) + "@example.com"))
        assertFalse(EmailRecipients.isValid("a".repeat(65) + "@example.com"))
        val longDomain = ("b".repeat(60) + ".").repeat(4) + "com"
        assertFalse(EmailRecipients.isValid("a".repeat(64) + "@" + longDomain))
    }
}
