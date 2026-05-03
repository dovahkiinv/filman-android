package com.filman.player.core.i18n

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromStream
import java.io.IOException
import java.util.Locale

@Immutable
class FilmanStrings internal constructor(
    private val locale: Locale,
    private val translations: Map<String, String>,
    private val polishFallback: Map<String, String>,
    private val englishFallback: Map<String, String>
) {
    fun get(key: String, vararg args: Any): String {
        val template = resolveTemplate(key)
        return if (args.isEmpty()) {
            template
        } else {
            runCatching {
                String.format(locale, template, *args)
            }.getOrElse {
                template
            }
        }
    }

    private fun resolveTemplate(key: String): String {
        return translations[key]
            ?: polishFallback[key]
            ?: englishFallback[key]
            ?: key
    }

    companion object {
        internal val Empty = FilmanStrings(
            locale = Locale.forLanguageTag(POLISH_LANGUAGE),
            translations = emptyMap(),
            polishFallback = emptyMap(),
            englishFallback = emptyMap()
        )

        private const val POLISH_LANGUAGE = "pl"
        private const val ENGLISH_LANGUAGE = "en"
    }
}

private val json = Json {
    ignoreUnknownKeys = true
}

private val LocalFilmanStrings = staticCompositionLocalOf { FilmanStrings.Empty }

@Composable
fun ProvideFilmanStrings(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) { configuration.currentLocale() }
    val strings = remember(locale, context) {
        loadFilmanStrings(
            context = context,
            locale = locale
        )
    }

    CompositionLocalProvider(
        LocalFilmanStrings provides strings,
        content = content
    )
}

@Composable
fun t(key: String, vararg args: Any): String {
    return LocalFilmanStrings.current.get(key, *args)
}

@Composable
fun resolveUiText(value: UiText?): String? {
    return value?.resolve(LocalFilmanStrings.current)
}

private fun loadFilmanStrings(
    context: Context,
    locale: Locale
): FilmanStrings {
    val polishFallback = loadTranslationsForTag(context, "pl")
    val englishFallback = loadTranslationsForTag(context, "en")
    val translations = buildLocaleCandidates(locale)
        .fold(emptyMap<String, String>()) { acc, languageTag ->
            acc + loadTranslationsForTag(context, languageTag)
        }

    return FilmanStrings(
        locale = locale,
        translations = translations,
        polishFallback = polishFallback,
        englishFallback = englishFallback
    )
}

private fun buildLocaleCandidates(locale: Locale): List<String> {
    val tags = linkedSetOf<String>()
    val fullTag = locale.toLanguageTag()
    if (fullTag.isNotBlank()) {
        tags += fullTag
    }
    if (locale.language.isNotBlank()) {
        tags += locale.language
    }
    return tags.toList()
}

@OptIn(ExperimentalSerializationApi::class)
private fun loadTranslationsForTag(
    context: Context,
    languageTag: String
): Map<String, String> {
    return try {
        context.assets.open("i18n/$languageTag.arb").use { input ->
            val rawCatalog = json.decodeFromStream<JsonObject>(input)
            rawCatalog.toTranslationMap()
        }
    } catch (_: IOException) {
        emptyMap()
    }
}

private fun JsonObject.toTranslationMap(): Map<String, String> {
    return entries
        .asSequence()
        .filterNot { (key, _) -> key.startsWith("@") }
        .mapNotNull { (key, value) ->
            val translation = value.stringValueOrNull() ?: return@mapNotNull null
            key to translation
        }
        .toMap()
}

private fun JsonElement.stringValueOrNull(): String? {
    val primitive = this as? JsonPrimitive ?: return null
    return primitive.content
}

private fun Configuration.currentLocale(): Locale {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        locales.get(0) ?: Locale.forLanguageTag("pl")
    } else {
        @Suppress("DEPRECATION")
        locale ?: Locale.forLanguageTag("pl")
    }
}
