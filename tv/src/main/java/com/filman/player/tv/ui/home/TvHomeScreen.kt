package com.filman.player.tv.ui.home

import androidx.compose.ui.zIndex

import androidx.compose.foundation.layout.offset

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.tv.material3.Button
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.presentation.home.CategoryFeedSort
import com.filman.player.core.presentation.home.HomeCategoryFeedType
import com.filman.player.core.presentation.home.HomeContentFilter
import com.filman.player.core.presentation.home.HomeState
import com.filman.player.core.presentation.home.HomeViewModel
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.media.overlayQuality
import com.filman.player.core.presentation.media.overlayVersion
import com.filman.player.core.presentation.media.rememberBannerGradientStartColor
import com.filman.player.core.presentation.series.activePlaybackProgress
import com.filman.player.core.presentation.theme.FilmanPrimary
import androidx.compose.foundation.shape.CircleShape
import androidx.activity.compose.BackHandler
import com.filman.player.tv.ui.components.TvPlaybackProgressBar
import com.filman.player.tv.ui.components.TvDetailsPoster
import com.filman.player.tv.ui.components.TvErrorState
import com.filman.player.tv.ui.components.TvTopContentRow
import com.filman.player.tv.ui.components.TvUiTestTags
import com.filman.player.tv.ui.components.rememberTvRestorableFocusModifier
import com.filman.player.tv.ui.profile.TvProfileEntryFocusTarget
import com.filman.player.tv.ui.settings.TvSettingsEntryFocusTarget
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.O)
@OptIn(ExperimentalTvMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun TvHomeScreen(
    viewModel: HomeViewModel,
    refreshSignal: Int = 0,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onMyListNavigationClick: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val focusedItemDetails by viewModel.focusedItemDetails.collectAsState()
    var rightPanelState by rememberSaveable { mutableStateOf<TvRightPanelState?>(null) }
    var profileEntryFocusTarget by rememberSaveable { mutableStateOf(TvProfileEntryFocusTarget.BackButton) }
    var showCategoryOverlay by rememberSaveable { mutableStateOf(false) }
    var showSortOverlay by rememberSaveable { mutableStateOf(false) }
    var returnFocusToProfileButton by rememberSaveable { mutableStateOf(false) }
    var categoryOverlayOpenedFromFeed by remember { mutableStateOf(false) }
    var focusFirstFeedItemAfterCategorySelection by remember { mutableStateOf(false) }
    var savedFocusRestoreKey by rememberSaveable { mutableStateOf<String?>(null) }
    var activeFocusRestoreKey by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreFocusOnNextResume by rememberSaveable { mutableStateOf(false) }
    var savedPagedFeedScrollContext by rememberSaveable { mutableStateOf<String?>(null) }
    var savedPagedFeedScrollIndex by rememberSaveable { mutableStateOf(0) }
    var savedPagedFeedScrollOffset by rememberSaveable { mutableStateOf(0) }
    var activePagedFeedScrollContext by rememberSaveable { mutableStateOf<String?>(null) }
    var activePagedFeedScrollIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var activePagedFeedScrollOffset by rememberSaveable { mutableStateOf(0) }
    val listState = rememberLazyListState()
    val profileButtonFocusRequester = remember { FocusRequester() }
    val topBarCategoryButtonFocusRequester = remember { FocusRequester() }
    val feedCategoryButtonFocusRequester = remember { FocusRequester() }
    val sortButtonFocusRequester = remember { FocusRequester() }

    val isRightPanelOpen = rightPanelState != null
    val overlaysOpen = isRightPanelOpen || showCategoryOverlay || showSortOverlay

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) {
            viewModel.refreshCurrentContent()
        }
    }

    fun requestCategoryFocus() {
        runCatching {
            if (categoryOverlayOpenedFromFeed) {
                feedCategoryButtonFocusRequester.requestFocus()
            } else {
                topBarCategoryButtonFocusRequester.requestFocus()
            }
        }
    }

    fun openProfilePanel() {
        profileEntryFocusTarget = TvProfileEntryFocusTarget.BackButton
        returnFocusToProfileButton = false
        rightPanelState = TvRightPanelState.Profile
    }

    fun openSettingsPanel() {
        returnFocusToProfileButton = false
        rightPanelState = TvRightPanelState.Settings
    }

    fun closeRightPanelToHome() {
        rightPanelState = null
        returnFocusToProfileButton = true
    }

    fun returnToProfileFromSettings() {
        profileEntryFocusTarget = TvProfileEntryFocusTarget.SettingsItem
        rightPanelState = TvRightPanelState.Profile
    }

    fun prepareFocusRestore(itemKey: String) {
        savedFocusRestoreKey = itemKey
        savedPagedFeedScrollContext = null
        savedPagedFeedScrollIndex = 0
        savedPagedFeedScrollOffset = 0
        restoreFocusOnNextResume = true
    }

    fun savePagedFeedScrollPosition(
        contextKey: String,
        firstVisibleItemIndex: Int,
        firstVisibleItemScrollOffset: Int
    ) {
        savedPagedFeedScrollContext = contextKey
        savedPagedFeedScrollIndex = firstVisibleItemIndex
        savedPagedFeedScrollOffset = firstVisibleItemScrollOffset
    }

    fun handleFocusableItemFocused(itemKey: String) {
        if (activeFocusRestoreKey == itemKey) {
            activeFocusRestoreKey = null
            activePagedFeedScrollContext = null
            activePagedFeedScrollIndex = null
            activePagedFeedScrollOffset = 0
        }
    }

    DisposableEffect(lifecycleOwner, restoreFocusOnNextResume, savedFocusRestoreKey) {
        val observer = LifecycleEventObserver { _, event ->
            if (
                event == Lifecycle.Event.ON_START &&
                restoreFocusOnNextResume &&
                savedFocusRestoreKey != null
            ) {
                activeFocusRestoreKey = savedFocusRestoreKey
                activePagedFeedScrollContext = savedPagedFeedScrollContext
                activePagedFeedScrollIndex = savedPagedFeedScrollIndex
                activePagedFeedScrollOffset = savedPagedFeedScrollOffset
                restoreFocusOnNextResume = false
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(rightPanelState, showCategoryOverlay, showSortOverlay, returnFocusToProfileButton) {
        if (rightPanelState == null && !showCategoryOverlay && !showSortOverlay && returnFocusToProfileButton) {
            profileButtonFocusRequester.requestFocus()
            returnFocusToProfileButton = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (val state = uiState) {
                is HomeState.Idle -> {}

                is HomeState.Loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                is HomeState.Error -> {
                    TvErrorState(
                        message = resolveUiText(state.message).orEmpty(),
                        onPrimaryAction = viewModel::loadContent
                    )
                }

                is HomeState.Success -> {
                    val activeFilter = state.selectedFilter
                    val isCategoryActive =
                        state.activeCategoryId != null &&
                            state.categoryFeed?.contentType == HomeCategoryFeedType.COMMON
                    val showPagedFeed = state.categoryFeed != null
                    val featured = state.featuredMovie ?: state.featuredSeries
                    val posterUrl = when {
                        showPagedFeed && focusedItemDetails != null -> {
                            when (val item = focusedItemDetails) {
                                is MovieView -> item.posterUrl
                                is SeriesView -> item.posterUrl
                                is com.filman.player.core.data.api.model.content.CommonSearchItemView -> item.posterUrl
                                else -> null
                            }
                        }
                        else -> {
                            when (featured) {
                                is MovieView -> featured.posterUrl
                                is SeriesView -> featured.posterUrl
                                else -> null
                            }
                        }
                    }

                    val gradientStart = rememberBannerGradientStartColor(posterUrl)
                    val suppressHeroRestoreBringIntoView =
                        activeFocusRestoreKey?.startsWith("hero:") == true

                    val topBarAlpha by remember(showPagedFeed, listState) {
                        derivedStateOf {
                            if (showPagedFeed) {
                                0.15f
                            } else if (listState.firstVisibleItemIndex > 0) {
                                0.15f
                            } else {
                                (listState.firstVisibleItemScrollOffset.toFloat() / 300f).coerceIn(0f, 0.15f)
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        gradientStart.copy(alpha = 0.8f),
                                        Color.Black.copy(alpha = 0.9f),
                                        Color.Black
                                    )
                                )
                            )
                            .focusProperties { if (overlaysOpen) canFocus = false }
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            TvHomeTopBar(
                                activeFilter = activeFilter,
                                isCategoryActive = isCategoryActive,
                                onFilterChange = { selectedFilter ->
                                    when (selectedFilter) {
                                        HomeContentFilter.ALL -> viewModel.loadContent()
                                        HomeContentFilter.MOVIES -> viewModel.loadTypeFeed(
                                            contentType = HomeCategoryFeedType.MOVIES
                                        )
                                        HomeContentFilter.SERIES -> viewModel.loadTypeFeed(
                                            contentType = HomeCategoryFeedType.SERIES
                                        )
                                    }
                                },
                                onSearchClick = onSearchClick,
                                onMyListNavigationClick = onMyListNavigationClick,
                                onProfileClick = ::openProfilePanel,
                                onCategoryClick = {
                                    categoryOverlayOpenedFromFeed = false
                                    showCategoryOverlay = true
                                },
                                profileButtonFocusRequester = profileButtonFocusRequester,
                                categoryButtonFocusRequester = topBarCategoryButtonFocusRequester,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (overlaysOpen) {
                                            Modifier.focusProperties { canFocus = false }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .background(Color.Black.copy(alpha = topBarAlpha))
                            )

                            if (showPagedFeed) {
                                TvPagedContentFeed(
                                    state = state,
                                    categories = categories,
                                    focusedItem = focusedItemDetails,
                                    onFocusedItemChange = { viewModel.loadFocusedItemDetails(it) },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (overlaysOpen) {
                                                Modifier.focusProperties { canFocus = false }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .then(
                                            if (overlaysOpen) {
                                                Modifier.blur(12.dp)
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    onMovieClick = onMovieClick,
                                    onSeriesClick = onSeriesClick,
                                    onLoadNextPage = viewModel::loadNextCategoryFeedPage,
                                    onCategoryClick = {
                                        categoryOverlayOpenedFromFeed = true
                                        showCategoryOverlay = true
                                    },
                                    onSortClick = { showSortOverlay = true },
                                    categoryButtonFocusRequester = feedCategoryButtonFocusRequester,
                                    sortButtonFocusRequester = sortButtonFocusRequester,
                                    canRequestInitialFocus = !overlaysOpen,
                                    focusFirstItemOnLoad = focusFirstFeedItemAfterCategorySelection,
                                    onFirstItemFocused = { focusFirstFeedItemAfterCategorySelection = false },
                                    restoreFocusKey = activeFocusRestoreKey,
                                    restoreScrollContextKey = activePagedFeedScrollContext,
                                    restoreScrollIndex = activePagedFeedScrollIndex,
                                    restoreScrollOffset = activePagedFeedScrollOffset,
                                    onItemFocused = ::handleFocusableItemFocused,
                                    onPrepareFocusRestore = ::prepareFocusRestore,
                                    onSaveScrollPosition = ::savePagedFeedScrollPosition
                                )
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (overlaysOpen) {
                                                Modifier.focusProperties { canFocus = false }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .then(if (overlaysOpen) Modifier.blur(12.dp) else Modifier),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    contentPadding = PaddingValues(bottom = 48.dp)
                                ) {
                                    item {
                                        Box(
                                            modifier = if (suppressHeroRestoreBringIntoView) {
                                                Modifier
                                            } else {
                                                Modifier.bringIntoViewResponder(remember {
                                                    object : BringIntoViewResponder {
                                                        override fun calculateRectForParent(localRect: Rect): Rect {
                                                            // By returning a rect that starts way above the child,
                                                            // we force the LazyColumn to scroll to the top of the banner
                                                            // when any button inside it gains focus from top navigation.
                                                            return localRect.copy(top = -600f)
                                                        }

                                                        override suspend fun bringChildIntoView(localRect: () -> Rect?) {}
                                                    }
                                                })
                                            }
                                        ) {
                                            if (featured != null) {
                                                val id = when (featured) {
                                                    is MovieView -> featured.id
                                                    is SeriesView -> featured.id
                                                    else -> 0
                                                }
                                                val title = when (featured) {
                                                    is MovieView -> featured.title
                                                    is SeriesView -> featured.title
                                                    else -> ""
                                                }
                                                val description = when (featured) {
                                                    is MovieView -> featured.description
                                                    is SeriesView -> featured.description ?: ""
                                                    else -> ""
                                                }
                                                val poster = when (featured) {
                                                    is MovieView -> featured.posterUrl
                                                    is SeriesView -> featured.posterUrl
                                                    else -> null
                                                }
                                                val year = when (featured) {
                                                    is MovieView -> featured.year
                                                    is SeriesView -> featured.year
                                                    else -> null
                                                }
                                                val rate = when (featured) {
                                                    is MovieView -> featured.rate
                                                    is SeriesView -> featured.rate
                                                    else -> null
                                                }
                                                val imdbRate = when (featured) {
                                                    is MovieView -> featured.imdb?.rate?.toString()
                                                    is SeriesView -> featured.imdb?.rate?.toString()
                                                    else -> null
                                                }
                                                val quality = when (featured) {
                                                    is MovieView -> featured.quality
                                                    is SeriesView -> featured.overlayQuality()
                                                    else -> null
                                                }
                                                val version = when (featured) {
                                                    is MovieView -> featured.version
                                                    is SeriesView -> featured.overlayVersion()
                                                    else -> null
                                                }
                                                val itemType = if (featured is SeriesView) "series" else "movie"
                                                val isInWatchlist = when (featured) {
                                                    is SeriesView -> id in state.watchlistSeriesIds
                                                    else -> id in state.watchlistMovieIds
                                                }

                                                TvHeroBanner(
                                                    title = title.substringBefore(" / ").trim(),
                                                    description = description,
                                                    posterUrl = poster,
                                                    year = year,
                                                    rate = rate,
                                                    imdbRate = imdbRate,
                                                    quality = quality,
                                                    version = version,
                                                    isInWatchlist = isInWatchlist,
                                                    onClick = {
                                                        prepareFocusRestore("hero:$itemType:$id:play")
                                                        if (featured is SeriesView) onSeriesClick(id) else onMovieClick(id)
                                                    },
                                                    onMyListClick = { viewModel.toggleWatchlist(itemType, id) },
                                                    playButtonModifier = rememberTvRestorableFocusModifier(
                                                        itemKey = "hero:$itemType:$id:play",
                                                        restoreFocusKey = activeFocusRestoreKey,
                                                        onFocused = ::handleFocusableItemFocused
                                                    )
                                                )
                                            }
                                        }
                                    }

                                                                        if (activeFilter == HomeContentFilter.ALL || activeFilter == HomeContentFilter.SERIES || activeFilter == HomeContentFilter.MOVIES) {
                                        item {
                                            val filteredContinueWatching = state.continueWatchingItems.filter { item ->
                                                val id = if (item is SeriesView) item.id else (item as? MovieView)?.id
                                                id != (featured as? SeriesView)?.id && id != (featured as? MovieView)?.id
                                            }
                                            if (filteredContinueWatching.isNotEmpty() && activeFilter == HomeContentFilter.ALL) {
                                                TvMixedContentRow(
                                                    title = t("home.section.continue_watching"),
                                                    items = filteredContinueWatching,
                                                    onMovieClick = onMovieClick,
                                                    onSeriesClick = onSeriesClick,
                                                    restoreFocusKey = activeFocusRestoreKey,
                                                    onItemFocused = ::handleFocusableItemFocused,
                                                    onPrepareFocusRestore = ::prepareFocusRestore
                                                )
                                            } else if (activeFilter == HomeContentFilter.SERIES) {
                                                val filteredContinueWatchingSeries = state.continueWatchingSeries
                                                    .filter { it.id != (featured as? SeriesView)?.id }
                                                if (filteredContinueWatchingSeries.isNotEmpty()) {
                                                    TvContentRow(
                                                        title = t("home.section.continue_series"),
                                                        series = filteredContinueWatchingSeries,
                                                        onClick = onSeriesClick,
                                                        restoreFocusKey = activeFocusRestoreKey,
                                                        onItemFocused = ::handleFocusableItemFocused,
                                                        onPrepareFocusRestore = ::prepareFocusRestore
                                                    )
                                                }
                                            } else if (activeFilter == HomeContentFilter.MOVIES) {
                                                val filteredContinueWatchingMovies = state.continueWatchingMovies
                                                    .filter { it.id != (featured as? MovieView)?.id }
                                                if (filteredContinueWatchingMovies.isNotEmpty()) {
                                                    TvContentRow(
                                                        title = t("home.section.continue_movies"),
                                                        movies = filteredContinueWatchingMovies,
                                                        onClick = onMovieClick,
                                                        restoreFocusKey = activeFocusRestoreKey,
                                                        onItemFocused = ::handleFocusableItemFocused,
                                                        onPrepareFocusRestore = ::prepareFocusRestore
                                                    )
                                                }
                                            }
                                        }

                                        if (activeFilter == HomeContentFilter.ALL || activeFilter == HomeContentFilter.MOVIES) {
                                            item {
                                                if (state.topMovies.isNotEmpty()) {
                                                    TvTopContentRow(
                                                        title = t("home.section.top_movies"),
                                                        movies = state.topMovies,
                                                        onClick = onMovieClick,
                                                        restoreFocusKey = activeFocusRestoreKey,
                                                        onItemFocused = ::handleFocusableItemFocused,
                                                        onPrepareFocusRestore = ::prepareFocusRestore
                                                    )
                                                }
                                            }
                                            item {
                                                val filteredRandom = state.randomMovies.filter { it.id != (featured as? MovieView)?.id }
                                                if (filteredRandom.isNotEmpty()) {
                                                    TvContentRow(
                                                        title = t("home.section.recommended_movies"),
                                                        movies = filteredRandom,
                                                        onClick = onMovieClick,
                                                        restoreFocusKey = activeFocusRestoreKey,
                                                        onItemFocused = ::handleFocusableItemFocused,
                                                        onPrepareFocusRestore = ::prepareFocusRestore
                                                    )
                                                }
                                            }
                                        }

                                        if (activeFilter == HomeContentFilter.ALL || activeFilter == HomeContentFilter.SERIES) {
                                            item {
                                                val filteredPopular = state.popularSeries.filter { it.id != (featured as? SeriesView)?.id }
                                                if (filteredPopular.isNotEmpty()) {
                                                    TvTopContentRow(
                                                        title = t("home.section.top_series"),
                                                        series = filteredPopular,
                                                        onClick = onSeriesClick,
                                                        restoreFocusKey = activeFocusRestoreKey,
                                                        onItemFocused = ::handleFocusableItemFocused,
                                                        onPrepareFocusRestore = ::prepareFocusRestore
                                                    )
                                                }
                                            }
                                            item {
                                                val filteredRandom = state.randomSeries.filter { it.id != (featured as? SeriesView)?.id }
                                                if (filteredRandom.isNotEmpty()) {
                                                    TvContentRow(
                                                        title = t("home.section.recommended_series"),
                                                        series = filteredRandom,
                                                        onClick = onSeriesClick,
                                                        restoreFocusKey = activeFocusRestoreKey,
                                                        onItemFocused = ::handleFocusableItemFocused,
                                                        onPrepareFocusRestore = ::prepareFocusRestore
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

        BackHandler(enabled = rightPanelState != null) {
            when (rightPanelState) {
                TvRightPanelState.Profile -> closeRightPanelToHome()
                TvRightPanelState.Settings -> returnToProfileFromSettings()
                null -> Unit
            }
        }

        TvRightPanelHost(
            panelState = rightPanelState,
            modifier = Modifier.align(Alignment.CenterEnd)
        ) { panelState ->
            when (panelState) {
                TvRightPanelState.Profile -> {
                    com.filman.player.tv.ui.profile.TvProfileScreen(
                        viewModel = androidx.hilt.navigation.compose.hiltViewModel(),
                        entryFocusTarget = profileEntryFocusTarget,
                        onLogoutSuccess = {
                            rightPanelState = null
                            onProfileClick()
                        },
                        onBackClick = ::closeRightPanelToHome,
                        onSettingsClick = ::openSettingsPanel
                    )
                }

                TvRightPanelState.Settings -> {
                    com.filman.player.tv.ui.settings.TvSettingsScreen(
                        entryFocusTarget = TvSettingsEntryFocusTarget.BackButton,
                        onBackClick = ::returnToProfileFromSettings
                    )
                }
            }
        }

        // Category Overlay Panel
    val currentSortOption = (uiState as? HomeState.Success)?.currentSortOption ?: CategoryFeedSort.CREATED_AT_DESC
        androidx.compose.animation.AnimatedVisibility(
            visible = showCategoryOverlay,
            enter = androidx.compose.animation.slideInHorizontally(initialOffsetX = { fullWidth -> -fullWidth }),
            exit = androidx.compose.animation.slideOutHorizontally(targetOffsetX = { fullWidth -> -fullWidth }),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            BackHandler(enabled = showCategoryOverlay) {
                showCategoryOverlay = false
                requestCategoryFocus()
            }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.35f)
                    .background(Color.Black.copy(alpha = 0.95f))
                    .focusGroup()
                    .focusProperties { exit = { FocusRequester.Cancel } }
            ) {
                TvCategoryOverlay(
                    categories = categories,
                    selectedCategoryId = (uiState as? HomeState.Success)?.activeCategoryId,
                    onDismiss = {
                        showCategoryOverlay = false
                        requestCategoryFocus()
                    },
                    onCategorySelected = { categoryId ->
                        val activeFeed = (uiState as? HomeState.Success)?.categoryFeed
                        val shouldFocusFeed =
                            categoryId != null || activeFeed?.contentType == HomeCategoryFeedType.MOVIES || activeFeed?.contentType == HomeCategoryFeedType.SERIES
                        if (categoryId == null) {
                            when (activeFeed?.contentType) {
                                HomeCategoryFeedType.MOVIES,
                                HomeCategoryFeedType.SERIES -> viewModel.loadTypeFeed(
                                    contentType = activeFeed.contentType,
                                    sortOption = currentSortOption
                                )
                                else -> viewModel.loadContent()
                            }
                        } else {
                            viewModel.loadCategoryFeed(
                                categoryId = categoryId,
                                contentType = activeFeed?.contentType ?: HomeCategoryFeedType.COMMON,
                                sortOption = currentSortOption
                            )
                        }
                        focusFirstFeedItemAfterCategorySelection = shouldFocusFeed
                        showCategoryOverlay = false
                        if (!shouldFocusFeed) {
                            requestCategoryFocus()
                        }
                    }
                )
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = showSortOverlay,
            enter = androidx.compose.animation.slideInHorizontally(initialOffsetX = { fullWidth -> fullWidth }),
            exit = androidx.compose.animation.slideOutHorizontally(targetOffsetX = { fullWidth -> fullWidth }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            BackHandler(enabled = showSortOverlay) {
                showSortOverlay = false
                sortButtonFocusRequester.requestFocus()
            }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.35f)
                    .background(Color.Black.copy(alpha = 0.95f))
                    .focusGroup()
                    .focusProperties { exit = { FocusRequester.Cancel } }
            ) {
                TvSortOverlay(
                    selectedSort = currentSortOption,
                    onDismiss = {
                        showSortOverlay = false
                        sortButtonFocusRequester.requestFocus()
                    },
                    onSortSelected = { sortOption ->
                        val activeFeed = (uiState as? HomeState.Success)?.categoryFeed
                        if (activeFeed != null) {
                            val categoryId = activeFeed.categoryId
                            if (categoryId != null) {
                                viewModel.loadCategoryFeed(
                                    categoryId = categoryId,
                                    contentType = activeFeed.contentType,
                                    sortOption = sortOption
                                )
                            } else {
                                viewModel.loadTypeFeed(
                                    contentType = activeFeed.contentType,
                                    sortOption = sortOption
                                )
                            }
                        }
                        showSortOverlay = false
                        sortButtonFocusRequester.requestFocus()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvCategoryOverlay(
    categories: List<com.filman.player.core.data.api.model.content.CategoryView>,
    selectedCategoryId: Int?,
    onDismiss: () -> Unit,
    onCategorySelected: (Int?) -> Unit
) {
    val listState = rememberLazyListState()
    val firstItemFocusRequester = remember { FocusRequester() }

    LaunchedEffect(categories.size, selectedCategoryId) {
        withFrameNanos { }
        withFrameNanos { }
        runCatching { firstItemFocusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp)
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
    ) {
        Text(
            text = t("home.filter.categories"),
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Surface(
                    onClick = { onCategorySelected(null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(firstItemFocusRequester),
                    shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                    colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                        containerColor = if (selectedCategoryId == null) Color.White.copy(alpha = 0.1f) else Color.Transparent,
                        contentColor = if (selectedCategoryId == null) FilmanPrimary else Color.White,
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black
                    )
                ) {
                    Text(
                        text = t("home.filter.all_categories"),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp)
                    )
                }
            }

            items(categories) { category ->
                val isSelected = category.id == selectedCategoryId
                Surface(
                    onClick = { onCategorySelected(category.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                    colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                        containerColor = if (isSelected) Color.White.copy(alpha = 0.1f) else Color.Transparent,
                        contentColor = if (isSelected) FilmanPrimary else Color.White,
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black
                    )
                ) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvSortOverlay(
    selectedSort: CategoryFeedSort,
    onDismiss: () -> Unit,
    onSortSelected: (CategoryFeedSort) -> Unit
) {
    val listState = rememberLazyListState()
    val firstItemFocusRequester = remember { FocusRequester() }
    val sortOptions = remember { CategoryFeedSort.entries.toList() }
    val firstSortOption = sortOptions.firstOrNull()

    LaunchedEffect(Unit) {
        firstItemFocusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp)
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
    ) {
        Text(
            text = t("home.filter.sort"),
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(sortOptions, key = { it.name }) { sortOption ->
                val isSelected = sortOption == selectedSort
                Surface(
                    onClick = { onSortSelected(sortOption) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (sortOption == firstSortOption) Modifier.focusRequester(firstItemFocusRequester) else Modifier),
                    shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                    colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                        containerColor = if (isSelected) Color.White.copy(alpha = 0.1f) else Color.Transparent,
                        contentColor = if (isSelected) FilmanPrimary else Color.White,
                        focusedContainerColor = Color.White,
                        focusedContentColor = Color.Black
                    )
                ) {
                    Text(
                        text = t(sortOption.labelKey),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TvPagedContentPreview(
    focusedItem: Any?,
    categories: List<com.filman.player.core.data.api.model.content.CategoryView>
) {
    val title = when (focusedItem) {
        is MovieView -> focusedItem.title
        is SeriesView -> focusedItem.title
        is com.filman.player.core.data.api.model.content.CommonSearchItemView -> focusedItem.title
        else -> ""
    }

    val rate = when (focusedItem) {
        is MovieView -> focusedItem.rate
        is SeriesView -> focusedItem.rate
        is com.filman.player.core.data.api.model.content.CommonSearchItemView -> focusedItem.rate
        else -> null
    }

    val imdbRate = when (focusedItem) {
        is MovieView -> focusedItem.imdb?.rate?.toString()
        is SeriesView -> focusedItem.imdb?.rate?.toString()
        else -> null
    }

    val year = when (focusedItem) {
        is MovieView -> focusedItem.year
        is SeriesView -> focusedItem.year
        is com.filman.player.core.data.api.model.content.CommonSearchItemView -> focusedItem.year
        else -> null
    }

    val description = when (focusedItem) {
        is MovieView -> focusedItem.description
        is SeriesView -> focusedItem.description
        is com.filman.player.core.data.api.model.content.CommonSearchItemView -> focusedItem.description
        else -> ""
    }

    val posterUrl = when (focusedItem) {
        is MovieView -> focusedItem.posterUrl
        is SeriesView -> focusedItem.posterUrl
        is com.filman.player.core.data.api.model.content.CommonSearchItemView -> focusedItem.posterUrl
        else -> null
    }
    val quality = when (focusedItem) {
        is MovieView -> focusedItem.quality
        is SeriesView -> focusedItem.overlayQuality()
        is com.filman.player.core.data.api.model.content.CommonSearchItemView -> focusedItem.overlayQuality()
        else -> null
    }
    val version = when (focusedItem) {
        is MovieView -> focusedItem.version
        is SeriesView -> focusedItem.overlayVersion()
        is com.filman.player.core.data.api.model.content.CommonSearchItemView -> focusedItem.overlayVersion()
        else -> null
    }

    val categoryIds = when (focusedItem) {
        is MovieView -> focusedItem.categoryIds
        is SeriesView -> focusedItem.categoryIds
        is com.filman.player.core.data.api.model.content.CommonSearchItemView -> focusedItem.categoryIds
        else -> emptyList()
    }

    val itemCategories = categoryIds.mapNotNull { id -> categories.find { it.id == id }?.name }
    val categoriesText = itemCategories.joinToString(" • ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.38f)
            .padding(start = 48.dp, top = 20.dp, bottom = 12.dp, end = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .height(144.dp)
                .aspectRatio(2f / 3f)
        ) {
            TvDetailsPoster(
                posterUrl = posterUrl,
                fallbackUrl = null,
                contentDescription = title,
                modifier = Modifier.fillMaxSize()
            )

            com.filman.player.tv.ui.components.TvPosterInfoBadge(
                quality = quality,
                version = version,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(top = 8.dp, end = 8.dp)
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
            color = Color.White,
            minLines = 1,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val resolvedQuality = quality?.trim()?.takeIf { it.isNotEmpty() }
            val resolvedVersion = version?.trim()?.takeIf { it.isNotEmpty() }

            if (resolvedQuality != null) {
                TvHeroValueBadge(text = resolvedQuality)
                Text(text = " • ", color = Color.White.copy(alpha = 0.5f))
            }

            if (resolvedVersion != null) {
                TvHeroValueBadge(text = resolvedVersion)
                Text(text = " • ", color = Color.White.copy(alpha = 0.5f))
            }

            if (rate != null && rate > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFD700),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = String.format("%.1f/5", rate),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFFFD700)
                    )
                }
                Text(text = " • ", color = Color.White.copy(alpha = 0.5f))
            }

            if (!imdbRate.isNullOrBlank()) {
                TvHeroImdbBadge(rate = imdbRate)
                Text(text = " • ", color = Color.White.copy(alpha = 0.5f))
            }

            if (year != null && year > 0) {
                Text(
                    text = year.toString(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Text(text = " • ", color = Color.White.copy(alpha = 0.5f))
            }

            Text(
                text = categoriesText,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = description ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
            minLines = 4,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        }
    }
}

@Composable
private fun TvPagedContentControls(
    categoryName: String?,
    sortOption: CategoryFeedSort,
    onCategoryClick: () -> Unit,
    onSortClick: () -> Unit,
    categoryButtonFocusRequester: FocusRequester,
    sortButtonFocusRequester: FocusRequester
) {
    val categoryButtonLabel = categoryName?.let { "${t("home.filter.category")}: $it" }
        ?: t("home.filter.categories")
    val sortButtonLabel = "${t("home.filter.sort")}: ${t(sortOption.labelKey)}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvTopBarItem(
            text = categoryButtonLabel,
            isSelected = false,
            onClick = onCategoryClick,
            modifier = Modifier.focusRequester(categoryButtonFocusRequester)
        )
        TvTopBarItem(
            text = sortButtonLabel,
            isSelected = false,
            onClick = onSortClick,
            modifier = Modifier.focusRequester(sortButtonFocusRequester)
        )
    }
}

@Composable
private fun TvPagedContentFeed(
    state: HomeState.Success,
    categories: List<com.filman.player.core.data.api.model.content.CategoryView>,
    focusedItem: Any?,
    onFocusedItemChange: (Any?) -> Unit,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit,
    onLoadNextPage: () -> Unit,
    onCategoryClick: () -> Unit,
    onSortClick: () -> Unit,
    categoryButtonFocusRequester: FocusRequester,
    sortButtonFocusRequester: FocusRequester,
    canRequestInitialFocus: Boolean,
    focusFirstItemOnLoad: Boolean,
    onFirstItemFocused: () -> Unit,
    restoreFocusKey: String?,
    restoreScrollContextKey: String?,
    restoreScrollIndex: Int?,
    restoreScrollOffset: Int,
    onItemFocused: (String) -> Unit,
    onPrepareFocusRestore: (String) -> Unit,
    onSaveScrollPosition: (String, Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryFeed = state.categoryFeed ?: return
    val gridState = rememberLazyGridState()
    val feedContextKey = remember(
        categoryFeed.contentType,
        categoryFeed.categoryId,
        categoryFeed.sortOption
    ) {
        "paged:${categoryFeed.contentType}:${categoryFeed.categoryId}:${categoryFeed.sortOption.name}"
    }
    val typeName = when (categoryFeed.contentType) {
        HomeCategoryFeedType.MOVIES -> t("content.movies")
        HomeCategoryFeedType.SERIES -> t("content.series")
        HomeCategoryFeedType.COMMON -> null
    }
    val categoryName = categoryFeed.categoryName.takeIf { it.isNotBlank() }
    val title = buildString {
        if (typeName != null) append(typeName)
        if (typeName != null && categoryName != null) append(" - ")
        if (categoryName != null) append(categoryName)
        if (isEmpty()) append(t("nav.home"))
    }

    val firstItemFocusRequester = remember { FocusRequester() }
    var pendingNonCommonFeedFocus by remember(
        categoryFeed.contentType,
        categoryFeed.categoryId,
        categoryFeed.sortOption
    ) {
        mutableStateOf(categoryFeed.contentType != HomeCategoryFeedType.COMMON)
    }
    val itemsCount = when (categoryFeed.contentType) {
        HomeCategoryFeedType.MOVIES -> categoryFeed.movies.size
        HomeCategoryFeedType.SERIES -> categoryFeed.series.size
        HomeCategoryFeedType.COMMON -> categoryFeed.commonItems.size
    }
    val restoreItemIndex = remember(
        restoreFocusKey,
        categoryFeed.contentType,
        categoryFeed.categoryId,
        categoryFeed.sortOption,
        itemsCount
    ) {
        when (categoryFeed.contentType) {
            HomeCategoryFeedType.MOVIES -> categoryFeed.movies.indexOfFirst { movie ->
                restoreFocusKey == "paged:${categoryFeed.contentType}:${categoryFeed.categoryId}:${categoryFeed.sortOption.name}:movie:${movie.id}"
            }
            HomeCategoryFeedType.SERIES -> categoryFeed.series.indexOfFirst { series ->
                restoreFocusKey == "paged:${categoryFeed.contentType}:${categoryFeed.categoryId}:${categoryFeed.sortOption.name}:series:${series.id}"
            }
            HomeCategoryFeedType.COMMON -> categoryFeed.commonItems.indexOfFirst { item ->
                restoreFocusKey == "paged:${categoryFeed.contentType}:${categoryFeed.categoryId}:${categoryFeed.sortOption.name}:${item.contentType}:${item.id}"
            }
        }.takeIf { it >= 0 }
    }
    val shouldLoadMore by remember(
        gridState,
        itemsCount,
        categoryFeed.hasMorePages,
        categoryFeed.isLoadingNextPage
    ) {
        derivedStateOf {
            if (!categoryFeed.hasMorePages || categoryFeed.isLoadingNextPage) {
                return@derivedStateOf false
            }

            val lastVisibleItemIndex = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                ?: return@derivedStateOf false
            lastVisibleItemIndex >= gridState.layoutInfo.totalItemsCount - 5
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadNextPage()
        }
    }

    LaunchedEffect(
        restoreScrollContextKey,
        restoreScrollIndex,
        restoreScrollOffset,
        feedContextKey,
        canRequestInitialFocus,
        itemsCount
    ) {
        if (!canRequestInitialFocus || itemsCount == 0) return@LaunchedEffect

        if (restoreScrollContextKey == feedContextKey && restoreScrollIndex != null) {
            pendingNonCommonFeedFocus = false
            runCatching { gridState.scrollToItem(restoreScrollIndex, restoreScrollOffset) }
            return@LaunchedEffect
        }

        val targetItemIndex = restoreItemIndex ?: return@LaunchedEffect
        pendingNonCommonFeedFocus = false
        runCatching { gridState.scrollToItem(targetItemIndex + 1) }
    }

    LaunchedEffect(
        itemsCount,
        focusFirstItemOnLoad,
        pendingNonCommonFeedFocus,
        canRequestInitialFocus,
        restoreFocusKey
    ) {
        if (restoreFocusKey != null) return@LaunchedEffect

        val shouldRequestFocus = focusFirstItemOnLoad || pendingNonCommonFeedFocus
        if (!shouldRequestFocus || !canRequestInitialFocus || itemsCount == 0) return@LaunchedEffect

        runCatching { gridState.scrollToItem(0) }
        withFrameNanos { }
        withFrameNanos { }
        runCatching { firstItemFocusRequester.requestFocus() }
    }

    fun handleFirstGridItemFocused(item: Any?) {
        pendingNonCommonFeedFocus = false
        onFocusedItemChange(item)
        if (focusFirstItemOnLoad) {
            onFirstItemFocused()
        }
    }

    fun handleGridItemFocused(item: Any?, isFirstItem: Boolean) {
        pendingNonCommonFeedFocus = false
        if (isFirstItem) {
            handleFirstGridItemFocused(item)
        } else {
            onFocusedItemChange(item)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (itemsCount > 0) {
            TvPagedContentPreview(
                focusedItem = focusedItem,
                categories = categories,
            )
        }

        if (itemsCount == 0) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = t("home.filtered.empty"),
                    color = Color.Gray
                )
            }
        } else {
            val gridFocusManager = LocalFocusManager.current
            val gridCoroutineScope = androidx.compose.runtime.rememberCoroutineScope()
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(6),
                modifier = Modifier.weight(1f).focusProperties {
                    @Suppress("DEPRECATION")
                    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
                    exit = { direction ->
                        if (direction == androidx.compose.ui.focus.FocusDirection.Right) {
                            gridCoroutineScope.launch {
                                gridFocusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Next)
                            }
                            FocusRequester.Cancel
                        } else if (direction == androidx.compose.ui.focus.FocusDirection.Left) {
                            FocusRequester.Cancel
                        } else {
                            FocusRequester.Default
                        }
                    }
                },
                contentPadding = PaddingValues(start = 48.dp, top = 24.dp, end = 48.dp, bottom = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    TvPagedContentControls(
                        categoryName = categoryName,
                        sortOption = categoryFeed.sortOption,
                        onCategoryClick = onCategoryClick,
                        onSortClick = onSortClick,
                        categoryButtonFocusRequester = categoryButtonFocusRequester,
                        sortButtonFocusRequester = sortButtonFocusRequester
                    )
                }

                when (categoryFeed.contentType) {
                    HomeCategoryFeedType.MOVIES -> {
                        items(categoryFeed.movies.size, key = { categoryFeed.movies[it].id }) { index ->
                            val movie = categoryFeed.movies[index]
                            val itemFocusKey =
                                "paged:${categoryFeed.contentType}:${categoryFeed.categoryId}:${categoryFeed.sortOption.name}:movie:${movie.id}"
                            TvPagedContentItem(
                                posterUrl = movie.posterUrl,
                                quality = movie.quality,
                                version = movie.version,
                                progressPercentage = movie.playbackProgress?.percentage,
                                onClick = {
                                    onSaveScrollPosition(
                                        feedContextKey,
                                        gridState.firstVisibleItemIndex,
                                        gridState.firstVisibleItemScrollOffset
                                    )
                                    onPrepareFocusRestore(itemFocusKey)
                                    onMovieClick(movie.id)
                                },
                                onFocus = {
                                    onItemFocused(itemFocusKey)
                                    handleGridItemFocused(movie, index == 0)
                                },
                                contentDescription = movie.title,
                                modifier = rememberTvRestorableFocusModifier(
                                    itemKey = itemFocusKey,
                                    restoreFocusKey = restoreFocusKey,
                                    onFocused = onItemFocused,
                                    focusRequester = if (index == 0) firstItemFocusRequester else null
                                )
                            )
                        }
                    }

                    HomeCategoryFeedType.SERIES -> {
                        items(categoryFeed.series.size, key = { categoryFeed.series[it].id }) { index ->
                            val series = categoryFeed.series[index]
                            val itemFocusKey =
                                "paged:${categoryFeed.contentType}:${categoryFeed.categoryId}:${categoryFeed.sortOption.name}:series:${series.id}"
                            TvPagedContentItem(
                                posterUrl = series.posterUrl,
                                quality = series.overlayQuality(),
                                version = series.overlayVersion(),
                                progressPercentage = series.activePlaybackProgress()?.percentage,
                                onClick = {
                                    onSaveScrollPosition(
                                        feedContextKey,
                                        gridState.firstVisibleItemIndex,
                                        gridState.firstVisibleItemScrollOffset
                                    )
                                    onPrepareFocusRestore(itemFocusKey)
                                    onSeriesClick(series.id)
                                },
                                onFocus = {
                                    onItemFocused(itemFocusKey)
                                    handleGridItemFocused(series, index == 0)
                                },
                                contentDescription = series.title,
                                modifier = rememberTvRestorableFocusModifier(
                                    itemKey = itemFocusKey,
                                    restoreFocusKey = restoreFocusKey,
                                    onFocused = onItemFocused,
                                    focusRequester = if (index == 0) firstItemFocusRequester else null
                                )
                            )
                        }
                    }

                    HomeCategoryFeedType.COMMON -> {
                        items(categoryFeed.commonItems.size, key = { "${categoryFeed.commonItems[it].contentType}-${categoryFeed.commonItems[it].id}" }) { index ->
                            val item = categoryFeed.commonItems[index]
                            val itemFocusKey =
                                "paged:${categoryFeed.contentType}:${categoryFeed.categoryId}:${categoryFeed.sortOption.name}:${item.contentType}:${item.id}"
                            TvPagedContentItem(
                                posterUrl = item.posterUrl,
                                quality = item.overlayQuality(),
                                version = item.overlayVersion(),
                                progressPercentage = when (item.contentType) {
                                    "series" -> item.activeEpisode?.playbackProgress?.percentage
                                    else -> item.playbackProgress?.percentage
                                },
                                onClick = {
                                    onSaveScrollPosition(
                                        feedContextKey,
                                        gridState.firstVisibleItemIndex,
                                        gridState.firstVisibleItemScrollOffset
                                    )
                                    onPrepareFocusRestore(itemFocusKey)
                                    when (item.contentType) {
                                        "series" -> onSeriesClick(item.id)
                                        else -> onMovieClick(item.id)
                                    }
                                },
                                onFocus = {
                                    onItemFocused(itemFocusKey)
                                    handleGridItemFocused(item, index == 0)
                                },
                                contentDescription = item.title,
                                modifier = rememberTvRestorableFocusModifier(
                                    itemKey = itemFocusKey,
                                    restoreFocusKey = restoreFocusKey,
                                    onFocused = onItemFocused,
                                    focusRequester = if (index == 0) firstItemFocusRequester else null
                                )
                            )
                        }
                    }
                }

                if (categoryFeed.isLoadingNextPage) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvPagedContentItem(
    posterUrl: String?,
    quality: String? = null,
    version: String? = null,
    progressPercentage: Int? = null,
    onClick: () -> Unit,
    onFocus: () -> Unit,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
        ) {
            Card(
                onClick = onClick,
                modifier = modifier
                    .fillMaxSize()
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            onFocus()
                        }
                    },
                shape = CardDefaults.shape(RoundedCornerShape(8.dp))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = contentDescription,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    com.filman.player.tv.ui.components.TvPosterInfoBadge(
                        quality = quality,
                        version = version,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(top = 8.dp, end = 8.dp)
                    )
                }
            }

            TvPlaybackProgressBar(
                progressPercentage = progressPercentage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .height(4.dp)
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvHomeTopBar(
    activeFilter: HomeContentFilter,
    isCategoryActive: Boolean,
    onFilterChange: (HomeContentFilter) -> Unit,
    onSearchClick: () -> Unit,
    onMyListNavigationClick: () -> Unit,
    onProfileClick: () -> Unit,
    onCategoryClick: () -> Unit,
    modifier: Modifier = Modifier,
    profileButtonFocusRequester: FocusRequester = FocusRequester(),
    categoryButtonFocusRequester: FocusRequester = FocusRequester()
) {
    Box(
        modifier = modifier
            .padding(horizontal = 32.dp, vertical = 8.dp)
            .fillMaxWidth()
    ) {
        // Logo na lewo
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(36.dp)
                .background(FilmanPrimary.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = FilmanPrimary,
                modifier = Modifier.size(28.dp)
            )
        }

        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            androidx.tv.material3.Surface(
                onClick = onSearchClick,
                modifier = Modifier.size(36.dp),
                shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(CircleShape),
                border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                    border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))),
                    focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(2.dp, Color.White))
                ),
                colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black
                )
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Search, contentDescription = t("nav.search"), modifier = Modifier.size(20.dp))
                }
            }

            TvTopBarItem(
                text = t("nav.home"),
                isSelected = activeFilter == HomeContentFilter.ALL && !isCategoryActive,
                onClick = { onFilterChange(HomeContentFilter.ALL) }
            )
            TvTopBarItem(
                text = t("content.series"),
                isSelected = activeFilter == HomeContentFilter.SERIES,
                onClick = { onFilterChange(HomeContentFilter.SERIES) }
            )
            TvTopBarItem(
                text = t("content.movies"),
                isSelected = activeFilter == HomeContentFilter.MOVIES,
                onClick = { onFilterChange(HomeContentFilter.MOVIES) }
            )
            TvTopBarItem(
                text = t("home.filter.categories"),
                isSelected = isCategoryActive,
                onClick = onCategoryClick,
                modifier = Modifier.focusRequester(categoryButtonFocusRequester)
            )
            TvTopBarItem(
                text = t("nav.my_list"),
                isSelected = false,
                onClick = onMyListNavigationClick
            )
        }

        Surface(
            onClick = onProfileClick,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .testTag(TvUiTestTags.HOME_PROFILE_BUTTON)
                .focusRequester(profileButtonFocusRequester),
            shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(RoundedCornerShape(24.dp)),
            border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))),
                focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(2.dp, Color.White))
            ),
            colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = Color.White,
                focusedContainerColor = Color.White,
                focusedContentColor = Color.Black
            )
        ) {
            Text(
                text = t("home.nav.profile"),
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvTopBarItem(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(RoundedCornerShape(24.dp)),
        border = androidx.tv.material3.ClickableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))),
            focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(2.dp, Color.White))
        ),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) Color.White else Color.Transparent,
            contentColor = if (isSelected) Color.Black else Color.LightGray,
            focusedContainerColor = Color.White.copy(alpha = 0.8f),
            focusedContentColor = Color.Black
        )
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvHeroBanner(
    title: String,
    description: String,
    posterUrl: String?,
    year: Int?,
    rate: Double?,
    imdbRate: String?,
    quality: String? = null,
    version: String? = null,
    isInWatchlist: Boolean,
    onClick: () -> Unit,
    onMyListClick: () -> Unit,
    playButtonModifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val bannerHeight = minOf(625.dp, configuration.screenHeightDp.dp * 0.7f)
    val dominantColor = rememberBannerGradientStartColor(posterUrl)
    val resolvedImdbRate = imdbRate?.trim()?.takeIf { it.isNotEmpty() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .focusGroup()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(bannerHeight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, top = 48.dp, bottom = 16.dp, end = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Transparent)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(dominantColor, Color.White.copy(alpha = 0.5f))
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    com.filman.player.tv.ui.components.TvPosterInfoBadge(
                        quality = quality,
                        version = version,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(top = 16.dp, end = 16.dp)
                    )
                }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = 42.sp,
                                        drawStyle = Stroke(width = 0.5f)
                                    ),
                                    color = Color.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = 42.sp
                                    ),
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val resolvedQuality = quality?.trim()?.takeIf { it.isNotEmpty() }
                                val resolvedVersion = version?.trim()?.takeIf { it.isNotEmpty() }

                                if (resolvedQuality != null) {
                                    TvHeroValueBadge(text = resolvedQuality)
                                }
                                if (resolvedVersion != null) {
                                    TvHeroValueBadge(text = resolvedVersion)
                                }
                                if (year != null) {
                                    androidx.tv.material3.Surface(
                                        colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = Color.DarkGray.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = year.toString(),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                if (rate != null) {
                                    Text(
                                        text = "\u2605 $rate",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                if (resolvedImdbRate != null) {
                                    TvHeroImdbBadge(rate = resolvedImdbRate)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(32.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Button(
                                    onClick = onClick,
                                    modifier = playButtonModifier,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    shape = androidx.tv.material3.ButtonDefaults.shape(RoundedCornerShape(8.dp))
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(t("details.play_now"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = onMyListClick,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    shape = androidx.tv.material3.ButtonDefaults.shape(RoundedCornerShape(8.dp))
                                ) {
                                    Icon(
                                        if (isInWatchlist) Icons.Default.Check else Icons.Default.Add,
                                        null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(t("nav.my_list"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvContentRow(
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
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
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
                        FocusRequester.Cancel
                    } else if (direction == androidx.compose.ui.focus.FocusDirection.Left) {
                        FocusRequester.Cancel
                    } else {
                        FocusRequester.Default
                    }
                }
            },
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, bottom = 16.dp)
        ) {
            if (movies.isNotEmpty()) {
                items(movies) { movie ->
                    val itemFocusKey = "content:$title:movie:${movie.id}"
                    TvMovieItem(
                        title = movie.title,
                        posterUrl = movie.posterUrl,
                        quality = movie.quality,
                        version = movie.version,
                        progressPercentage = movie.playbackProgress?.percentage,
                        cardModifier = rememberTvRestorableFocusModifier(
                            itemKey = itemFocusKey,
                            restoreFocusKey = restoreFocusKey,
                            onFocused = onItemFocused
                        )
                    ) {
                        onPrepareFocusRestore(itemFocusKey)
                        onClick(movie.id)
                    }
                }
            } else {
                items(series) { s ->
                    val itemFocusKey = "content:$title:series:${s.id}"
                    TvMovieItem(
                        title = s.title,
                        posterUrl = s.posterUrl,
                        quality = s.overlayQuality(),
                        version = s.overlayVersion(),
                        progressPercentage = s.activePlaybackProgress()?.percentage,
                        cardModifier = rememberTvRestorableFocusModifier(
                            itemKey = itemFocusKey,
                            restoreFocusKey = restoreFocusKey,
                            onFocused = onItemFocused
                        )
                    ) {
                        onPrepareFocusRestore(itemFocusKey)
                        onClick(s.id)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvMovieItem(
    title: String,
    posterUrl: String?,
    quality: String? = null,
    version: String? = null,
    progressPercentage: Int? = null,
    cardModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.width(140.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp), // Proporcje plakatu 2:3
        ) {
            Card(
                onClick = onClick,
                modifier = cardModifier.fillMaxSize(),
                shape = CardDefaults.shape(RoundedCornerShape(8.dp))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    com.filman.player.tv.ui.components.TvPosterInfoBadge(
                        quality = quality,
                        version = version,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(top = 8.dp, end = 8.dp)
                    )
                }
            }

            TvPlaybackProgressBar(
                progressPercentage = progressPercentage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .height(4.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .padding(top = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvMixedContentRow(
    title: String,
    items: List<Any>,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit,
    restoreFocusKey: String? = null,
    onItemFocused: (String) -> Unit = {},
    onPrepareFocusRestore: (String) -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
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
                        FocusRequester.Cancel
                    } else if (direction == androidx.compose.ui.focus.FocusDirection.Left) {
                        FocusRequester.Cancel
                    } else {
                        FocusRequester.Default
                    }
                }
            },
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, bottom = 16.dp)
        ) {
            items(items) { item ->
                when (item) {
                    is MovieView -> {
                        val itemFocusKey = "mixed:$title:movie:${item.id}"
                        TvMovieItem(
                            title = item.title,
                            posterUrl = item.posterUrl,
                            quality = item.quality,
                            version = item.version,
                            progressPercentage = item.playbackProgress?.percentage,
                            cardModifier = rememberTvRestorableFocusModifier(
                                itemKey = itemFocusKey,
                                restoreFocusKey = restoreFocusKey,
                                onFocused = onItemFocused
                            ),
                            onClick = {
                                onPrepareFocusRestore(itemFocusKey)
                                onMovieClick(item.id)
                            }
                        )
                    }
                    is SeriesView -> {
                        val itemFocusKey = "mixed:$title:series:${item.id}"
                        TvMovieItem(
                            title = item.title,
                            posterUrl = item.posterUrl,
                            quality = item.overlayQuality(),
                            version = item.overlayVersion(),
                            progressPercentage = item.activePlaybackProgress()?.percentage,
                            cardModifier = rememberTvRestorableFocusModifier(
                                itemKey = itemFocusKey,
                                restoreFocusKey = restoreFocusKey,
                                onFocused = onItemFocused
                            ),
                            onClick = {
                                onPrepareFocusRestore(itemFocusKey)
                                onSeriesClick(item.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvHeroImdbBadge(rate: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.tv.material3.Surface(
            modifier = Modifier.zIndex(1f),
            colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = Color(0xFFF3C317)),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = "IMDb",
                color = Color.Black,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium
            )
        }

        androidx.tv.material3.Surface(
            modifier = Modifier.offset(x = (-6).dp),
            shape = RoundedCornerShape(
                topStart = 2.dp,
                bottomStart = 2.dp,
                topEnd = 6.dp,
                bottomEnd = 6.dp
            ),
            colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = Color.Transparent),
            border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(0.6.dp, Color.White))
        ) {
            Text(
                text = rate,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(start = 18.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
            )
        }
    }
}

@Composable
private fun TvHeroValueBadge(text: String) {
    androidx.tv.material3.Surface(
        colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = Color.DarkGray.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}
