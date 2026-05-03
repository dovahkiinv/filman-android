package com.filman.player.core.data.api

import com.filman.player.core.data.api.model.content.*
import retrofit2.Response
import retrofit2.http.*

interface ContentApi {

    @GET("movies/{id}")
    suspend fun getMovie(@Path("id") id: Int): MovieView

    @POST("movies/{id}/playback-progress")
    suspend fun updateMoviePlaybackProgress(
        @Path("id") id: Int,
        @Body request: PlaybackProgressUpdateRequest
    ): PlaybackProgressView

    @POST("movies/search")
    suspend fun searchMovies(@Body payload: SearchPayload): MovieSearchView

    @GET("continue-watching/movies")
    suspend fun getContinueWatchingMovies(): ContinueWatchingMovieListView

    @GET("series/{id}")
    suspend fun getSeries(@Path("id") id: Int): SeriesView

    @GET("series/{seriesId}/episode/{episodeId}")
    suspend fun getEpisode(
        @Path("seriesId") seriesId: Int,
        @Path("episodeId") episodeId: Int
    ): SeriesEpisodeView

    @POST("series/{seriesId}/episode/{episodeId}/playback-progress")
    suspend fun updateEpisodePlaybackProgress(
        @Path("seriesId") seriesId: Int,
        @Path("episodeId") episodeId: Int,
        @Body request: PlaybackProgressUpdateRequest
    ): PlaybackProgressView

    @PUT("series/{seriesId}/episode/{episodeId}/watched")
    suspend fun markEpisodeAsWatched(
        @Path("seriesId") seriesId: Int,
        @Path("episodeId") episodeId: Int
    )

    @PUT("series/{seriesId}/episode/{episodeId}/active")
    suspend fun setActiveEpisode(
        @Path("seriesId") seriesId: Int,
        @Path("episodeId") episodeId: Int
    ): SeriesActiveEpisodeView

    @POST("series/search")
    suspend fun searchSeries(@Body payload: SearchPayload): SeriesSearchView

    @GET("continue-watching/series")
    suspend fun getContinueWatchingSeries(): ContinueWatchingSeriesListView

    @POST("common/search")
    suspend fun searchCommon(@Body payload: SearchPayload): CommonSearchView

    @POST("recommendations/{sourceType}/{sourceId}")
    suspend fun getRecommendations(
        @Path("sourceType") sourceType: String,
        @Path("sourceId") sourceId: Int,
        @Body payload: RecommendationRequest
    ): RecommendationResponse

    @GET("categories")
    suspend fun getCategories(): List<CategoryView>

    // Favourites
    @PUT("favourites")
    suspend fun addToFavourites(@Body request: FavouriteWatchlistRequest): FavouriteVisibilityView

    @HTTP(method = "DELETE", path = "favourites", hasBody = true)
    suspend fun removeFromFavourites(@Body request: FavouriteWatchlistRequest): Response<Unit>

    @GET("favourites")
    suspend fun getFavourites(): FavouriteListView

    // Watchlist
    @PUT("watchlist")
    suspend fun addToWatchlist(@Body request: FavouriteWatchlistRequest): Response<Unit>

    @HTTP(method = "DELETE", path = "watchlist", hasBody = true)
    suspend fun removeFromWatchlist(@Body request: FavouriteWatchlistRequest): Response<Unit>

    @GET("watchlist")
    suspend fun getWatchlist(): WatchlistListView

    @POST("signed-links")
    suspend fun createSignedLink(@Body request: SignedLinkCreateRequest): SignedLinkView

    @POST("signed-links/verify")
    suspend fun verifySignedLink(@Body request: SignedLinkVerifyRequest): Response<Unit>
}
