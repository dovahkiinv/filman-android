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

@Singleton
class PlaybackSettingsStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("filman_prefs", Context.MODE_PRIVATE)

    fun isAutoPlayNextEpisodeEnabled(): Boolean =
        prefs.getBoolean(KEY_AUTO_PLAY_NEXT_EPISODE, true)

    fun observeAutoPlayNextEpisodeEnabled(): Flow<Boolean> =
        callbackFlow {
            trySend(isAutoPlayNextEpisodeEnabled())

            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY_AUTO_PLAY_NEXT_EPISODE) {
                    trySend(isAutoPlayNextEpisodeEnabled())
                }
            }

            prefs.registerOnSharedPreferenceChangeListener(listener)
            awaitClose {
                prefs.unregisterOnSharedPreferenceChangeListener(listener)
            }
        }.distinctUntilChanged()

    fun setAutoPlayNextEpisodeEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_AUTO_PLAY_NEXT_EPISODE, enabled) }
    }

    private companion object {
        private const val KEY_AUTO_PLAY_NEXT_EPISODE = "auto_play_next_episode"
    }
}
