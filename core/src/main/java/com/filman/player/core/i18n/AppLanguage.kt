package com.filman.player.core.i18n

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

const val DEFAULT_APP_LANGUAGE_TAG = "pl"

fun ensureDefaultAppLanguage() {
    val currentLanguageTag = AppCompatDelegate.getApplicationLocales()
        .toLanguageTags()
        .substringBefore(',')
        .ifBlank { null }
    val normalizedLanguageTag = normalizeSupportedLanguageTag(currentLanguageTag)

    if (currentLanguageTag != normalizedLanguageTag) {
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(normalizedLanguageTag)
        )
    }
}

fun normalizeSupportedLanguageTag(languageTag: String?): String {
    return when (languageTag?.substringBefore('-')?.lowercase()) {
        "en" -> "en"
        else -> DEFAULT_APP_LANGUAGE_TAG
    }
}
