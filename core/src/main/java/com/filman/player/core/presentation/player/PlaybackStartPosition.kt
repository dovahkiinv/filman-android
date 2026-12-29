package com.filman.player.core.presentation.player

import com.filman.player.core.data.api.model.content.PlaybackProgressView
import com.filman.player.core.presentation.playback.toResumePositionMs

/**
 * Pozycja, od ktorej startuje odtwarzanie.
 *
 * [startFromBeginning] = true oznacza "odtworz od nowa" - zapisany postep jest ignorowany
 * i odtwarzanie startuje od 0 ms, niezaleznie od tego co mialo zapisane w API.
 */
fun resolvePlaybackStartPositionMs(
    startFromBeginning: Boolean,
    playbackProgress: PlaybackProgressView?
): Long {
    if (startFromBeginning) {
        return 0L
    }

    return playbackProgress.toResumePositionMs()
}
