package com.filman.player.core.data.api.model.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginView(
    @SerialName("token")
    val token: String,

    @SerialName("refreshToken")
    val refreshToken: String,

    @SerialName("refreshTokenExpiration")
    val refreshTokenExpiration: Long,

    @SerialName("deviceCode")
    val deviceCode: String? = null
)
