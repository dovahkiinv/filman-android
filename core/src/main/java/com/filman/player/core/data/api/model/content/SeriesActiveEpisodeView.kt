package com.filman.player.core.data.api.model.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SeriesActiveEpisodeView(
    @SerialName("id")
    val id: Int,
    @SerialName("title")
    val title: String = "",
    @SerialName("season")
    val season: Int = 0,
    @SerialName("episode")
    val episode: Int = 0,
    @SerialName("quality")
    @Serializable(with = FlexibleStringValueSerializer::class)
    val quality: String? = null,
    @SerialName("version")
    @Serializable(with = FlexibleStringValueSerializer::class)
    val version: String? = null,
    @SerialName("availableQualities")
    val availableQualities: List<String> = emptyList(),
    @SerialName("playbackProgress")
    val playbackProgress: PlaybackProgressView? = null,
    @SerialName("updatedAt")
    val updatedAt: String? = null
)
