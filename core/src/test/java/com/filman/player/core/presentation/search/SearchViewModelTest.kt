package com.filman.player.core.presentation.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

class SearchViewModelTest {

    @Test
    fun `trimSearchResultsForDisplay should keep only 9 items`() {
        val items = (1..12).toList()

        val result = trimSearchResultsForDisplay(items)

        assertEquals((1..9).toList(), result)
    }

    @Test
    fun `trimSearchResultsForDisplay should keep shorter lists unchanged`() {
        val items = (1..7).toList()

        val result = trimSearchResultsForDisplay(items)

        assertEquals(items, result)
    }

    @Test
    fun `buildSearchFilters should include title and direct filters`() {
        val result = buildSearchFilters("matrix")

        assertEquals(2, result.size)
        assertEquals("title", result[0].type)
        assertEquals("contains", result[0].condition)
        assertEquals(JsonPrimitive("matrix"), result[0].payload)
        assertNull(result[0].value)

        assertEquals("direct", result[1].type)
        assertEquals("not_equals", result[1].condition)
        assertEquals(JsonNull, result[1].value)
        assertNull(result[1].payload)
    }
}
