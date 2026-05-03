package com.filman.player.core.data.api.model.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginInput(
    @SerialName("username")
    val username: String,
    @SerialName("password")
    val password: String,
    @SerialName("deviceName")
    val deviceName: String? = null,
    @SerialName("devicePlatform")
    val devicePlatform: String? = null,
    @SerialName("deviceType")
    val deviceType: String? = null,
    @SerialName("appVersion")
    val appVersion: String? = null,
    @SerialName("takeOver")
    val takeOver: Boolean? = null
)
