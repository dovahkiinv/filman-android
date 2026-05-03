package com.filman.player.core.presentation.player

internal class PlayerScreenVisibilityController {

    var isPlayerScreenVisible: Boolean = false
        private set

    var resumeWhenVisible: Boolean = false
        private set

    fun onPlayerScreenStarted(): Boolean {
        isPlayerScreenVisible = true
        val shouldResumePlayback = resumeWhenVisible
        resumeWhenVisible = false
        return shouldResumePlayback
    }

    fun onPlayerScreenStopped(wasPlaying: Boolean) {
        resumeWhenVisible = isPlayerScreenVisible && wasPlaying
        isPlayerScreenVisible = false
    }

    fun onPlayerScreenExited(wasPlaying: Boolean) {
        onPlayerScreenStopped(wasPlaying = wasPlaying)
        resumeWhenVisible = false
    }

    fun shouldPlayImmediately(requestedAutoPlay: Boolean): Boolean {
        if (!requestedAutoPlay) {
            return false
        }
        if (isPlayerScreenVisible) {
            return true
        }
        resumeWhenVisible = true
        return false
    }
}
