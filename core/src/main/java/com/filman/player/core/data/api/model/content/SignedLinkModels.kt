package com.filman.player.core.data.api.model.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
enum class SignedLinkSourceTarget {
    @SerialName("movie")
    MOVIE,

    @SerialName("series")
    SERIES
}

@Serializable
data class SignedLinkCreateRequest(
    @SerialName("sourceTarget")
    val sourceTarget: SignedLinkSourceTarget,
    @SerialName("sourceId")
    val sourceId: Int,
    @SerialName("code")
    val code: String,
    @SerialName("data")
    val data: JsonObject = JsonObject(emptyMap())
)

@Serializable
data class SignedLinkVerifyRequest(
    @SerialName("signature")
    val signature: String
)

@Serializable
data class SignedLinkView(
    @SerialName("id")
    val id: Int,
    @SerialName("sourceTarget")
    val sourceTarget: SignedLinkSourceTarget,
    @SerialName("sourceId")
    val sourceId: Int,
    @SerialName("code")
    val code: String,
    @SerialName("data")
    val data: JsonElement,
    @SerialName("signature")
    val signature: String,
    @SerialName("url")
    val url: String,
    @SerialName("userId")
    val userId: Int,
    @SerialName("createdAt")
    val createdAt: String,
    @SerialName("expiresAt")
    val expiresAt: String
)
