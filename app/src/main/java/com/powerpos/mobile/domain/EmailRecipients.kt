package com.powerpos.mobile.domain

/** Recipient addresses parsed from the email-receipt dialog. */
data class EmailParseResult(
    val addresses: List<String>,
    val invalid: List<String>,
)

/**
 * Parses the receipt-email recipient field. More than one address can be
 * entered by separating them with `;` or `,` (new lines also work). Addresses
 * are trimmed and duplicates are removed case-insensitively.
 */
object EmailRecipients {
    private val SEPARATORS = Regex("[;,\\r\\n]+")
    private val ADDRESS = Regex(
        "^[A-Za-z0-9_%+-]+(?:\\.[A-Za-z0-9_%+-]+)*@" +
            "(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+" +
            "[A-Za-z]{2,63}$",
    )

    fun parse(raw: String): EmailParseResult {
        val addresses = mutableListOf<String>()
        val invalid = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        for (part in raw.split(SEPARATORS)) {
            val address = part.trim()
            if (address.isEmpty()) continue
            if (!isValid(address)) {
                invalid += address
                continue
            }
            if (seen.add(address.lowercase())) addresses += address
        }
        return EmailParseResult(addresses, invalid)
    }

    fun isValid(address: String): Boolean {
        val value = address.trim()
        if (value.length > 254 || !ADDRESS.matches(value)) return false
        val at = value.indexOf('@')
        return at > 0 && at == value.lastIndexOf('@') && at <= 64
    }
}
