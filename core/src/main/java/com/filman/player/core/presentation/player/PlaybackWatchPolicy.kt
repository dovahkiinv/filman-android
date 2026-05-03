package com.filman.player.core.presentation.player

internal fun shouldMarkEpisodeAsWatched(
    timeSeconds: Int,
    durationSeconds: Int,
    watchedPercentageThreshold: Int = DEFAULT_WATCHED_PERCENTAGE_THRESHOLD
): Boolean {
    if (timeSeconds <= 0 || durationSeconds <= 0) return false
    return timeSeconds.toLong() * 100L >= durationSeconds.toLong() * watchedPercentageThreshold.toLong()
}

private const val DEFAULT_WATCHED_PERCENTAGE_THRESHOLD = 95
