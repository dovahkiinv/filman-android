package com.filman.player.core.presentation.mylist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.data.repository.ContentRepository
import com.filman.player.core.i18n.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MyListViewModel @Inject constructor(
    private val contentRepository: ContentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<MyListState>(MyListState.Loading)
    val uiState: StateFlow<MyListState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData(
        showLoading: Boolean = true,
        preserveOnFailure: Boolean = false
    ) {
        viewModelScope.launch {
            if (showLoading) {
                _uiState.value = MyListState.Loading
            }

            val favouritesResult = contentRepository.getFavourites()
            val watchlistResult = contentRepository.getWatchlist()

            if (favouritesResult.isSuccess && watchlistResult.isSuccess) {
                val favourites = favouritesResult.getOrThrow()
                val watchlist = watchlistResult.getOrThrow()

                val favouriteMovies = favourites.movies
                    .map { async { contentRepository.getMovieDetails(it.id).getOrNull() } }
                    .awaitAll()
                    .filterNotNull()
                val favouriteSeries = favourites.series
                    .map { async { contentRepository.getSeriesDetails(it.id).getOrNull() } }
                    .awaitAll()
                    .filterNotNull()

                val watchlistMovies = watchlist.movies
                    .map { async { contentRepository.getMovieDetails(it.id).getOrNull() } }
                    .awaitAll()
                    .filterNotNull()
                val watchlistSeries = watchlist.series
                    .map { async { contentRepository.getSeriesDetails(it.id).getOrNull() } }
                    .awaitAll()
                    .filterNotNull()

                _uiState.value = MyListState.Success(
                    favouriteMovies = favouriteMovies,
                    favouriteSeries = favouriteSeries,
                    watchlistMovies = watchlistMovies,
                    watchlistSeries = watchlistSeries
                )
            } else if (!preserveOnFailure || _uiState.value !is MyListState.Success) {
                _uiState.value = MyListState.Error(UiText.key("my_list.error.load_failed"))
            }
        }
    }

    fun refreshCurrentData() {
        loadData(
            showLoading = _uiState.value !is MyListState.Success,
            preserveOnFailure = true
        )
    }
}

sealed interface MyListState {
    object Loading : MyListState

    data class Success(
        val favouriteMovies: List<MovieView>,
        val favouriteSeries: List<SeriesView>,
        val watchlistMovies: List<MovieView>,
        val watchlistSeries: List<SeriesView>
    ) : MyListState

    data class Error(val message: UiText) : MyListState
}
