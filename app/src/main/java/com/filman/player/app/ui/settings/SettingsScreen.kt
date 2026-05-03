package com.filman.player.app.ui.settings

import android.content.Context
import android.content.pm.PackageInfo
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import com.filman.player.core.data.preferences.PlaybackSettingsStore
import com.filman.player.core.i18n.t

private data class LanguageOption(
    val tag: String,
    val label: String
)

@Composable
fun SettingsScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val appVersion = remember(context) { context.packageInfoVersionLabel() }
    val playbackSettingsStore = remember(context) { PlaybackSettingsStore(context.applicationContext) }
    val selectedLanguageTag = effectiveLanguageTag(context)
    val languageOptions = remember {
        listOf(
            LanguageOption("pl", ""),
            LanguageOption("en", "")
        )
    }
    var isLanguageDialogVisible by remember { mutableStateOf(false) }
    val autoPlayNextEpisodeEnabled by playbackSettingsStore
        .observeAutoPlayNextEpisodeEnabled()
        .collectAsState(initial = playbackSettingsStore.isAutoPlayNextEpisodeEnabled())

    val localizedLanguageOptions = languageOptions.map { option ->
        option.copy(label = languageLabel(option.tag))
    }
    val selectedLanguageLabel = localizedLanguageOptions
        .firstOrNull { it.tag == selectedLanguageTag }
        ?.label
        ?: languageLabel("pl")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = t("common.back"),
                        tint = Color.White
                    )
                }
                Text(
                    text = t("settings.title"),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight(950),
                        fontSize = 20.sp,
                        letterSpacing = (-1.2).sp
                    ),
                    color = Color.White
                )
            }
        }

        item {
            SettingsGroup(title = t("settings.language.title")) {
                SettingsRow(
                    title = t("settings.language.title"),
                    value = selectedLanguageLabel,
                    showChevron = true,
                    onClick = { isLanguageDialogVisible = true }
                )
            }
        }

        item {
            SettingsGroup(title = t("settings.player.title")) {
                SettingsRow(
                    title = t("settings.player.autoplay_next_episode"),
                    value = if (autoPlayNextEpisodeEnabled) {
                        t("settings.value.enabled")
                    } else {
                        t("settings.value.disabled")
                    },
                    showChevron = false,
                    onClick = {
                        playbackSettingsStore.setAutoPlayNextEpisodeEnabled(!autoPlayNextEpisodeEnabled)
                    }
                )
            }
        }

        item {
            SettingsGroup(title = t("settings.app.title")) {
                SettingsInfoBlock(
                    title = t("settings.app.version"),
                    value = appVersion
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                SettingsInfoBlock(
                    title = t("settings.app.system_version"),
                    value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                )
            }
        }
    }

    if (isLanguageDialogVisible) {
        AlertDialog(
            onDismissRequest = { isLanguageDialogVisible = false },
            title = {
                Text(
                    text = t("settings.language.title"),
                    color = Color.White
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    localizedLanguageOptions.forEach { option ->
                        LanguageDialogRow(
                            title = option.label,
                            selected = option.tag == selectedLanguageTag,
                            onClick = {
                                setAppLanguage(option.tag)
                                isLanguageDialogVisible = false
                            }
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { isLanguageDialogVisible = false }) {
                    Text(
                        text = t("common.back"),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            containerColor = Color(0xFF161616),
            titleContentColor = Color.White,
            textContentColor = Color.White
        )
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.Gray,
            modifier = Modifier.padding(start = 8.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White.copy(alpha = 0.05f),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    value: String,
    showChevron: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.Gray
            )
        }
    }
}

@Composable
private fun SettingsInfoBlock(
    title: String,
    value: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Gray,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LanguageDialogRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White
        )
    }
}

@Composable
private fun effectiveLanguageTag(context: Context): String {
    val appLanguageTag = AppCompatDelegate.getApplicationLocales()
        .toLanguageTags()
        .substringBefore(',')
        .ifBlank { null }

    return normalizeSupportedLanguageTag(
        appLanguageTag ?: context.resources.configuration.currentLocaleTag()
    )
}

@Composable
private fun languageLabel(languageTag: String): String {
    return when (languageTag) {
        "pl" -> t("settings.language.option.polish")
        "en" -> t("settings.language.option.english")
        else -> t("settings.language.option.polish")
    }
}

private fun setAppLanguage(languageTag: String) {
    val locales = LocaleListCompat.forLanguageTags(languageTag)
    AppCompatDelegate.setApplicationLocales(locales)
}

private fun normalizeSupportedLanguageTag(languageTag: String?): String {
    return when (languageTag?.substringBefore('-')?.lowercase()) {
        "en" -> "en"
        else -> "pl"
    }
}

private fun Configuration.currentLocaleTag(): String? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        locales.get(0)?.toLanguageTag()
    } else {
        @Suppress("DEPRECATION")
        locale?.toLanguageTag()
    }
}

private fun Context.packageInfoVersionLabel(): String {
    val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(
            packageName,
            android.content.pm.PackageManager.PackageInfoFlags.of(0)
        )
    } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0)
    }
    return packageInfo.toVersionLabel()
}

private fun PackageInfo.toVersionLabel(): String {
    val resolvedVersionName = versionName?.takeIf { it.isNotBlank() } ?: "-"
    val resolvedVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        longVersionCode
    } else {
        @Suppress("DEPRECATION")
        versionCode.toLong()
    }
    return "$resolvedVersionName ($resolvedVersionCode)"
}
