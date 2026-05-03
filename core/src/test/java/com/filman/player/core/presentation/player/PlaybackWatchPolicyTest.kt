package com.filman.player.core.presentation.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackWatchPolicyTest {

    @Test
    fun `should mark episode as watched at 95 percent threshold`() {
        assertTrue(
            shouldMarkEpisodeAsWatched(
                timeSeconds = 570,
                durationSeconds = 600
            )
        )
    }

    @Test
    fun `should not mark episode as watched below 95 percent threshold`() {
        assertFalse(
            shouldMarkEpisodeAsWatched(
                timeSeconds = 569,
                durationSeconds = 600
            )
        )
    }

    @Test
    fun `should not mark episode as watched without known duration`() {
        assertFalse(
            shouldMarkEpisodeAsWatched(
                timeSeconds = 180,
                durationSeconds = 0
            )
        )
    }
}
