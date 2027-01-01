package com.powerpos.mobile.domain

import java.net.URI
import java.util.Locale

enum class SelfOrderLinkError {
    TOO_LONG,
    INVALID,
    LOCAL_ONLY,
}

/**
 * Validates the customer self-order link printed as a QR code on the brochure
 * cover and the pre-sale bill. A blank value is allowed and simply omits the QR.
 */
object SelfOrderLink {
    const val MAX_LENGTH = 512
    private val loopbackHosts = setOf("localhost", "127.0.0.1", "::1")

    fun validate(raw: String): SelfOrderLinkError? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        if (clean.length > MAX_LENGTH) return SelfOrderLinkError.TOO_LONG
        if (clean.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) return SelfOrderLinkError.INVALID
        val uri = runCatching { URI(clean) }.getOrNull() ?: return SelfOrderLinkError.INVALID
        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme != "http" && scheme != "https") return SelfOrderLinkError.INVALID
        val host = uri.host?.lowercase(Locale.US)?.removeSurrounding("[", "]")
        if (host.isNullOrBlank()) return SelfOrderLinkError.INVALID
        if (uri.rawUserInfo != null) return SelfOrderLinkError.INVALID
        if (host in loopbackHosts) return SelfOrderLinkError.LOCAL_ONLY
        return null
    }

    fun normalize(raw: String): String {
        return when (validate(raw)) {
            null -> raw.trim()
            SelfOrderLinkError.TOO_LONG -> throw IllegalArgumentException(
                "The self-order URL must be 512 characters or fewer.",
            )
            SelfOrderLinkError.INVALID -> throw IllegalArgumentException(
                "Enter a full http:// or https:// self-order link.",
            )
            SelfOrderLinkError.LOCAL_ONLY -> throw IllegalArgumentException(
                "Use a LAN or public address; localhost links only work on this device.",
            )
        }
    }

    fun qrContent(raw: String): String? = raw.trim().takeIf { it.isNotEmpty() && validate(it) == null }

    /**
     * The QR is printed only when self order is enabled in Shop settings and the
     * stored link is a valid, non-loopback http/https address.
     */
    fun qrContent(shop: Shop): String? =
        if (shop.selfOrderEnabled) qrContent(shop.selfOrderUrl) else null
}
