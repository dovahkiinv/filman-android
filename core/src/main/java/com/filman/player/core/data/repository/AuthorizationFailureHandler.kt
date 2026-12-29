@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.filman.player.core.data.repository

import android.util.Log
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
internal const val DeviceRevokedReason = "device_revoked"
internal const val DeviceNotFoundReason = "device_not_found"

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

/**
 * Backend zwraca 401 z `reason: device_revoked` / `device_not_found`, gdy urzadzenie
 * zostalo wylogowane zdalnie (np. zalogowano sie na innym urzadzeniu i przejeto slot).
 */
internal fun HttpException.deviceRevocationReason(json: Json): String? {
    if (code() != 401 && code() != 403) {
        return null
    }

    val reason = authorizationErrorBody(json)?.reason ?: return null
    return reason.takeIf { it == DeviceRevokedReason || it == DeviceNotFoundReason }
}

internal fun Throwable.clearSessionIfAuthorizationFailed(tokenManager: TokenManager, json: Json? = null) {
    val httpException = this as? HttpException ?: return
    if ((httpException.code() == 401 || httpException.code() == 403) &&
        tokenManager.currentSessionState != SessionState.PremiumBlocked
    ) {
        val revocationReason = json?.let { httpException.deviceRevocationReason(it) }
        // Powod zapisujemy przed czyszczeniem sesji, zeby ekran logowania
        // mogl wyjasnic uzytkownikowi zdalne wylogowanie.
        revocationReason?.let { reason ->
            Log.w(LOG_TAG, "sesja zakonczona zdalnie: $reason")
            tokenManager.markSessionEndedRemotely(reason)
        }
        tokenManager.clear()
    }
}

private const val LOG_TAG = "FILMAN_AUTH"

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
