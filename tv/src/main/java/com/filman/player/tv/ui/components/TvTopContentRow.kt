package com.filman.player.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.presentation.media.overlayQuality
import com.filman.player.core.presentation.media.overlayVersion
import com.filman.player.core.presentation.series.activePlaybackProgress
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvTopContentRow(
    title: String,
    movies: List<MovieView> = emptyList(),
    series: List<SeriesView> = emptyList(),
    onClick: (Int) -> Unit,
    restoreFocusKey: String? = null,
    onItemFocused: (String) -> Unit = {},
    onPrepareFocusRestore: (String) -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            ),
            modifier = Modifier.padding(start = 48.dp, bottom = 12.dp),
            color = Color.White
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth().focusProperties {
                @Suppress("DEPRECATION")
                @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
                exit = { direction ->
                    if (direction == androidx.compose.ui.focus.FocusDirection.Right) {
                        coroutineScope.launch {
                            focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Next)
                        }
                        androidx.compose.ui.focus.FocusRequester.Cancel
                    } else if (direction == androidx.compose.ui.focus.FocusDirection.Left) {
                        androidx.compose.ui.focus.FocusRequester.Cancel
                    } else {
                        androidx.compose.ui.focus.FocusRequester.Default
                    }
                }
            },
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, bottom = 16.dp)
        ) {
            if (movies.isNotEmpty()) {
                itemsIndexed(movies.take(10)) { index, movie ->
                    val itemFocusKey = "top:$title:movie:${movie.id}"
                    TvTopMovieItem(
                        rank = index + 1,
                        title = movie.title,
                        posterUrl = movie.posterUrl,
                        quality = movie.quality,
                        version = movie.version,
                        progressPercentage = movie.playbackProgress?.percentage,
                        cardModifier = rememberTvRestorableFocusModifier(
                            itemKey = itemFocusKey,
                            restoreFocusKey = restoreFocusKey,
                            onFocused = onItemFocused
                        ),
                        onClick = {
                            onPrepareFocusRestore(itemFocusKey)
                            onClick(movie.id)
                        }
                    )
                }
            } else {
                itemsIndexed(series.take(10)) { index, s ->
                    val itemFocusKey = "top:$title:series:${s.id}"
                    TvTopMovieItem(
                        rank = index + 1,
                        title = s.title,
                        posterUrl = s.posterUrl,
                        quality = s.overlayQuality(),
                        version = s.overlayVersion(),
                        progressPercentage = s.activePlaybackProgress()?.percentage,
                        cardModifier = rememberTvRestorableFocusModifier(
                            itemKey = itemFocusKey,
                            restoreFocusKey = restoreFocusKey,
                            onFocused = onItemFocused
                        ),
                        onClick = {
                            onPrepareFocusRestore(itemFocusKey)
                            onClick(s.id)
                        }
                    )
                }
            }
        }
    }
}
