package com.filman.player.core.data.api.model.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FavouriteWatchlistRequest(
    @SerialName("sourceTarget")
    val sourceTarget: String, // "movie" or "series"
    @SerialName("sourceId")
    val sourceId: Int
)

@Serializable
data class FavouriteVisibilityView(
    @SerialName("visible")
    val visible: Boolean
)

@Serializable
data class WatchlistVisibilityView(
    @SerialName("visible")
    val visible: Boolean
)

@Serializable
data class FavouriteListView(
    @SerialName("movies")
    val movies: List<MovieView> = emptyList(),
    @SerialName("series")
    val series: List<SeriesView> = emptyList()
)

@Serializable
data class WatchlistListView(
    @SerialName("movies")
    val movies: List<MovieView> = emptyList(),
    @SerialName("series")
    val series: List<SeriesView> = emptyList()
)
