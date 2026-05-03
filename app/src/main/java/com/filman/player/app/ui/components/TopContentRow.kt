package com.filman.player.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun TopContentRow(
    title: String,
    items: List<ContentItem>,
    modifier: Modifier = Modifier,
    onItemClick: (Int) -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(items.take(10), key = { _, item -> item.id }) { index, item ->
                TopMovieItem(
                    rank = index + 1,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    quality = item.quality,
                    version = item.version,
                    progressPercentage = item.progressPercentage,
                    onClick = { onItemClick(item.id) }
                )
            }
        }
    }
}
