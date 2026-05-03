package com.filman.player.core.data.api.model.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PlaybackProgressView(
    @SerialName("time")
    val time: Int = 0,
    @SerialName("duration")
    val duration: Int = 0,
    @SerialName("percentage")
    val percentage: Int = 0,
    @SerialName("updatedAt")
    val updatedAt: String? = null
)

@Serializable
data class PlaybackProgressUpdateRequest(
    @SerialName("time")
    val time: Int,
    @SerialName("duration")
    val duration: Int
)
