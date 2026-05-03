package com.filman.player.core.data.api.model.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CommonSearchView(
    @SerialName("items")
    val items: List<CommonSearchItemView> = emptyList(),
    @SerialName("page")
    val page: Int = 1,
    @SerialName("itemsPerPage")
    val itemsPerPage: Int = 0
)

@Serializable
data class CommonSearchItemView(
    @SerialName("type")
    val contentType: String = "",
    @SerialName("id")
    val id: Int = 0,
    @SerialName("title")
    val title: String = "",
    @SerialName("description")
    val description: String? = null,
    @SerialName("available")
    val available: Boolean = false,
    @SerialName("year")
    val year: Int = 0,
    @SerialName("rate")
    val rate: Double = 0.0,
    @SerialName("quality")
    @Serializable(with = FlexibleStringValueSerializer::class)
    val quality: String? = null,
    @SerialName("version")
    @Serializable(with = FlexibleStringValueSerializer::class)
    val version: String? = null,
    @SerialName("viewCount")
    val viewCount: Int = 0,
    @SerialName("posterUrl")
    val posterUrl: String? = null,
    @SerialName("bannerUrl")
    val bannerUrl: String? = null,
    @SerialName("createdAt")
    val createdAt: String? = null,
    @SerialName("categoryIds")
    val categoryIds: List<Int> = emptyList(),
    @SerialName("commentIds")
    val commentIds: List<Int>? = null,
    @SerialName("playbackProgress")
    val playbackProgress: PlaybackProgressView? = null,
    @SerialName("activeEpisode")
    val activeEpisode: SeriesActiveEpisodeView? = null
)
