package com.filman.player.tv.ui.settings

import android.content.Context
import android.content.pm.PackageInfo
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.filman.player.core.data.preferences.PlaybackSettingsStore
import com.filman.player.core.i18n.t
import com.filman.player.tv.ui.components.TvUiTestTags

private data class LanguageOption(
    val tag: String,
    val label: String
)

enum class TvSettingsEntryFocusTarget {
    BackButton,
    LanguageRow
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSettingsScreen(
    entryFocusTarget: TvSettingsEntryFocusTarget = TvSettingsEntryFocusTarget.BackButton,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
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
    var pendingFocusTarget by remember { mutableStateOf(entryFocusTarget) }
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

    val backButtonFocusRequester = remember { FocusRequester() }
    val languageRowFocusRequester = remember { FocusRequester() }
    val autoPlayRowFocusRequester = remember { FocusRequester() }
    val languageDialogOptionFocusRequesters = remember(languageOptions.size) {
        List(languageOptions.size) { FocusRequester() }
    }
    val languageDialogDismissFocusRequester = remember { FocusRequester() }

    LaunchedEffect(entryFocusTarget) {
        pendingFocusTarget = entryFocusTarget
    }

    LaunchedEffect(isLanguageDialogVisible) {
        if (!isLanguageDialogVisible) return@LaunchedEffect

        repeat(4) { withFrameNanos { } }
        focusManager.clearFocus(force = true)
        runCatching {
            languageDialogOptionFocusRequesters.firstOrNull()?.requestFocus()
                ?: languageDialogDismissFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(isLanguageDialogVisible, pendingFocusTarget) {
        if (isLanguageDialogVisible) return@LaunchedEffect

        withFrameNanos { }
        withFrameNanos { }
        focusManager.clearFocus(force = true)
        runCatching {
            when (pendingFocusTarget) {
                TvSettingsEntryFocusTarget.BackButton -> backButtonFocusRequester.requestFocus()
                TvSettingsEntryFocusTarget.LanguageRow -> languageRowFocusRequester.requestFocus()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isLanguageDialogVisible) {
                        Modifier.focusProperties { canFocus = false }
                    } else {
                        Modifier
                    }
                ),
            contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 32.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .padding(bottom = 16.dp)
                        .testTag(TvUiTestTags.SETTINGS_BACK_BUTTON)
                        .focusRequester(backButtonFocusRequester)
                        .focusProperties {
                            up = FocusRequester.Cancel
                            down = languageRowFocusRequester
                            left = FocusRequester.Cancel
                            right = FocusRequester.Cancel
                        },
                    colors = IconButtonDefaults.colors(
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black
                    )
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("common.back"))
                }
            }

            item {
                Text(
                    text = t("settings.title"),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight(950),
                        fontSize = 24.sp,
                        letterSpacing = (-1.2).sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            item {
                SettingsGroup(title = t("settings.language.title")) {
                    SettingsRow(
                        title = t("settings.language.title"),
                        value = selectedLanguageLabel,
                        showChevron = true,
                        modifier = Modifier
                            .testTag(TvUiTestTags.SETTINGS_LANGUAGE_ROW)
                            .focusRequester(languageRowFocusRequester)
                            .focusProperties {
                                up = backButtonFocusRequester
                                down = autoPlayRowFocusRequester
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            },
                        onClick = {
                            isLanguageDialogVisible = true
                        }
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
                        modifier = Modifier
                            .focusRequester(autoPlayRowFocusRequester)
                            .focusProperties {
                                up = languageRowFocusRequester
                                down = FocusRequester.Cancel
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            },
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
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsInfoBlock(
                        title = t("settings.app.system_version"),
                        value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsInfoBlock(
                        title = "Device Info",
                        value = "${Build.MANUFACTURER} ${Build.MODEL}"
                    )
                }
            }
        }

        if (isLanguageDialogVisible) {
            AlertDialog(
                onDismissRequest = {
                    pendingFocusTarget = TvSettingsEntryFocusTarget.LanguageRow
                    isLanguageDialogVisible = false
                },
                title = {
                    Text(
                        text = t("settings.language.title"),
                        color = Color.White
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        localizedLanguageOptions.forEachIndexed { index, option ->
                            LanguageDialogRow(
                                title = option.label,
                                selected = option.tag == selectedLanguageTag,
                                modifier = Modifier
                                    .testTag(TvUiTestTags.SETTINGS_LANGUAGE_OPTION_PREFIX + option.tag)
                                    .focusRequester(languageDialogOptionFocusRequesters[index])
                                    .focusProperties {
                                        up = if (index == 0) {
                                            FocusRequester.Cancel
                                        } else {
                                            languageDialogOptionFocusRequesters[index - 1]
                                        }
                                        down = if (index == localizedLanguageOptions.lastIndex) {
                                            languageDialogDismissFocusRequester
                                        } else {
                                            languageDialogOptionFocusRequesters[index + 1]
                                        }
                                        left = FocusRequester.Cancel
                                        right = FocusRequester.Cancel
                                    },
                                onClick = {
                                    setAppLanguage(option.tag)
                                    pendingFocusTarget = TvSettingsEntryFocusTarget.LanguageRow
                                    isLanguageDialogVisible = false
                                }
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(
                        onClick = {
                            pendingFocusTarget = TvSettingsEntryFocusTarget.LanguageRow
                            isLanguageDialogVisible = false
                        },
                        modifier = Modifier
                            .focusRequester(languageDialogDismissFocusRequester)
                            .focusProperties {
                                up = languageDialogOptionFocusRequesters.lastOrNull()
                                    ?: FocusRequester.Cancel
                                down = FocusRequester.Cancel
                                left = FocusRequester.Cancel
                                right = FocusRequester.Cancel
                            }
                    ) {
                        androidx.compose.material3.Text(
                            text = t("common.back"),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                        )
                    }
                },
                containerColor = Color(0xFF161616),
                titleContentColor = Color.White,
                textContentColor = Color.White
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                .padding(vertical = 8.dp)
        ) {
            Column {
                content()
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingsRow(
    title: String,
    value: String,
    showChevron: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(72.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.White.copy(alpha = 0.8f),
            focusedContentColor = Color.Black
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.Unspecified // Inherits focus color
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray // Static secondary color
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color.Unspecified
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingsInfoBlock(
    title: String,
    value: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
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

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun LanguageDialogRow(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.White.copy(alpha = 0.8f),
            focusedContentColor = Color.Black
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = null
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.Unspecified,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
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
