package com.powerpos.mobile.domain

enum class ReceiptPaper(val key: String, val label: String) {
    EIGHTY_MM("80mm", "80 mm thermal"),
    A4("a4", "A4 sheet");

    companion object {
        fun fromKey(key: String?): ReceiptPaper = entries.firstOrNull { it.key == key } ?: EIGHTY_MM
    }
}
