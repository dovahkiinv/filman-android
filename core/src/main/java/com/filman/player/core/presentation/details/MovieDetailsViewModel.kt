package com.filman.player.core.presentation.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.repository.ContentRepository
import com.filman.player.core.i18n.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class MovieDetailsViewModel @Inject constructor(
    private val contentRepository: ContentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<MovieDetailsState>(MovieDetailsState.Loading)
    val uiState: StateFlow<MovieDetailsState> = _uiState.asStateFlow()

    private val _isFavourite = MutableStateFlow(false)
    val isFavourite: StateFlow<Boolean> = _isFavourite.asStateFlow()

    private val _isInWatchlist = MutableStateFlow(false)
    val isInWatchlist: StateFlow<Boolean> = _isInWatchlist.asStateFlow()

    private val _recommendationsState = MutableStateFlow(DetailsRecommendationsState.idle())
    val recommendationsState: StateFlow<DetailsRecommendationsState> = _recommendationsState.asStateFlow()

    private var categoryMap: Map<Int, String> = emptyMap()
    private var currentId: Int? = null

    init {
        loadCategories()
    }

    private fun loadCategories() {
        viewModelScope.launch {
            contentRepository.getCategories().onSuccess { categories ->
                categoryMap = categories.associate { it.id to it.name }
            }
        }
    }

    fun loadMovieDetails(
        id: Int,
        showLoading: Boolean = true,
        preserveOnFailure: Boolean = false
    ) {
        currentId = id

        viewModelScope.launch {
            if (showLoading) {
                _uiState.value = MovieDetailsState.Loading
                _isFavourite.value = false
                _isInWatchlist.value = false
                _recommendationsState.value = DetailsRecommendationsState.loading()
            }

            contentRepository.getMovieDetails(id).onSuccess { movie ->
                if (currentId != id) return@onSuccess

                _uiState.value = MovieDetailsState.Success(
                    movie = movie,
                    categoryNames = movie.categoryIds.mapNotNull { categoryMap[it] }
                )
                refreshStatus(id)
                loadRecommendations(
                    sourceType = "movie",
                    sourceId = id,
                    preserveOnFailure = preserveOnFailure
                )
            }.onFailure {
                if (currentId == id && (!preserveOnFailure || _uiState.value !is MovieDetailsState.Success)) {
                    _recommendationsState.value = DetailsRecommendationsState.idle()
                    _uiState.value = MovieDetailsState.Error(
                        it.message?.let(UiText::raw) ?: UiText.key("details.error.load_failed")
                    )
                }
            }
        }
    }

    fun refreshCurrentMovieDetails() {
        val id = currentId ?: return
        loadMovieDetails(
            id = id,
            showLoading = _uiState.value !is MovieDetailsState.Success,
            preserveOnFailure = true
        )
    }

    private fun refreshStatus(targetId: Int) {
        viewModelScope.launch {
            contentRepository.getFavourites().onSuccess { favourites ->
                if (currentId == targetId) {
                    _isFavourite.value = favourites.movies.any { it.id == targetId }
                }
            }
        }

        viewModelScope.launch {
            contentRepository.getWatchlist().onSuccess { watchlist ->
                if (currentId == targetId) {
                    _isInWatchlist.value = watchlist.movies.any { it.id == targetId }
                }
            }
        }
    }

    fun toggleFavourite() {
        val id = currentId ?: return
        val wasFavourite = _isFavourite.value
        _isFavourite.value = !wasFavourite

        viewModelScope.launch {
            val result = if (wasFavourite) {
                contentRepository.removeFromFavourites("movie", id)
            } else {
                contentRepository.addToFavourites("movie", id)
            }

            result.onSuccess { visible ->
                if (currentId == id) {
                    _isFavourite.value = visible
                }
            }.onFailure {
                if (currentId == id) {
                    _isFavourite.value = wasFavourite
                }
            }
        }
    }

    fun toggleWatchlist() {
        val id = currentId ?: return
        val wasInWatchlist = _isInWatchlist.value
        _isInWatchlist.value = !wasInWatchlist

        viewModelScope.launch {
            val result = if (wasInWatchlist) {
                contentRepository.removeFromWatchlist("movie", id)
            } else {
                contentRepository.addToWatchlist("movie", id)
            }

            result.onSuccess { visible ->
                if (currentId == id) {
                    _isInWatchlist.value = visible
                }
            }.onFailure {
                if (currentId == id) {
                    _isInWatchlist.value = wasInWatchlist
                }
            }
        }
    }

    private fun loadRecommendations(
        sourceType: String,
        sourceId: Int,
        preserveOnFailure: Boolean
    ) {
        DetailsRecommendationType.values().forEach { recommendationType ->
            viewModelScope.launch {
                contentRepository.getRecommendations(
                    sourceType = sourceType,
                    sourceId = sourceId,
                    recommendationType = recommendationType.apiValue
                ).onSuccess { response ->
                    if (currentId == sourceId) {
                        updateRecommendationTab(
                            type = recommendationType,
                            state = DetailsRecommendationTabState(
                                items = response.items.take(MAX_RECOMMENDATIONS),
                                isLoading = false,
                                errorMessage = null
                            )
                        )
                    }
                }.onFailure {
                    if (currentId == sourceId && !preserveOnFailure) {
                        updateRecommendationTab(
                            type = recommendationType,
                            state = DetailsRecommendationTabState(
                                items = emptyList(),
                                isLoading = false,
                                errorMessage = it.message?.let(UiText::raw)
                                    ?: UiText.key(DEFAULT_RECOMMENDATION_ERROR_KEY)
                            )
                        )
                    }
                }
            }
        }
    }

    private fun updateRecommendationTab(
        type: DetailsRecommendationType,
        state: DetailsRecommendationTabState
    ) {
        _recommendationsState.value = _recommendationsState.value.copy(
            tabs = _recommendationsState.value.tabs + (type to state)
        )
    }

    private companion object {
        private const val MAX_RECOMMENDATIONS = 6
        private const val DEFAULT_RECOMMENDATION_ERROR_KEY = "details.recommendations.error.load_failed"
    }
}

sealed interface MovieDetailsState {
    data object Loading : MovieDetailsState
    data class Success(
        val movie: MovieView,
        val categoryNames: List<String> = emptyList()
    ) : MovieDetailsState

    data class Error(val message: UiText) : MovieDetailsState
}
