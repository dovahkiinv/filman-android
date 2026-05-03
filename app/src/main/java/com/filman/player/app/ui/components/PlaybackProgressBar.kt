package com.filman.player.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun PlaybackProgressBar(
    progressPercentage: Int?,
    modifier: Modifier = Modifier,
    barHeight: Dp = 4.dp,
    trackAlpha: Float = 0.18f
) {
    val normalizedProgress = (progressPercentage ?: 0).coerceIn(0, 100)
    if (normalizedProgress <= 0) return

    Box(
        modifier = modifier
            .height(barHeight)
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = trackAlpha))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(normalizedProgress / 100f)
                .height(barHeight)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
