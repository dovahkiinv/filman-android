package com.filman.player.core.presentation.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackQualitiesTest {

    @Test
    fun `supported manual playback qualities keeps only switchable variants`() {
        assertEquals(
            listOf("1080p", "720p"),
            supportedManualPlaybackQualities(
                listOf("1080p", "720p", "480p", "HD", "1080P")
            )
        )
    }

    @Test
    fun `resolve playback quality falls back to auto when variant is unavailable`() {
        assertEquals(
            PLAYBACK_QUALITY_AUTO,
            resolvePlaybackQualitySelection(
                selectedQuality = "720p",
                availableManualQualities = listOf("1080p")
            )
        )
    }
}
