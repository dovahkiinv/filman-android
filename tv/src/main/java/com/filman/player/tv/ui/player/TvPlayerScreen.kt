package com.filman.player.tv.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.filman.player.core.data.preferences.PlaybackSettingsStore
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.player.EpisodeNavigationTarget
import com.filman.player.core.presentation.player.NextContentState
import com.filman.player.core.presentation.player.RecommendationNavigationTarget
import com.filman.player.core.presentation.player.VideoPlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvPlayerScreen(
    viewModel: VideoPlayerViewModel,
    movieId: Int,
    seriesId: Int,
    season: Int,
    episodeId: Int,
    startFromBeginning: Boolean = false,
    onBackClick: () -> Unit,
    onNavigateToEpisode: (EpisodeNavigationTarget) -> Unit,
    onNavigateToRecommendation: (RecommendationNavigationTarget) -> Unit,
    onNavigateToSeries: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val playbackSettingsStore = remember(context) { PlaybackSettingsStore(context.applicationContext) }
    val player = viewModel.player
    val uiState by viewModel.uiState.collectAsState()
    val errorMessage = resolveUiText(uiState.errorMessage)
    val autoPlayNextEpisodeEnabled by playbackSettingsStore
        .observeAutoPlayNextEpisodeEnabled()
        .collectAsState(initial = playbackSettingsStore.isAutoPlayNextEpisodeEnabled())

    var showControls by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var isPlayWhenReady by remember { mutableStateOf(player.playWhenReady) }
    var playerPlaybackState by remember { mutableStateOf(player.playbackState) }
    var contentDuration by remember { mutableStateOf(0L) }
    var contentPosition by remember { mutableStateOf(0L) }
    var controlsActiveToken by remember { mutableStateOf(0) }
    var watchCreditsClicked by remember { mutableStateOf(false) }

    val controlsFocusRequester = remember { FocusRequester() }
    val seekBarFocusRequester = remember { FocusRequester() }
    val rootFocusRequester = remember { FocusRequester() }

    val timeToEnd = if (contentDuration > 0) contentDuration - contentPosition else Long.MAX_VALUE
    val showNextContentOverlay = uiState.nextContent != null && !watchCreditsClicked && (
        (uiState.nextContent is NextContentState.Episode && timeToEnd <= 120000L) ||
        (uiState.nextContent is NextContentState.RecommendedSeries && uiState.isEnded) ||
        (uiState.nextContent is NextContentState.MovieRecommendations && timeToEnd <= 120000L)
    )
    val shouldKeepScreenOn = isPlayWhenReady &&
        playerPlaybackState != Player.STATE_IDLE &&
        playerPlaybackState != Player.STATE_ENDED

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                isPlayWhenReady = playWhenReady
            }
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                contentPosition = newPosition.positionMs
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                playerPlaybackState = playbackState
                contentDuration = player.duration
                contentPosition = player.currentPosition
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // RESET ONLY ON NEW MOVIE/EPISODE
                watchCreditsClicked = false
                contentPosition = player.currentPosition
                contentDuration = player.duration
            }
        }

        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
        }
    }

    LaunchedEffect(player) {
        while (isActive) {
            val currentPos = player.currentPosition
            val duration = player.duration
            if (duration > 0) {
                contentPosition = currentPos
                contentDuration = duration
            }
            
            val tte = if (contentDuration > 0) contentDuration - contentPosition else Long.MAX_VALUE
            delay(if (tte < 150000L) 500 else 1000)
        }
    }

    DisposableEffect(activity, shouldKeepScreenOn) {
        val window = activity?.window
        if (window != null) {
            if (shouldKeepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(showControls, showNextContentOverlay) {
        if (showNextContentOverlay) {
            showControls = false
            return@LaunchedEffect
        }

        if (showControls) {
            try {
                controlsFocusRequester.requestFocus()
            } catch (e: Exception) {}
        } else {
            try {
                rootFocusRequester.requestFocus()
            } catch (e: Exception) {}
        }
    }

    LaunchedEffect(showControls, isPlaying, controlsActiveToken) {
        if (showControls && isPlaying) {
            delay(5000)
            showControls = false
        }
    }

    LaunchedEffect(movieId, seriesId, season, episodeId, startFromBeginning) {
        watchCreditsClicked = false
        viewModel.initializePlayback(
            movieId = movieId,
            seriesId = seriesId,
            season = season,
            episodeId = episodeId,
            startFromBeginning = startFromBeginning
        )
    }

    LaunchedEffect(uiState.isEnded, uiState.nextEpisodeTarget, autoPlayNextEpisodeEnabled, watchCreditsClicked) {
        if (uiState.isEnded && autoPlayNextEpisodeEnabled && !watchCreditsClicked) {
            uiState.nextEpisodeTarget?.let(onNavigateToEpisode)
        }
    }

    fun resolvedSeekUpperBound(): Long {
        val duration = player.duration.takeIf { it > 0L } ?: contentDuration
        return duration.takeIf { it > 0L } ?: Long.MAX_VALUE
    }

    fun seekToPosition(targetPositionMs: Long) {
        val upperBound = resolvedSeekUpperBound()
        val safeTargetPosition = if (upperBound == Long.MAX_VALUE) {
            targetPositionMs.coerceAtLeast(0L)
        } else {
            targetPositionMs.coerceIn(0L, upperBound)
        }

        player.seekTo(safeTargetPosition)
        contentPosition = safeTargetPosition
        controlsActiveToken++
    }

    fun seekBy(deltaMs: Long) {
        seekToPosition(contentPosition.coerceAtLeast(0L) + deltaMs)
    }

    fun exitPlayer() {
        viewModel.onPlayerScreenExited()
        onBackClick()
    }

    fun navigateToRecommendation(target: RecommendationNavigationTarget) {
        viewModel.onPlayerScreenExited()
        onNavigateToRecommendation(target)
    }

    fun navigateToSeries(seriesId: Int) {
        viewModel.onPlayerScreenExited()
        onNavigateToSeries(seriesId)
    }

    BackHandler {
        if (showNextContentOverlay) {
            watchCreditsClicked = true
        } else {
            exitPlayer()
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onPlayerScreenStarted()
                Lifecycle.Event.ON_STOP -> viewModel.onPlayerScreenStopped()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            viewModel.onPlayerScreenStarted()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    if (showNextContentOverlay) return@onKeyEvent false

                    val wasHidden = !showControls
                    showControls = true
                    controlsActiveToken++

                    if (wasHidden && (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                        return@onKeyEvent true
                    }
                }
                false
            }
    ) {
        AndroidView(
            factory = {
                PlayerView(context).apply {
                    this.player = viewModel.player
                    useController = false
                }
            },
            update = { playerView ->
                playerView.player = player
            },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = showControls && !showNextContentOverlay,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .padding(32.dp)
                        .align(Alignment.TopStart),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = ::exitPlayer
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, t("common.back"))
                    }
                    if (!uiState.title.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = uiState.title ?: "",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp, start = 64.dp, end = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (contentDuration > 0) {
                        TvPlayerSeekBar(
                            positionMs = contentPosition,
                            durationMs = contentDuration,
                            seekBarFocusRequester = seekBarFocusRequester,
                            controlsFocusRequester = controlsFocusRequester,
                            onSeekTo = ::seekToPosition
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatTime(contentPosition), style = MaterialTheme.typography.labelSmall)
                            Text(formatTime(contentDuration), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        if (uiState.currentEpisode != null) {
                            Button(
                                onClick = {
                                    uiState.previousEpisodeTarget?.let(onNavigateToEpisode)
                                },
                                modifier = Modifier.focusProperties {
                                    up = seekBarFocusRequester
                                },
                                enabled = uiState.previousEpisodeTarget != null
                            ) {
                                Text(t("player.previous"))
                            }
                        }

                        IconButton(
                            onClick = {
                                seekBy(-10000L)
                            },
                            modifier = Modifier
                                .focusProperties {
                                    up = seekBarFocusRequester
                                }
                                .progressiveSeek(
                                    onSeek = { deltaMs ->
                                        seekBy(-deltaMs)
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.FastRewind,
                                contentDescription = null
                            )
                        }

                        Button(
                            onClick = {
                                if (isPlaying) player.pause() else player.play()
                                controlsActiveToken++
                            },
                            modifier = Modifier
                                .focusRequester(controlsFocusRequester)
                                .focusProperties {
                                    up = seekBarFocusRequester
                                }
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) t("player.pause") else t("player.play")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isPlaying) t("player.pause") else t("player.play"))
                        }

                        IconButton(
                            onClick = {
                                viewModel.restartCurrentPlaybackFromBeginning()
                                contentPosition = 0L
                                controlsActiveToken++
                            },
                            modifier = Modifier
                                .focusProperties {
                                    up = seekBarFocusRequester
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = t("common.play_from_beginning")
                            )
                        }

                        IconButton(
                            onClick = {
                                seekBy(10000L)
                            },
                            modifier = Modifier
                                .focusProperties {
                                    up = seekBarFocusRequester
                                }
                                .progressiveSeek(
                                    onSeek = { deltaMs ->
                                        seekBy(deltaMs)
                                    }
                                )
                        ) {
                            Icon(Icons.Default.FastForward, null)
                        }

                        if (uiState.currentEpisode != null) {
                            Button(
                                onClick = {
                                    uiState.nextEpisodeTarget?.let(onNavigateToEpisode)
                                },
                                modifier = Modifier.focusProperties {
                                    up = seekBarFocusRequester
                                },
                                enabled = uiState.nextEpisodeTarget != null
                            ) {
                                Text(t("player.next"))
                            }
                        }
                    }
                }
            }
        }

        if (uiState.isLoading || !errorMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = errorMessage ?: t("player.preparing"),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!uiState.isLoading && !errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = viewModel::retryPlayback) {
                            Text(t("common.retry"))
                        }
                    }
                }
            }
        }

        if (showNextContentOverlay) {
            TvNextContentOverlay(
                nextContent = uiState.nextContent,
                isVisible = true,
                autoPlayNextEpisodeEnabled = autoPlayNextEpisodeEnabled,
                onWatchCredits = {
                    watchCreditsClicked = true
                },
                onPlayNext = {
                    when (val content = uiState.nextContent) {
                        is NextContentState.Episode -> {
                            uiState.nextEpisodeTarget?.let(onNavigateToEpisode)
                        }
                        is NextContentState.RecommendedSeries -> {
                            navigateToSeries(content.seriesId)
                        }
                        is NextContentState.MovieRecommendations -> {
                            content.items.firstOrNull()?.target?.let(::navigateToRecommendation)
                        }
                        null -> {}
                    }
                },
                onRecommendationClick = ::navigateToRecommendation,
                timeToEndMs = timeToEnd
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
