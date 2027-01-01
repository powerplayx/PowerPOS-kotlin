package com.powerpos.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PriceTierTest {
    @Test
    fun numericTiersMapToCustomerLabels() {
        assertEquals(1, PriceTier.WALK_IN)
        assertEquals(2, PriceTier.MEMBER)
        assertEquals(3, PriceTier.VIP)
        assertEquals("Walk-in", PriceTier.label(PriceTier.WALK_IN))
        assertEquals("Member", PriceTier.label(PriceTier.MEMBER))
        assertEquals("VIP", PriceTier.label(PriceTier.VIP))
    }

    @Test
    fun unknownTiersFallBackToWalkIn() {
        assertEquals("Walk-in", PriceTier.label(0))
        assertEquals("Walk-in", PriceTier.label(4))
    }
}
