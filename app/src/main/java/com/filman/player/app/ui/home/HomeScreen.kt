package com.filman.player.app.ui.home

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.filman.player.app.ui.components.ContentItem
import com.filman.player.app.ui.components.ContentRow
import com.filman.player.app.ui.components.HeroBanner
import com.filman.player.app.ui.components.MixedContentRow
import com.filman.player.app.ui.components.MovieItem
import com.filman.player.app.ui.components.TopContentRow
import com.filman.player.core.data.api.model.content.CategoryView
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.home.CategoryFeedSort
import com.filman.player.core.presentation.home.HomeCategoryFeedType
import com.filman.player.core.presentation.home.HomeState
import com.filman.player.core.presentation.home.HomeViewModel
import com.filman.player.core.presentation.media.rememberBannerGradientStartColor
import com.filman.player.core.presentation.series.activePlaybackProgress

private val DefaultCategoryFeedSort = CategoryFeedSort.CREATED_AT_DESC

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    refreshSignal: Int,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit,
    onSearchClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val categories by viewModel.categories.collectAsState()
    var showCategoryOverlay by remember { mutableStateOf(false) }
    var showSortOverlay by remember { mutableStateOf(false) }
    val currentSortOption = when (val state = uiState) {
        is HomeState.Success -> state.currentSortOption
        else -> DefaultCategoryFeedSort
    }
    val featuredPosterUrl = when (val state = uiState) {
        is HomeState.Success -> {
            when (val featured = state.featuredMovie ?: state.featuredSeries) {
                is MovieView -> featured.posterUrl
                is SeriesView -> featured.posterUrl
                else -> null
            }
        }
        else -> null
    }
    val homeBackgroundStartColor = rememberBannerGradientStartColor(
        bannerUrl = featuredPosterUrl,
        fallback = Color.Black
    )

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val rawScrollOffsetPx by remember(listState, density) {
        derivedStateOf {
            val itemStepPx = with(density) { 120.dp.toPx() }
            listState.firstVisibleItemIndex * itemStepPx +
                listState.firstVisibleItemScrollOffset.toFloat()
        }
    }
    val targetTopBarBackgroundAlpha by remember(listState, density) {
        derivedStateOf {
            val fadeDistancePx = with(density) { 220.dp.toPx() }
            (rawScrollOffsetPx / fadeDistancePx).coerceIn(0f, 1f)
        }
    }
    val topBarBackgroundAlpha by animateFloatAsState(
        targetValue = targetTopBarBackgroundAlpha,
        animationSpec = tween(durationMillis = 95),
        label = "topBarBackgroundAlpha"
    )
    val isAtBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            lastVisibleItem.index == layoutInfo.totalItemsCount - 1 &&
                lastVisibleItem.offset + lastVisibleItem.size <= layoutInfo.viewportEndOffset
        }
    }
    var areTopButtonsVisible by remember { mutableStateOf(true) }
    val topBarBottomPadding by animateDpAsState(
        targetValue = if (areTopButtonsVisible) 2.dp else 0.dp,
        animationSpec = tween(durationMillis = 180),
        label = "topBarBottomPadding"
    )
    val titleBottomPadding by animateDpAsState(
        targetValue = 0.dp,
        animationSpec = tween(durationMillis = 180),
        label = "titleBottomPadding"
    )

    LaunchedEffect(listState) {
        var previousIndex = 0
        var previousOffset = 0

        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (currentIndex, currentOffset) ->
            val scrollingDown = currentIndex > previousIndex ||
                (currentIndex == previousIndex && currentOffset > previousOffset)
            val scrollingUp = currentIndex < previousIndex ||
                (currentIndex == previousIndex && currentOffset < previousOffset)

            when {
                currentIndex == 0 && currentOffset == 0 -> areTopButtonsVisible = true
                scrollingDown -> areTopButtonsVisible = false
                scrollingUp && !isAtBottom -> areTopButtonsVisible = true
            }

            previousIndex = currentIndex
            previousOffset = currentOffset
        }
    }

    LaunchedEffect(refreshSignal) {
        if (refreshSignal > 0) {
            viewModel.refreshCurrentContent()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds()
    ) {
        AnchoredHomeBackground(
            scrollOffsetPx = rawScrollOffsetPx,
            startColor = homeBackgroundStartColor
        )

        when (val state = uiState) {
            is HomeState.Idle -> Unit

            is HomeState.Loading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            is HomeState.Error -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = resolveUiText(state.message).orEmpty(), color = Color.White)
                    Button(onClick = { viewModel.loadContent() }) {
                        Text(t("common.retry"))
                    }
                }
            }

            is HomeState.Success -> {
                if (state.categoryFeed != null) {
                    FilteredCategoryFeed(
                        state = state,
                        onMovieClick = onMovieClick,
                        onSeriesClick = onSeriesClick,
                        onSearchClick = onSearchClick,
                        onChangeCategory = { showCategoryOverlay = true },
                        onChangeSort = { showSortOverlay = true },
                        onClearFilters = viewModel::loadContent,
                        onLoadNextPage = viewModel::loadNextCategoryFeedPage
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 118.dp, bottom = 32.dp)
                        ) {
                            item {
                                val featured = state.featuredMovie ?: state.featuredSeries
                                featured?.let { item ->
                                    val (id, title, poster, year, rate, imdbRate, quality, version) = when (item) {
                                        is MovieView -> HomeHeroData(
                                            id = item.id,
                                            title = item.title,
                                            posterUrl = item.posterUrl,
                                            year = item.year,
                                            rate = item.rate,
                                            imdbRate = item.imdb?.rate,
                                            quality = item.quality,
                                            version = item.version
                                        )
                                        is SeriesView -> HomeHeroData(
                                            id = item.id,
                                            title = item.title,
                                            posterUrl = item.posterUrl,
                                            year = item.year,
                                            rate = item.rate,
                                            imdbRate = item.imdb?.rate,
                                            quality = item.quality,
                                            version = item.version
                                        )
                                        else -> HomeHeroData(
                                            id = 0,
                                            title = "",
                                            posterUrl = null,
                                            year = 0,
                                            rate = 0.0,
                                            imdbRate = null,
                                            quality = null,
                                            version = null
                                        )
                                    }
                                    val itemType = if (item is SeriesView) "series" else "movie"
                                    val isInWatchlist = when (item) {
                                        is SeriesView -> id in state.watchlistSeriesIds
                                        else -> id in state.watchlistMovieIds
                                    }
                                    Spacer(modifier = Modifier.height(9.dp))
                                    HeroBanner(
                                        title = title.substringBefore(" / ").trim(),
                                        bannerUrl = poster,
                                        year = year,
                                        rate = rate,
                                        imdbRate = imdbRate,
                                        quality = quality,
                                        version = version,
                                        isInWatchlist = isInWatchlist,
                                        onPlayClick = {
                                            if (item is SeriesView) onSeriesClick(id) else onMovieClick(id)
                                        },
                                        onMyListClick = {
                                            viewModel.toggleWatchlist(itemType, id)
                                        },
                                        onClick = {
                                            if (item is SeriesView) onSeriesClick(id) else onMovieClick(id)
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(9.dp))
                                }
                            }

//                            item {
//                                if (state.trendingMovies.isNotEmpty()) {
//                                    ContentRow(
//                                        title = t("home.section.trending_movies"),
//                                        items = state.trendingMovies.map {
//                                            ContentItem(
//                                                id = it.id,
//                                                title = it.title,
//                                                posterUrl = it.posterUrl,
//                                                quality = it.quality,
//                                                version = it.version,
//                                                progressPercentage = it.playbackProgress?.percentage
//                                            )
//                                        },
//                                        onItemClick = onMovieClick
//                                    )
//                                }
//                            }

                            item {
                                if (state.continueWatchingItems.isNotEmpty()) {
                                    MixedContentRow(
                                        title = t("home.section.continue_watching"),
                                        items = state.continueWatchingItems,
                                        onMovieClick = onMovieClick,
                                        onSeriesClick = onSeriesClick
                                    )
                                }
                            }
                            item {
                                if (state.topMovies.isNotEmpty()) {
                                    TopContentRow(
                                        title = t("home.section.top_movies"),
                                        items = state.topMovies.map {
                                            ContentItem(
                                                id = it.id,
                                                title = it.title,
                                                posterUrl = it.posterUrl,
                                                quality = it.quality,
                                                version = it.version,
                                                progressPercentage = it.playbackProgress?.percentage
                                            )
                                        },
                                        onItemClick = onMovieClick
                                    )
                                }
                            }
                            item {
                                if (state.randomMovies.isNotEmpty()) {
                                    ContentRow(
                                        title = t("home.section.recommended_movies"),
                                        items = state.randomMovies.map {
                                            ContentItem(
                                                id = it.id,
                                                title = it.title,
                                                posterUrl = it.posterUrl,
                                                quality = it.quality,
                                                version = it.version,
                                                progressPercentage = it.playbackProgress?.percentage
                                            )
                                        },
                                        onItemClick = onMovieClick
                                    )
                                }
                            }
                            item {
                                if (state.popularSeries.isNotEmpty()) {
                                    TopContentRow(
                                        title = t("home.section.top_series"),
                                        items = state.popularSeries.map {
                                            ContentItem(
                                                id = it.id,
                                                title = it.title,
                                                posterUrl = it.posterUrl,
                                                quality = it.quality,
                                                version = it.version,
                                                progressPercentage = it.activePlaybackProgress()?.percentage
                                            )
                                        },
                                        onItemClick = onSeriesClick
                                    )
                                }
                            }
                            item {
                                if (state.randomSeries.isNotEmpty()) {
                                    ContentRow(
                                        title = t("home.section.recommended_series"),
                                        items = state.randomSeries.map {
                                            ContentItem(
                                                id = it.id,
                                                title = it.title,
                                                posterUrl = it.posterUrl,
                                                quality = it.quality,
                                                version = it.version,
                                                progressPercentage = it.activePlaybackProgress()?.percentage
                                            )
                                        },
                                        onItemClick = onSeriesClick
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = topBarBackgroundAlpha))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(start = 16.dp, top = 6.dp, end = 10.dp, bottom = titleBottomPadding),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.clickable(onClick = viewModel::loadContent),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = t("home.title"),
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontWeight = FontWeight(1000),
                                            fontSynthesis = FontSynthesis.Weight,
                                            fontSize = 20.sp,
                                            letterSpacing = (-1.3).sp
                                        ),
                                        color = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = onSearchClick,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = t("common.search"),
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = areTopButtonsVisible,
                                enter = slideInVertically(initialOffsetY = { -it / 2 }) +
                                    expandVertically(expandFrom = Alignment.Top) +
                                    fadeIn(),
                                exit = slideOutVertically(targetOffsetY = { -it }) +
                                    shrinkVertically(shrinkTowards = Alignment.Top) +
                                    fadeOut()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(start = 16.dp, end = 16.dp, bottom = topBarBottomPadding),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    FilterChip(
                                        onClick = {
                                            viewModel.loadTypeFeed(
                                                contentType = HomeCategoryFeedType.SERIES,
                                                sortOption = DefaultCategoryFeedSort
                                            )
                                        },
                                        label = t("content.series")
                                    )
                                    FilterChip(
                                        onClick = {
                                            viewModel.loadTypeFeed(
                                                contentType = HomeCategoryFeedType.MOVIES,
                                                sortOption = DefaultCategoryFeedSort
                                            )
                                        },
                                        label = t("content.movies")
                                    )
                                    FilterChip(
                                        onClick = { showCategoryOverlay = true },
                                        label = t("home.filter.categories"),
                                        hasDropdown = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCategoryOverlay) {
            val activeFeed = (uiState as? HomeState.Success)?.categoryFeed
            CategoryOverlay(
                categories = categories,
                selectedCategoryId = activeFeed?.categoryId,
                onDismiss = { showCategoryOverlay = false },
                onCategorySelected = { categoryId ->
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
                    showCategoryOverlay = false
                }
            )
        }

        if (showSortOverlay && (uiState as? HomeState.Success)?.categoryFeed != null) {
            SortOverlay(
                selectedSort = currentSortOption,
                onDismiss = { showSortOverlay = false },
                onSortSelected = { sortOption ->
                    val categoryFeed = (uiState as? HomeState.Success)?.categoryFeed
                    if (categoryFeed != null) {
                        val categoryId = categoryFeed.categoryId
                        if (categoryId != null) {
                            viewModel.loadCategoryFeed(
                                categoryId = categoryId,
                                contentType = categoryFeed.contentType,
                                sortOption = sortOption
                            )
                        } else {
                            viewModel.loadTypeFeed(
                                contentType = categoryFeed.contentType,
                                sortOption = sortOption
                            )
                        }
                    }
                    showSortOverlay = false
                }
            )
        }
    }
}

private data class HomeHeroData(
    val id: Int,
    val title: String,
    val posterUrl: String?,
    val year: Int,
    val rate: Double,
    val imdbRate: String?,
    val quality: String?,
    val version: String?
)

@Composable
private fun FilteredCategoryFeed(
    state: HomeState.Success,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit,
    onSearchClick: () -> Unit,
    onChangeCategory: () -> Unit,
    onChangeSort: () -> Unit,
    onClearFilters: () -> Unit,
    onLoadNextPage: () -> Unit
) {
    val categoryFeed = state.categoryFeed ?: return
    val gridState = rememberLazyGridState()
    val itemsCount = when (categoryFeed.contentType) {
        HomeCategoryFeedType.COMMON -> categoryFeed.commonItems.size
        HomeCategoryFeedType.MOVIES -> categoryFeed.movies.size
        HomeCategoryFeedType.SERIES -> categoryFeed.series.size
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
            lastVisibleItemIndex >= gridState.layoutInfo.totalItemsCount - 4
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadNextPage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, top = 6.dp, end = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.clickable(onClick = onClearFilters),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = t("home.title"),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight(1000),
                            fontSynthesis = FontSynthesis.Weight,
                            fontSize = 20.sp,
                            letterSpacing = (-1.3).sp
                        ),
                        color = Color.White
                    )
                }
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = t("common.search"),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            ActiveFilterChips(
                labels = buildList {
                    when (categoryFeed.contentType) {
                        HomeCategoryFeedType.COMMON -> Unit
                        HomeCategoryFeedType.MOVIES -> add(t("content.movies"))
                        HomeCategoryFeedType.SERIES -> add(t("content.series"))
                    }
                },
                categoryLabel = categoryFeed.categoryName.takeIf { it.isNotBlank() },
                sortLabel = "${t("home.filter.sort")}: ${t(categoryFeed.sortOption.labelKey)}",
                onCategoryClick = onChangeCategory,
                onSortClick = onChangeSort,
                onClear = onClearFilters,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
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
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (categoryFeed.contentType) {
                    HomeCategoryFeedType.COMMON -> {
                        items(categoryFeed.commonItems, key = { "${it.contentType}-${it.id}" }) { item ->
                            MovieItem(
                                title = item.title,
                                posterUrl = item.posterUrl,
                                quality = item.quality,
                                version = item.version,
                                progressPercentage = when (item.contentType) {
                                    "series" -> item.activeEpisode?.playbackProgress?.percentage
                                    else -> item.playbackProgress?.percentage
                                },
                                fillWidth = true,
                                onClick = {
                                    when (item.contentType) {
                                        "series" -> onSeriesClick(item.id)
                                        else -> onMovieClick(item.id)
                                    }
                                }
                            )
                        }
                    }

                    HomeCategoryFeedType.MOVIES -> {
                        items(categoryFeed.movies, key = { it.id }) { movie ->
                            MovieItem(
                                title = movie.title,
                                posterUrl = movie.posterUrl,
                                quality = movie.quality,
                                version = movie.version,
                                progressPercentage = movie.playbackProgress?.percentage,
                                fillWidth = true,
                                onClick = { onMovieClick(movie.id) }
                            )
                        }
                    }

                    HomeCategoryFeedType.SERIES -> {
                        items(categoryFeed.series, key = { it.id }) { series ->
                            MovieItem(
                                title = series.title,
                                posterUrl = series.posterUrl,
                                quality = series.quality,
                                version = series.version,
                                progressPercentage = series.activePlaybackProgress()?.percentage,
                                fillWidth = true,
                                onClick = { onSeriesClick(series.id) }
                            )
                        }
                    }
                }

                if (categoryFeed.isLoadingNextPage) {
                    item(span = { GridItemSpan(3) }) {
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

@Composable
private fun AnchoredHomeBackground(
    scrollOffsetPx: Float,
    startColor: Color
) {
    val density = LocalDensity.current
    val fadeToBlackDistancePx = remember(density) { with(density) { 520.dp.toPx() } }
    val darkeningProgress = (scrollOffsetPx / fadeToBlackDistancePx).coerceIn(0f, 1f)
    val backgroundColor by animateColorAsState(
        targetValue = lerp(startColor, Color.Black, darkeningProgress),
        animationSpec = tween(durationMillis = 90),
        label = "homeBackgroundColor"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
    )
}

@Composable
private fun CategoryOverlay(
    categories: List<CategoryView>,
    selectedCategoryId: Int? = null,
    onDismiss: () -> Unit,
    onCategorySelected: (Int?) -> Unit
) {
    SelectionOverlay(
        options = buildList {
            add(
                SelectionOverlayOption(
                    key = AllCategoriesOptionKey,
                    label = t("home.filter.all_categories")
                )
            )
            addAll(
                categories.map {
                    SelectionOverlayOption(
                        key = it.id.toString(),
                        label = it.name
                    )
                }
            )
        },
        selectedKey = selectedCategoryId?.toString() ?: AllCategoriesOptionKey,
        onDismiss = onDismiss,
        onOptionSelected = { optionKey ->
            onCategorySelected(
                if (optionKey == AllCategoriesOptionKey) null else optionKey.toInt()
            )
        }
    )
}

@Composable
private fun SortOverlay(
    selectedSort: CategoryFeedSort,
    onDismiss: () -> Unit,
    onSortSelected: (CategoryFeedSort) -> Unit
) {
    SelectionOverlay(
        options = CategoryFeedSort.entries.map { sortOption ->
            SelectionOverlayOption(
                key = sortOption.name,
                label = t(sortOption.labelKey)
            )
        },
        selectedKey = selectedSort.name,
        onDismiss = onDismiss,
        onOptionSelected = { optionKey ->
            CategoryFeedSort.entries
                .firstOrNull { it.name == optionKey }
                ?.let(onSortSelected)
        }
    )
}

private data class SelectionOverlayOption(
    val key: String,
    val label: String
)

private const val AllCategoriesOptionKey = "all-categories"

@Composable
private fun SelectionOverlay(
    options: List<SelectionOverlayOption>,
    onDismiss: () -> Unit,
    onOptionSelected: (String) -> Unit,
    selectedKey: String? = null
) {
    val listState = rememberLazyListState()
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
                state = listState,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 96.dp)
            ) {
                items(options, key = { it.key }) { option ->
                    val isSelected = option.key == selectedKey
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.clickable { onOptionSelected(option.key) }
                    )
                }
            }

            Surface(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
                shape = CircleShape,
                color = Color.White,
                contentColor = Color.Black,
                shadowElevation = 10.dp
            ) {
                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = t("home.categories.close"),
                        tint = Color.Black,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChip(
    onClick: () -> Unit,
    label: String,
    isSelected: Boolean = false,
    hasDropdown: Boolean = false,
    elevation: Dp = 0.dp
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(32.dp),
        border = BorderStroke(
            1.2.dp,
            if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                Color.White.copy(alpha = 0.6f)
            }
        ),
        color = Color.Transparent,
        contentColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
        shadowElevation = elevation
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp)
            )
            if (hasDropdown) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(start = 4.dp, end = 10.dp)
                        .size(16.dp)
                )
            } else {
                Spacer(modifier = Modifier.width(14.dp))
            }
        }
    }
}

@Composable
private fun ActiveFilterChips(
    labels: List<String>,
    categoryLabel: String? = null,
    sortLabel: String? = null,
    onCategoryClick: (() -> Unit)? = null,
    onSortClick: (() -> Unit)? = null,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            onClick = onClear,
            shape = CircleShape,
            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.6f)),
            color = Color.Transparent,
            contentColor = Color.White
        ) {
            Box(
                modifier = Modifier.size(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            labels.forEach { label ->
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.6f)),
                    color = Color.Transparent,
                    contentColor = Color.White
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            onCategoryClick?.let { handleCategoryClick ->
                Surface(
                    onClick = handleCategoryClick,
                    shape = RoundedCornerShape(32.dp),
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.6f)),
                    color = Color.Transparent,
                    contentColor = Color.White
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, end = 10.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = categoryLabel
                                ?.let { "${t("home.filter.category")}: $it" }
                                ?: t("home.filter.categories"),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            sortLabel?.let { currentSortLabel ->
                Surface(
                    onClick = { onSortClick?.invoke() },
                    shape = RoundedCornerShape(32.dp),
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.6f)),
                    color = Color.Transparent,
                    contentColor = Color.White
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, end = 10.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = currentSortLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
