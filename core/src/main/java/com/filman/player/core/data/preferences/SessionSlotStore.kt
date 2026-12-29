package com.filman.player.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Backend trzyma maksymalnie 1 aktywna sesje `tv` i 1 aktywna sesje `app` per konto.
 * Logowanie klienta TV (takze przez kod parowania) zajmuje slot `tv` i natychmiast
 * wylogowuje poprzednie urzadzenie z tego slotu.
 *
 * Ten przełącznik pozwala zalogowac sie z emulatora TV do slotu `app`,
 * zeby nie wyrzucac prawdziwego telewizora z sesji.
 */
@Singleton
class SessionSlotStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("filman_prefs", Context.MODE_PRIVATE)

    /**
     * Emulator (takze AVD z obrazem Android TV) domyślnie korzysta ze slotu `app`,
     * bo to zwykle środowisko deweloperskie - nie chcemy tam wyrzucać prawdziwego TV.
     * Użytkownik może to nadpisać przełącznikiem na ekranie logowania.
     */
    fun isAppSlotPreferred(): Boolean {
        if (prefs.contains(KEY_PREFER_APP_SLOT)) {
            return prefs.getBoolean(KEY_PREFER_APP_SLOT, false)
        }
        return DeviceBuildInfo.current().isEmulatorDevice()
    }

    fun observeAppSlotPreferred(): Flow<Boolean> =
        callbackFlow {
            trySend(isAppSlotPreferred())

            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY_PREFER_APP_SLOT) {
                    trySend(isAppSlotPreferred())
                }
            }

            prefs.registerOnSharedPreferenceChangeListener(listener)
            awaitClose {
                prefs.unregisterOnSharedPreferenceChangeListener(listener)
            }
        }.distinctUntilChanged()

    fun setAppSlotPreferred(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_PREFER_APP_SLOT, enabled) }
    }

    private companion object {
        private const val KEY_PREFER_APP_SLOT = "prefer_app_session_slot"
    }
}
