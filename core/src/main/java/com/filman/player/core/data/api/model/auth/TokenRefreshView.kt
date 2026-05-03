package com.filman.player.core.data.api.model.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TokenRefreshView(
    @SerialName("token")
    val token: String,
    @SerialName("deviceCode")
    val deviceCode: String? = null
)
