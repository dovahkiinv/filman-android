package com.filman.player.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SeasonSelectionStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("filman_prefs", Context.MODE_PRIVATE)

    fun getSelectedSeason(seriesId: Int): String? =
        prefs.getString(seasonKey(seriesId), null)

    fun setSelectedSeason(seriesId: Int, seasonKey: String) {
        prefs.edit { putString(this@SeasonSelectionStore.seasonKey(seriesId), seasonKey) }
    }

    fun getSelectedEpisodeId(seriesId: Int, seasonKey: String): Int =
        prefs.getInt(episodeKey(seriesId, seasonKey), -1)

    fun setSelectedEpisodeId(seriesId: Int, seasonKey: String, episodeId: Int) {
        prefs.edit { putInt(episodeKey(seriesId, seasonKey), episodeId) }
    }

    private fun seasonKey(seriesId: Int): String = "selected_season_$seriesId"

    private fun episodeKey(seriesId: Int, seasonKey: String): String =
        "selected_episode_${seriesId}_$seasonKey"
}
