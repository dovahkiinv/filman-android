package com.filman.player.core.data.api.model.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SeriesView(
    @SerialName("id")
    val id: Int,
    @SerialName("title")
    val title: String = "",
    @SerialName("description")
    val description: String? = "",
    @SerialName("available")
    val available: Boolean = true,
    @SerialName("year")
    val year: Int = 0,
    @SerialName("rate")
    val rate: Double = 0.0,
    @SerialName("imdb")
    val imdb: ImdbView? = null,
    @SerialName("quality")
    @Serializable(with = FlexibleStringValueSerializer::class)
    val quality: String? = null,
    @SerialName("version")
    @Serializable(with = FlexibleStringValueSerializer::class)
    val version: String? = null,
    @SerialName("viewCount")
    val viewCount: Int = 0,
    @SerialName("createdAt")
    val createdAt: String? = null,
    @SerialName("categoryIds")
    val categoryIds: List<Int> = emptyList(),
    @SerialName("posterUrl")
    val posterUrl: String? = null,
    @SerialName("bannerUrl")
    val bannerUrl: String? = null,
    @SerialName("activeEpisode")
    val activeEpisode: SeriesActiveEpisodeView? = null,
    @Serializable(with = SeasonsSerializer::class)
    @SerialName("seasons")
    val seasons: Map<String, List<SeriesEpisodeView>> = emptyMap()
)
