package com.filman.player.core.data.repository

import com.filman.player.core.data.api.ContentApi
import com.filman.player.core.data.api.TokenManager
import com.filman.player.core.data.api.model.content.CategoryView
import com.filman.player.core.data.api.model.content.CommonSearchView
import com.filman.player.core.data.api.model.content.ContinueWatchingMovieListView
import com.filman.player.core.data.api.model.content.ContinueWatchingSeriesListView
import com.filman.player.core.data.api.model.content.FavouriteListView
import com.filman.player.core.data.api.model.content.FavouriteVisibilityView
import com.filman.player.core.data.api.model.content.FavouriteWatchlistRequest
import com.filman.player.core.data.api.model.content.MovieSearchView
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.PlaybackProgressUpdateRequest
import com.filman.player.core.data.api.model.content.PlaybackProgressView
import com.filman.player.core.data.api.model.content.RecommendationRequest
import com.filman.player.core.data.api.model.content.RecommendationResponse
import com.filman.player.core.data.api.model.content.SearchPayload
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.api.model.content.SeriesActiveEpisodeView
import com.filman.player.core.data.api.model.content.SeriesSearchView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.data.api.model.content.SignedLinkCreateRequest
import com.filman.player.core.data.api.model.content.SignedLinkSourceTarget
import com.filman.player.core.data.api.model.content.SignedLinkVerifyRequest
import com.filman.player.core.data.api.model.content.SignedLinkView
import com.filman.player.core.data.api.model.content.WatchlistListView
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class ContentRepository(
    private val contentApi: ContentApi,
    private val tokenManager: TokenManager,
    private val json: Json
) {

    suspend fun getMovies(payload: SearchPayload = SearchPayload()): Result<MovieSearchView> =
        runCatchingRepositoryCall { contentApi.searchMovies(payload) }

    suspend fun getContinueWatchingMovies(): Result<ContinueWatchingMovieListView> =
        runCatchingRepositoryCall { contentApi.getContinueWatchingMovies() }

    suspend fun getSeries(payload: SearchPayload = SearchPayload()): Result<SeriesSearchView> =
        runCatchingRepositoryCall { contentApi.searchSeries(payload) }

    suspend fun getContinueWatchingSeries(): Result<ContinueWatchingSeriesListView> =
        runCatchingRepositoryCall { contentApi.getContinueWatchingSeries() }

    suspend fun getCommon(payload: SearchPayload = SearchPayload()): Result<CommonSearchView> =
        runCatchingRepositoryCall { contentApi.searchCommon(payload) }

    suspend fun getRecommendations(
        sourceType: String,
        sourceId: Int,
        recommendationType: String,
        page: Int = 1,
        itemsPerPage: Int = DEFAULT_RECOMMENDATIONS_PAGE_SIZE
    ): Result<RecommendationResponse> = runCatchingRepositoryCall {
        contentApi.getRecommendations(
            sourceType = sourceType,
            sourceId = sourceId,
            payload = RecommendationRequest(
                type = recommendationType,
                page = page,
                itemsPerPage = itemsPerPage
            )
        )
    }

    suspend fun getMovieDetails(id: Int): Result<MovieView> =
        runCatchingRepositoryCall { contentApi.getMovie(id) }

    suspend fun updateMoviePlaybackProgress(
        id: Int,
        timeSeconds: Int,
        durationSeconds: Int
    ): Result<PlaybackProgressView> = runCatchingRepositoryCall {
        contentApi.updateMoviePlaybackProgress(
            id = id,
            request = PlaybackProgressUpdateRequest(
                time = timeSeconds,
                duration = durationSeconds
            )
        )
    }

    suspend fun getSeriesDetails(id: Int): Result<SeriesView> =
        runCatchingRepositoryCall { contentApi.getSeries(id) }

    suspend fun getEpisodeDetails(seriesId: Int, episodeId: Int): Result<SeriesEpisodeView> =
        runCatchingRepositoryCall { contentApi.getEpisode(seriesId, episodeId) }

    suspend fun updateEpisodePlaybackProgress(
        seriesId: Int,
        episodeId: Int,
        timeSeconds: Int,
        durationSeconds: Int
    ): Result<PlaybackProgressView> = runCatchingRepositoryCall {
        contentApi.updateEpisodePlaybackProgress(
            seriesId = seriesId,
            episodeId = episodeId,
            request = PlaybackProgressUpdateRequest(
                time = timeSeconds,
                duration = durationSeconds
            )
        )
    }

    suspend fun markEpisodeAsWatched(seriesId: Int, episodeId: Int): Result<Unit> =
        runCatchingRepositoryCall {
            contentApi.markEpisodeAsWatched(seriesId, episodeId)
            Unit
        }

    suspend fun setActiveEpisode(
        seriesId: Int,
        episodeId: Int
    ): Result<SeriesActiveEpisodeView> = runCatchingRepositoryCall {
        contentApi.setActiveEpisode(seriesId, episodeId)
    }

    suspend fun getCategories(): Result<List<CategoryView>> =
        runCatchingRepositoryCall { contentApi.getCategories() }

    suspend fun addToFavourites(sourceTarget: String, sourceId: Int): Result<Boolean> =
        runCatchingRepositoryCall {
            val response: FavouriteVisibilityView = contentApi.addToFavourites(
                FavouriteWatchlistRequest(sourceTarget, sourceId)
            )
            response.visible
        }

    suspend fun removeFromFavourites(sourceTarget: String, sourceId: Int): Result<Boolean> =
        runCatchingRepositoryCall {
            val response = contentApi.removeFromFavourites(
                FavouriteWatchlistRequest(sourceTarget, sourceId)
            )
            if (response.isSuccessful) {
                false
            } else {
                error("Blad usuwania z ulubionych")
            }
        }

    suspend fun getFavourites(): Result<FavouriteListView> =
        runCatchingRepositoryCall { contentApi.getFavourites() }

    suspend fun addToWatchlist(sourceTarget: String, sourceId: Int): Result<Boolean> =
        runCatchingRepositoryCall {
            val response = contentApi.addToWatchlist(
                FavouriteWatchlistRequest(sourceTarget, sourceId)
            )
            if (response.isSuccessful) {
                true
            } else {
                error("Blad dodawania do obejrzenia")
            }
        }

    suspend fun removeFromWatchlist(sourceTarget: String, sourceId: Int): Result<Boolean> =
        runCatchingRepositoryCall {
            val response = contentApi.removeFromWatchlist(
                FavouriteWatchlistRequest(sourceTarget, sourceId)
            )
            if (response.isSuccessful) {
                false
            } else {
                error("Blad usuwania z do obejrzenia")
            }
        }

    suspend fun getWatchlist(): Result<WatchlistListView> =
        runCatchingRepositoryCall { contentApi.getWatchlist() }

    suspend fun createSignedLink(
        sourceTarget: SignedLinkSourceTarget,
        sourceId: Int,
        code: String = DEFAULT_SIGNED_LINK_CODE,
        quality: String = DEFAULT_SIGNED_LINK_QUALITY
    ): Result<SignedLinkView> = runCatchingRepositoryCall {
        contentApi.createSignedLink(
            SignedLinkCreateRequest(
                sourceTarget = sourceTarget,
                sourceId = sourceId,
                code = code,
                data = JsonObject(
                    mapOf(
                        "quality" to JsonPrimitive(quality)
                    )
                )
            )
        )
    }

    suspend fun verifySignedLink(signature: String): Result<Boolean> =
        runCatchingRepositoryCall {
            contentApi.verifySignedLink(SignedLinkVerifyRequest(signature)).isSuccessful
        }

    private suspend fun <T> runCatchingRepositoryCall(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.clearSessionIfAuthorizationFailed(tokenManager, json)
            Result.failure(e)
        }
    }

    private companion object {
        private const val DEFAULT_SIGNED_LINK_CODE = "meganta_md5_v1"
        private const val DEFAULT_SIGNED_LINK_QUALITY = "auto"
        private const val DEFAULT_RECOMMENDATIONS_PAGE_SIZE = 10
    }
}
