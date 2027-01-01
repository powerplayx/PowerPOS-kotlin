package com.powerpos.mobile.domain

import java.util.Locale

/**
 * Builds the shared backup folder for a product's current category. Category
 * names become one safe, visible folder segment under Download/PowerPOS; the
 * shop logo and settings file stay at the root and reserve their names.
 */
object BackupFolderName {
    const val UNCATEGORISED = "Uncategorised"

    private val RESERVED_ROOT_NAMES = setOf("shoplogo.png", "shopsetting.json")
    private val INVALID_FOLDER_CHARS = setOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')
    private val WHITESPACE = Regex("\\s+")

    fun forCategory(categoryName: String): String {
        val builder = StringBuilder(categoryName.length)
        for (character in categoryName) {
            builder.append(
                when {
                    character in INVALID_FOLDER_CHARS ||
                        character.code < 0x20 ||
                        character.code == 0x7F -> ' '
                    else -> character
                },
            )
        }
        val clean = WHITESPACE.replace(builder, " ").trim { it == '.' || it.isWhitespace() }
        val base = clean.ifBlank { UNCATEGORISED }
        return if (base.lowercase(Locale.ROOT) in RESERVED_ROOT_NAMES) "$base-category" else base
    }
}
