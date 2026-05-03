package com.filman.player.tv.ui.player

import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.onKeyEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun Modifier.progressiveSeek(
    onSeek: (Long) -> Unit,
    baseSeekMs: Long = 10000L
): Modifier = composed {
    val coroutineScope = rememberCoroutineScope()
    var seekJob by remember { mutableStateOf<Job?>(null) }
    var multiplier by remember { mutableStateOf(1L) }
    var isLongPressing by remember { mutableStateOf(false) }

    this.onKeyEvent { keyEvent ->
        if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) {
            when (keyEvent.nativeKeyEvent.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (keyEvent.nativeKeyEvent.repeatCount == 0 && seekJob == null) {
                        seekJob = coroutineScope.launch {
                            delay(500L) // Wait for long press
                            isLongPressing = true
                            while (true) {
                                onSeek(baseSeekMs * multiplier)
                                multiplier = (multiplier + 1).coerceAtMost(5L)
                                delay(200L)
                            }
                        }
                    }
                    true
                }
                KeyEvent.ACTION_UP -> {
                    seekJob?.cancel()
                    seekJob = null
                    multiplier = 1L
                    if (!isLongPressing) {
                        onSeek(baseSeekMs)
                    }
                    isLongPressing = false
                    true
                }
                else -> false
            }
        } else {
            false
        }
    }
}
