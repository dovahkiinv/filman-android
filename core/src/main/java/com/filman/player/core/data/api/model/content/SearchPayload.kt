package com.filman.player.core.data.api.model.content

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class SearchPayload(
    @SerialName("filters")
    val filters: List<Filter> = emptyList(),
    @SerialName("sorts")
    val sorts: List<Sort> = emptyList(),
    @SerialName("page")
    val page: Int = 1,
    @EncodeDefault
    @SerialName("itemsPerPage")
    val itemsPerPage: Int = 10
)

@Serializable
data class Filter(
    @SerialName("type")
    val type: String,
    @SerialName("condition")
    val condition: String? = null,
    @SerialName("payload")
    val payload: JsonElement? = null,
    @SerialName("value") // Alias support
    val value: JsonElement? = null
)

@Serializable
data class Sort(
    @SerialName("type")
    val type: String? = null,
    @SerialName("field") // Alias support
    val field: String? = null,
    @SerialName("direction")
    val direction: String? = null,
    @SerialName("dir") // Alias support
    val dir: String? = null
)
