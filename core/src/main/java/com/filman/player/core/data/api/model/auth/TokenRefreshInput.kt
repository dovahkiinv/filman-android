package com.filman.player.core.data.api.model.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TokenRefreshInput(
    @SerialName("refreshToken")
    val refreshToken: String
)
