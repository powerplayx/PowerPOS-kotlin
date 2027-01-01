package com.powerpos.mobile.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val key: String) {
    EN("en"),
    TH("th");

    companion object {
        fun fromKey(key: String?): AppLanguage = entries.firstOrNull { it.key == key } ?: EN
    }
}

/** Translates UI text for the active interface language. */
class AppStrings(val language: AppLanguage) {
    fun t(text: String): String = when (language) {
        AppLanguage.EN -> text
        AppLanguage.TH -> ThaiTranslations.translate(text)
    }
}

val LocalAppStrings = staticCompositionLocalOf { AppStrings(AppLanguage.EN) }
