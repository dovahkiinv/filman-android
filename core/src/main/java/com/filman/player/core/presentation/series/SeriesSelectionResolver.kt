package com.filman.player.core.presentation.series

import com.filman.player.core.data.api.model.content.PlaybackProgressView
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.api.model.content.SeriesView

object SeriesSelectionResolver {

    fun resolveActiveEpisode(series: SeriesView): SeriesEpisodeView? {
        val activeEpisodeId = series.activeEpisode?.id ?: return null
        return sortedEpisodes(series).firstOrNull { it.id == activeEpisodeId }
    }

    fun sortedSeasonKeys(series: SeriesView): List<String> =
        series.seasons.keys.sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }

    fun sortedEpisodes(series: SeriesView): List<SeriesEpisodeView> =
        sortedSeasonKeys(series).flatMap { seasonKey ->
            series.seasons[seasonKey]
                .orEmpty()
                .sortedWith(compareBy<SeriesEpisodeView> { normalizedEpisodeNumber(it) }.thenBy { it.id })
        }

    fun resolveSelectedSeason(series: SeriesView, savedSeason: String?): String? {
        val sortedSeasonKeys = sortedSeasonKeys(series)
        if (sortedSeasonKeys.isEmpty()) return null
        resolveActiveEpisode(series)?.let { return it.season.toString() }
        if (savedSeason in series.seasons.keys) return savedSeason

        return sortedSeasonKeys.firstOrNull { seasonKey ->
            series.seasons[seasonKey].orEmpty().any { !it.watched }
        } ?: sortedSeasonKeys.first()
    }

    fun episodesForSeason(series: SeriesView, seasonKey: String?): List<SeriesEpisodeView> {
        val resolvedSeasonKey = seasonKey?.takeIf { it in series.seasons.keys } ?: return emptyList()
        return series.seasons[resolvedSeasonKey]
            .orEmpty()
            .sortedWith(compareBy<SeriesEpisodeView> { normalizedEpisodeNumber(it) }.thenBy { it.id })
    }

    fun resolveSelectedEpisodeId(
        series: SeriesView,
        seasonKey: String?,
        savedEpisodeId: Int
    ): Int? {
        val episodes = episodesForSeason(series, seasonKey)
        if (episodes.isEmpty()) return null
        resolveActiveEpisode(series)
            ?.takeIf { it.season.toString() == seasonKey }
            ?.let { return it.id }
        if (episodes.any { it.id == savedEpisodeId }) return savedEpisodeId

        return episodes.firstOrNull { !it.watched }?.id ?: episodes.first().id
    }

    fun resolveSelectedEpisode(
        series: SeriesView,
        seasonKey: String?,
        selectedEpisodeId: Int?
    ): SeriesEpisodeView? {
        val episodes = episodesForSeason(series, seasonKey)
        if (episodes.isEmpty()) return null
        return episodes.firstOrNull { it.id == selectedEpisodeId } ?: episodes.first()
    }

    fun resolveInitialEpisode(
        series: SeriesView,
        requestedSeasonKey: String?,
        requestedEpisodeId: Int?,
        savedSeason: String?,
        savedEpisodeIdForSeason: (String) -> Int
    ): SeriesEpisodeView? {
        val orderedEpisodes = sortedEpisodes(series)
        if (orderedEpisodes.isEmpty()) return null

        requestedEpisodeId?.let { targetEpisodeId ->
            orderedEpisodes.firstOrNull { it.id == targetEpisodeId }?.let { return it }
        }

        resolveActiveEpisode(series)?.let { return it }

        val validSavedSeason = savedSeason?.takeIf { it in series.seasons.keys }
        if (validSavedSeason != null) {
            val savedEpisodeId = resolveSelectedEpisodeId(
                series = series,
                seasonKey = validSavedSeason,
                savedEpisodeId = savedEpisodeIdForSeason(validSavedSeason)
            )
            orderedEpisodes.firstOrNull { it.id == savedEpisodeId }?.let { return it }
        }

        val validRequestedSeason = requestedSeasonKey?.takeIf { it in series.seasons.keys }
        if (validRequestedSeason != null) {
            val requestedSeasonEpisodeId = resolveSelectedEpisodeId(
                series = series,
                seasonKey = validRequestedSeason,
                savedEpisodeId = -1
            )
            orderedEpisodes.firstOrNull { it.id == requestedSeasonEpisodeId }?.let { return it }
        }

        val fallbackSeason = resolveSelectedSeason(series, savedSeason)
        val fallbackEpisodeId = resolveSelectedEpisodeId(
            series = series,
            seasonKey = fallbackSeason,
            savedEpisodeId = fallbackSeason?.let(savedEpisodeIdForSeason) ?: -1
        )

        return orderedEpisodes.firstOrNull { it.id == fallbackEpisodeId } ?: orderedEpisodes.first()
    }

    fun findAdjacentEpisode(
        series: SeriesView,
        currentEpisodeId: Int,
        offset: Int
    ): SeriesEpisodeView? {
        if (offset == 0) return sortedEpisodes(series).firstOrNull { it.id == currentEpisodeId }

        val orderedEpisodes = sortedEpisodes(series)
        val currentIndex = orderedEpisodes.indexOfFirst { it.id == currentEpisodeId }
        if (currentIndex == -1) return null

        return orderedEpisodes.getOrNull(currentIndex + offset)
    }

    fun findAdjacentPlayableEpisode(
        series: SeriesView,
        currentEpisodeId: Int,
        offset: Int
    ): SeriesEpisodeView? {
        if (offset == 0) {
            return sortedEpisodes(series)
                .filter(SeriesEpisodeView::available)
                .firstOrNull { it.id == currentEpisodeId }
        }

        val playableEpisodes = sortedEpisodes(series).filter(SeriesEpisodeView::available)
        val currentIndex = playableEpisodes.indexOfFirst { it.id == currentEpisodeId }
        if (currentIndex == -1) return null

        return playableEpisodes.getOrNull(currentIndex + offset)
    }

    private fun normalizedEpisodeNumber(episode: SeriesEpisodeView): Int =
        episode.episode.takeIf { it > 0 } ?: Int.MAX_VALUE
}

fun SeriesView.activePlaybackProgress(): PlaybackProgressView? =
    SeriesSelectionResolver.resolveActiveEpisode(this)?.playbackProgress
        ?: activeEpisode?.playbackProgress
