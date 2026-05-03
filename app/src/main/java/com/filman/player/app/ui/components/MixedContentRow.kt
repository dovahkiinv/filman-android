package com.filman.player.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.presentation.series.activePlaybackProgress

@Composable
fun MixedContentRow(
    title: String,
    items: List<Any>,
    modifier: Modifier = Modifier,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit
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
            items(
                items = items,
                key = { item ->
                    when (item) {
                        is MovieView -> "movie-${item.id}"
                        is SeriesView -> "series-${item.id}"
                        else -> item.hashCode().toString()
                    }
                }
            ) { item ->
                when (item) {
                    is MovieView -> {
                        MovieItem(
                            title = item.title,
                            posterUrl = item.posterUrl,
                            quality = item.quality,
                            version = item.version,
                            progressPercentage = item.playbackProgress?.percentage,
                            onClick = { onMovieClick(item.id) }
                        )
                    }

                    is SeriesView -> {
                        MovieItem(
                            title = item.title,
                            posterUrl = item.posterUrl,
                            quality = item.quality,
                            version = item.version,
                            progressPercentage = item.activePlaybackProgress()?.percentage,
                            onClick = { onSeriesClick(item.id) }
                        )
                    }
                }
            }
        }
    }
}
