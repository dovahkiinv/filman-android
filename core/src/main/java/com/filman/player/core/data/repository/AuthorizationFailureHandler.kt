@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.filman.player.core.data.repository

import com.filman.player.core.data.api.SessionState
import com.filman.player.core.data.api.TokenManager
import com.filman.player.core.data.api.model.auth.DeviceSlotConflict
import com.filman.player.core.data.api.model.auth.OccupiedDeviceView
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.Json
import retrofit2.HttpException

internal const val PremiumRequiredReason = "premium_required"
internal const val DeviceSlotOccupiedReason = "device_slot_occupied"
internal const val DeviceTakeoverCooldownReason = "device_takeover_cooldown"

class PremiumRequiredException : Exception("Premium membership is required.")

class DeviceSlotOccupiedException(
    val conflict: DeviceSlotConflict
) : Exception(conflict.message ?: "Device slot is occupied.")

class DeviceTakeoverCooldownException(
    val retryAfterSeconds: Int? = null
) : Exception("Device takeover cooldown is active.")

@Serializable
internal data class AuthorizationErrorBody(
    @SerialName("reason")
    val reason: String? = null,
    @SerialName("message")
    val message: String? = null,
    @JsonNames("slotType")
    @SerialName("slot_type")
    val slotType: String? = null,
    @JsonNames("canTakeOver")
    @SerialName("can_take_over")
    val canTakeOver: Boolean? = null,
    @SerialName("retry_after_seconds")
    val retryAfterSeconds: Int? = null,
    @JsonNames("occupiedDevice")
    @SerialName("occupied_device")
    val occupiedDevice: OccupiedDeviceView? = null
)

internal fun HttpException.isPremiumRequired(json: Json): Boolean {
    return code() == 401 && authorizationErrorBody(json)?.reason == PremiumRequiredReason
}

internal fun HttpException.deviceSlotConflict(json: Json): DeviceSlotConflict? {
    if (code() != 409) {
        return null
    }

    val errorBody = authorizationErrorBody(json) ?: return null
    if (errorBody.reason != DeviceSlotOccupiedReason) {
        return null
    }

    return DeviceSlotConflict(
        slotType = errorBody.slotType,
        canTakeOver = errorBody.canTakeOver == true,
        retryAfterSeconds = errorBody.retryAfterSeconds,
        occupiedDevice = errorBody.occupiedDevice,
        message = errorBody.message
    )
}

internal fun HttpException.deviceTakeoverCooldown(json: Json): Int? {
    if (code() != 409) {
        return null
    }

    val errorBody = authorizationErrorBody(json) ?: return null
    if (errorBody.reason != DeviceTakeoverCooldownReason) {
        return null
    }

    return errorBody.retryAfterSeconds
}

internal fun Throwable.toAuthDomainFailure(json: Json): Throwable {
    val httpException = this as? HttpException ?: return this
    if (httpException.isPremiumRequired(json)) {
        return PremiumRequiredException()
    }

    httpException.deviceSlotConflict(json)?.let { conflict ->
        return DeviceSlotOccupiedException(conflict)
    }

    httpException.deviceTakeoverCooldown(json)?.let { retryAfter ->
        return DeviceTakeoverCooldownException(retryAfter)
    }

    return this
}

internal fun Throwable.clearSessionIfAuthorizationFailed(tokenManager: TokenManager) {
    val httpException = this as? HttpException ?: return
    if ((httpException.code() == 401 || httpException.code() == 403) &&
        tokenManager.currentSessionState != SessionState.PremiumBlocked
    ) {
        tokenManager.clear()
    }
}

private fun HttpException.authorizationErrorBody(json: Json): AuthorizationErrorBody? {
    val rawBody = response()
        ?.errorBody()
        ?.source()
        ?.peek()
        ?.readUtf8()
        ?.takeIf(String::isNotBlank)
        ?: return null

    return runCatching {
        json.decodeFromString(AuthorizationErrorBody.serializer(), rawBody)
    }.getOrNull()
}
