package com.filman.player.core.data.repository

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build

/**
 * Metadane urzadzenia wysylane przy logowaniu.
 *
 * `deviceType` decyduje jaki slot backend przydzieli:
 * - `tv` -> slot `tv` (tylko prawdziwy telewizor),
 * - kazdy inny (np. `mobile`) -> slot `app`.
 */
internal data class AuthDeviceMetadata(
    val deviceName: String? = null,
    val devicePlatform: String,
    val deviceType: String,
    val appVersion: String? = null
) {
    /**
     * Slot, ktory backend przydzieli tej sesji.
     * Backend traktuje `deviceType = tv` jako slot `tv`, a kazde inne logowanie
     * jako slot `app` - dzieki temu urzadzenie w trybie testowym nie rusza
     * sesji prawdziwego telewizora.
     */
    val slotType: String
        get() = if (deviceType == "tv") "tv" else "app"
}

/**
 * Backend trzyma maksymalnie 1 aktywna sesje `tv` i 1 aktywna sesje `app` per konto.
 * Logowanie klienta TV (takze przez kod parowania) zajmuje slot `tv` i natychmiast
 * wylogowuje poprzednie urzadzenie z tego slotu.
 *
 * `preferAppSlot = true` wysyla `deviceType = mobile`, dzieki czemu test na
 * emulatorze/komputerze zajmuje slot `app` i nie wyrzuca prawdziwego telewizora.
 */
internal fun resolveDeviceType(
    isTelevision: Boolean,
    preferAppSlot: Boolean
): String {
    return if (isTelevision && !preferAppSlot) "tv" else "mobile"
}

internal fun resolveDevicePlatform(isTelevision: Boolean): String =
    if (isTelevision) "android_tv" else "android"

internal fun resolveDeviceMetadata(
    context: Context,
    preferAppSlot: Boolean = false
): AuthDeviceMetadata {
    val packageManager = context.packageManager
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTelevision = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
        packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        context.packageName.endsWith(".tv")

    val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
    val model = Build.MODEL?.trim().orEmpty()
    val deviceName = listOf(manufacturer, model)
        .filter(String::isNotBlank)
        .distinct()
        .joinToString(" ")
        .ifBlank { null }

    val appVersion = runCatching {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()

    return AuthDeviceMetadata(
        deviceName = deviceName,
        devicePlatform = resolveDevicePlatform(isTelevision),
        deviceType = resolveDeviceType(isTelevision = isTelevision, preferAppSlot = preferAppSlot),
        appVersion = appVersion
    )
}
