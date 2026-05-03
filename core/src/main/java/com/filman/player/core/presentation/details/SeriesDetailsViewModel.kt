package com.filman.player.core.presentation.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.data.preferences.SeasonSelectionStore
import com.filman.player.core.data.repository.ContentRepository
import com.filman.player.core.i18n.UiText
import com.filman.player.core.presentation.series.SeriesSelectionResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SeriesDetailsViewModel @Inject constructor(
    private val contentRepository: ContentRepository,
    private val seasonSelectionStore: SeasonSelectionStore
) : ViewModel() {

    private val _uiState = MutableStateFlow<SeriesDetailsState>(SeriesDetailsState.Loading)
    val uiState: StateFlow<SeriesDetailsState> = _uiState.asStateFlow()

    private val _isFavourite = MutableStateFlow(false)
    val isFavourite: StateFlow<Boolean> = _isFavourite.asStateFlow()

    private val _isInWatchlist = MutableStateFlow(false)
    val isInWatchlist: StateFlow<Boolean> = _isInWatchlist.asStateFlow()

    private val _selectedSeason = MutableStateFlow<String?>(null)
    val selectedSeason: StateFlow<String?> = _selectedSeason.asStateFlow()

    private val _selectedEpisodeId = MutableStateFlow<Int?>(null)
    val selectedEpisodeId: StateFlow<Int?> = _selectedEpisodeId.asStateFlow()

    private val _recommendationsState = MutableStateFlow(DetailsRecommendationsState.idle())
    val recommendationsState: StateFlow<DetailsRecommendationsState> = _recommendationsState.asStateFlow()

    private var categoryMap: Map<Int, String> = emptyMap()
    private var currentId: Int? = null
    private var lastSyncedActiveEpisode: ActiveEpisodeSelection? = null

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

    fun loadSeriesDetails(
        id: Int,
        showLoading: Boolean = true,
        preserveOnFailure: Boolean = false
    ) {
        currentId = id

        viewModelScope.launch {
            if (showLoading) {
                _uiState.value = SeriesDetailsState.Loading
                _isFavourite.value = false
                _isInWatchlist.value = false
                _recommendationsState.value = DetailsRecommendationsState.loading()
            }

            contentRepository.getSeriesDetails(id).onSuccess { series ->
                if (currentId != id) return@onSuccess

                val selectedSeason = resolveSelectedSeason(id, series)
                _selectedSeason.value = selectedSeason
                _selectedEpisodeId.value = resolveSelectedEpisodeId(id, series, selectedSeason)
                _uiState.value = SeriesDetailsState.Success(
                    series = series,
                    categoryNames = series.categoryIds.mapNotNull { categoryMap[it] }
                )
                refreshStatus(id)
                loadRecommendations(
                    sourceType = "series",
                    sourceId = id,
                    preserveOnFailure = preserveOnFailure
                )
            }.onFailure {
                if (currentId == id && (!preserveOnFailure || _uiState.value !is SeriesDetailsState.Success)) {
                    _recommendationsState.value = DetailsRecommendationsState.idle()
                    _uiState.value = SeriesDetailsState.Error(
                        it.message?.let(UiText::raw) ?: UiText.key("details.error.load_failed")
                    )
                }
            }
        }
    }

    fun refreshCurrentSeriesDetails() {
        val id = currentId ?: return
        loadSeriesDetails(
            id = id,
            showLoading = _uiState.value !is SeriesDetailsState.Success,
            preserveOnFailure = true
        )
    }

    fun selectSeason(seasonKey: String) {
        val id = currentId ?: return
        _selectedSeason.value = seasonKey
        seasonSelectionStore.setSelectedSeason(id, seasonKey)
        val state = _uiState.value as? SeriesDetailsState.Success ?: return
        _selectedEpisodeId.value = resolveSelectedEpisodeId(id, state.series, seasonKey)
    }

    fun selectEpisode(episode: SeriesEpisodeView) {
        val id = currentId ?: return
        val seasonKey = episode.season.toString()
        _selectedSeason.value = seasonKey
        _selectedEpisodeId.value = episode.id
        seasonSelectionStore.setSelectedSeason(id, seasonKey)
        seasonSelectionStore.setSelectedEpisodeId(id, seasonKey, episode.id)
        syncActiveEpisode(seriesId = id, episode = episode)
    }

    private fun refreshStatus(targetId: Int) {
        viewModelScope.launch {
            contentRepository.getFavourites().onSuccess { favourites ->
                if (currentId == targetId) {
                    _isFavourite.value = favourites.series.any { it.id == targetId }
                }
            }
        }

        viewModelScope.launch {
            contentRepository.getWatchlist().onSuccess { watchlist ->
                if (currentId == targetId) {
                    _isInWatchlist.value = watchlist.series.any { it.id == targetId }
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
                contentRepository.removeFromFavourites("series", id)
            } else {
                contentRepository.addToFavourites("series", id)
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
                contentRepository.removeFromWatchlist("series", id)
            } else {
                contentRepository.addToWatchlist("series", id)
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

    fun markAsWatched(episodeId: Int) {
        val seriesId = currentId ?: return
        viewModelScope.launch {
            contentRepository.markEpisodeAsWatched(seriesId, episodeId).onSuccess {
                if (currentId == seriesId) {
                    loadSeriesDetails(seriesId)
                }
            }
        }
    }

    private fun resolveSelectedSeason(id: Int, series: SeriesView): String? {
        val savedSeason = seasonSelectionStore.getSelectedSeason(id)
        val resolvedSeason = SeriesSelectionResolver.resolveSelectedSeason(series, savedSeason)
        if (resolvedSeason != null && resolvedSeason != savedSeason) {
            seasonSelectionStore.setSelectedSeason(id, resolvedSeason)
        }
        return resolvedSeason
    }

    private fun resolveSelectedEpisodeId(id: Int, series: SeriesView, seasonKey: String?): Int? {
        val resolvedSeasonKey = seasonKey ?: return null
        val savedEpisodeId = seasonSelectionStore.getSelectedEpisodeId(id, resolvedSeasonKey)
        val resolvedEpisodeId = SeriesSelectionResolver.resolveSelectedEpisodeId(
            series = series,
            seasonKey = resolvedSeasonKey,
            savedEpisodeId = savedEpisodeId
        )
        if (resolvedEpisodeId != null && resolvedEpisodeId != savedEpisodeId) {
            seasonSelectionStore.setSelectedEpisodeId(id, resolvedSeasonKey, resolvedEpisodeId)
        }
        return resolvedEpisodeId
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

    private fun syncActiveEpisode(seriesId: Int, episode: SeriesEpisodeView) {
        val selection = ActiveEpisodeSelection(seriesId = seriesId, episodeId = episode.id)
        if (lastSyncedActiveEpisode == selection) return
        lastSyncedActiveEpisode = selection

        viewModelScope.launch {
            contentRepository.setActiveEpisode(seriesId, episode.id).onFailure {
                if (lastSyncedActiveEpisode == selection) {
                    lastSyncedActiveEpisode = null
                }
            }
        }
    }

    private companion object {
        private const val MAX_RECOMMENDATIONS = 6
        private const val DEFAULT_RECOMMENDATION_ERROR_KEY = "details.recommendations.error.load_failed"
    }

    private data class ActiveEpisodeSelection(
        val seriesId: Int,
        val episodeId: Int
    )
}

sealed interface SeriesDetailsState {
    data object Loading : SeriesDetailsState
    data class Success(
        val series: SeriesView,
        val categoryNames: List<String> = emptyList()
    ) : SeriesDetailsState

    data class Error(val message: UiText) : SeriesDetailsState
}
