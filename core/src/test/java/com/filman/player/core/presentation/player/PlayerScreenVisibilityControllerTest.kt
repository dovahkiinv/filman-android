package com.filman.player.core.presentation.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerScreenVisibilityControllerTest {

    @Test
    fun `hidden screen should defer autoplay until player screen starts`() {
        val controller = PlayerScreenVisibilityController()

        assertFalse(controller.shouldPlayImmediately(requestedAutoPlay = true))
        assertTrue(controller.resumeWhenVisible)
        assertTrue(controller.onPlayerScreenStarted())
        assertFalse(controller.resumeWhenVisible)
    }

    @Test
    fun `screen stop should remember resume only when playback was active`() {
        val controller = PlayerScreenVisibilityController()

        controller.onPlayerScreenStarted()
        controller.onPlayerScreenStopped(wasPlaying = false)
        assertFalse(controller.resumeWhenVisible)
        assertFalse(controller.onPlayerScreenStarted())

        controller.onPlayerScreenStopped(wasPlaying = true)
        assertTrue(controller.resumeWhenVisible)
        assertTrue(controller.onPlayerScreenStarted())
    }

    @Test
    fun `screen exit should clear deferred resume request`() {
        val controller = PlayerScreenVisibilityController()

        controller.shouldPlayImmediately(requestedAutoPlay = true)
        controller.onPlayerScreenExited(wasPlaying = false)

        assertFalse(controller.resumeWhenVisible)
        assertFalse(controller.onPlayerScreenStarted())
    }
}
