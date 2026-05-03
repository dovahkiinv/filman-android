package com.filman.player.core.presentation.media

import com.filman.player.core.data.api.model.content.CommonSearchItemView
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.SeriesActiveEpisodeView
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.presentation.player.normalizeAvailablePlaybackQualities
import com.filman.player.core.presentation.series.SeriesSelectionResolver

fun MovieView.overlayQuality(): String? = quality.normalizedBadgeValue()

fun MovieView.overlayVersion(): String? = version.normalizedBadgeValue()

fun SeriesView.overlayQuality(): String? {
    val activeEpisodeQuality = activeEpisode?.overlayQuality()
    if (activeEpisodeQuality != null) return activeEpisodeQuality

    val firstEpisodeQuality = SeriesSelectionResolver.sortedEpisodes(this).firstEpisodeOverlayQuality()
    if (firstEpisodeQuality != null) return firstEpisodeQuality

    return quality.normalizedBadgeValue()
}

fun SeriesView.overlayVersion(): String? {
    val activeEpisodeVersion = activeEpisode?.overlayVersion()
    if (activeEpisodeVersion != null) return activeEpisodeVersion

    val firstEpisodeVersion = SeriesSelectionResolver.sortedEpisodes(this).firstEpisodeOverlayVersion()
    if (firstEpisodeVersion != null) return firstEpisodeVersion

    return version.normalizedBadgeValue()
}

fun CommonSearchItemView.overlayQuality(): String? {
    if (contentType.equals("series", ignoreCase = true)) {
        return activeEpisode?.overlayQuality()
            ?: quality.normalizedBadgeValue()
    }

    return quality.normalizedBadgeValue()
}

fun CommonSearchItemView.overlayVersion(): String? {
    if (contentType.equals("series", ignoreCase = true)) {
        return activeEpisode?.overlayVersion()
            ?: version.normalizedBadgeValue()
    }

    return version.normalizedBadgeValue()
}

private fun String?.normalizedBadgeValue(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

private fun List<String>.firstBadgeQuality(): String? =
    normalizeAvailablePlaybackQualities(this).firstOrNull()

private fun SeriesActiveEpisodeView.overlayQuality(): String? =
    quality.normalizedBadgeValue() ?: availableQualities.firstBadgeQuality()

private fun SeriesActiveEpisodeView.overlayVersion(): String? =
    version.normalizedBadgeValue()

private fun List<SeriesEpisodeView>.firstEpisodeOverlayQuality(): String? =
    asSequence()
        .mapNotNull { episode -> episode.overlayQuality() }
        .firstOrNull()

private fun List<SeriesEpisodeView>.firstEpisodeOverlayVersion(): String? =
    asSequence()
        .mapNotNull { episode -> episode.overlayVersion() }
        .firstOrNull()

private fun SeriesEpisodeView.overlayQuality(): String? =
    quality.normalizedBadgeValue() ?: availableQualities.firstBadgeQuality()

private fun SeriesEpisodeView.overlayVersion(): String? =
    version.normalizedBadgeValue()
