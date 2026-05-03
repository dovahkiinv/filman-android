package com.filman.player.tv.ui.player

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TvPlayerSeekBar(
    positionMs: Long,
    durationMs: Long,
    seekBarFocusRequester: FocusRequester,
    controlsFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    onSeekTo: (Long) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val latestPositionMs by rememberUpdatedState(positionMs.coerceAtLeast(0L))
    val latestDurationMs by rememberUpdatedState(durationMs.coerceAtLeast(0L))
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)

    var isFocused by remember { mutableStateOf(false) }
    var seekJob by remember { mutableStateOf<Job?>(null) }
    var activeDirection by remember { mutableIntStateOf(0) }
    var multiplier by remember { mutableLongStateOf(1L) }

    fun seekToAdjustedPosition(direction: Int, stepMultiplier: Long) {
        val currentPosition = latestPositionMs
        val durationLimit = latestDurationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val deltaMs = SEEK_BAR_BASE_STEP_MS * stepMultiplier * direction
        val targetPosition = if (durationLimit == Long.MAX_VALUE) {
            (currentPosition + deltaMs).coerceAtLeast(0L)
        } else {
            (currentPosition + deltaMs).coerceIn(0L, durationLimit)
        }

        if (targetPosition != currentPosition) {
            latestOnSeekTo(targetPosition)
        }
    }

    fun stopContinuousSeek() {
        seekJob?.cancel()
        seekJob = null
        activeDirection = 0
        multiplier = 1L
    }

    fun startContinuousSeek(direction: Int) {
        if (seekJob != null && activeDirection == direction) return

        stopContinuousSeek()
        activeDirection = direction
        multiplier = 1L
        seekToAdjustedPosition(direction = direction, stepMultiplier = multiplier)

        seekJob = coroutineScope.launch {
            delay(SEEK_BAR_LONG_PRESS_DELAY_MS)
            while (true) {
                multiplier = (multiplier + 1L).coerceAtMost(MAX_SEEK_BAR_MULTIPLIER)
                seekToAdjustedPosition(direction = direction, stepMultiplier = multiplier)
                delay(SEEK_BAR_REPEAT_INTERVAL_MS)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopContinuousSeek()
        }
    }

    val clampedDuration = durationMs.coerceAtLeast(0L)
    val clampedPosition = positionMs.coerceIn(0L, clampedDuration.takeIf { it > 0L } ?: positionMs)
    val progress = if (clampedDuration > 0L) {
        clampedPosition.toFloat() / clampedDuration.toFloat()
    } else {
        0f
    }
    val roundedShape = RoundedCornerShape(999.dp)
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        Color.White.copy(alpha = 0.18f)
    }
    val trackColor = if (isFocused) {
        Color.White.copy(alpha = 0.36f)
    } else {
        Color.White.copy(alpha = 0.18f)
    }
    val thumbSize = if (isFocused) 16.dp else 12.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(seekBarFocusRequester)
            .focusProperties {
                down = controlsFocusRequester
            }
            .onFocusChanged { focusState ->
                isFocused = focusState.isFocused
                if (!focusState.isFocused) {
                    stopContinuousSeek()
                }
            }
            .onPreviewKeyEvent { keyEvent ->
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        when (keyEvent.nativeKeyEvent.action) {
                            KeyEvent.ACTION_DOWN -> {
                                startContinuousSeek(direction = -1)
                                true
                            }

                            KeyEvent.ACTION_UP -> {
                                stopContinuousSeek()
                                true
                            }

                            else -> false
                        }
                    }

                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        when (keyEvent.nativeKeyEvent.action) {
                            KeyEvent.ACTION_DOWN -> {
                                startContinuousSeek(direction = 1)
                                true
                            }

                            KeyEvent.ACTION_UP -> {
                                stopContinuousSeek()
                                true
                            }

                            else -> false
                        }
                    }

                    else -> false
                }
            }
            .focusable()
            .height(36.dp)
            .clip(roundedShape)
            .background(Color.White.copy(alpha = if (isFocused) 0.08f else 0.03f))
            .border(width = 1.5.dp, color = borderColor, shape = roundedShape)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        val thumbTravel = (maxWidth - thumbSize).coerceAtLeast(0.dp)
        val thumbOffset = thumbTravel * progress.coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(8.dp)
                .clip(roundedShape)
                .background(trackColor)
        )

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(8.dp)
                .clip(roundedShape)
                .background(MaterialTheme.colorScheme.primary)
        )

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = thumbOffset)
                .size(thumbSize)
                .background(Color.White, CircleShape)
        )
    }
}

private const val SEEK_BAR_BASE_STEP_MS = 10_000L
private const val SEEK_BAR_LONG_PRESS_DELAY_MS = 350L
private const val SEEK_BAR_REPEAT_INTERVAL_MS = 140L
private const val MAX_SEEK_BAR_MULTIPLIER = 5L
