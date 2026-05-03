package com.filman.player.core.data.api.model.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MovieSearchView(
    @SerialName("items")
    val items: List<MovieView>,
    @SerialName("page")
    val page: Int,
    @SerialName("itemsPerPage")
    val itemsPerPage: Int
)

@Serializable
data class SeriesSearchView(
    @SerialName("items")
    val items: List<SeriesView>,
    @SerialName("page")
    val page: Int,
    @SerialName("itemsPerPage")
    val itemsPerPage: Int
)

@Serializable
data class ContinueWatchingMovieListView(
    @SerialName("items")
    val items: List<MovieView> = emptyList()
)

@Serializable
data class ContinueWatchingSeriesListView(
    @SerialName("items")
    val items: List<SeriesView> = emptyList()
)
