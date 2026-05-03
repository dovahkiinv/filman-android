package com.filman.player.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class ContentItem(
    val id: Int,
    val title: String,
    val posterUrl: String?,
    val quality: String? = null,
    val version: String? = null,
    val progressPercentage: Int? = null
)

@Composable
fun ContentRow(
    title: String,
    items: List<ContentItem>,
    modifier: Modifier = Modifier,
    onItemClick: (Int) -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White, // Jawnie ustawiony biały kolor tekstu
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
        
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items) { item ->
                MovieItem(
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
