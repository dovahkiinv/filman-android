package com.filman.player.tv.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.ArrowDropDown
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
import androidx.compose.ui.draw.alpha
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
import androidx.tv.material3.CompactCard
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.Surface
import androidx.tv.material3.StandardCardContainer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.details.SeriesDetailsState
import com.filman.player.core.presentation.details.SeriesDetailsViewModel
import com.filman.player.core.presentation.media.overlayQuality
import com.filman.player.core.presentation.media.overlayVersion
import com.filman.player.core.presentation.media.rememberBannerGradientStartColor
import com.filman.player.core.presentation.series.SeriesSelectionResolver
import com.filman.player.tv.ui.components.TvErrorState
import com.filman.player.tv.ui.components.TvExpandableDescription
import com.filman.player.tv.ui.components.TvPlaybackProgressBar
import com.filman.player.tv.ui.components.decodeHtml

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSeriesDetailsScreen(
    id: Int,
    viewModel: SeriesDetailsViewModel,
    refreshSignal: Int = 0,
    onPlayClick: (SeriesEpisodeView?) -> Unit,
    onPlayFromStartClick: (SeriesEpisodeView?) -> Unit,
    onBackClick: () -> Unit,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val isFavourite by viewModel.isFavourite.collectAsState()
    val isInWatchlist by viewModel.isInWatchlist.collectAsState()
    val selectedSeason by viewModel.selectedSeason.collectAsState()
    val selectedEpisodeId by viewModel.selectedEpisodeId.collectAsState()
    val recommendationsState by viewModel.recommendationsState.collectAsState()
    val showSeasonOverlay = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val playButtonFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    LaunchedEffect(id) {
        viewModel.loadSeriesDetails(id)
    }

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) {
            viewModel.refreshCurrentSeriesDetails()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (val state = uiState) {
            is SeriesDetailsState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(t("common.loading"), color = Color.White)
                }
            }

            is SeriesDetailsState.Error -> {
                TvErrorState(
                    message = resolveUiText(state.message).orEmpty(),
                    onPrimaryAction = viewModel::refreshCurrentSeriesDetails,
                    onSecondaryAction = onBackClick
                )
            }

            is SeriesDetailsState.Success -> {
                val series = state.series
                val gradientStartColor = rememberBannerGradientStartColor(series.bannerUrl)
                val categoryNames = state.categoryNames.joinToString(" • ")
                val sortedSeasons = series.seasons.toSortedMap(compareBy { it.toIntOrNull() ?: Int.MAX_VALUE })
                val activeSeason = selectedSeason?.takeIf { it in series.seasons.keys }
                val activeSeasonEpisodes = SeriesSelectionResolver.episodesForSeason(series, activeSeason)
                val activeEpisode = SeriesSelectionResolver.resolveSelectedEpisode(
                    series = series,
                    seasonKey = activeSeason,
                    selectedEpisodeId = selectedEpisodeId
                )
                val canPlayActiveEpisode = activeEpisode?.available == true
                val hasPlaybackProgress = activeEpisode?.playbackProgress?.time?.let { it > 0 } == true

                LaunchedEffect(series.id) {
                    withFrameNanos { }
                    withFrameNanos { }
                    runCatching { playButtonFocusRequester.requestFocus() }
                    withFrameNanos { }
                    runCatching { listState.scrollToItem(0, 0) }
                }

                AsyncImage(
                    model = series.bannerUrl,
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
                    contentPadding = PaddingValues(top = 60.dp, bottom = 48.dp)
                ) {
                    item {
                        androidx.tv.material3.IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.padding(start = 58.dp, end = 58.dp, bottom = 24.dp)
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
                            Column(modifier = Modifier.padding(horizontal = 58.dp).width(760.dp)) {
                            Text(
                                text = series.title,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 48.sp
                                ),
                                color = Color.White
                            )

                            com.filman.player.tv.ui.components.TvDetailsMetadataRow(
                                year = series.year,
                                rate = series.rate,
                                imdbRate = series.imdb?.rate?.toString(),
                                quality = series.overlayQuality(),
                                version = series.overlayVersion()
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
                                    text = series.year.toString(),
                                    color = Color.LightGray,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.width(32.dp))
                                Text(
                                    text = "★ ${series.rate}",
                                    color = Color(0xFFFFD700),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )

                                val imdbRate = series.imdb?.rate?.toString()?.trim()?.takeIf { it.isNotEmpty() }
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
                                    onClick = { activeEpisode?.let(onPlayClick) },
                                    enabled = canPlayActiveEpisode,
                                    modifier = Modifier.focusRequester(playButtonFocusRequester)
                                ) {
                                    Icon(Icons.Default.PlayArrow, null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        when {
                                            !series.available || activeEpisode?.available == false -> "Niedostepne"
                                            activeSeasonEpisodes.isEmpty() -> "Brak odcinkow"
                                            hasPlaybackProgress -> "Kontynuuj"
                                            else -> "Odtworz teraz"
                                        }
                                    )
                                }
                                Button(
                                    onClick = { activeEpisode?.let(onPlayFromStartClick) },
                                    enabled = canPlayActiveEpisode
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

                            if (activeEpisode != null) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "S${activeEpisode.season}:O${activeEpisode.episode} ${activeEpisode.title}",
                                    color = Color.LightGray,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            val description = decodeHtml(series.description.orEmpty())
                            if (description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(24.dp))
                                TvExpandableDescription(text = description, collapsedMaxLength = 300)
                            }
                        }
                        }
                    }

                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 58.dp, end = 58.dp, top = 48.dp, bottom = 16.dp)
                        ) {
                            Text(
                                text = "Sezon ${activeSeason ?: ""}",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )

                            if (sortedSeasons.size > 1) {
                                Spacer(modifier = Modifier.width(16.dp))
                                Button(onClick = { showSeasonOverlay.value = true }) {
                                    Text("Zmien sezon")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                            }
                        }
                    }

                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            contentPadding = PaddingValues(horizontal = 58.dp)
                        ) {
                            items(activeSeasonEpisodes, key = { it.id }) { episode ->
                                TvEpisodeCard(
                                    episode = episode,
                                    bannerUrl = series.bannerUrl,
                                    onPlayClick = {
                                        viewModel.selectEpisode(episode)
                                        onPlayClick(episode)
                                    }
                                )
                            }
                        }
                    }

                    item {
                        val mergedState = recommendationsState.mergedRecommendations()
                        if (mergedState.items.isNotEmpty()) {
                            Text(
                                text = t("details.recommendations.similar.title"),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                modifier = Modifier.padding(start = 58.dp, top = 48.dp, bottom = 16.dp),
                                color = Color.White
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                                contentPadding = PaddingValues(horizontal = 58.dp)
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

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black,
                                    0.03f to Color.Transparent,
                                    0.97f to Color.Transparent,
                                    1.0f to Color.Black
                                )
                            )
                        )
                )

                if (showSeasonOverlay.value) {
                    Dialog(
                        onDismissRequest = { showSeasonOverlay.value = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.85f))
                        ) {
                            LazyColumn(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(vertical = 48.dp)
                            ) {
                                items(sortedSeasons.keys.toList(), key = { it }) { seasonKey ->
                                    val isActive = seasonKey == selectedSeason
                                    Surface(
                                        onClick = {
                                            viewModel.selectSeason(seasonKey)
                                            showSeasonOverlay.value = false
                                        },
                                        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                                            containerColor = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent,
                                            contentColor = if (isActive) MaterialTheme.colorScheme.primary else Color.White
                                        ),
                                        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)),
                                        modifier = Modifier.width(200.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Sezon $seasonKey",
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                                                )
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
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvEpisodeCard(
    episode: SeriesEpisodeView,
    bannerUrl: String?,
    onPlayClick: () -> Unit
) {
    val cardModifier = Modifier
        .width(280.dp)
        .height(160.dp)

    if (episode.available) {
        CompactCard(
            onClick = onPlayClick,
            modifier = cardModifier,
            image = {
                TvEpisodeCardArtwork(
                    episode = episode,
                    bannerUrl = bannerUrl
                )
            },
            title = {
                Text(
                    text = "Odcinek ${episode.episode}: ${episode.title}",
                    modifier = Modifier.padding(8.dp)
                )
            }
        )
    } else {
        Surface(
            modifier = cardModifier.alpha(0.55f),
            shape = RoundedCornerShape(8.dp)
        ) {
            Box(contentAlignment = Alignment.BottomStart) {
                TvEpisodeCardArtwork(
                    episode = episode,
                    bannerUrl = bannerUrl
                )
                Text(
                    text = "Odcinek ${episode.episode}: ${episode.title}",
                    modifier = Modifier.padding(8.dp),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun TvEpisodeCardArtwork(
    episode: SeriesEpisodeView,
    bannerUrl: String?
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF222222))
    ) {
        AsyncImage(
            model = bannerUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.6f
        )

        if (!episode.available) {
            Text(
                text = t("details.unavailable"),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                color = Color.LightGray,
                style = MaterialTheme.typography.labelMedium
            )
        }

        TvPlaybackProgressBar(
            progressPercentage = episode.playbackProgress?.percentage,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .height(4.dp)
        )
    }
}
