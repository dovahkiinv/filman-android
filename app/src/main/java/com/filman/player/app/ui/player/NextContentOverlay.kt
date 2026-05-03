package com.filman.player.app.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.player.NextContentState
import com.filman.player.core.presentation.player.PlayerRecommendationItem
import com.filman.player.core.presentation.player.RecommendationNavigationTarget
import kotlinx.coroutines.delay

@Composable
fun NextContentOverlay(
    nextContent: NextContentState?,
    isVisible: Boolean,
    autoPlayNextEpisodeEnabled: Boolean,
    onWatchCredits: () -> Unit,
    onPlayNext: () -> Unit,
    onRecommendationClick: (RecommendationNavigationTarget) -> Unit
) {
    if (nextContent == null) return

    var creditsClicked by remember(isVisible) { mutableStateOf(false) }
    var timerRunning by remember(isVisible) { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (timerRunning) 1f else 0f,
        animationSpec = tween(durationMillis = if (timerRunning) 10000 else 0, easing = LinearEasing),
        label = "progress"
    )

    val isEpisode = nextContent is NextContentState.Episode
    val isMovieRecommendations = nextContent is NextContentState.MovieRecommendations

    val autoPlayCountdownEnabled = isEpisode && autoPlayNextEpisodeEnabled

    LaunchedEffect(isVisible, creditsClicked, autoPlayCountdownEnabled) {
        if (isVisible && !creditsClicked && autoPlayCountdownEnabled) {
            timerRunning = true
            delay(10000L) // 10 seconds timer
            if (timerRunning) {
                onPlayNext()
            }
        } else {
            timerRunning = false
        }
    }

    AnimatedVisibility(
        visible = isVisible && !creditsClicked,
        enter = fadeIn(animationSpec = tween(500)),
        exit = fadeOut(animationSpec = tween(500))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.8f))
        ) {
            if (isMovieRecommendations) {
                MovieRecommendationsOverlay(
                    recommendations = (nextContent as NextContentState.MovieRecommendations).items,
                    onWatchCredits = {
                        creditsClicked = true
                        onWatchCredits()
                    },
                    onRecommendationClick = onRecommendationClick,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(24.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(32.dp)
                ) {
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

                    Row(
                        modifier = Modifier
                            .width(480.dp)
                            .background(Color.DarkGray.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AsyncImage(
                            model = posterUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .width(120.dp)
                                .height(180.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            contentScale = ContentScale.Crop
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isEpisode) t("player.next_episode") else t("home.section.recommended_series"),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.LightGray
                            )
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (description.isNotBlank()) {
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        timerRunning = false
                                        creditsClicked = true
                                        onWatchCredits()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.DarkGray,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(t("player.watch_credits"))
                                }

                                Box(modifier = Modifier.height(40.dp)) {
                                    Button(
                                        onClick = {
                                            timerRunning = false
                                            onPlayNext()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color.Black
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.Black
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (isEpisode) t("player.next_episode") else t("details.play"),
                                            color = Color.Black
                                        )
                                    }

                                    if (autoPlayCountdownEnabled && timerRunning) {
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clip(RoundedCornerShape(50))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(progress)
                                                    .background(Color.Black.copy(alpha = 0.2f))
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

@Composable
private fun MovieRecommendationsOverlay(
    recommendations: List<PlayerRecommendationItem>,
    onWatchCredits: () -> Unit,
    onRecommendationClick: (RecommendationNavigationTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(620.dp)
            .background(Color.DarkGray.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = t("home.section.recommended_movies"),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = recommendations,
                key = { recommendation ->
                    "${recommendation.target.contentType}:${recommendation.target.id}:${recommendation.isCollection}"
                }
            ) { recommendation ->
                MovieRecommendationCard(
                    recommendation = recommendation,
                    modifier = Modifier.width(184.dp),
                    onClick = { onRecommendationClick(recommendation.target) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(
                onClick = onWatchCredits,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.DarkGray,
                    contentColor = Color.White
                )
            ) {
                Text(t("player.watch_credits"))
            }
        }
    }
}

@Composable
private fun MovieRecommendationCard(
    recommendation: PlayerRecommendationItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(Color(0xFF1B1B1B))
        ) {
            AsyncImage(
                model = recommendation.posterUrl,
                contentDescription = recommendation.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            if (recommendation.isCollection) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = t("details.recommendations.collection_badge"),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        Text(
            text = recommendation.title,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
