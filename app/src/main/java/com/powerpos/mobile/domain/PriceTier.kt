package com.powerpos.mobile.domain

/** Customer price tiers keep their numeric database values; only the labels change. */
object PriceTier {
    const val WALK_IN = 1
    const val MEMBER = 2
    const val VIP = 3

    fun label(tier: Int): String = when (tier) {
        MEMBER -> "Member"
        VIP -> "VIP"
        else -> "Walk-in"
    }
}
