package com.filman.player.tv.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.player.NextContentState
import com.filman.player.core.presentation.player.PlayerRecommendationItem
import com.filman.player.core.presentation.player.RecommendationNavigationTarget
import kotlinx.coroutines.delay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvNextContentOverlay(
    nextContent: NextContentState?,
    isVisible: Boolean,
    autoPlayNextEpisodeEnabled: Boolean,
    onWatchCredits: () -> Unit,
    onPlayNext: () -> Unit,
    onRecommendationClick: (RecommendationNavigationTarget) -> Unit,
    timeToEndMs: Long = 0L
) {
    if (nextContent == null) return

    var creditsClicked by remember(isVisible) { mutableStateOf(false) }
    
    val nextEpisodeFocusRequester = remember { FocusRequester() }
    val recommendationFocusRequester = remember { FocusRequester() }
    val isEpisode = nextContent is NextContentState.Episode
    val isMovieRecommendations = nextContent is NextContentState.MovieRecommendations
    // Timer only starts in the last 15 seconds and only when auto play is enabled.
    val timerActive = isEpisode && autoPlayNextEpisodeEnabled && isVisible && timeToEndMs in 1L..15000L
    var timerTriggered by remember { mutableStateOf(false) }

    val progress by animateFloatAsState(
        targetValue = if (timerActive) 1f else 0f,
        animationSpec = tween(durationMillis = if (timerActive) 15000 else 0, easing = LinearEasing),
        label = "progress"
    )

    LaunchedEffect(isVisible, creditsClicked) {
        if (isVisible && !creditsClicked) {
            delay(100L)
            try {
                if (isMovieRecommendations) {
                    recommendationFocusRequester.requestFocus()
                } else {
                    nextEpisodeFocusRequester.requestFocus()
                }
            } catch (e: Exception) {}
        }
    }

    LaunchedEffect(timerActive) {
        if (timerActive && !timerTriggered) {
            delay(15000L)
            if (timerActive) {
                timerTriggered = true
                onPlayNext()
            }
        }
    }

    AnimatedVisibility(
        visible = isVisible && !creditsClicked,
        enter = fadeIn(animationSpec = tween(500)),
        exit = fadeOut(animationSpec = tween(500))
    ) {
        if (isMovieRecommendations) {
            TvMovieRecommendationsOverlay(
                recommendations = (nextContent as NextContentState.MovieRecommendations).items,
                recommendationFocusRequester = recommendationFocusRequester,
                onWatchCredits = {
                    creditsClicked = true
                    onWatchCredits()
                },
                onRecommendationClick = onRecommendationClick
            )
            return@AnimatedVisibility
        }

        val title = when (nextContent) {
            is NextContentState.Episode -> nextContent.title
            is NextContentState.RecommendedSeries -> nextContent.title
            is NextContentState.MovieRecommendations -> ""
        }
        val description = when (nextContent) {
            is NextContentState.Episode -> nextContent.description
            is NextContentState.RecommendedSeries -> nextContent.description
            is NextContentState.MovieRecommendations -> ""
        }
        val posterUrl = when (nextContent) {
            is NextContentState.Episode -> nextContent.posterUrl
            is NextContentState.RecommendedSeries -> nextContent.posterUrl
            is NextContentState.MovieRecommendations -> null
        }

        val subtleScale = ButtonDefaults.scale(focusedScale = 1.05f)

        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(400.dp)
                    .align(Alignment.CenterEnd)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.8f),
                                Color.Black.copy(alpha = 0.9f),
                                Color.Black
                            )
                        )
                    )
                    .padding(start = 32.dp, end = 48.dp, top = 48.dp, bottom = 48.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    Column(
                        modifier = Modifier.weight(1f, fill = false),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = if (isEpisode) t("player.next_episode") else t("home.section.recommended_series"),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.LightGray
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        AsyncImage(
                            model = posterUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(120.dp)
                                .height(180.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.LightGray,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                        ) {
                            Button(
                                onClick = {
                                    onPlayNext()
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .focusRequester(nextEpisodeFocusRequester),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                scale = subtleScale,
                                colors = ButtonDefaults.colors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black,
                                    focusedContainerColor = MaterialTheme.colorScheme.primary,
                                    focusedContentColor = Color.White
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isEpisode) t("player.next_episode") else t("details.play"),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }

                            if (isEpisode && timerActive) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clip(RoundedCornerShape(50))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(progress)
                                            .background(Color.White.copy(alpha = 0.3f))
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                creditsClicked = true
                                onWatchCredits()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            scale = subtleScale,
                            colors = ButtonDefaults.colors(
                                containerColor = Color.DarkGray,
                                contentColor = Color.White,
                                focusedContainerColor = Color.LightGray,
                                focusedContentColor = Color.Black
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = t("player.watch_credits"),
                                    style = MaterialTheme.typography.labelMedium
                                )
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
private fun TvMovieRecommendationsOverlay(
    recommendations: List<PlayerRecommendationItem>,
    recommendationFocusRequester: FocusRequester,
    onWatchCredits: () -> Unit,
    onRecommendationClick: (RecommendationNavigationTarget) -> Unit
) {
    val subtleScale = ButtonDefaults.scale(focusedScale = 1.05f)

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(480.dp)
                .align(Alignment.CenterEnd)
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.8f),
                            Color.Black.copy(alpha = 0.9f),
                            Color.Black
                        )
                    )
                )
                .padding(start = 32.dp, end = 48.dp, top = 48.dp, bottom = 48.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = t("home.section.recommended_movies"),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )

                recommendations.forEachIndexed { index, recommendation ->
                    Button(
                        onClick = { onRecommendationClick(recommendation.target) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .then(
                                if (index == 0) Modifier.focusRequester(recommendationFocusRequester)
                                else Modifier
                            ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        scale = subtleScale,
                        colors = ButtonDefaults.colors(
                            containerColor = Color.DarkGray.copy(alpha = 0.88f),
                            contentColor = Color.White,
                            focusedContainerColor = MaterialTheme.colorScheme.primary,
                            focusedContentColor = Color.White
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = recommendation.title,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (recommendation.isCollection) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = t("details.recommendations.collection_badge"),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = onWatchCredits,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    scale = subtleScale,
                    colors = ButtonDefaults.colors(
                        containerColor = Color.DarkGray,
                        contentColor = Color.White,
                        focusedContainerColor = Color.LightGray,
                        focusedContentColor = Color.Black
                    )
                ) {
                    Text(
                        text = t("player.watch_credits"),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
