package com.filman.player.core.presentation.home

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.api.model.content.CategoryView
import com.filman.player.core.data.api.model.content.CommonSearchItemView
import com.filman.player.core.data.api.model.content.Filter
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.SearchPayload
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.data.api.model.content.Sort
import com.filman.player.core.data.repository.ContentRepository
import com.filman.player.core.i18n.UiText
import com.filman.player.core.presentation.media.overlayQuality
import com.filman.player.core.presentation.media.overlayVersion
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

@RequiresApi(Build.VERSION_CODES.O)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val contentRepository: ContentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeState>(HomeState.Loading)
    val uiState: StateFlow<HomeState> = _uiState.asStateFlow()

    private val _categories = MutableStateFlow<List<CategoryView>>(emptyList())
    val categories: StateFlow<List<CategoryView>> = _categories.asStateFlow()

    private val _focusedItemDetails = MutableStateFlow<Any?>(null)
    val focusedItemDetails: StateFlow<Any?> = _focusedItemDetails.asStateFlow()

    private var detailFetchJob: Job? = null

    init {
        loadCategories()
        loadContent()
    }

    fun loadCategories() {
        viewModelScope.launch {
            contentRepository.getCategories().onSuccess {
                _categories.value = it
            }
        }
    }

    fun loadFocusedItemDetails(item: Any?) {
        detailFetchJob?.cancel()

        if (item == null) {
            _focusedItemDetails.value = null
            return
        }

        // Optimistically set the summary item first
        _focusedItemDetails.value = item

        detailFetchJob = viewModelScope.launch {
            when (item) {
                is MovieView -> {
                    contentRepository.getMovieDetails(item.id).onSuccess { detailedMovie ->
                        if (_focusedItemDetails.value is MovieView && (_focusedItemDetails.value as MovieView).id == detailedMovie.id) {
                            _focusedItemDetails.value = detailedMovie
                        }
                    }
                }
                is SeriesView -> {
                    contentRepository.getSeriesDetails(item.id).onSuccess { detailedSeries ->
                        if (_focusedItemDetails.value is SeriesView && (_focusedItemDetails.value as SeriesView).id == detailedSeries.id) {
                            _focusedItemDetails.value = detailedSeries
                        }
                    }
                }
                is CommonSearchItemView -> {
                    when (item.contentType) {
                        "series" -> {
                            contentRepository.getSeriesDetails(item.id).onSuccess { detailedSeries ->
                                if (_focusedItemDetails.value is CommonSearchItemView && (_focusedItemDetails.value as CommonSearchItemView).id == detailedSeries.id) {
                                    _focusedItemDetails.value = item.copy(
                                        description = detailedSeries.description,
                                        quality = detailedSeries.overlayQuality() ?: item.quality,
                                        version = detailedSeries.overlayVersion() ?: item.version,
                                        activeEpisode = detailedSeries.activeEpisode
                                    )
                                }
                            }
                        }
                        else -> {
                            contentRepository.getMovieDetails(item.id).onSuccess { detailedMovie ->
                                if (_focusedItemDetails.value is CommonSearchItemView && (_focusedItemDetails.value as CommonSearchItemView).id == detailedMovie.id) {
                                    _focusedItemDetails.value = item.copy(
                                        description = detailedMovie.description,
                                        quality = detailedMovie.quality ?: item.quality,
                                        version = detailedMovie.version ?: item.version
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun loadContent(
        showLoading: Boolean = true,
        preserveOnFailure: Boolean = false
    ) {
        viewModelScope.launch {
            if (showLoading) {
                _uiState.value = HomeState.Loading
            }

            val successState = fetchHomeSuccess()
            if (successState != null) {
                _uiState.value = successState
            } else if (!preserveOnFailure || _uiState.value !is HomeState.Success) {
                _uiState.value = HomeState.Error(UiText.key("home.error.server"))
            }
        }
    }

    fun loadCategoryFeed(
        categoryId: Int,
        contentType: HomeCategoryFeedType,
        sortOption: CategoryFeedSort = DEFAULT_CATEGORY_FEED_SORT_OPTION,
        showLoading: Boolean = true,
        preserveOnFailure: Boolean = false
    ) = loadFeed(
        contentType = contentType,
        categoryId = categoryId,
        sortOption = sortOption,
        showLoading = showLoading,
        preserveOnFailure = preserveOnFailure
    )

    fun loadTypeFeed(
        contentType: HomeCategoryFeedType,
        sortOption: CategoryFeedSort = DEFAULT_CATEGORY_FEED_SORT_OPTION,
        showLoading: Boolean = true,
        preserveOnFailure: Boolean = false
    ) = loadFeed(
        contentType = contentType,
        categoryId = null,
        sortOption = sortOption,
        showLoading = showLoading,
        preserveOnFailure = preserveOnFailure
    )

    private fun loadFeed(
        contentType: HomeCategoryFeedType,
        categoryId: Int?,
        sortOption: CategoryFeedSort,
        showLoading: Boolean,
        preserveOnFailure: Boolean
    ) {
        viewModelScope.launch {
            if (showLoading) {
                _uiState.value = HomeState.Loading
            }

            val successState = fetchCategoryFeedSuccess(
                categoryId = categoryId,
                contentType = contentType,
                sortOption = sortOption,
                pagesToLoad = 1
            )
            if (successState != null) {
                _uiState.value = successState
            } else if (!preserveOnFailure || _uiState.value !is HomeState.Success) {
                _uiState.value = HomeState.Error(UiText.key("home.error.server"))
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun refreshCurrentContent() {
        val currentState = _uiState.value as? HomeState.Success
        when (val currentMode = currentState?.mode) {
            is HomeMode.Feed -> {
                loadFeed(
                    contentType = currentMode.data.contentType,
                    categoryId = currentMode.data.categoryId,
                    sortOption = currentMode.data.sortOption,
                    showLoading = false,
                    preserveOnFailure = true
                )
            }
            HomeMode.Dashboard, null -> {
                loadContent(
                    showLoading = false,
                    preserveOnFailure = true
                )
            }
        }
    }

    fun loadNextCategoryFeedPage() {
        val currentState = _uiState.value as? HomeState.Success ?: return
        val activeMode = currentState.mode as? HomeMode.Feed ?: return
        val currentFeed = activeMode.data

        if (currentFeed.isLoadingNextPage || !currentFeed.hasMorePages) {
            return
        }

        _uiState.update { state ->
            val success = state as? HomeState.Success ?: return@update state
            val feedMode = success.mode as? HomeMode.Feed ?: return@update state
            success.copy(
                mode = feedMode.copy(
                    data = feedMode.data.copy(isLoadingNextPage = true)
                )
            )
        }

        viewModelScope.launch {
            when (currentFeed.contentType) {
                HomeCategoryFeedType.COMMON -> {
                    val response = contentRepository.getCommon(
                        buildCommonCategoryFeedPayload(
                            categoryId = currentFeed.categoryId,
                            page = currentFeed.page + 1,
                            sortOption = currentFeed.sortOption
                        )
                    ).getOrNull()

                    if (response != null) {
                        val enrichedItems = enrichCommonItemsForBadges(response.items)
                        _uiState.update { state ->
                            val success = state as? HomeState.Success ?: return@update state
                            val feedMode = success.mode as? HomeMode.Feed ?: return@update state
                            val activeFeed = feedMode.data
                            if (activeFeed.categoryId != currentFeed.categoryId ||
                                activeFeed.contentType != currentFeed.contentType
                            ) {
                                return@update state
                            }
                            val requestedPage = activeFeed.page + 1
                            val mergedItems = mergeCommonItems(activeFeed.commonItems, enrichedItems)
                            val addedNewItems = mergedItems.size > activeFeed.commonItems.size
                            val canLoadMorePages = response.items.isNotEmpty() && addedNewItems
                            success.copy(
                                mode = feedMode.copy(
                                    data = activeFeed.copy(
                                        commonItems = mergedItems,
                                        page = if (canLoadMorePages) requestedPage else activeFeed.page,
                                        canLoadMorePages = canLoadMorePages,
                                        isLoadingNextPage = false
                                    )
                                )
                            )
                        }
                    } else {
                        resetCategoryFeedLoading()
                    }
                }

                HomeCategoryFeedType.MOVIES -> {
                    contentRepository.getMovies(
                        buildMovieCategoryFeedPayload(
                            categoryId = currentFeed.categoryId,
                            page = currentFeed.page + 1,
                            sortOption = currentFeed.sortOption
                        )
                    ).onSuccess { response ->
                        _uiState.update { state ->
                            val success = state as? HomeState.Success ?: return@update state
                            val feedMode = success.mode as? HomeMode.Feed ?: return@update state
                            val activeFeed = feedMode.data
                            if (activeFeed.categoryId != currentFeed.categoryId ||
                                activeFeed.contentType != currentFeed.contentType
                            ) {
                                return@update state
                            }
                            val requestedPage = activeFeed.page + 1
                            val mergedItems = mergeMovies(activeFeed.movies, response.items)
                            val addedNewItems = mergedItems.size > activeFeed.movies.size
                            val canLoadMorePages = response.items.isNotEmpty() && addedNewItems
                            success.copy(
                                mode = feedMode.copy(
                                    data = activeFeed.copy(
                                        movies = mergedItems,
                                        page = if (canLoadMorePages) requestedPage else activeFeed.page,
                                        canLoadMorePages = canLoadMorePages,
                                        isLoadingNextPage = false
                                    )
                                )
                            )
                        }
                    }.onFailure {
                        resetCategoryFeedLoading()
                    }
                }

                HomeCategoryFeedType.SERIES -> {
                    val response = contentRepository.getSeries(
                        buildSeriesCategoryFeedPayload(
                            categoryId = currentFeed.categoryId,
                            page = currentFeed.page + 1,
                            sortOption = currentFeed.sortOption
                        )
                    ).getOrNull()

                    if (response != null) {
                        val enrichedItems = enrichSeriesForBadges(response.items)
                        _uiState.update { state ->
                            val success = state as? HomeState.Success ?: return@update state
                            val feedMode = success.mode as? HomeMode.Feed ?: return@update state
                            val activeFeed = feedMode.data
                            if (activeFeed.categoryId != currentFeed.categoryId ||
                                activeFeed.contentType != currentFeed.contentType
                            ) {
                                return@update state
                            }
                            val requestedPage = activeFeed.page + 1
                            val mergedItems = mergeSeries(activeFeed.series, enrichedItems)
                            val addedNewItems = mergedItems.size > activeFeed.series.size
                            val canLoadMorePages = response.items.isNotEmpty() && addedNewItems
                            success.copy(
                                mode = feedMode.copy(
                                    data = activeFeed.copy(
                                        series = mergedItems,
                                        page = if (canLoadMorePages) requestedPage else activeFeed.page,
                                        canLoadMorePages = canLoadMorePages,
                                        isLoadingNextPage = false
                                    )
                                )
                            )
                        }
                    } else {
                        resetCategoryFeedLoading()
                    }
                }
            }
        }
    }

    private suspend fun fetchHomeSuccess(): HomeState.Success? {
        val dateSixDaysAgo = LocalDate.now().minusDays(6).format(DateTimeFormatter.ISO_DATE)
        val trendingMoviesDeferred = viewModelScope.async {
            contentRepository.getMovies(
                SearchPayload(
                    filters = listOf(
                        Filter(type = "created_at", condition = "gte", value = JsonPrimitive(dateSixDaysAgo)),
                        Filter(type = "direct", condition = "not_equals", value = JsonNull),
                        Filter(type = "view_legacy_count", condition = "lte", value = JsonPrimitive(12000))
                    ),
                    sorts = listOf(Sort(type = "view_legacy_count", direction = "DESC")),
                    itemsPerPage = HOME_INITIAL_PAGE_SIZE
                )
            )
        }

        val topMoviesDeferred = viewModelScope.async {
            contentRepository.getMovies(
                SearchPayload(
                    filters = listOf(
                        Filter(type = "view_date", condition = "gte", value = JsonPrimitive(3)),
                        Filter(type = "direct", condition = "not_equals", value = JsonNull),
                        Filter(type = "year", condition = "gte", value = JsonPrimitive(2018))
                    ),
                    sorts = listOf(Sort(type = "view_count", direction = "DESC")),
                    itemsPerPage = HOME_INITIAL_PAGE_SIZE
                )
            )
        }

        val randomMoviesDeferred = viewModelScope.async {
            contentRepository.getMovies(
                SearchPayload(
                    filters = listOf(
                        Filter(type = "slider", condition = "equals", value = JsonPrimitive(1)),
                        Filter(type = "direct", condition = "not_equals", value = JsonNull)
                    ),
                    sorts = listOf(Sort(type = "random", direction = "DESC")),
                    itemsPerPage = HOME_INITIAL_PAGE_SIZE
                )
            )
        }

        val popularSeriesDeferred = viewModelScope.async {
            contentRepository.getSeries(
                SearchPayload(
                    filters = listOf(
                        Filter(type = "view_date", condition = "gte", value = JsonPrimitive(2)),
                        Filter(type = "direct", condition = "not_equals", value = JsonNull)
                    ),
                    sorts = listOf(Sort(type = "view_count", direction = "DESC")),
                    itemsPerPage = HOME_INITIAL_PAGE_SIZE
                )
            )
        }

        val randomSeriesDeferred = viewModelScope.async {
            contentRepository.getSeries(
                SearchPayload(
                    filters = listOf(
                        Filter(type = "favourite", condition = "equals", value = JsonPrimitive(1)),
                        Filter(type = "direct", condition = "not_equals", value = JsonNull)
                    ),
                    sorts = listOf(Sort(type = "random", direction = "DESC")),
                    itemsPerPage = HOME_INITIAL_PAGE_SIZE
                )
            )
        }

        val continueWatchingMoviesDeferred = viewModelScope.async {
            contentRepository.getContinueWatchingMovies()
        }

        val continueWatchingSeriesDeferred = viewModelScope.async {
            contentRepository.getContinueWatchingSeries()
        }

        val watchlistDeferred = viewModelScope.async { contentRepository.getWatchlist() }

        val trendingResult = trendingMoviesDeferred.await()
        val topResult = topMoviesDeferred.await()
        val randomMoviesResult = randomMoviesDeferred.await()
        val popularSeriesResult = popularSeriesDeferred.await()
        val randomSeriesResult = randomSeriesDeferred.await()
        val continueWatchingMoviesResult = continueWatchingMoviesDeferred.await()
        val continueWatchingSeriesResult = continueWatchingSeriesDeferred.await()
        val watchlistResult = watchlistDeferred.await()

        if (trendingResult.isFailure && popularSeriesResult.isFailure) {
            return null
        }

        val topMovies = topResult.getOrNull()?.items.orEmpty()
        val featuredMovie = topMovies.firstOrNull()?.let {
            contentRepository.getMovieDetails(it.id).getOrNull() ?: it
        }

        val enrichedContinueWatchingMovies = continueWatchingMoviesResult.getOrNull()
            ?.items
            .orEmpty()
            .map { movie ->
                viewModelScope.async {
                    if (!movie.quality.isNullOrBlank() && !movie.version.isNullOrBlank()) {
                        movie
                    } else {
                        contentRepository.getMovieDetails(movie.id).getOrNull() ?: movie
                    }
                }
            }
            .awaitAll()
        val enrichedContinueWatchingSeries = continueWatchingSeriesResult.getOrNull()
            ?.items
            .orEmpty()
            .let { series -> enrichSeriesForBadges(series) }
        val enrichedPopularSeries = enrichSeriesForBadges(popularSeriesResult.getOrNull()?.items.orEmpty())
        val enrichedRandomSeries = enrichSeriesForBadges(randomSeriesResult.getOrNull()?.items.orEmpty())
        val watchlist = watchlistResult.getOrNull()
        return HomeState.Success(
            continueWatchingSeries = enrichedContinueWatchingSeries,
            continueWatchingMovies = enrichedContinueWatchingMovies,
            trendingMovies = trendingResult.getOrNull()?.items ?: emptyList(),
            topMovies = topMovies,
            randomMovies = randomMoviesResult.getOrNull()?.items ?: emptyList(),
            popularSeries = enrichedPopularSeries,
            randomSeries = enrichedRandomSeries,
            featuredMovie = featuredMovie,
            featuredSeries = null,
            watchlistMovieIds = watchlist?.movies?.map { it.id }?.toSet() ?: emptySet(),
            watchlistSeriesIds = watchlist?.series?.map { it.id }?.toSet() ?: emptySet(),
            mode = HomeMode.Dashboard
        )
    }

    private suspend fun fetchCategoryFeedSuccess(
        categoryId: Int?,
        contentType: HomeCategoryFeedType,
        sortOption: CategoryFeedSort,
        pagesToLoad: Int
    ): HomeState.Success? {
        val categoryName = categoryId?.let { id ->
            _categories.value.find { it.id == id }?.name
        }.orEmpty()
        var page = 1
        var requestedPage = 1
        var loadedPages = 0
        var canLoadMorePages = true
        val commonItems = mutableListOf<CommonSearchItemView>()
        val movies = mutableListOf<MovieView>()
        val series = mutableListOf<SeriesView>()

        while (loadedPages < pagesToLoad && canLoadMorePages) {
            when (contentType) {
                HomeCategoryFeedType.COMMON -> {
                    val response = contentRepository.getCommon(
                        buildCommonCategoryFeedPayload(
                            categoryId = categoryId,
                            page = requestedPage,
                            sortOption = sortOption
                        )
                    ).getOrNull() ?: return null
                    val enrichedItems = enrichCommonItemsForBadges(response.items)
                    val mergedItems = mergeCommonItems(commonItems, enrichedItems)
                    canLoadMorePages = response.items.isNotEmpty() && mergedItems.size > commonItems.size
                    commonItems.clear()
                    commonItems += mergedItems
                }

                HomeCategoryFeedType.MOVIES -> {
                    val response = contentRepository.getMovies(
                        buildMovieCategoryFeedPayload(
                            categoryId = categoryId,
                            page = requestedPage,
                            sortOption = sortOption
                        )
                    ).getOrNull() ?: return null
                    val mergedItems = mergeMovies(movies, response.items)
                    canLoadMorePages = response.items.isNotEmpty() && mergedItems.size > movies.size
                    movies.clear()
                    movies += mergedItems
                }

                HomeCategoryFeedType.SERIES -> {
                    val response = contentRepository.getSeries(
                        buildSeriesCategoryFeedPayload(
                            categoryId = categoryId,
                            page = requestedPage,
                            sortOption = sortOption
                        )
                    ).getOrNull() ?: return null
                    val enrichedItems = enrichSeriesForBadges(response.items)
                    val mergedItems = mergeSeries(series, enrichedItems)
                    canLoadMorePages = response.items.isNotEmpty() && mergedItems.size > series.size
                    series.clear()
                    series += mergedItems
                }
            }

            if (!canLoadMorePages) {
                break
            }

            page = requestedPage
            requestedPage += 1
            loadedPages += 1
        }

        return HomeState.Success(
            continueWatchingSeries = emptyList(),
            continueWatchingMovies = emptyList(),
            trendingMovies = emptyList(),
            topMovies = emptyList(),
            randomMovies = emptyList(),
            popularSeries = emptyList(),
            randomSeries = emptyList(),
            mode = HomeMode.Feed(
                data = CategoryFeed(
                    categoryId = categoryId,
                    categoryName = categoryName,
                    contentType = contentType,
                    sortOption = sortOption,
                    commonItems = commonItems,
                    movies = movies,
                    series = series,
                    page = page,
                    canLoadMorePages = canLoadMorePages
                )
            )
        )
    }

    fun toggleWatchlist(type: String, id: Int) {
        val currentState = _uiState.value as? HomeState.Success ?: return
        val wasInWatchlist = when (type) {
            "series" -> id in currentState.watchlistSeriesIds
            else -> id in currentState.watchlistMovieIds
        }

        _uiState.update { state ->
            val success = state as? HomeState.Success ?: return@update state
            when (type) {
                "series" -> success.copy(
                    watchlistSeriesIds = if (wasInWatchlist) {
                        success.watchlistSeriesIds - id
                    } else {
                        success.watchlistSeriesIds + id
                    }
                )

                else -> success.copy(
                    watchlistMovieIds = if (wasInWatchlist) {
                        success.watchlistMovieIds - id
                    } else {
                        success.watchlistMovieIds + id
                    }
                )
            }
        }

        viewModelScope.launch {
            val result = if (wasInWatchlist) {
                contentRepository.removeFromWatchlist(type, id)
            } else {
                contentRepository.addToWatchlist(type, id)
            }

            result.onSuccess { visible ->
                _uiState.update { state ->
                    val success = state as? HomeState.Success ?: return@update state
                    when (type) {
                        "series" -> success.copy(
                            watchlistSeriesIds = if (visible) {
                                success.watchlistSeriesIds + id
                            } else {
                                success.watchlistSeriesIds - id
                            }
                        )

                        else -> success.copy(
                            watchlistMovieIds = if (visible) {
                                success.watchlistMovieIds + id
                            } else {
                                success.watchlistMovieIds - id
                            }
                        )
                    }
                }
            }.onFailure {
                _uiState.update { state ->
                    val success = state as? HomeState.Success ?: return@update state
                    when (type) {
                        "series" -> success.copy(
                            watchlistSeriesIds = if (wasInWatchlist) {
                                success.watchlistSeriesIds + id
                            } else {
                                success.watchlistSeriesIds - id
                            }
                        )

                        else -> success.copy(
                            watchlistMovieIds = if (wasInWatchlist) {
                                success.watchlistMovieIds + id
                            } else {
                                success.watchlistMovieIds - id
                            }
                        )
                    }
                }
            }
        }
    }

    private fun resetCategoryFeedLoading() {
        _uiState.update { state ->
            val success = state as? HomeState.Success ?: return@update state
            val feedMode = success.mode as? HomeMode.Feed ?: return@update state
            success.copy(
                mode = feedMode.copy(
                    data = feedMode.data.copy(isLoadingNextPage = false)
                )
            )
        }
    }

    private suspend fun enrichSeriesForBadges(items: List<SeriesView>): List<SeriesView> =
        items.map { series ->
            viewModelScope.async {
                if (series.overlayQuality() != null && series.overlayVersion() != null) {
                    series
                } else {
                    contentRepository.getSeriesDetails(series.id).getOrNull() ?: series
                }
            }
        }.awaitAll()

    private suspend fun enrichCommonItemsForBadges(items: List<CommonSearchItemView>): List<CommonSearchItemView> =
        items.map { item ->
            viewModelScope.async {
                if (!item.contentType.equals("series", ignoreCase = true)) {
                    return@async item
                }

                if (item.overlayQuality() != null && item.overlayVersion() != null) {
                    return@async item
                }

                contentRepository.getSeriesDetails(item.id).getOrNull()?.let { detailedSeries ->
                    item.copy(
                        description = detailedSeries.description ?: item.description,
                        quality = detailedSeries.overlayQuality() ?: item.quality,
                        version = detailedSeries.overlayVersion() ?: item.version,
                        activeEpisode = detailedSeries.activeEpisode
                    )
                } ?: item
            }
        }.awaitAll()

    private fun mergeMovies(
        existing: List<MovieView>,
        incoming: List<MovieView>
    ): List<MovieView> {
        if (incoming.isEmpty()) return existing

        val seenIds = existing.mapTo(mutableSetOf()) { it.id }
        return buildList(existing.size + incoming.size) {
            addAll(existing)
            incoming.forEach { movie ->
                if (seenIds.add(movie.id)) {
                    add(movie)
                }
            }
        }
    }

    private fun mergeSeries(
        existing: List<SeriesView>,
        incoming: List<SeriesView>
    ): List<SeriesView> {
        if (incoming.isEmpty()) return existing

        val seenIds = existing.mapTo(mutableSetOf()) { it.id }
        return buildList(existing.size + incoming.size) {
            addAll(existing)
            incoming.forEach { seriesItem ->
                if (seenIds.add(seriesItem.id)) {
                    add(seriesItem)
                }
            }
        }
    }

    private fun mergeCommonItems(
        existing: List<CommonSearchItemView>,
        incoming: List<CommonSearchItemView>
    ): List<CommonSearchItemView> {
        if (incoming.isEmpty()) return existing

        val seenKeys = existing.mapTo(mutableSetOf()) { "${it.contentType}-${it.id}" }
        return buildList(existing.size + incoming.size) {
            addAll(existing)
            incoming.forEach { item ->
                val key = "${item.contentType}-${item.id}"
                if (seenKeys.add(key)) {
                    add(item)
                }
            }
        }
    }

    private fun buildMovieCategoryFeedPayload(
        categoryId: Int?,
        page: Int,
        sortOption: CategoryFeedSort
    ): SearchPayload =
        SearchPayload(
            filters = listOfNotNull(
                categoryId?.let {
                    Filter(type = "category", condition = "equals", value = JsonPrimitive(it))
                },
                Filter(type = "direct", condition = "not_equals", value = JsonNull)
            ),
            sorts = listOf(sortOption.apiSort),
            page = page,
            itemsPerPage = CATEGORY_FEED_PAGE_SIZE
        )

    private fun buildSeriesCategoryFeedPayload(
        categoryId: Int?,
        page: Int,
        sortOption: CategoryFeedSort
    ): SearchPayload =
        SearchPayload(
            filters = listOfNotNull(
                categoryId?.let {
                    Filter(type = "category", condition = "equals", value = JsonPrimitive(it))
                },
                Filter(type = "direct", condition = "not_equals", value = JsonNull)
            ),
            sorts = listOf(sortOption.apiSort),
            page = page,
            itemsPerPage = CATEGORY_FEED_PAGE_SIZE
        )

    private fun buildCommonCategoryFeedPayload(
        categoryId: Int?,
        page: Int,
        sortOption: CategoryFeedSort
    ): SearchPayload =
        SearchPayload(
            filters = listOfNotNull(
                categoryId?.let {
                    Filter(type = "category", condition = "equals", value = JsonPrimitive(it))
                },
                Filter(type = "direct", condition = "not_equals", value = JsonNull)
            ),
            sorts = listOf(sortOption.apiSort),
            page = page,
            itemsPerPage = CATEGORY_FEED_PAGE_SIZE
        )

    private companion object {
        private const val HOME_INITIAL_PAGE_SIZE = 10
        private const val CATEGORY_FEED_PAGE_SIZE = 10
        private val DEFAULT_CATEGORY_FEED_SORT_OPTION = CategoryFeedSort.CREATED_AT_DESC
    }
}

enum class HomeCategoryFeedType {
    COMMON,
    MOVIES,
    SERIES
}

enum class HomeContentFilter {
    ALL,
    MOVIES,
    SERIES
}

enum class CategoryFeedSort(
    val apiSort: Sort,
    val labelKey: String
) {
    CREATED_AT_DESC(
        apiSort = Sort(type = "created_at", direction = "DESC"),
        labelKey = "home.sort.created_at_desc"
    ),
    RATING_DESC(
        apiSort = Sort(type = "rate", direction = "DESC"),
        labelKey = "home.sort.rating_desc"
    ),
    POPULAR_DESC(
        apiSort = Sort(type = "view_count", direction = "DESC"),
        labelKey = "home.sort.popular_desc"
    ),
    RATE_COUNT_DESC(
        apiSort = Sort(type = "rate_count", direction = "DESC"),
        labelKey = "home.sort.rate_count_desc"
    ),
    VIEWS_DESC(
        apiSort = Sort(type = "view_legacy_count", direction = "DESC"),
        labelKey = "home.sort.views_desc"
    ),
    IMDB_RATING_DESC(
        apiSort = Sort(type = "imdb_rate", direction = "DESC"),
        labelKey = "home.sort.imdb_rating_desc"
    ),
    PREMIERE_DESC(
        apiSort = Sort(type = "year", direction = "DESC"),
        labelKey = "home.sort.premiere_desc"
    )
}

data class CategoryFeed(
    val categoryId: Int?,
    val categoryName: String,
    val contentType: HomeCategoryFeedType,
    val sortOption: CategoryFeedSort = CategoryFeedSort.CREATED_AT_DESC,
    val commonItems: List<CommonSearchItemView> = emptyList(),
    val movies: List<MovieView> = emptyList(),
    val series: List<SeriesView> = emptyList(),
    val page: Int = 1,
    val canLoadMorePages: Boolean = true,
    val isLoadingNextPage: Boolean = false
) {
    val hasMorePages: Boolean = canLoadMorePages
}

sealed interface HomeMode {
    object Dashboard : HomeMode

    data class Feed(
        val data: CategoryFeed
    ) : HomeMode {
        val selectedFilter: HomeContentFilter =
            when (data.contentType) {
                HomeCategoryFeedType.COMMON -> HomeContentFilter.ALL
                HomeCategoryFeedType.MOVIES -> HomeContentFilter.MOVIES
                HomeCategoryFeedType.SERIES -> HomeContentFilter.SERIES
            }
    }
}

sealed interface HomeState {
    object Idle : HomeState
    object Loading : HomeState

    data class Success(
        val continueWatchingSeries: List<SeriesView> = emptyList(),
        val continueWatchingMovies: List<MovieView> = emptyList(),
        val trendingMovies: List<MovieView>,
        val topMovies: List<MovieView> = emptyList(),
        val randomMovies: List<MovieView> = emptyList(),
        val popularSeries: List<SeriesView>,
        val randomSeries: List<SeriesView> = emptyList(),
        val featuredMovie: MovieView? = null,
        val featuredSeries: SeriesView? = null,
        val watchlistMovieIds: Set<Int> = emptySet(),
        val watchlistSeriesIds: Set<Int> = emptySet(),
        val mode: HomeMode = HomeMode.Dashboard
    ) : HomeState {
        val categoryFeed: CategoryFeed?
            get() = (mode as? HomeMode.Feed)?.data

        val activeCategoryId: Int?
            get() = categoryFeed?.categoryId

        val activeCategoryName: String?
            get() = categoryFeed?.categoryName?.takeIf { it.isNotBlank() }

        val selectedFilter: HomeContentFilter
            get() = when (val currentMode = mode) {
                HomeMode.Dashboard -> HomeContentFilter.ALL
                is HomeMode.Feed -> currentMode.selectedFilter
            }
        val continueWatchingItems: List<Any>
            get() = (continueWatchingMovies + continueWatchingSeries).sortedByDescending { item ->
                when (item) {
                    is com.filman.player.core.data.api.model.content.MovieView -> item.playbackProgress?.updatedAt ?: ""
                    is com.filman.player.core.data.api.model.content.SeriesView -> item.activeEpisode?.updatedAt ?: ""
                    else -> ""
                }
            }


        val currentSortOption: CategoryFeedSort
            get() = categoryFeed?.sortOption ?: CategoryFeedSort.CREATED_AT_DESC
    }

    data class Error(val message: UiText) : HomeState
}
