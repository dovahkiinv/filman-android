package com.filman.player.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.filman.player.core.presentation.theme.FilmanPrimary

@Composable
fun TvPlaybackProgressBar(
    progressPercentage: Int?,
    modifier: Modifier = Modifier
) {
    val normalizedProgress = (progressPercentage ?: 0).coerceIn(0, 100)
    if (normalizedProgress <= 0) return

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.18f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(normalizedProgress / 100f)
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(FilmanPrimary)
        )
    }
}
