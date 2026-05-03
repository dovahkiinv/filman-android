package com.filman.player.tv.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager

enum class TvRightPanelState {
    Profile,
    Settings
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun TvRightPanelHost(
    panelState: TvRightPanelState?,
    modifier: Modifier = Modifier,
    panelWidthFraction: Float = 0.40f,
    content: @Composable (TvRightPanelState) -> Unit
) {
    val focusManager = LocalFocusManager.current

    LaunchedEffect(panelState) {
        if (panelState != null) {
            focusManager.clearFocus(force = true)
        }
    }

    AnimatedVisibility(
        visible = panelState != null,
        enter = slideInHorizontally(initialOffsetX = { fullWidth -> fullWidth }),
        exit = slideOutHorizontally(targetOffsetX = { fullWidth -> fullWidth }),
        modifier = modifier
    ) {
        val currentPanelState = panelState ?: return@AnimatedVisibility

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(panelWidthFraction)
                .background(Color.Black.copy(alpha = 0.6f))
                .focusGroup()
                .focusProperties {
                    @Suppress("DEPRECATION")
                    exit = { FocusRequester.Cancel }
                }
        ) {
            content(currentPanelState)
        }
    }
}
