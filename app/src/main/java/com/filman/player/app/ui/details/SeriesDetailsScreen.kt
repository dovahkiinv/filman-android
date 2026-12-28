package com.filman.player.app.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.filman.player.app.ui.components.PlaybackProgressBar
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.details.SeriesDetailsState
import com.filman.player.core.presentation.details.SeriesDetailsViewModel
import com.filman.player.core.presentation.series.SeriesSelectionResolver

@Composable
fun SeriesDetailsScreen(
    id: Int,
    viewModel: SeriesDetailsViewModel,
    refreshSignal: Int,
    onBackClick: () -> Unit,
    onPlayClick: (SeriesEpisodeView?) -> Unit,
    onPlayFromStartClick: (SeriesEpisodeView?) -> Unit,
    onSearchClick: () -> Unit,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val isFavourite by viewModel.isFavourite.collectAsState()
    val isInWatchlist by viewModel.isInWatchlist.collectAsState()
    val selectedSeason by viewModel.selectedSeason.collectAsState()
    val selectedEpisodeId by viewModel.selectedEpisodeId.collectAsState()
    val recommendationsState by viewModel.recommendationsState.collectAsState()
    val showSeasonOverlay = remember { androidx.compose.runtime.mutableStateOf(false) }

    LaunchedEffect(id) {
        viewModel.loadSeriesDetails(id)
    }

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) {
            viewModel.refreshCurrentSeriesDetails()
        }
    }

    DetailsScreenScaffold(
        onBackClick = onBackClick,
        onSearchClick = onSearchClick
    ) { paddingValues ->
        when (val state = uiState) {
            is SeriesDetailsState.Loading -> DetailsLoadingState()
            is SeriesDetailsState.Error -> DetailsErrorState(resolveUiText(state.message).orEmpty())
            is SeriesDetailsState.Success -> {
                val series = state.series
                val activeSeason = selectedSeason?.takeIf { it in series.seasons.keys }
                val activeSeasonEpisodes = SeriesSelectionResolver.episodesForSeason(series, activeSeason)
                val activeEpisode = SeriesSelectionResolver.resolveSelectedEpisode(
                    series = series,
                    seasonKey = activeSeason,
                    selectedEpisodeId = selectedEpisodeId
                )
                val description = decodeHtml(
                    activeEpisode?.description?.takeIf { !it.isNullOrBlank() }
                        ?: series.description.orEmpty()
                )
                val currentEpisodeLabel = activeEpisode?.let {
                    "S${it.season}:O${it.episode} ${it.title}"
                }
                val categoryNames = state.categoryNames.take(4).joinToString(" • ")
                val canPlayActiveEpisode = activeEpisode?.available == true
                val hasPlaybackProgress = activeEpisode?.playbackProgress?.time?.let { it > 0 } == true

                LazyColumn(modifier = Modifier.padding(paddingValues)) {
                    detailsBannerItem(series.bannerUrl)
                    detailsBodyItem {
                        DetailsTitleBlock(
                            title = series.title,
                            categoryNames = categoryNames
                        )
                        DetailsMetadataRow(
                            year = series.year,
                            rate = series.rate,
                            imdbRate = series.imdb?.rate,
                            quality = series.quality,
                            version = series.version
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        DetailsPrimaryButton(
                            enabled = canPlayActiveEpisode,
                            text = if (!series.available || activeEpisode?.available == false) {
                                t("details.unavailable")
                            } else if (activeSeasonEpisodes.isEmpty()) {
                                t("details.no_episodes")
                            } else if (hasPlaybackProgress) {
                                t("details.continue")
                            } else {
                                t("details.play")
                            },
                            onClick = {
                                if (canPlayActiveEpisode) {
                                    activeEpisode?.let(viewModel::selectEpisode)
                                    onPlayClick(activeEpisode)
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        DetailsSecondaryButton(
                            text = t("common.play_from_beginning"),
                            enabled = canPlayActiveEpisode,
                            onClick = {
                                if (canPlayActiveEpisode) {
                                    activeEpisode?.let(viewModel::selectEpisode)
                                    onPlayFromStartClick(activeEpisode)
                                }
                            }
                        )

                        if (!currentEpisodeLabel.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = currentEpisodeLabel,
                                color = Color.Gray,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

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
                        DetailsTabbedSection(
                            tabs = listOf(
                                t("details.episodes"),
                                t("details.recommendations.similar.title")
                            )
                        ) { selectedTabIndex, _ ->
                            when (selectedTabIndex) {
                                0 -> EpisodesTabContent(
                                    seasons = series.seasons,
                                    selectedSeason = selectedSeason,
                                    selectedEpisodeId = selectedEpisodeId,
                                    onSeasonPickerClick = { showSeasonOverlay.value = true },
                                    onSeasonSelected = viewModel::selectSeason,
                                    onEpisodeClick = { episode ->
                                        if (episode.available) {
                                            viewModel.selectEpisode(episode)
                                            onPlayClick(episode)
                                        }
                                    },
                                    onMarkAsWatched = { viewModel.markAsWatched(it) }
                                )

                                else -> {
                                    DetailsRecommendationsContent(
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
        }
    }

    if (showSeasonOverlay.value) {
        SeasonOverlay(
            seasonKeys = when (val state = uiState) {
                is SeriesDetailsState.Success -> state.series.seasons.keys.toList()
                    .sortedBy { it.toIntOrNull() ?: 0 }
                else -> emptyList()
            },
            selectedSeason = selectedSeason,
            onDismiss = { showSeasonOverlay.value = false },
            onSeasonSelected = { seasonKey ->
                viewModel.selectSeason(seasonKey)
                showSeasonOverlay.value = false
            }
        )
    }
}

@Composable
private fun EpisodesTabContent(
    seasons: Map<String, List<SeriesEpisodeView>>,
    selectedSeason: String?,
    selectedEpisodeId: Int?,
    onSeasonPickerClick: () -> Unit,
    onSeasonSelected: (String) -> Unit,
    onEpisodeClick: (SeriesEpisodeView) -> Unit,
    onMarkAsWatched: (Int) -> Unit
) {
    val sortedSeasonKeys = remember(seasons) {
        seasons.keys.toList().sortedBy { it.toIntOrNull() ?: 0 }
    }
    val activeSeason = selectedSeason
        ?.takeIf { it in seasons.keys }
        ?: sortedSeasonKeys.firstOrNull()
        ?: "1"
    val episodes = seasons[activeSeason] ?: emptyList()

    LaunchedEffect(activeSeason, selectedSeason, sortedSeasonKeys) {
        if (selectedSeason != activeSeason && sortedSeasonKeys.isNotEmpty()) {
            onSeasonSelected(activeSeason)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (seasons.size > 1) {
            Text(
                text = t("details.seasons"),
                style = MaterialTheme.typography.labelMedium,
                color = Color.Gray
            )
            SeasonPickerButton(
                seasonLabel = t("details.season_number", activeSeason),
                onClick = onSeasonPickerClick
            )
        }

        Text(
            text = t("details.episodes_for_season", activeSeason),
            style = MaterialTheme.typography.labelMedium,
            color = Color.Gray
        )

        if (episodes.isEmpty()) {
            DetailsEmptyStateMessage(message = t("details.no_episodes"))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                episodes.forEach { episode ->
                    EpisodeListItem(
                        episode = episode,
                        isSelected = episode.id == selectedEpisodeId,
                        onEpisodeClick = onEpisodeClick,
                        onMarkAsWatched = onMarkAsWatched
                    )
                }
            }
        }
    }
}

@Composable
private fun SeasonPickerButton(
    seasonLabel: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val backgroundColor = if (isPressed) Color(0xFFC9C9C9) else Color(0xFF3A3A3A)
    val contentColor = if (isPressed) Color.Black else Color.White

    Button(
        onClick = onClick,
        shape = RoundedCornerShape(2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = backgroundColor,
            contentColor = contentColor
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = seasonLabel,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                textAlign = TextAlign.Center
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = contentColor
            )
        }
    }
}

@Composable
private fun SeasonOverlay(
    seasonKeys: List<String>,
    selectedSeason: String?,
    onDismiss: () -> Unit,
    onSeasonSelected: (String) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.85f))
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 96.dp),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                items(seasonKeys, key = { it }) { seasonKey ->
                    val isActive = seasonKey == selectedSeason
                    Text(
                        text = t("details.season_number", seasonKey),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.clickable { onSeasonSelected(seasonKey) }
                    )
                }
            }

            Surface(
                onClick = onDismiss,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
                shape = CircleShape,
                color = Color.White,
                contentColor = Color.Black,
                shadowElevation = 10.dp
            ) {
                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = t("details.close_seasons"),
                        tint = Color.Black,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeListItem(
    episode: SeriesEpisodeView,
    isSelected: Boolean,
    onEpisodeClick: (SeriesEpisodeView) -> Unit,
    onMarkAsWatched: (Int) -> Unit
) {
    val isPlayable = episode.available
    val shape = RoundedCornerShape(10.dp)
    val containerColor = if (isSelected) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Transparent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 1.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = shape
            )
            .alpha(if (isPlayable) 1f else 0.55f)
            .clickable(enabled = isPlayable) { onEpisodeClick(episode) }
    ) {
        ListItem(
            headlineContent = { Text(episode.title, color = Color.White) },
            supportingContent = {
                Column {
                    Text(t("details.episode_number", episode.episode), color = Color.Gray)
                    val episodeDescription = decodeHtml(episode.description.orEmpty())
                    if (episodeDescription.isNotBlank()) {
                        ExpandableDescription(
                            text = episodeDescription,
                            collapsedMaxLength = 50
                        )
                    }
                }
            },
            leadingContent = {
                IconButton(
                    onClick = { onEpisodeClick(episode) },
                    enabled = isPlayable
                ) {
                    Icon(
                        imageVector = when {
                            !isPlayable -> Icons.Filled.Lock
                            else -> Icons.Filled.PlayArrow
                        },
                        contentDescription = null,
                        tint = when {
                            !isPlayable -> Color.Gray
                            else -> Color.Gray
                        }
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ListItemDefaults.colors(containerColor = containerColor)
        )

        PlaybackProgressBar(
            progressPercentage = episode.playbackProgress?.percentage,
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                .fillMaxWidth(),
            barHeight = 4.dp,
            trackAlpha = 0.28f
        )
    }
}
