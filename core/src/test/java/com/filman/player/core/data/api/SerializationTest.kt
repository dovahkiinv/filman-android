package com.filman.player.core.data.api

import com.filman.player.core.data.api.model.auth.DeviceAuthorizationView
import com.filman.player.core.data.api.model.auth.MeView
import com.filman.player.core.data.api.model.auth.OccupiedDeviceView
import com.filman.player.core.data.api.model.content.CommonSearchView
import com.filman.player.core.data.api.model.content.MovieSearchView
import com.filman.player.core.data.api.model.content.MovieView
import com.filman.player.core.data.api.model.content.RecommendationRequest
import com.filman.player.core.data.api.model.content.RecommendationResponse
import com.filman.player.core.data.api.model.content.SearchPayload
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.api.model.content.SeriesSearchView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.data.api.model.content.SignedLinkCreateRequest
import com.filman.player.core.data.api.model.content.SignedLinkSourceTarget
import com.filman.player.core.data.api.model.content.SignedLinkView
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SerializationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun `MovieView should deserialize when description is missing`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Movie",
                "year": 2024,
                "rate": 8.5
            }
        """.trimIndent()

        val movie = json.decodeFromString<MovieView>(rawJson)
        assertEquals(1, movie.id)
        assertEquals("Test Movie", movie.title)
        assertEquals("", movie.description)
    }

    @Test
    fun `SearchPayload should serialize filter values with native json types`() {
        val payload = SearchPayload(
            filters = listOf(
                com.filman.player.core.data.api.model.content.Filter(
                    type = "year",
                    condition = "gte",
                    value = JsonPrimitive(2018)
                ),
                com.filman.player.core.data.api.model.content.Filter(
                    type = "direct",
                    condition = "not_equals",
                    value = JsonNull
                ),
                com.filman.player.core.data.api.model.content.Filter(
                    type = "view_date",
                    condition = "between",
                    value = JsonObject(
                        mapOf(
                            "from" to JsonPrimitive("2026-03-01"),
                            "to" to JsonPrimitive("2026-03-07")
                        )
                    )
                )
            ),
            page = 1,
            itemsPerPage = 10
        )

        val encoded = json.encodeToString(payload)

        assertTrue(encoded.contains("\"value\":2018"))
        assertTrue(encoded.contains("\"value\":null"))
        assertTrue(encoded.contains("\"value\":{\"from\":\"2026-03-01\",\"to\":\"2026-03-07\"}"))
    }

    @Test
    fun `SearchPayload should encode default itemsPerPage`() {
        val encoded = json.encodeToString(SearchPayload())

        assertTrue(encoded.contains("\"itemsPerPage\":10"))
    }

    @Test
    fun `RecommendationRequest should encode default itemsPerPage`() {
        val encoded = json.encodeToString(RecommendationRequest())

        assertTrue(encoded.contains("\"itemsPerPage\":10"))
    }

    @Test
    fun `MovieView should deserialize when description is null`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Movie",
                "description": null,
                "year": 2024
            }
        """.trimIndent()

        val movie = json.decodeFromString<MovieView>(rawJson)
        assertEquals("", movie.description)
    }

    @Test
    fun `MovieView should deserialize playback progress`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Movie",
                "year": 2024,
                "playbackProgress": {
                    "time": 321,
                    "duration": 5400,
                    "percentage": 6,
                    "updatedAt": "2026-03-22T12:34:56+01:00"
                }
            }
        """.trimIndent()

        val movie = json.decodeFromString<MovieView>(rawJson)
        assertEquals(321, movie.playbackProgress?.time)
        assertEquals(5400, movie.playbackProgress?.duration)
        assertEquals(6, movie.playbackProgress?.percentage)
    }

    @Test
    fun `MovieView should deserialize metadata badges fields`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Movie",
                "imdb": {
                    "rate": 7.8
                },
                "quality": "1080p",
                "version": 2
            }
        """.trimIndent()

        val movie = json.decodeFromString<MovieView>(rawJson)
        assertEquals("7.8", movie.imdb?.rate)
        assertEquals("1080p", movie.quality)
        assertEquals("2", movie.version)
    }

    @Test
    fun `MovieView should deserialize available qualities`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Movie",
                "availableQualities": ["1080p", "720p", "480p"]
            }
        """.trimIndent()

        val movie = json.decodeFromString<MovieView>(rawJson)
        assertEquals(listOf("1080p", "720p", "480p"), movie.availableQualities)
    }

    @Test
    fun `SeriesView should deserialize when description is missing`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Series",
                "seasons": {}
            }
        """.trimIndent()

        val series = json.decodeFromString<SeriesView>(rawJson)
        assertEquals("", series.description)
    }

    @Test
    fun `SeriesView should deserialize active episode`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Series",
                "activeEpisode": {
                    "id": 11,
                    "title": "Episode 11",
                    "season": 1,
                    "episode": 2,
                    "playbackProgress": {
                        "time": 120,
                        "duration": 2400,
                        "percentage": 5,
                        "updatedAt": "2026-03-22T12:00:00+01:00"
                    },
                    "updatedAt": "2026-03-22T12:34:56+01:00"
                },
                "seasons": {
                    "1": [
                        {
                            "id": 10,
                            "title": "Episode 10",
                            "episode": 1,
                            "season": 1
                        },
                        {
                            "id": 11,
                            "title": "Episode 11",
                            "episode": 2,
                            "season": 1
                        }
                    ]
                }
            }
        """.trimIndent()

        val series = json.decodeFromString<SeriesView>(rawJson)
        assertEquals(11, series.activeEpisode?.id)
        assertEquals(2, series.activeEpisode?.episode)
        assertEquals(120, series.activeEpisode?.playbackProgress?.time)
    }

    @Test
    fun `SeriesView should deserialize metadata badges fields`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Series",
                "imdb": {
                    "rate": "8.4"
                },
                "quality": 2160,
                "version": "PL",
                "seasons": {}
            }
        """.trimIndent()

        val series = json.decodeFromString<SeriesView>(rawJson)
        assertEquals("8.4", series.imdb?.rate)
        assertEquals("2160", series.quality)
        assertEquals("PL", series.version)
    }

    @Test
    fun `SeriesSearchView should deserialize items without seasons`() {
        val rawJson = """
            {
                "items": [
                    {
                        "id": 9,
                        "title": "Dark",
                        "activeEpisode": {
                            "id": 3,
                            "title": "Secrets",
                            "season": 1,
                            "episode": 3
                        }
                    }
                ],
                "page": 1,
                "itemsPerPage": 20
            }
        """.trimIndent()

        val response = json.decodeFromString<SeriesSearchView>(rawJson)
        assertEquals(1, response.items.size)
        assertEquals(9, response.items.first().id)
        assertTrue(response.items.first().seasons.isEmpty())
        assertEquals(3, response.items.first().activeEpisode?.id)
    }

    @Test
    fun `MovieSearchView should deserialize without pagination totals`() {
        val rawJson = """
            {
                "items": [
                    {
                        "id": 7,
                        "title": "Heat"
                    }
                ],
                "page": 1,
                "itemsPerPage": 20
            }
        """.trimIndent()

        val response = json.decodeFromString<MovieSearchView>(rawJson)
        assertEquals(1, response.items.size)
        assertEquals(7, response.items.first().id)
        assertEquals(1, response.page)
        assertEquals(20, response.itemsPerPage)
    }

    @Test
    fun `SeriesSearchView should deserialize without pagination totals`() {
        val rawJson = """
            {
                "items": [
                    {
                        "id": 9,
                        "title": "Dark"
                    }
                ],
                "page": 1,
                "itemsPerPage": 20
            }
        """.trimIndent()

        val response = json.decodeFromString<SeriesSearchView>(rawJson)
        assertEquals(1, response.items.size)
        assertEquals(9, response.items.first().id)
        assertEquals(1, response.page)
        assertEquals(20, response.itemsPerPage)
    }

    @Test
    fun `MovieSearchView should deserialize without pagination totals and preserve paging fields`() {
        val rawJson = """
            {
                "items": [
                    {
                        "id": 7,
                        "title": "Heat"
                    }
                ],
                "page": 1,
                "itemsPerPage": 20
            }
        """.trimIndent()

        val response = json.decodeFromString<MovieSearchView>(rawJson)
        assertEquals(1, response.items.size)
        assertEquals(1, response.page)
        assertEquals(20, response.itemsPerPage)
    }

    @Test
    fun `SeriesSearchView should deserialize without pagination totals and preserve paging fields`() {
        val rawJson = """
            {
                "items": [
                    {
                        "id": 9,
                        "title": "Dark"
                    }
                ],
                "page": 1,
                "itemsPerPage": 20
            }
        """.trimIndent()

        val response = json.decodeFromString<SeriesSearchView>(rawJson)
        assertEquals(1, response.items.size)
        assertEquals(1, response.page)
        assertEquals(20, response.itemsPerPage)
    }

    @Test
    fun `CommonSearchView should deserialize without pagination totals`() {
        val rawJson = """
            {
                "items": [
                    {
                        "type": "movie",
                        "id": 7,
                        "title": "Heat"
                    }
                ],
                "page": 1,
                "itemsPerPage": 21
            }
        """.trimIndent()

        val response = json.decodeFromString<CommonSearchView>(rawJson)
        assertEquals(1, response.items.size)
        assertEquals(1, response.page)
        assertEquals(21, response.itemsPerPage)
    }

    @Test
    fun `SeriesEpisodeView should deserialize when description is missing`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Episode",
                "episode": 1,
                "season": 1
            }
        """.trimIndent()

        val episode = json.decodeFromString<SeriesEpisodeView>(rawJson)
        assertEquals("", episode.description)
        assertTrue(episode.available)
    }

    @Test
    fun `SeriesEpisodeView should deserialize playback progress`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Episode",
                "episode": 1,
                "season": 1,
                "playbackProgress": {
                    "time": 95,
                    "duration": 1800,
                    "percentage": 5,
                    "updatedAt": "2026-03-22T12:34:56+01:00"
                }
            }
        """.trimIndent()

        val episode = json.decodeFromString<SeriesEpisodeView>(rawJson)
        assertEquals(95, episode.playbackProgress?.time)
        assertEquals(1800, episode.playbackProgress?.duration)
    }

    @Test
    fun `SeriesEpisodeView should deserialize available qualities`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Episode",
                "episode": 1,
                "season": 1,
                "availableQualities": ["1080p", "720p"]
            }
        """.trimIndent()

        val episode = json.decodeFromString<SeriesEpisodeView>(rawJson)
        assertEquals(listOf("1080p", "720p"), episode.availableQualities)
    }

    @Test
    fun `SeriesEpisodeView should deserialize unavailable episode`() {
        val rawJson = """
            {
                "id": 1,
                "title": "Test Episode",
                "episode": 1,
                "season": 1,
                "available": false
            }
        """.trimIndent()

        val episode = json.decodeFromString<SeriesEpisodeView>(rawJson)
        assertFalse(episode.available)
    }

    @Test
    fun `SignedLinkCreateRequest should encode requested quality in data`() {
        val encoded = json.encodeToString(
            SignedLinkCreateRequest(
                sourceTarget = SignedLinkSourceTarget.MOVIE,
                sourceId = 7,
                code = "meganta_md5_v1",
                data = JsonObject(
                    mapOf(
                        "quality" to JsonPrimitive("720p")
                    )
                )
            )
        )

        assertTrue(encoded.contains("\"quality\":\"720p\""))
    }

    @Test
    fun `SignedLinkView should deserialize when data is an array`() {
        val rawJson = """
            {
                "id": 5,
                "sourceTarget": "movie",
                "sourceId": 1,
                "code": "meganta_md5_v1",
                "data": [],
                "signature": "Xqrt3QrFzoRPrbr3Wgv9mQ",
                "url": "https://example.com/video.mp4",
                "userId": 1,
                "createdAt": "2026-03-19T00:12:45+01:00",
                "expiresAt": "2026-03-19T03:12:45+01:00"
            }
        """.trimIndent()

        val signedLink = json.decodeFromString<SignedLinkView>(rawJson)
        assertEquals(5, signedLink.id)
        assertEquals(SignedLinkSourceTarget.MOVIE, signedLink.sourceTarget)
        assertTrue(signedLink.url.endsWith(".mp4"))
    }

    @Test
    fun `DeviceAuthorizationView should deserialize pairing response`() {
        val rawJson = """
            {
                "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo",
                "userCode": "123456",
                "status": "pending",
                "deviceName": "Samsung TV Living Room",
                "devicePlatform": "android_tv",
                "deviceType": "tv",
                "appVersion": "1.2.3",
                "expiresAt": 1774003200
            }
        """.trimIndent()

        val authorization = json.decodeFromString<DeviceAuthorizationView>(rawJson)
        assertEquals("123456", authorization.userCode)
        assertEquals("android_tv", authorization.devicePlatform)
        assertEquals(1774003200L, authorization.expiresAt)
    }

    @Test
    fun `MeView should deserialize premium date from snake case field`() {
        val rawJson = """
            {
                "id": 1,
                "username": "tester",
                "premium_until": "2026-04-30T23:59:59+02:00"
            }
        """.trimIndent()

        val me = json.decodeFromString<MeView>(rawJson)

        assertEquals("2026-04-30T23:59:59+02:00", me.premiumUntil)
        assertEquals("30.04.2026", me.premiumUntilLabel)
    }

    @Test
    fun `MeView should deserialize premium date from camel case field`() {
        val rawJson = """
            {
                "id": 1,
                "username": "tester",
                "premiumUntil": "2026-04-30"
            }
        """.trimIndent()

        val me = json.decodeFromString<MeView>(rawJson)

        assertEquals("2026-04-30", me.premiumUntil)
        assertEquals("30.04.2026", me.premiumUntilLabel)
    }

    @Test
    fun `MeView should preserve raw premium date when format is unknown`() {
        val rawJson = """
            {
                "id": 1,
                "username": "tester",
                "premium_until": "30/04/2026"
            }
        """.trimIndent()

        val me = json.decodeFromString<MeView>(rawJson)

        assertEquals("30/04/2026", me.premiumUntilLabel)
    }

    @Test
    fun `MeView should deserialize auth timing fields from camel case response`() {
        val rawJson = """
            {
                "id": 123,
                "email": "user@example.com",
                "username": "joe_doe",
                "premiumUntil": "2026-12-31",
                "tokenExpiresAt": 1735689600,
                "tokenExpiresIn": 1432,
                "serverTime": 1735688168,
                "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
            }
        """.trimIndent()

        val me = json.decodeFromString<MeView>(rawJson)

        assertEquals("user@example.com", me.email)
        assertEquals("joe_doe", me.username)
        assertEquals("2026-12-31", me.premiumUntil)
        assertEquals(1735689600L, me.tokenExpiresAt)
        assertEquals(1432L, me.tokenExpiresIn)
        assertEquals(1735688168L, me.serverTime)
        assertEquals("hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo", me.deviceCode)
    }

    @Test
    fun `MeView should deserialize auth timing fields from snake case response`() {
        val rawJson = """
            {
                "id": 123,
                "username": "joe_doe",
                "premium_until": "2026-12-31",
                "token_expires_at": 1735689600,
                "token_expires_in": 1432,
                "server_time": 1735688168,
                "device_code": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo"
            }
        """.trimIndent()

        val me = json.decodeFromString<MeView>(rawJson)

        assertEquals("2026-12-31", me.premiumUntil)
        assertEquals(1735689600L, me.tokenExpiresAt)
        assertEquals(1432L, me.tokenExpiresIn)
        assertEquals(1735688168L, me.serverTime)
        assertEquals("hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo", me.deviceCode)
    }

    @Test
    fun `OccupiedDeviceView should deserialize slot conflict payload`() {
        val rawJson = """
            {
                "deviceCode": "hKn4Xv8EOr4jvAB5JQHj8F2QojfALP8-WDkC9mmn0Qo",
                "name": "Pixel 8",
                "platform": "android",
                "type": "mobile",
                "slotType": "app",
                "appVersion": "1.4.2",
                "lastActivityAt": "2026-03-30T23:27:40+02:00"
            }
        """.trimIndent()

        val occupiedDevice = json.decodeFromString<OccupiedDeviceView>(rawJson)

        assertEquals("Pixel 8", occupiedDevice.name)
        assertEquals("android", occupiedDevice.platform)
        assertEquals("mobile", occupiedDevice.type)
        assertEquals("app", occupiedDevice.slotType)
        assertEquals("1.4.2", occupiedDevice.appVersion)
    }

    @Test
    fun `RecommendationResponse should deserialize mixed recommendations`() {
        val rawJson = """
            {
                "sourceType": "movie",
                "sourceId": 1,
                "type": "similar",
                "items": [
                    {
                        "type": "movie",
                        "id": 7118,
                        "title": "Toy Story 2",
                        "posterUrl": "https://example.com/movie.jpg"
                    },
                    {
                        "type": "series",
                        "id": 910,
                        "title": "Monsters at Work",
                        "posterUrl": "https://example.com/series.jpg"
                    }
                ],
                "page": 1,
                "itemsPerPage": 6
            }
        """.trimIndent()

        val response = json.decodeFromString<RecommendationResponse>(rawJson)
        assertEquals("movie", response.sourceType)
        assertEquals("similar", response.type)
        assertEquals(2, response.items.size)
        assertEquals("movie", response.items.first().contentType)
        assertEquals("series", response.items.last().contentType)
    }

    @Test
    fun `CommonSearchView should deserialize mixed search items`() {
        val rawJson = """
            {
                "items": [
                    {
                        "type": "movie",
                        "id": 7,
                        "title": "Heat",
                        "posterUrl": "https://example.com/heat.jpg",
                        "playbackProgress": {
                            "time": 10,
                            "duration": 100,
                            "percentage": 10
                        }
                    },
                    {
                        "type": "series",
                        "id": 9,
                        "title": "Dark",
                        "posterUrl": "https://example.com/dark.jpg",
                        "activeEpisode": {
                            "id": 3,
                            "title": "Secrets",
                            "season": 1,
                            "episode": 3,
                            "playbackProgress": {
                                "time": 25,
                                "duration": 50,
                                "percentage": 50
                            }
                        }
                    }
                ],
                "page": 1,
                "itemsPerPage": 21
            }
        """.trimIndent()

        val response = json.decodeFromString<com.filman.player.core.data.api.model.content.CommonSearchView>(rawJson)
        assertEquals(2, response.items.size)
        assertEquals("movie", response.items.first().contentType)
        assertEquals(10, response.items.first().playbackProgress?.percentage)
        assertEquals("series", response.items.last().contentType)
        assertEquals(50, response.items.last().activeEpisode?.playbackProgress?.percentage)
    }
}
