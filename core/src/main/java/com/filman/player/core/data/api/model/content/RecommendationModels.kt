package com.filman.player.core.data.api.model.content

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class RecommendationRequest(
    @SerialName("type")
    val type: String = "similar",
    @SerialName("page")
    val page: Int = 1,
    @EncodeDefault
    @SerialName("itemsPerPage")
    val itemsPerPage: Int = 10
)

@Serializable
data class RecommendationResponse(
    @SerialName("sourceType")
    val sourceType: String = "",
    @SerialName("sourceId")
    val sourceId: Int = 0,
    @SerialName("type")
    val type: String = "",
    @SerialName("items")
    val items: List<RecommendationItemView> = emptyList(),
    @SerialName("page")
    val page: Int = 1,
    @SerialName("itemsPerPage")
    val itemsPerPage: Int = 0
)

@Serializable
data class RecommendationItemView(
    @SerialName("type")
    val contentType: String = "",
    @SerialName("id")
    val id: Int,
    @SerialName("title")
    val title: String = "",
    @SerialName("description")
    val description: String = "",
    @SerialName("available")
    val available: Boolean = false,
    @SerialName("year")
    val year: Int = 0,
    @SerialName("rate")
    val rate: Double = 0.0,
    @SerialName("viewCount")
    val viewCount: Int = 0,
    @SerialName("score")
    val score: Int = 0,
    @SerialName("position")
    val position: Int = 0,
    @SerialName("posterUrl")
    val posterUrl: String? = null,
    @SerialName("bannerUrl")
    val bannerUrl: String? = null,
    @SerialName("createdAt")
    val createdAt: String? = null
)
