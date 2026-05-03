package com.filman.player.core.presentation.series

import com.filman.player.core.data.api.model.content.PlaybackProgressView
import com.filman.player.core.data.api.model.content.SeriesActiveEpisodeView
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.api.model.content.SeriesView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeriesSelectionResolverTest {

    @Test
    fun `sortedEpisodes orders episodes across seasons`() {
        val series = seriesWithSeasons(
            "2" to listOf(
                episode(id = 21, season = 2, episode = 2),
                episode(id = 20, season = 2, episode = 1)
            ),
            "1" to listOf(
                episode(id = 11, season = 1, episode = 2),
                episode(id = 10, season = 1, episode = 1)
            )
        )

        val orderedIds = SeriesSelectionResolver.sortedEpisodes(series).map { it.id }

        assertEquals(listOf(10, 11, 20, 21), orderedIds)
    }

    @Test
    fun `resolveInitialEpisode prefers saved selection when no explicit episode was requested`() {
        val series = seriesWithSeasons(
            "1" to listOf(
                episode(id = 10, season = 1, episode = 1),
                episode(id = 11, season = 1, episode = 2)
            ),
            "2" to listOf(
                episode(id = 20, season = 2, episode = 1),
                episode(id = 21, season = 2, episode = 2)
            )
        )

        val initialEpisode = SeriesSelectionResolver.resolveInitialEpisode(
            series = series,
            requestedSeasonKey = "1",
            requestedEpisodeId = null,
            savedSeason = "2",
            savedEpisodeIdForSeason = { seasonKey ->
                if (seasonKey == "2") 21 else -1
            }
        )

        assertEquals(21, initialEpisode?.id)
    }

    @Test
    fun `resolveInitialEpisode falls back to requested season when nothing saved`() {
        val series = seriesWithSeasons(
            "1" to listOf(
                episode(id = 10, season = 1, episode = 1, watched = true),
                episode(id = 11, season = 1, episode = 2, watched = true)
            ),
            "2" to listOf(
                episode(id = 20, season = 2, episode = 1, watched = false),
                episode(id = 21, season = 2, episode = 2, watched = false)
            )
        )

        val initialEpisode = SeriesSelectionResolver.resolveInitialEpisode(
            series = series,
            requestedSeasonKey = "2",
            requestedEpisodeId = null,
            savedSeason = null,
            savedEpisodeIdForSeason = { -1 }
        )

        assertEquals(20, initialEpisode?.id)
    }

    @Test
    fun `resolveSelectedSeason prefers active episode from api`() {
        val series = seriesWithSeasons(
            "1" to listOf(
                episode(id = 10, season = 1, episode = 1),
                episode(id = 11, season = 1, episode = 2)
            ),
            "2" to listOf(
                episode(id = 20, season = 2, episode = 1)
            ),
            activeEpisodeId = 20
        )

        val selectedSeason = SeriesSelectionResolver.resolveSelectedSeason(
            series = series,
            savedSeason = "1"
        )

        assertEquals("2", selectedSeason)
    }

    @Test
    fun `resolveSelectedEpisode returns null for empty selected season`() {
        val series = seriesWithSeasons(
            "1" to emptyList(),
            "2" to listOf(
                episode(id = 20, season = 2, episode = 1)
            )
        )

        val episode = SeriesSelectionResolver.resolveSelectedEpisode(
            series = series,
            seasonKey = "1",
            selectedEpisodeId = null
        )

        assertEquals(null, episode)
    }

    @Test
    fun `resolveSelectedEpisode falls back to first episode when saved id is missing`() {
        val series = seriesWithSeasons(
            "2" to listOf(
                episode(id = 21, season = 2, episode = 2),
                episode(id = 20, season = 2, episode = 1)
            )
        )

        val episode = SeriesSelectionResolver.resolveSelectedEpisode(
            series = series,
            seasonKey = "2",
            selectedEpisodeId = 999
        )

        assertEquals(20, episode?.id)
    }

    @Test
    fun `resolveInitialEpisode prefers requested episode over saved and remote state`() {
        val series = seriesWithSeasons(
            "1" to listOf(
                episode(id = 10, season = 1, episode = 1),
                episode(id = 11, season = 1, episode = 2)
            ),
            "2" to listOf(
                episode(id = 20, season = 2, episode = 1),
                episode(id = 21, season = 2, episode = 2)
            ),
            activeEpisodeId = 20
        )

        val initialEpisode = SeriesSelectionResolver.resolveInitialEpisode(
            series = series,
            requestedSeasonKey = "1",
            requestedEpisodeId = 11,
            savedSeason = "2",
            savedEpisodeIdForSeason = { seasonKey ->
                if (seasonKey == "2") 21 else -1
            }
        )

        assertEquals(11, initialEpisode?.id)
    }

    @Test
    fun `findAdjacentEpisode returns next episode across seasons`() {
        val series = seriesWithSeasons(
            "1" to listOf(
                episode(id = 10, season = 1, episode = 1),
                episode(id = 11, season = 1, episode = 2)
            ),
            "2" to listOf(
                episode(id = 20, season = 2, episode = 1)
            )
        )

        val nextEpisode = SeriesSelectionResolver.findAdjacentEpisode(
            series = series,
            currentEpisodeId = 11,
            offset = 1
        )

        assertEquals(20, nextEpisode?.id)
    }

    @Test
    fun `findAdjacentEpisode returns previous episode across seasons`() {
        val series = seriesWithSeasons(
            "1" to listOf(
                episode(id = 10, season = 1, episode = 1)
            ),
            "2" to listOf(
                episode(id = 20, season = 2, episode = 1),
                episode(id = 21, season = 2, episode = 2)
            )
        )

        val previousEpisode = SeriesSelectionResolver.findAdjacentEpisode(
            series = series,
            currentEpisodeId = 20,
            offset = -1
        )

        assertEquals(10, previousEpisode?.id)
    }

    @Test
    fun `findAdjacentPlayableEpisode returns next episode across seasons`() {
        val series = seriesWithSeasons(
            "1" to listOf(
                episode(id = 10, season = 1, episode = 1),
                episode(id = 11, season = 1, episode = 2)
            ),
            "2" to listOf(
                episode(id = 20, season = 2, episode = 1)
            )
        )

        val nextEpisode = SeriesSelectionResolver.findAdjacentPlayableEpisode(
            series = series,
            currentEpisodeId = 11,
            offset = 1
        )

        assertEquals(20, nextEpisode?.id)
    }

    @Test
    fun `findAdjacentPlayableEpisode skips unavailable episodes`() {
        val series = seriesWithSeasons(
            "1" to listOf(
                episode(id = 10, season = 1, episode = 1),
                episode(id = 11, season = 1, episode = 2)
            ),
            "2" to listOf(
                episode(id = 20, season = 2, episode = 1, available = false),
                episode(id = 21, season = 2, episode = 2)
            )
        )

        val nextEpisode = SeriesSelectionResolver.findAdjacentPlayableEpisode(
            series = series,
            currentEpisodeId = 11,
            offset = 1
        )

        assertEquals(21, nextEpisode?.id)
    }

    @Test
    fun `activePlaybackProgress resolves progress from active episode in seasons`() {
        val series = seriesWithSeasons(
            "1" to listOf(
                episode(id = 10, season = 1, episode = 1),
                episode(
                    id = 11,
                    season = 1,
                    episode = 2,
                    playbackProgress = PlaybackProgressView(time = 120, duration = 2400, percentage = 5)
                )
            ),
            activeEpisode = SeriesActiveEpisodeView(
                id = 11,
                title = "Episode 11",
                season = 1,
                episode = 2,
                playbackProgress = null
            )
        )

        assertEquals(5, series.activePlaybackProgress()?.percentage)
    }

    @Test
    fun `activePlaybackProgress falls back to lightweight active episode payload`() {
        val series = seriesWithSeasons(
            "1" to emptyList(),
            activeEpisode = SeriesActiveEpisodeView(
                id = 11,
                title = "Episode 11",
                season = 1,
                episode = 2,
                playbackProgress = PlaybackProgressView(time = 300, duration = 2400, percentage = 13)
            )
        )

        assertEquals(13, series.activePlaybackProgress()?.percentage)
        assertNull(SeriesSelectionResolver.resolveActiveEpisode(series))
    }

    private fun seriesWithSeasons(
        vararg seasons: Pair<String, List<SeriesEpisodeView>>,
        activeEpisodeId: Int? = null,
        activeEpisode: SeriesActiveEpisodeView? = null
    ) = SeriesView(
        id = 1,
        title = "Test",
        activeEpisode = activeEpisode ?: activeEpisodeId?.let { activeId ->
            seasons
                .flatMap { it.second }
                .firstOrNull { it.id == activeId }
                ?.let { episode ->
                    SeriesActiveEpisodeView(
                        id = episode.id,
                        title = episode.title,
                        season = episode.season,
                        episode = episode.episode
                    )
                }
        },
        seasons = linkedMapOf(*seasons)
    )

    private fun episode(
        id: Int,
        season: Int,
        episode: Int,
        available: Boolean = true,
        watched: Boolean = false,
        playbackProgress: PlaybackProgressView? = null
    ) = SeriesEpisodeView(
        id = id,
        title = "Episode $id",
        available = available,
        season = season,
        episode = episode,
        watched = watched,
        playbackProgress = playbackProgress
    )
}
