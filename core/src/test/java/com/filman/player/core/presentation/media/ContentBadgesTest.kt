package com.filman.player.core.presentation.media

import com.filman.player.core.data.api.model.content.CommonSearchItemView
import com.filman.player.core.data.api.model.content.SeriesActiveEpisodeView
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.api.model.content.SeriesView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContentBadgesTest {

    @Test
    fun `series overlay quality prefers active episode qualities`() {
        val series = SeriesView(
            id = 1,
            activeEpisode = SeriesActiveEpisodeView(
                id = 10,
                quality = "1080p",
                version = "Lektor",
                availableQualities = listOf("1080p", "720p")
            ),
            quality = "HD"
        )

        assertEquals("1080p", series.overlayQuality())
        assertEquals("Lektor", series.overlayVersion())
    }

    @Test
    fun `series overlay quality falls back to first episode when active episode is missing`() {
        val series = SeriesView(
            id = 1,
            seasons = mapOf(
                "1" to listOf(
                    SeriesEpisodeView(
                        id = 11,
                        episode = 1,
                        season = 1,
                        quality = "720p",
                        version = "Napisy",
                        availableQualities = listOf("720p")
                    ),
                    SeriesEpisodeView(
                        id = 12,
                        episode = 2,
                        season = 1,
                        availableQualities = listOf("1080p")
                    )
                )
            ),
            quality = "HD"
        )

        assertEquals("720p", series.overlayQuality())
        assertEquals("Napisy", series.overlayVersion())
    }

    @Test
    fun `series overlay quality falls back to series quality when episode qualities are unavailable`() {
        val series = SeriesView(
            id = 1,
            quality = "HD"
        )

        assertEquals("HD", series.overlayQuality())
    }

    @Test
    fun `common search series overlay quality prefers active episode qualities`() {
        val item = CommonSearchItemView(
            contentType = "series",
            activeEpisode = SeriesActiveEpisodeView(
                id = 10,
                quality = "1080p",
                version = "Lektor",
                availableQualities = listOf("1080p", "720p")
            ),
            quality = "HD"
        )

        assertEquals("1080p", item.overlayQuality())
        assertEquals("Lektor", item.overlayVersion())
    }

    @Test
    fun `blank badge values resolve to null`() {
        val item = CommonSearchItemView(
            contentType = "movie",
            quality = "   ",
            version = ""
        )

        assertNull(item.overlayQuality())
        assertNull(item.overlayVersion())
    }
}
