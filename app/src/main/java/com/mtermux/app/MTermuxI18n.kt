package com.mtermux.app

import java.util.Locale

/**
 * MTermux Multi-Language Localization Engine (RU / UK / EN + Global Languages).
 * Static dictionaries and dynamic template interpolation live in pure Rust (`i18n.rs`)
 * using O(log N) binary search over compile-time sorted tables with zero JVM HashMap overhead.
 */
object MTermuxI18n {

    data class LangOption(
        val index: Int,
        val code: String,
        val titleRu: String,
        val titleUk: String,
        val titleEn: String
    )

    val SUPPORTED_LANGUAGES: List<LangOption> = listOf(
        LangOption(0, "auto", "Системный (Авто)", "Системна (Авто)", "System default"),
        LangOption(1, "ru", "Русский", "Русский", "Русский"),
        LangOption(2, "uk", "Українська", "Українська", "Українська"),
        LangOption(3, "en", "English", "English", "English"),
        LangOption(4, "de", "Deutsch", "Deutsch", "Deutsch"),
        LangOption(5, "es", "Español", "Español", "Español"),
        LangOption(6, "fr", "Français", "Français", "Français"),
        LangOption(7, "pl", "Polski", "Polski", "Polski"),
        LangOption(8, "pt", "Português", "Português", "Português"),
        LangOption(9, "tr", "Türkçe", "Türkçe", "Türkçe"),
        LangOption(10, "zh", "中文 (简体)", "中文 (简体)", "中文 (简体)")
    )

    fun resolveLangCode(appLangPref: Int): String {
        return when (appLangPref) {
            1 -> "ru"
            2 -> "uk"
            3 -> "en"
            4 -> "de"
            5 -> "es"
            6 -> "fr"
            7 -> "pl"
            8 -> "pt"
            9 -> "tr"
            10 -> "zh"
            else -> {
                val sys = Locale.getDefault().language.lowercase(Locale.ROOT)
                when {
                    sys.startsWith("uk") -> "uk"
                    sys.startsWith("ru") || sys.startsWith("be") || sys.startsWith("kk") -> "ru"
                    sys.startsWith("de") -> "de"
                    sys.startsWith("es") -> "es"
                    sys.startsWith("fr") -> "fr"
                    sys.startsWith("pl") -> "pl"
                    sys.startsWith("pt") -> "pt"
                    sys.startsWith("tr") -> "tr"
                    sys.startsWith("zh") -> "zh"
                    else -> "en"
                }
            }
        }
    }

    fun languagePickerLabels(activeLangCode: String): List<String> {
        return SUPPORTED_LANGUAGES.map { opt ->
            if (opt.index == 0) {
                when (activeLangCode) {
                    "ru" -> opt.titleRu
                    "uk" -> opt.titleUk
                    "de" -> "Systemstandard (Auto)"
                    "es" -> "Predeterminado del sistema"
                    "fr" -> "Par défaut du système"
                    "pl" -> "Domyślny systemowy"
                    "pt" -> "Padrão do sistema"
                    "tr" -> "Sistem varsayılanı"
                    "zh" -> "跟随系统 (自动)"
                    else -> opt.titleEn
                }
            } else {
                opt.titleEn
            }
        }
    }

    fun translate(langCode: String, ru: String, en: String, uk: String? = null): String {
        return when (langCode) {
            "ru" -> ru
            "en" -> en
            "uk" -> uk ?: TermuxActivity.nativeTranslateUi("uk", ru, en)
            else -> TermuxActivity.nativeTranslateUi(langCode, ru, en)
        }
    }
}
