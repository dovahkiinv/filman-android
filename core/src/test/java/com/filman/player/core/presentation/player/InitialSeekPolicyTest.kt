package com.filman.player.core.presentation.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InitialSeekPolicyTest {

    @Test
    fun `should reapply initial seek when player falls back to start`() {
        assertTrue(
            shouldReapplyInitialSeek(
                targetPositionMs = 95_000L,
                actualPositionMs = 0L
            )
        )
    }

    @Test
    fun `should not reapply initial seek when player is already near target`() {
        assertFalse(
            shouldReapplyInitialSeek(
                targetPositionMs = 95_000L,
                actualPositionMs = 94_200L
            )
        )
    }

    @Test
    fun `should not reapply initial seek for empty resume position`() {
        assertFalse(
            shouldReapplyInitialSeek(
                targetPositionMs = 0L,
                actualPositionMs = 0L
            )
        )
    }
}
