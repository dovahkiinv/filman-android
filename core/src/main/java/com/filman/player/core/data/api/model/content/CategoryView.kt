package com.filman.player.core.data.api.model.content

import kotlinx.serialization.Serializable

@Serializable
data class CategoryView(
    val id: Int,
    val name: String
)
