package com.filman.player.core.presentation.home

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryFeedSortTest {

    @Test
    fun `category feed sorts should map to expected api sort types`() {
        val expectedSortTypes = mapOf(
            CategoryFeedSort.CREATED_AT_DESC to "created_at",
            CategoryFeedSort.RATING_DESC to "rate",
            CategoryFeedSort.POPULAR_DESC to "view_count",
            CategoryFeedSort.RATE_COUNT_DESC to "rate_count",
            CategoryFeedSort.VIEWS_DESC to "view_legacy_count",
            CategoryFeedSort.IMDB_RATING_DESC to "imdb_rate",
            CategoryFeedSort.PREMIERE_DESC to "year"
        )

        expectedSortTypes.forEach { (sortOption, expectedType) ->
            assertEquals(expectedType, sortOption.apiSort.type)
            assertEquals("DESC", sortOption.apiSort.direction)
        }
    }
}
