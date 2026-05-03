package com.filman.player.core.presentation.player

import kotlin.math.abs

private const val INITIAL_SEEK_TOLERANCE_MS = 1_500L

internal fun shouldReapplyInitialSeek(
    targetPositionMs: Long,
    actualPositionMs: Long
): Boolean {
    if (targetPositionMs <= 0L) return false
    return abs(targetPositionMs - actualPositionMs.coerceAtLeast(0L)) > INITIAL_SEEK_TOLERANCE_MS
}
