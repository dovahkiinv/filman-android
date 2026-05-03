package com.filman.player.core.presentation.details

import com.filman.player.core.data.api.model.content.RecommendationItemView
import com.filman.player.core.i18n.UiText

enum class DetailsRecommendationType(
    val apiValue: String
) {
    SEQUEL(apiValue = "sequel"),
    SIMILAR(apiValue = "similar")
}

data class DetailsRecommendationTabState(
    val items: List<RecommendationItemView> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null
)

data class DetailsRecommendationListItem(
    val item: RecommendationItemView,
    val isCollection: Boolean = false
)

data class DetailsMergedRecommendationState(
    val items: List<DetailsRecommendationListItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null
)

data class DetailsRecommendationsState(
    val tabs: Map<DetailsRecommendationType, DetailsRecommendationTabState> = defaultTabs()
) {
    operator fun get(type: DetailsRecommendationType): DetailsRecommendationTabState {
        return tabs[type] ?: DetailsRecommendationTabState()
    }

    fun mergedRecommendations(): DetailsMergedRecommendationState {
        val collectionTab = this[DetailsRecommendationType.SEQUEL]
        val similarTab = this[DetailsRecommendationType.SIMILAR]
        val mergedItems = linkedMapOf<String, DetailsRecommendationListItem>()

        collectionTab.items.forEach { item ->
            mergedItems[item.mergeKey()] = DetailsRecommendationListItem(
                item = item,
                isCollection = true
            )
        }
        similarTab.items.forEach { item ->
            mergedItems.putIfAbsent(
                item.mergeKey(),
                DetailsRecommendationListItem(item = item)
            )
        }

        val hasItems = mergedItems.isNotEmpty()

        return DetailsMergedRecommendationState(
            items = mergedItems.values.toList(),
            isLoading = !hasItems && (collectionTab.isLoading || similarTab.isLoading),
            errorMessage = if (hasItems) null else similarTab.errorMessage ?: collectionTab.errorMessage
        )
    }

    companion object {
        fun loading(): DetailsRecommendationsState = DetailsRecommendationsState(
            tabs = defaultTabs(isLoading = true)
        )

        fun idle(): DetailsRecommendationsState = DetailsRecommendationsState()

        private fun defaultTabs(
            isLoading: Boolean = false
        ): Map<DetailsRecommendationType, DetailsRecommendationTabState> {
            return DetailsRecommendationType.values().associateWith {
                DetailsRecommendationTabState(isLoading = isLoading)
            }
        }
    }
}

private fun RecommendationItemView.mergeKey(): String = "$contentType:$id"
