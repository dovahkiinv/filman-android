package com.filman.player.core.presentation.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackProgressWriteGuardTest {

    @Test
    fun `allows write when nothing is protected`() {
        val guard = PlaybackProgressWriteGuard()

        assertTrue(guard.allowsWrite(mediaId = "movie:1", positionSeconds = 0))
    }

    @Test
    fun `blocks write below protected position`() {
        val guard = PlaybackProgressWriteGuard()
        guard.protect(mediaId = "movie:1", savedPositionSeconds = 120)

        assertFalse(guard.allowsWrite(mediaId = "movie:1", positionSeconds = 0))
        assertFalse(guard.allowsWrite(mediaId = "movie:1", positionSeconds = 119))
        assertTrue(guard.isProtected("movie:1"))
    }

    @Test
    fun `blocks write at protected position`() {
        val guard = PlaybackProgressWriteGuard()
        guard.protect(mediaId = "movie:1", savedPositionSeconds = 120)

        // Po restarcie seekTo(0) jest asynchroniczne, wiec pozycja odczytana
        // chwile po restarcie moze jeszcze wynosc stara wartosc.
        assertFalse(guard.allowsWrite(mediaId = "movie:1", positionSeconds = 120))
        assertTrue(guard.isProtected("movie:1"))
    }

    @Test
    fun `allows write when protected position is passed`() {
        val guard = PlaybackProgressWriteGuard()
        guard.protect(mediaId = "movie:1", savedPositionSeconds = 120)

        assertTrue(guard.allowsWrite(mediaId = "movie:1", positionSeconds = 121))
        assertFalse(guard.isProtected("movie:1"))
    }

    @Test
    fun `protection applies only to protected media`() {
        val guard = PlaybackProgressWriteGuard()
        guard.protect(mediaId = "movie:1", savedPositionSeconds = 120)

        assertTrue(guard.allowsWrite(mediaId = "movie:2", positionSeconds = 0))
    }

    @Test
    fun `does not protect zero progress`() {
        val guard = PlaybackProgressWriteGuard()
        guard.protect(mediaId = "movie:1", savedPositionSeconds = 0)

        assertTrue(guard.allowsWrite(mediaId = "movie:1", positionSeconds = 0))
        assertFalse(guard.isProtected("movie:1"))
    }

    @Test
    fun `keeps the furthest protected position`() {
        val guard = PlaybackProgressWriteGuard()
        guard.protect(mediaId = "movie:1", savedPositionSeconds = 120)
        guard.protect(mediaId = "movie:1", savedPositionSeconds = 60)

        assertFalse(guard.allowsWrite(mediaId = "movie:1", positionSeconds = 100))
    }

    @Test
    fun `release removes protection`() {
        val guard = PlaybackProgressWriteGuard()
        guard.protect(mediaId = "movie:1", savedPositionSeconds = 120)
        guard.release("movie:1")

        assertTrue(guard.allowsWrite(mediaId = "movie:1", positionSeconds = 0))
    }
}
