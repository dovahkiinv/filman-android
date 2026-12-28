package com.filman.player.tv.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.StandardCardContainer
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.details.DetailsRecommendationsState
import com.filman.player.core.presentation.details.MovieDetailsState
import com.filman.player.core.presentation.details.MovieDetailsViewModel
import com.filman.player.core.presentation.media.rememberBannerGradientStartColor
import com.filman.player.tv.ui.components.TvErrorState
import com.filman.player.tv.ui.components.TvExpandableDescription
import com.filman.player.tv.ui.components.decodeHtml

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvMovieDetailsScreen(
    id: Int,
    viewModel: MovieDetailsViewModel,
    refreshSignal: Int = 0,
    onPlayClick: () -> Unit,
    onPlayFromStartClick: () -> Unit,
    onBackClick: () -> Unit,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val isFavourite by viewModel.isFavourite.collectAsState()
    val isInWatchlist by viewModel.isInWatchlist.collectAsState()
    val recommendationsState by viewModel.recommendationsState.collectAsState()
    val playButtonFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    LaunchedEffect(id) {
        viewModel.loadMovieDetails(id)
    }

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) {
            viewModel.refreshCurrentMovieDetails()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (val state = uiState) {
            is MovieDetailsState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(t("common.loading"), color = Color.White)
                }
            }

            is MovieDetailsState.Error -> {
                TvErrorState(
                    message = resolveUiText(state.message).orEmpty(),
                    onPrimaryAction = viewModel::refreshCurrentMovieDetails,
                    onSecondaryAction = onBackClick
                )
            }

            is MovieDetailsState.Success -> {
                val movie = state.movie
                val gradientStartColor = rememberBannerGradientStartColor(movie.bannerUrl)
                val categoryNames = state.categoryNames.joinToString(" • ")
                val hasPlaybackProgress = movie.playbackProgress?.time?.let { it > 0 } == true

                LaunchedEffect(movie.id) {
                    withFrameNanos { }
                    withFrameNanos { }
                    runCatching { playButtonFocusRequester.requestFocus() }
                    withFrameNanos { }
                    runCatching { listState.scrollToItem(0, 0) }
                }

                AsyncImage(
                    model = movie.bannerUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = 0.3f
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.4f to gradientStartColor.copy(alpha = 0.18f),
                                    0.72f to gradientStartColor.copy(alpha = 0.72f),
                                    1.0f to Color.Black
                                )
                            )
                        )
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 58.dp, end = 58.dp, top = 60.dp, bottom = 48.dp)
                ) {
                    item {
                        androidx.tv.material3.IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.padding(bottom = 24.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wroc")
                        }
                    }

                    item {
                        Box(
                            modifier = Modifier.bringIntoViewResponder(remember {
                                object : BringIntoViewResponder {
                                    override fun calculateRectForParent(localRect: Rect): Rect = localRect

                                    override suspend fun bringChildIntoView(localRect: () -> Rect?) {}
                                }
                            })
                        ) {
                            Column(modifier = Modifier.width(700.dp)) {
                            Text(
                                text = movie.title,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 48.sp
                                ),
                                color = Color.White
                            )

                            com.filman.player.tv.ui.components.TvDetailsMetadataRow(
                                year = movie.year,
                                rate = movie.rate,
                                imdbRate = movie.imdb?.rate?.toString(),
                                quality = movie.quality,
                                version = movie.version
                            ) {
                                Spacer(modifier = Modifier.width(32.dp))
                                Text(
                                    text = categoryNames,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            if (false) Row(
                                modifier = Modifier.padding(vertical = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = movie.year.toString(),
                                    color = Color.LightGray,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.width(32.dp))
                                Text(
                                    text = "★ ${movie.rate}",
                                    color = Color(0xFFFFD700),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )

                                val imdbRate = movie.imdb?.rate?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                                if (imdbRate != null) {
                                    Spacer(modifier = Modifier.width(32.dp))
                                    com.filman.player.tv.ui.components.TvDetailsImdbBadge(rate = imdbRate)
                                }

                                Spacer(modifier = Modifier.width(32.dp))
                                Text(
                                    text = categoryNames,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Button(
                                    onClick = onPlayClick,
                                    modifier = Modifier.focusRequester(playButtonFocusRequester)
                                ) {
                                    Icon(Icons.Default.PlayArrow, null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (hasPlaybackProgress) t("details.continue") else t("details.play_now"))
                                }
                                Button(
                                    onClick = onPlayFromStartClick,
                                    enabled = movie.available
                                ) {
                                    Icon(Icons.Default.Replay, null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(t("common.play_from_beginning"))
                                }
                                Button(onClick = { viewModel.toggleWatchlist() }) {
                                    Icon(if (isInWatchlist) Icons.Default.Check else Icons.Default.Add, null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(t("details.watchlist"))
                                }
                                Button(onClick = { viewModel.toggleFavourite() }) {
                                    Icon(if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(t("details.favourites"))
                                }
                            }

                            val description = decodeHtml(movie.description)
                            if (description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(24.dp))
                                TvExpandableDescription(text = description, collapsedMaxLength = 300)
                            }
                        }
                        }
                    }

                    item {
                        val mergedState = recommendationsState.mergedRecommendations()
                        if (mergedState.items.isNotEmpty()) {
                            Text(
                                text = t("details.recommendations.similar.title"),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                modifier = Modifier.padding(top = 48.dp, bottom = 16.dp),
                                color = Color.White
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                items(mergedState.items, key = { it.item.id.toString() + it.item.contentType }) { recommendation ->
                                    val item = recommendation.item
                                    StandardCardContainer(
                                        imageCard = { interactionSource ->
                                            androidx.tv.material3.Card(
                                                onClick = {
                                                    if (item.contentType == "series") {
                                                        onSeriesClick(item.id)
                                                    } else {
                                                        onMovieClick(item.id)
                                                    }
                                                },
                                                interactionSource = interactionSource,
                                                modifier = Modifier
                                                    .width(140.dp)
                                                    .height(210.dp)
                                            ) {
                                                AsyncImage(
                                                    model = item.posterUrl,
                                                    contentDescription = item.title,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                        },
                                        title = {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White,
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                        },
                                        modifier = Modifier.width(140.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
