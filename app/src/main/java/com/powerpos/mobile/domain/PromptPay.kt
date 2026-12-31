package com.powerpos.mobile.domain

import java.util.Locale

data class PromptPayAccount(
    val type: String,
    val subTag: String,
    val value: String,
    val display: String,
)

/** EMVCo PromptPay payload builder (Thailand). */
object PromptPay {
    fun parse(raw: String?): PromptPayAccount? {
        val value = raw.orEmpty().filter { it.isDigit() }
        if (value.isEmpty()) return null
        if (value.length == 13 && value.startsWith("0066")) {
            return PromptPayAccount("phone", "01", value, "0" + value.substring(4))
        }
        if (value.length == 10 && value[0] == '0') {
            return PromptPayAccount("phone", "01", "0066" + value.substring(1), value)
        }
        if (value.length == 11 && value.startsWith("66")) {
            return PromptPayAccount("phone", "01", "00" + value, "0" + value.substring(2))
        }
        if (value.length == 13) return PromptPayAccount("national_id", "02", value, value)
        if (value.length == 15) return PromptPayAccount("e_wallet", "03", value, value)
        return null
    }

    fun buildPayload(rawAccount: String?, amount: Double): String? {
        val account = parse(rawAccount) ?: return null
        val cleanAmount = Money.round2(amount)
        if (cleanAmount <= 0 || cleanAmount > 9_999_999.99) return null
        val merchant = tlv("00", "A000000677010111") + tlv(account.subTag, account.value)
        val payload = tlv("00", "01") +
            tlv("01", "11") +
            tlv("29", merchant) +
            tlv("53", "764") +
            tlv("54", String.format(Locale.US, "%.2f", cleanAmount)) +
            tlv("58", "TH")
        return payload + "6304" + crc16(payload + "6304")
    }

    private fun tlv(tag: String, value: String): String =
        tag + String.format(Locale.US, "%02d", value.length) + value

    fun crc16(value: String): String {
        var crc = 0xFFFF
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            crc = crc xor ((byte.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1
                crc = crc and 0xFFFF
            }
        }
        return String.format(Locale.US, "%04X", crc)
    }
}
