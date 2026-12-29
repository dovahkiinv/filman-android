package com.filman.player.app.ui.details

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.details.MovieDetailsState
import com.filman.player.core.presentation.details.MovieDetailsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieDetailsScreen(
    id: Int,
    viewModel: MovieDetailsViewModel,
    refreshSignal: Int,
    onBackClick: () -> Unit,
    onPlayClick: () -> Unit,
    onPlayFromStartClick: () -> Unit,
    onSearchClick: () -> Unit,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val isFavourite by viewModel.isFavourite.collectAsState()
    val isInWatchlist by viewModel.isInWatchlist.collectAsState()
    val recommendationsState by viewModel.recommendationsState.collectAsState()

    LaunchedEffect(id) {
        viewModel.loadMovieDetails(id)
    }

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) {
            viewModel.refreshCurrentMovieDetails()
        }
    }

    DetailsScreenScaffold(
        onBackClick = onBackClick,
        onSearchClick = onSearchClick
    ) { paddingValues ->
        when (val state = uiState) {
            is MovieDetailsState.Loading -> DetailsLoadingState()
            is MovieDetailsState.Error -> DetailsErrorState(resolveUiText(state.message).orEmpty())
            is MovieDetailsState.Success -> {
                val movie = state.movie
                val description = decodeHtml(movie.description)
                val hasPlaybackProgress = movie.playbackProgress?.time?.let { it > 0 } == true
                val categoryNames = state.categoryNames.take(4).joinToString(" • ")

                LazyColumn(modifier = Modifier.padding(paddingValues)) {
                    detailsBannerItem(movie.bannerUrl)
                    detailsBodyItem {
                        DetailsTitleBlock(
                            title = movie.title,
                            categoryNames = categoryNames
                        )
                        DetailsMetadataRow(
                            year = movie.year,
                            rate = movie.rate,
                            imdbRate = movie.imdb?.rate,
                            quality = movie.quality,
                            version = movie.version
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        DetailsPrimaryButton(
                            enabled = movie.available,
                            text = if (!movie.available) {
                                t("details.unavailable")
                            } else if (hasPlaybackProgress) {
                                t("details.continue")
                            } else {
                                t("details.play")
                            },
                            onClick = { if (movie.available) onPlayClick() }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        DetailsSecondaryButton(
                            text = t("common.play_from_beginning"),
                            enabled = movie.available,
                            onClick = { if (movie.available) onPlayFromStartClick() }
                        )

                        if (description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            ExpandableDescription(text = description)
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        DetailsActionsRow {
                            ActionIconButton(
                                icon = if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                label = t("details.favourites"),
                                onClick = { viewModel.toggleFavourite() }
                            )
                            ActionIconButton(
                                icon = if (isInWatchlist) Icons.Default.Check else Icons.Default.Add,
                                label = t("details.watchlist"),
                                onClick = { viewModel.toggleWatchlist() }
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                        DetailsRecommendationsSection(
                            recommendationsState = recommendationsState,
                            onItemClick = { item ->
                                if (item.contentType == "series") {
                                    onSeriesClick(item.id)
                                } else {
                                    onMovieClick(item.id)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
