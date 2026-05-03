package com.filman.player.core.presentation.playback

import com.filman.player.core.data.api.model.content.PlaybackProgressView

fun PlaybackProgressView?.hasPlaybackProgress(): Boolean =
    this != null && (time > 0 || duration > 0)

fun PlaybackProgressView?.toResumePositionMs(): Long {
    val progress = this ?: return 0L
    if (progress.time <= 0) return 0L
    if (progress.duration > 0 && progress.time >= progress.duration) return 0L
    return progress.time * 1000L
}

fun PlaybackProgressView?.toPlaybackSummaryText(): String? {
    val progress = this ?: return null
    if (progress.time <= 0) return null

    val watchedText = formatPlaybackDuration(progress.time)
    val durationText = progress.duration
        .takeIf { it > 0 }
        ?.let(::formatPlaybackDuration)

    return if (durationText != null) {
        "Obejrzano $watchedText z $durationText"
    } else {
        "Obejrzano $watchedText"
    }
}

private fun formatPlaybackDuration(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val hours = safeSeconds / 3600
    val minutes = (safeSeconds % 3600) / 60
    val seconds = safeSeconds % 60

    return when {
        hours > 0 && minutes > 0 -> "${hours} godz. ${minutes} min"
        hours > 0 -> "${hours} godz."
        minutes > 0 -> "${minutes} min"
        else -> "${seconds} sek"
    }
}
