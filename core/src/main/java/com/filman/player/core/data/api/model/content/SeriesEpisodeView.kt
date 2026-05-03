package com.filman.player.core.data.api.model.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SeriesEpisodeView(
    @SerialName("id")
    val id: Int,
    @SerialName("title")
    val title: String = "",
    @SerialName("description")
    val description: String? = "",
    @SerialName("available")
    val available: Boolean = true,
    @SerialName("episode")
    val episode: Int = 0,
    @SerialName("season")
    val season: Int = 0,
    @SerialName("quality")
    @Serializable(with = FlexibleStringValueSerializer::class)
    val quality: String? = null,
    @SerialName("version")
    @Serializable(with = FlexibleStringValueSerializer::class)
    val version: String? = null,
    @SerialName("availableQualities")
    val availableQualities: List<String> = emptyList(),
    @SerialName("createdAt")
    val createdAt: String? = null,
    @SerialName("watched")
    val watched: Boolean = false,
    @SerialName("commentIds")
    val commentIds: List<Int> = emptyList(),
    @SerialName("playbackProgress")
    val playbackProgress: PlaybackProgressView? = null
)
