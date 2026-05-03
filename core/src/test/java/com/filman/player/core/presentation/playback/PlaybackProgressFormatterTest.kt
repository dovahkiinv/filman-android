package com.filman.player.core.presentation.playback

import com.filman.player.core.data.api.model.content.PlaybackProgressView
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackProgressFormatterTest {

    @Test
    fun `should format watched minutes with known duration`() {
        val progress = PlaybackProgressView(
            time = 780,
            duration = 5400,
            percentage = 14,
            updatedAt = "2026-03-22T12:00:00+01:00"
        )

        assertEquals("Obejrzano 13 min z 1 godz. 30 min", progress.toPlaybackSummaryText())
    }

    @Test
    fun `should format seconds when watched time is short`() {
        val progress = PlaybackProgressView(
            time = 42,
            duration = 0,
            percentage = 0,
            updatedAt = null
        )

        assertEquals("Obejrzano 42 sek", progress.toPlaybackSummaryText())
    }

    @Test
    fun `should not resume from finished playback`() {
        val progress = PlaybackProgressView(
            time = 3600,
            duration = 3600,
            percentage = 100,
            updatedAt = "2026-03-22T12:00:00+01:00"
        )

        assertEquals(0L, progress.toResumePositionMs())
    }
}
