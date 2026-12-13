package com.mtermux.app

import java.util.Locale

/**
 * Thin Kotlin facade for the Rust localization engine (`i18n.rs` + `app_logic.rs`).
 */
object MTermuxI18n {
    val SUPPORTED_LANGUAGES: List<String> =
        listOf("auto", "ru", "uk", "en", "de", "es", "fr", "pl", "pt", "tr", "zh")

    fun resolveLangCode(appLangPref: Int): String =
        TermuxActivity.nativeResolveLangCode(appLangPref, Locale.getDefault().language)

    fun languagePickerLabels(activeLangCode: String): List<String> =
        TermuxActivity.nativeLanguagePickerLabels(activeLangCode).split("\n")

    fun translate(langCode: String, ru: String, en: String, uk: String? = null): String = when (langCode) {
        "ru" -> ru
        "en" -> en
        "uk" -> uk ?: TermuxActivity.nativeTranslateUi("uk", ru, en)
        else -> TermuxActivity.nativeTranslateUi(langCode, ru, en)
    }
}
