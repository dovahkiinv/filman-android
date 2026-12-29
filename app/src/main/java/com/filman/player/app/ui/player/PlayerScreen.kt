package com.filman.player.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.cast.MediaRouteButtonFactory
import androidx.media3.common.DeviceInfo
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.mediarouter.app.MediaRouteButton
import com.filman.player.core.data.preferences.PlaybackSettingsStore
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.player.EpisodeNavigationTarget
import com.filman.player.core.presentation.player.NextContentState
import com.filman.player.core.presentation.player.PLAYBACK_QUALITY_AUTO
import com.filman.player.core.presentation.player.RecommendationNavigationTarget
import com.filman.player.core.presentation.player.VideoPlayerViewModel
import com.filman.player.core.presentation.player.playbackQualityOptions
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: VideoPlayerViewModel,
    movieId: Int,
    seriesId: Int,
    season: Int,
    episodeId: Int,
    startFromBeginning: Boolean = false,
    isLandscapeMode: Boolean,
    onOrientationToggle: () -> Unit,
    onBackClick: () -> Unit,
    onNavigateToEpisode: (EpisodeNavigationTarget) -> Unit,
    onNavigateToRecommendation: (RecommendationNavigationTarget) -> Unit,
    onNavigateToSeries: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val playbackSettingsStore = remember(context) { PlaybackSettingsStore(context.applicationContext) }
    val player = viewModel.player
    val uiState by viewModel.uiState.collectAsState()
    val errorMessage = resolveUiText(uiState.errorMessage)
    val autoPlayNextEpisodeEnabled by playbackSettingsStore
        .observeAutoPlayNextEpisodeEnabled()
        .collectAsState(initial = playbackSettingsStore.isAutoPlayNextEpisodeEnabled())
    var isRemotePlayback by remember(player) {
        mutableStateOf(player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE)
    }
    var showCastButton by remember { mutableStateOf(true) }
    var isTopBarVisible by remember { mutableStateOf(false) }
    var arePlayerControlsVisible by remember { mutableStateOf(false) }
    var topBarVisibilityToken by remember { mutableIntStateOf(0) }

    var contentDuration by remember { mutableStateOf(0L) }
    var contentPosition by remember { mutableStateOf(0L) }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var watchCreditsClicked by remember { mutableStateOf(false) }
    val previousEpisodeLabel = t("player.previous")
    val nextEpisodeLabel = t("player.next")

    LaunchedEffect(uiState.currentEpisode?.id) {
        watchCreditsClicked = false
    }
    LaunchedEffect(uiState.isEnded, uiState.nextEpisodeTarget, autoPlayNextEpisodeEnabled, watchCreditsClicked) {
        if (uiState.isEnded && autoPlayNextEpisodeEnabled && !watchCreditsClicked) {
            uiState.nextEpisodeTarget?.let(onNavigateToEpisode)
        }
    }
    val showNextContentOverlay = uiState.nextContent != null && !watchCreditsClicked && (
        (uiState.nextContent is NextContentState.Episode && contentDuration > 0L && (contentDuration - contentPosition) <= 15000L) ||
        (uiState.nextContent is NextContentState.RecommendedSeries && uiState.isEnded) ||
        (uiState.nextContent is NextContentState.MovieRecommendations && contentDuration > 0L && (contentDuration - contentPosition) <= 120000L)
    )

    LaunchedEffect(isPlaying, player) {
        while (isPlaying) {
            contentPosition = player.currentPosition
            contentDuration = player.duration
            delay(1000)
        }
    }

    fun revealTopBar() {
        isTopBarVisible = true
        topBarVisibilityToken++
    }

    LaunchedEffect(movieId, seriesId, season, episodeId, startFromBeginning) {
        viewModel.initializePlayback(
            movieId = movieId,
            seriesId = seriesId,
            season = season,
            episodeId = episodeId,
            startFromBeginning = startFromBeginning
        )
    }

    LaunchedEffect(isTopBarVisible, topBarVisibilityToken) {
        if (isTopBarVisible) {
            delay(3000)
            isTopBarVisible = false
        }
    }

    DisposableEffect(activity) {
        val currentActivity = activity
        if (currentActivity == null) {
            onDispose { }
        } else {
            val window = currentActivity.window
            val decorView = window.decorView
            val insetsController = WindowInsetsControllerCompat(window, window.decorView).apply {
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }

            ViewCompat.setOnApplyWindowInsetsListener(decorView) { _, insets ->
                if (insets.isVisible(WindowInsetsCompat.Type.statusBars())) {
                    revealTopBar()
                }
                insets
            }

            onDispose {
                ViewCompat.setOnApplyWindowInsetsListener(decorView, null)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) {
                isRemotePlayback = deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE
            }
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }

        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.pause()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = {
                PlayerView(context).apply {
                    this.player = player
                    useController = true
                    controllerAutoShow = true
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { visibility ->
                            arePlayerControlsVisible = visibility == View.VISIBLE
                        }
                    )
                    arePlayerControlsVisible = isControllerFullyVisible
                }
            },
            update = { playerView ->
                playerView.player = player
                applyPlayerControlLayout(
                    playerView = playerView,
                    showEpisodeNavigation = uiState.currentEpisode != null && !showNextContentOverlay,
                    previousLabel = previousEpisodeLabel,
                    nextLabel = nextEpisodeLabel,
                    previousEnabled = uiState.previousEpisodeTarget != null,
                    nextEnabled = uiState.nextEpisodeTarget != null,
                    onPreviousClick = { uiState.previousEpisodeTarget?.let(onNavigateToEpisode) },
                    onNextClick = { uiState.nextEpisodeTarget?.let(onNavigateToEpisode) },
                    qualityOptions = playbackQualityOptions(uiState.availablePlaybackQualities),
                    selectedQuality = uiState.selectedPlaybackQuality,
                    onQualitySelected = viewModel::selectPlaybackQuality
                )
                playerView.post {
                    applyPlayerControlLayout(
                        playerView = playerView,
                        showEpisodeNavigation = uiState.currentEpisode != null && !showNextContentOverlay,
                        previousLabel = previousEpisodeLabel,
                        nextLabel = nextEpisodeLabel,
                        previousEnabled = uiState.previousEpisodeTarget != null,
                        nextEnabled = uiState.nextEpisodeTarget != null,
                        onPreviousClick = { uiState.previousEpisodeTarget?.let(onNavigateToEpisode) },
                        onNextClick = { uiState.nextEpisodeTarget?.let(onNavigateToEpisode) },
                        qualityOptions = playbackQualityOptions(uiState.availablePlaybackQualities),
                        selectedQuality = uiState.selectedPlaybackQuality,
                        onQualitySelected = viewModel::selectPlaybackQuality
                    )
                }

                arePlayerControlsVisible = playerView.isControllerFullyVisible
            },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = isTopBarVisible || arePlayerControlsVisible,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            enter = slideInVertically(initialOffsetY = { -it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it / 2 }) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                if (!uiState.title.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 64.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = uiState.title.orEmpty(),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier.align(Alignment.TopStart),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = t("player.exit"),
                            tint = Color.White
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.72f)
                    ) {
                        IconButton(
                            onClick = { viewModel.restartCurrentPlaybackFromBeginning() }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = t("common.play_from_beginning"),
                                tint = Color.White
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.72f)
                    ) {
                        IconButton(onClick = onOrientationToggle) {
                            Icon(
                                imageVector = Icons.Filled.ScreenRotation,
                                contentDescription = if (isLandscapeMode) {
                                    t("player.orientation_portrait")
                                } else {
                                    t("player.orientation_landscape")
                                },
                                tint = Color.White
                            )
                        }
                    }

                    if (showCastButton) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.72f)
                        ) {
                            AndroidView(
                                factory = {
                                    val routeButtonContext = ContextThemeWrapper(
                                        context,
                                        androidx.appcompat.R.style.Theme_AppCompat
                                    )

                                    MediaRouteButton(routeButtonContext).apply {
                                        val isConfigured = runCatching {
                                            MediaRouteButtonFactory.setUpMediaRouteButton(
                                                routeButtonContext,
                                                this
                                            )
                                            setAlwaysVisible(true)
                                            setBackgroundColor(AndroidColor.TRANSPARENT)
                                        }.isSuccess

                                        if (!isConfigured) {
                                            post { showCastButton = false }
                                        }
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }
                }
            }
        }

        if (uiState.isLoading || !errorMessage.isNullOrBlank()) {
            Surface(
                modifier = Modifier.align(Alignment.Center),
                color = Color.Black.copy(alpha = 0.72f),
                shape = MaterialTheme.shapes.medium
            ) {
                Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = errorMessage ?: t("player.preparing"),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!uiState.isLoading && !errorMessage.isNullOrBlank()) {
                            TextButton(onClick = viewModel::retryPlayback) {
                                Text(t("common.retry"))
                            }
                        }
                    }
                }
            }
        }

        if (isRemotePlayback) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                color = Color.Black.copy(alpha = 0.74f),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    text = t("player.remote_playback"),
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        if (showNextContentOverlay) {
            NextContentOverlay(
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
                            onNavigateToSeries(content.seriesId)
                        }
                        is NextContentState.MovieRecommendations -> {
                            content.items.firstOrNull()?.target?.let(onNavigateToRecommendation)
                        }
                        null -> {}
                    }
                },
                onRecommendationClick = onNavigateToRecommendation
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun applyPlayerControlLayout(
    playerView: PlayerView,
    showEpisodeNavigation: Boolean,
    previousLabel: String,
    nextLabel: String,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    qualityOptions: List<String>,
    selectedQuality: String,
    onQualitySelected: (String) -> Unit
) {
    playerView.setShowPreviousButton(false)
    playerView.setShowNextButton(false)
    updateEpisodeNavigationControls(
        playerView = playerView,
        isVisible = showEpisodeNavigation,
        previousLabel = previousLabel,
        nextLabel = nextLabel,
        previousEnabled = previousEnabled,
        nextEnabled = nextEnabled,
        onPreviousClick = onPreviousClick,
        onNextClick = onNextClick
    )
    updateQualityControl(
        playerView = playerView,
        qualityOptions = qualityOptions,
        selectedQuality = selectedQuality,
        onQualitySelected = onQualitySelected
    )
}

private fun updateEpisodeNavigationControls(
    playerView: PlayerView,
    isVisible: Boolean,
    previousLabel: String,
    nextLabel: String,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit
) {
    val bottomBar = playerView.findViewById<FrameLayout>(androidx.media3.ui.R.id.exo_bottom_bar) ?: return
    val timeView = playerView.findViewById<View>(androidx.media3.ui.R.id.exo_time)
    val basicControls = playerView.findViewById<View>(androidx.media3.ui.R.id.exo_basic_controls)
    val context = playerView.context

    val row = (bottomBar.findViewWithTag<LinearLayout>(EPISODE_NAV_ROW_TAG))
        ?: createEpisodeNavigationRow(
            context = context,
            previousLabel = previousLabel,
            nextLabel = nextLabel
        ).also { bottomBar.addView(it) }
    val previousView = row.findViewWithTag<TextView>(EPISODE_NAV_PREVIOUS_TAG) ?: return
    val nextView = row.findViewWithTag<TextView>(EPISODE_NAV_NEXT_TAG) ?: return
    (row.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
        val targetBottomMargin = if (isVisible) context.dp(34) else 0
        if (params.bottomMargin != targetBottomMargin) {
            params.bottomMargin = targetBottomMargin
            row.layoutParams = params
        }
    }

    updateBottomBarLayout(
        context = context,
        bottomBar = bottomBar,
        timeView = timeView,
        basicControls = basicControls,
        showEpisodeNavigation = isVisible
    )

    row.visibility = if (isVisible) View.VISIBLE else View.GONE

    previousView.text = previousLabel
    previousView.isEnabled = previousEnabled
    previousView.alpha = if (previousEnabled) 1f else 0.45f
    previousView.setOnClickListener { if (previousEnabled) onPreviousClick() }

    nextView.text = nextLabel
    nextView.isEnabled = nextEnabled
    nextView.alpha = if (nextEnabled) 1f else 0.45f
    nextView.setOnClickListener { if (nextEnabled) onNextClick() }
}

private fun updateQualityControl(
    playerView: PlayerView,
    qualityOptions: List<String>,
    selectedQuality: String,
    onQualitySelected: (String) -> Unit
) {
    val basicControls = playerView.findViewById<ViewGroup>(androidx.media3.ui.R.id.exo_basic_controls) ?: return
    val context = playerView.context
    val settingsView = basicControls.findViewById<View>(androidx.media3.ui.R.id.exo_settings)
    val qualityView = (basicControls.findViewWithTag<TextView>(QUALITY_BUTTON_TAG))
        ?: createQualitySelectionTextView(context).also { qualityButton ->
            val insertIndex = settingsView
                ?.let(basicControls::indexOfChild)
                ?.takeIf { it >= 0 }
                ?: basicControls.childCount
            basicControls.addView(qualityButton, insertIndex)
        }

    syncQualityControlLayout(
        context = context,
        qualityView = qualityView,
        settingsView = settingsView
    )

    qualityView.text = playbackQualityButtonLabel(
        selectedQuality = selectedQuality,
        qualityOptions = qualityOptions
    )
    qualityView.visibility = View.VISIBLE
    qualityView.alpha = 1f
    qualityView.setOnClickListener {
        if (qualityOptions.size <= 1) {
            return@setOnClickListener
        }

        PopupMenu(context, qualityView).apply {
            qualityOptions.forEachIndexed { index, quality ->
                menu.add(Menu.NONE, index, index, playbackQualityLabelValue(quality))
            }
            setOnMenuItemClickListener { menuItem ->
                qualityOptions.getOrNull(menuItem.itemId)?.let(onQualitySelected)
                true
            }
            show()
        }
    }
}

private fun createEpisodeNavigationRow(
    context: Context,
    previousLabel: String,
    nextLabel: String
): LinearLayout {
    val row = LinearLayout(context).apply {
        tag = EPISODE_NAV_ROW_TAG
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        clipToPadding = false
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply {
            bottomMargin = 0
        }
    }

    row.addView(
        createEpisodeNavigationTextView(context, previousLabel).apply {
            tag = EPISODE_NAV_PREVIOUS_TAG
        }
    )
    row.addView(
        createEpisodeNavigationTextView(context, nextLabel).apply {
            tag = EPISODE_NAV_NEXT_TAG
        }
    )
    return row
}

private fun createEpisodeNavigationTextView(context: Context, label: String): TextView {
    return TextView(context).apply {
        text = label
        setTextColor(AndroidColor.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(context.dp(8), context.dp(2), context.dp(8), context.dp(2))
        background = null
        isClickable = true
        isFocusable = false
        includeFontPadding = false
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            marginStart = context.dp(8)
            marginEnd = context.dp(8)
        }
    }
}

private fun createQualitySelectionTextView(context: Context): TextView {
    return TextView(context).apply {
        tag = QUALITY_BUTTON_TAG
        setTextColor(AndroidColor.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        typeface = Typeface.DEFAULT_BOLD
        minHeight = context.dp(QUALITY_BUTTON_FALLBACK_MIN_HEIGHT_DP)
        setPadding(
            context.dp(QUALITY_BUTTON_HORIZONTAL_PADDING_DP),
            0,
            context.dp(QUALITY_BUTTON_HORIZONTAL_PADDING_DP),
            0
        )
        background = null
        isClickable = true
        isFocusable = false
        includeFontPadding = false
        gravity = Gravity.CENTER
        maxLines = 1
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            context.dp(QUALITY_BUTTON_FALLBACK_MIN_HEIGHT_DP)
        ).apply {
            gravity = Gravity.CENTER_VERTICAL
            marginStart = context.dp(CONTROL_ITEM_HORIZONTAL_MARGIN_DP)
            marginEnd = context.dp(CONTROL_ITEM_HORIZONTAL_MARGIN_DP)
        }
    }
}

private fun updateBottomBarLayout(
    context: Context,
    bottomBar: FrameLayout,
    timeView: View?,
    basicControls: View?,
    showEpisodeNavigation: Boolean
) {
    val defaultHeight = context.resources.getDimensionPixelSize(androidx.media3.ui.R.dimen.exo_styled_bottom_bar_height)
    val expandedHeight = context.dp(86)
    val movieBottomBarHeight = context.dp(MOVIE_BOTTOM_BAR_HEIGHT_DP)
    (bottomBar.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
        val targetHeight = if (showEpisodeNavigation) expandedHeight else movieBottomBarHeight
        if (params.height != targetHeight) {
            params.height = targetHeight
            bottomBar.layoutParams = params
        }
    }

    updateBottomBarChildLayout(
        context = context,
        view = timeView,
        gravity = if (showEpisodeNavigation) (Gravity.BOTTOM or Gravity.START) else (Gravity.CENTER_VERTICAL or Gravity.START),
        topMargin = 0,
        bottomMargin = if (showEpisodeNavigation) context.dp(SERIES_TIMER_BOTTOM_MARGIN_DP) else 0
    )
    updateBottomBarChildLayout(
        context = context,
        view = basicControls,
        gravity = if (showEpisodeNavigation) (Gravity.BOTTOM or Gravity.END) else (Gravity.CENTER_VERTICAL or Gravity.END),
        topMargin = 0,
        bottomMargin = if (showEpisodeNavigation) context.dp(SERIES_CONTROLS_BOTTOM_MARGIN_DP) else 0
    )
}

private fun syncQualityControlLayout(
    context: Context,
    qualityView: TextView,
    settingsView: View?
) {
    val settingsLayoutParams = settingsView?.layoutParams as? LinearLayout.LayoutParams
    val targetHeight = settingsView?.layoutParams?.height
        ?.takeIf { it > 0 }
        ?: settingsView?.minimumHeight
            ?.takeIf { it > 0 }
        ?: context.dp(QUALITY_BUTTON_FALLBACK_MIN_HEIGHT_DP)
    val targetMinHeight = settingsView?.minimumHeight
        ?.takeIf { it > 0 }
        ?: targetHeight
    val targetPaddingStart = settingsView?.paddingStart ?: context.dp(QUALITY_BUTTON_HORIZONTAL_PADDING_DP)
    val targetPaddingTop = settingsView?.paddingTop ?: 0
    val targetPaddingEnd = settingsView?.paddingEnd ?: context.dp(QUALITY_BUTTON_HORIZONTAL_PADDING_DP)
    val targetPaddingBottom = settingsView?.paddingBottom ?: 0
    val targetLayoutParams = (qualityView.layoutParams as? LinearLayout.LayoutParams)
        ?: LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            targetHeight
        )
    var changed = false

    if (qualityView.minHeight != targetMinHeight) {
        qualityView.minHeight = targetMinHeight
        changed = true
    }
    if (
        qualityView.paddingStart != targetPaddingStart ||
        qualityView.paddingTop != targetPaddingTop ||
        qualityView.paddingEnd != targetPaddingEnd ||
        qualityView.paddingBottom != targetPaddingBottom
    ) {
        qualityView.setPaddingRelative(
            targetPaddingStart,
            targetPaddingTop,
            targetPaddingEnd,
            targetPaddingBottom
        )
        changed = true
    }
    if (targetLayoutParams.width != ViewGroup.LayoutParams.WRAP_CONTENT) {
        targetLayoutParams.width = ViewGroup.LayoutParams.WRAP_CONTENT
        changed = true
    }
    if (targetLayoutParams.height != targetHeight) {
        targetLayoutParams.height = targetHeight
        changed = true
    }
    val targetGravity = settingsLayoutParams?.gravity ?: Gravity.CENTER_VERTICAL
    if (targetLayoutParams.gravity != targetGravity) {
        targetLayoutParams.gravity = targetGravity
        changed = true
    }
    val targetMarginStart = settingsLayoutParams?.marginStart ?: context.dp(CONTROL_ITEM_HORIZONTAL_MARGIN_DP)
    if (targetLayoutParams.marginStart != targetMarginStart) {
        targetLayoutParams.marginStart = targetMarginStart
        changed = true
    }
    val targetMarginEnd = settingsLayoutParams?.marginEnd ?: context.dp(CONTROL_ITEM_HORIZONTAL_MARGIN_DP)
    if (targetLayoutParams.marginEnd != targetMarginEnd) {
        targetLayoutParams.marginEnd = targetMarginEnd
        changed = true
    }
    val targetTopMargin = settingsLayoutParams?.topMargin ?: 0
    if (targetLayoutParams.topMargin != targetTopMargin) {
        targetLayoutParams.topMargin = targetTopMargin
        changed = true
    }
    val targetBottomMargin = settingsLayoutParams?.bottomMargin ?: 0
    if (targetLayoutParams.bottomMargin != targetBottomMargin) {
        targetLayoutParams.bottomMargin = targetBottomMargin
        changed = true
    }
    if (changed) {
        qualityView.layoutParams = targetLayoutParams
    }
}

private fun updateBottomBarChildLayout(
    context: Context,
    view: View?,
    gravity: Int,
    topMargin: Int,
    bottomMargin: Int
) {
    view ?: return
    (view.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
        val defaultHorizontalMargin = context.resources.getDimensionPixelSize(androidx.media3.ui.R.dimen.exo_styled_bottom_bar_time_padding)
        var changed = false
        if (params.gravity != gravity) {
            params.gravity = gravity
            changed = true
        }
        if (params.topMargin != topMargin) {
            params.topMargin = topMargin
            changed = true
        }
        if (params.bottomMargin != bottomMargin) {
            params.bottomMargin = bottomMargin
            changed = true
        }
        if (params.marginStart != defaultHorizontalMargin) {
            params.marginStart = defaultHorizontalMargin
            changed = true
        }
        if (params.marginEnd != defaultHorizontalMargin) {
            params.marginEnd = defaultHorizontalMargin
            changed = true
        }
        if (changed) {
            view.layoutParams = params
        }
    }
}

private fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

private fun playbackQualityLabelValue(quality: String): String {
    return if (quality.equals(PLAYBACK_QUALITY_AUTO, ignoreCase = true)) {
        "Auto"
    } else {
        quality
    }
}

private fun playbackQualityButtonLabel(
    selectedQuality: String,
    qualityOptions: List<String>
): String {
    if (qualityOptions.size == 1) {
        return playbackQualityLabelValue(qualityOptions.first())
    }
    return playbackQualityLabelValue(selectedQuality)
}

private const val EPISODE_NAV_ROW_TAG = "episode_navigation_row"
private const val EPISODE_NAV_PREVIOUS_TAG = "episode_navigation_previous"
private const val EPISODE_NAV_NEXT_TAG = "episode_navigation_next"
private const val QUALITY_BUTTON_TAG = "quality_selection_button"
private const val MOVIE_BOTTOM_BAR_HEIGHT_DP = 64
private const val SERIES_TIMER_BOTTOM_MARGIN_DP = 34
private const val SERIES_CONTROLS_BOTTOM_MARGIN_DP = 22
private const val CONTROL_ITEM_HORIZONTAL_MARGIN_DP = 8
private const val QUALITY_BUTTON_FALLBACK_MIN_HEIGHT_DP = 40
private const val QUALITY_BUTTON_HORIZONTAL_PADDING_DP = 8
