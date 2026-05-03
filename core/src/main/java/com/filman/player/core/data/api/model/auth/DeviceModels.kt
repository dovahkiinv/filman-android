@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.filman.player.core.data.api.model.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class DeviceAuthorizationCreateInput(
    @SerialName("deviceName")
    val deviceName: String,
    @SerialName("devicePlatform")
    val devicePlatform: String? = null,
    @SerialName("deviceType")
    val deviceType: String? = null,
    @SerialName("appVersion")
    val appVersion: String? = null
)

@Serializable
data class DeviceAuthorizationStartView(
    @SerialName("userCode")
    val userCode: String,
    @SerialName("deviceCode")
    val deviceCode: String,
    @SerialName("expiresAt")
    val expiresAt: Long,
    @SerialName("interval")
    val interval: Int
)

@Serializable
data class DeviceTokenInput(
    @SerialName("deviceCode")
    val deviceCode: String
)

@Serializable
data class DeviceTokenView(
    @SerialName("token")
    val token: String,
    @SerialName("refreshToken")
    val refreshToken: String,
    @SerialName("refreshTokenExpiration")
    val refreshTokenExpiration: Long,
    @SerialName("deviceCode")
    val deviceCode: String? = null
)

@Serializable
data class DeviceAuthorizationResolveByDeviceCodeInput(
    @SerialName("deviceCode")
    val deviceCode: String
)

@Serializable
data class DeviceAuthorizationResolveByUserCodeInput(
    @SerialName("userCode")
    val userCode: String
)

@Serializable
data class DeviceAuthorizationView(
    @SerialName("deviceCode")
    val deviceCode: String,
    @SerialName("userCode")
    val userCode: String,
    @SerialName("deviceName")
    val deviceName: String,
    @SerialName("status")
    val status: String? = null,
    @SerialName("devicePlatform")
    val devicePlatform: String? = null,
    @SerialName("deviceType")
    val deviceType: String? = null,
    @SerialName("appVersion")
    val appVersion: String? = null,
    @SerialName("expiresAt")
    val expiresAt: Long? = null
)

@Serializable
data class DeviceAuthorizationDecisionInput(
    @SerialName("deviceCode")
    val deviceCode: String,
    @SerialName("takeOver")
    val takeOver: Boolean? = null
)

@Serializable
data class LogoutInput(
    @SerialName("deviceCode")
    val deviceCode: String? = null
)

@Serializable
data class AuthErrorView(
    @SerialName("error")
    val error: String
)

@Serializable
data class OccupiedDeviceView(
    @JsonNames("deviceCode")
    @SerialName("device_code")
    val deviceCode: String? = null,
    @SerialName("name")
    val name: String? = null,
    @SerialName("platform")
    val platform: String? = null,
    @SerialName("type")
    val type: String? = null,
    @JsonNames("slotType")
    @SerialName("slot_type")
    val slotType: String? = null,
    @JsonNames("appVersion")
    @SerialName("app_version")
    val appVersion: String? = null,
    @JsonNames("createdAt")
    @SerialName("created_at")
    val createdAt: String? = null,
    @JsonNames("lastSeenAt")
    @SerialName("last_seen_at")
    val lastSeenAt: String? = null,
    @JsonNames("lastActivityAt")
    @SerialName("last_activity_at")
    val lastActivityAt: String? = null
)

data class DeviceSlotConflict(
    val slotType: String? = null,
    val canTakeOver: Boolean = false,
    val retryAfterSeconds: Int? = null,
    val occupiedDevice: OccupiedDeviceView? = null,
    val message: String? = null
)

sealed class DeviceTokenPollResult {
    object Success : DeviceTokenPollResult()
    object Pending : DeviceTokenPollResult()
    object AccessDenied : DeviceTokenPollResult()
    object AuthorizationConsumed : DeviceTokenPollResult()
    object ExpiredToken : DeviceTokenPollResult()
    object SlowDown : DeviceTokenPollResult()
    data class Failure(val message: String) : DeviceTokenPollResult()
    data class NetworkError(val message: String) : DeviceTokenPollResult()
}
