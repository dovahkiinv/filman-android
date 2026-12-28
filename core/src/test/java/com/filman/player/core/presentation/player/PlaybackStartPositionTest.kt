package com.filman.player.core.presentation.player

import com.filman.player.core.data.api.model.content.PlaybackProgressView
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackStartPositionTest {

    @Test
    fun `starts from saved progress by default`() {
        val progress = PlaybackProgressView(time = 120, duration = 3600)

        assertEquals(
            120_000L,
            resolvePlaybackStartPositionMs(
                startFromBeginning = false,
                playbackProgress = progress
            )
        )
    }

    @Test
    fun `ignores saved progress when starting from beginning`() {
        val progress = PlaybackProgressView(time = 120, duration = 3600)

        assertEquals(
            0L,
            resolvePlaybackStartPositionMs(
                startFromBeginning = true,
                playbackProgress = progress
            )
        )
    }

    @Test
    fun `starts from beginning without saved progress`() {
        assertEquals(
            0L,
            resolvePlaybackStartPositionMs(
                startFromBeginning = true,
                playbackProgress = null
            )
        )
    }

    @Test
    fun `starts from zero without saved progress`() {
        assertEquals(
            0L,
            resolvePlaybackStartPositionMs(
                startFromBeginning = false,
                playbackProgress = null
            )
        )
    }

    @Test
    fun `treats fully watched content as not started`() {
        val progress = PlaybackProgressView(time = 3600, duration = 3600)

        assertEquals(
            0L,
            resolvePlaybackStartPositionMs(
                startFromBeginning = false,
                playbackProgress = progress
            )
        )
    }
}
