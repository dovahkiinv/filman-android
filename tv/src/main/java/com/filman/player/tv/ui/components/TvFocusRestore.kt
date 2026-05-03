package com.filman.player.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

@Composable
fun rememberTvRestorableFocusModifier(
    itemKey: String,
    restoreFocusKey: String?,
    onFocused: (String) -> Unit,
    focusRequester: FocusRequester? = null
): Modifier {
    val internalFocusRequester = remember { FocusRequester() }
    val activeFocusRequester = focusRequester ?: internalFocusRequester
    var isCurrentlyFocused by remember { mutableStateOf(false) }

    LaunchedEffect(itemKey, restoreFocusKey, isCurrentlyFocused) {
        if (restoreFocusKey != itemKey) return@LaunchedEffect
        if (isCurrentlyFocused) return@LaunchedEffect

        withFrameNanos { }
        withFrameNanos { }
        runCatching { activeFocusRequester.requestFocus() }
    }

    return Modifier
        .focusRequester(activeFocusRequester)
        .onFocusChanged { focusState ->
            isCurrentlyFocused = focusState.isFocused
            if (focusState.isFocused) {
                onFocused(itemKey)
            }
        }
}
