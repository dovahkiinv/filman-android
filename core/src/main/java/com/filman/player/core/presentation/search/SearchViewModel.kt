package com.filman.player.core.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.api.model.content.Filter
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.SearchPayload
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.data.repository.ContentRepository
import com.filman.player.core.i18n.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

internal const val SEARCH_REQUEST_ITEMS_PER_PAGE = 10
internal const val SEARCH_VISIBLE_ITEMS_PER_SECTION = 9

internal fun <T> trimSearchResultsForDisplay(items: List<T>): List<T> =
    items.take(SEARCH_VISIBLE_ITEMS_PER_SECTION)

internal fun buildSearchFilters(query: String): List<Filter> = listOf(
    Filter(type = "title", condition = "contains", payload = JsonPrimitive(query)),
    Filter(type = "direct", condition = "not_equals", value = JsonNull)
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val contentRepository: ContentRepository
) : ViewModel() {

    companion object {
        private const val SEARCH_ITEMS_PER_PAGE = SEARCH_REQUEST_ITEMS_PER_PAGE
    }

    private val _uiState = MutableStateFlow<SearchState>(SearchState.Idle)
    val uiState: StateFlow<SearchState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var currentQuery: String = ""

    fun onQueryChanged(query: String) {
        currentQuery = query
        if (query.isBlank()) {
            _uiState.value = SearchState.Idle
            searchJob?.cancel()
            return
        }

        executeSearch(
            query = query,
            debounceMs = 500L,
            showLoading = true,
            preserveOnFailure = false
        )
    }

    fun refreshCurrentQuery() {
        val query = currentQuery.takeIf { it.isNotBlank() } ?: return
        executeSearch(
            query = query,
            debounceMs = 0L,
            showLoading = _uiState.value !is SearchState.Success,
            preserveOnFailure = true
        )
    }

    private fun executeSearch(
        query: String,
        debounceMs: Long,
        showLoading: Boolean,
        preserveOnFailure: Boolean
    ) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMs > 0) {
                delay(debounceMs)
            }
            if (showLoading) {
                _uiState.value = SearchState.Loading
            }

            val searchPayload = SearchPayload(
                filters = buildSearchFilters(query),
                itemsPerPage = SEARCH_ITEMS_PER_PAGE
            )
            val moviesResult = contentRepository.getMovies(searchPayload)
            val seriesResult = contentRepository.getSeries(searchPayload)

            if (moviesResult.isSuccess && seriesResult.isSuccess) {
                _uiState.value = SearchState.Success(
                    movies = trimSearchResultsForDisplay(moviesResult.getOrNull()?.items ?: emptyList()),
                    series = trimSearchResultsForDisplay(seriesResult.getOrNull()?.items ?: emptyList())
                )
            } else if (!preserveOnFailure || _uiState.value !is SearchState.Success) {
                _uiState.value = SearchState.Error(UiText.key("search.error.fetch_failed"))
            }
        }
    }
}

sealed interface SearchState {
    object Idle : SearchState
    object Loading : SearchState
    data class Success(val movies: List<MovieView>, val series: List<SeriesView>) : SearchState
    data class Error(val message: UiText) : SearchState
}
