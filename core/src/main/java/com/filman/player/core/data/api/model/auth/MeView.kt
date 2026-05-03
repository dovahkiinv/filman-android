@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.filman.player.core.data.api.model.auth

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Serializable
data class MeView(
    @SerialName("id")
    val id: Int,
    @SerialName("email")
    val email: String? = null,
    @SerialName("username")
    val username: String,
    @JsonNames("premiumUntil")
    @SerialName("premium_until")
    val premiumUntil: String? = null,
    @JsonNames("token_expires_at")
    @SerialName("tokenExpiresAt")
    val tokenExpiresAt: Long? = null,
    @JsonNames("token_expires_in")
    @SerialName("tokenExpiresIn")
    val tokenExpiresIn: Long? = null,
    @JsonNames("server_time")
    @SerialName("serverTime")
    val serverTime: Long? = null,
    @JsonNames("device_code")
    @SerialName("deviceCode")
    val deviceCode: String? = null
) {
    val premiumUntilLabel: String?
        get() = premiumUntil?.toPremiumUntilLabel()
}

private fun String.toPremiumUntilLabel(): String {
    val value = trim()
    if (value.isBlank()) return value

    return runCatching {
        OffsetDateTime.parse(value).toLocalDate().format(PremiumUntilFormatter)
    }.getOrElse {
        runCatching {
            Instant.parse(value)
                .atOffset(java.time.ZoneOffset.UTC)
                .toLocalDate()
                .format(PremiumUntilFormatter)
        }.getOrElse {
            runCatching {
                LocalDate.parse(value).format(PremiumUntilFormatter)
            }.getOrDefault(value)
        }
    }
}

private val PremiumUntilFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
