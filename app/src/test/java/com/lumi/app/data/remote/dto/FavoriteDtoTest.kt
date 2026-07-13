package com.lumi.app.data.remote.dto

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class FavoriteDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    // =========================================================================
    // FavoriteCountsDto
    // =========================================================================

    @Test
    fun `FavoriteCountsDto decodes complete payload`() {
        val jsonStr = """
        {"total": 18, "movies": 10, "tvShows": 5, "liveTv": 3}
        """

        val counts = json.decodeFromString<FavoriteCountsDto>(jsonStr)

        assertEquals(18, counts.total)
        assertEquals(10, counts.movies)
        assertEquals(5, counts.tvShows)
        assertEquals(3, counts.liveTv)
    }

    @Test
    fun `FavoriteCountsDto defaults counts to zero`() {
        val jsonStr = """{}"""

        val counts = json.decodeFromString<FavoriteCountsDto>(jsonStr)

        assertEquals(0, counts.total)
        assertEquals(0, counts.movies)
        assertEquals(0, counts.tvShows)
        assertEquals(0, counts.liveTv)
    }

    // =========================================================================
    // FavoriteMediaItemDto
    // =========================================================================

    @Test
    fun `FavoriteMediaItemDto decodes complete payload`() {
        val jsonStr = """
        {
            "id": "fav-1",
            "mediaItemId": "m1",
            "title": "Inception",
            "posterPath": "/poster.jpg",
            "year": 2010,
            "rating": 8.8,
            "type": "movie",
            "isWatched": true,
            "addedAt": "2025-01-15T00:00:00Z"
        }
        """

        val item = json.decodeFromString<FavoriteMediaItemDto>(jsonStr)

        assertEquals("fav-1", item.id)
        assertEquals("m1", item.mediaItemId)
        assertEquals("Inception", item.title)
        assertEquals(2010, item.year)
        assertEquals(8.8, item.rating!!, 0.01)
        assertEquals("movie", item.type)
        assertTrue(item.isWatched!!)
    }

    @Test
    fun `FavoriteMediaItemDto allows null optional fields`() {
        val jsonStr = """
        {"id": "fav-2", "title": "Unknown"}
        """

        val item = json.decodeFromString<FavoriteMediaItemDto>(jsonStr)

        assertEquals("fav-2", item.id)
        assertEquals("Unknown", item.title)
        assertNull(item.mediaItemId)
        assertNull(item.posterPath)
        assertNull(item.year)
        assertNull(item.rating)
        assertNull(item.type)
        assertNull(item.isWatched)
        assertNull(item.addedAt)
    }

    // =========================================================================
    // FavoriteLiveTvChannelDto
    // =========================================================================

    @Test
    fun `FavoriteLiveTvChannelDto decodes complete payload`() {
        val jsonStr = """
        {
            "id": "fav-ch-1",
            "channelId": "ch-1",
            "name": "BBC One",
            "logoUrl": "/logo.png",
            "groupTitle": "News",
            "addedAt": "2025-02-01T00:00:00Z"
        }
        """

        val channel = json.decodeFromString<FavoriteLiveTvChannelDto>(jsonStr)

        assertEquals("fav-ch-1", channel.id)
        assertEquals("ch-1", channel.channelId)
        assertEquals("BBC One", channel.name)
        assertEquals("/logo.png", channel.logoUrl)
        assertEquals("News", channel.groupTitle)
    }

    // =========================================================================
    // AllFavoritesDto
    // =========================================================================

    @Test
    fun `AllFavoritesDto decodes empty response`() {
        val jsonStr = """
        {
            "movies": [],
            "tvShows": [],
            "liveTvChannels": [],
            "counts": {"total": 0, "movies": 0, "tvShows": 0, "liveTv": 0}
        }
        """

        val response = json.decodeFromString<AllFavoritesDto>(jsonStr)

        assertTrue(response.movies.isEmpty())
        assertTrue(response.tvShows.isEmpty())
        assertTrue(response.liveTvChannels.isEmpty())
        assertEquals(0, response.counts.total)
    }

    @Test
    fun `AllFavoritesDto decodes populated response`() {
        val jsonStr = """
        {
            "movies": [{"id": "f1", "title": "Movie 1"}],
            "tvShows": [{"id": "f2", "title": "Show 1"}],
            "liveTvChannels": [{"id": "fc1", "name": "Channel 1"}],
            "counts": {"total": 3, "movies": 1, "tvShows": 1, "liveTv": 1}
        }
        """

        val response = json.decodeFromString<AllFavoritesDto>(jsonStr)

        assertEquals(1, response.movies.size)
        assertEquals("Movie 1", response.movies[0].title)
        assertEquals(1, response.tvShows.size)
        assertEquals(1, response.liveTvChannels.size)
        assertEquals(3, response.counts.total)
    }

    @Test
    fun `AllFavoritesDto handles default values`() {
        val jsonStr = """{}"""

        val response = json.decodeFromString<AllFavoritesDto>(jsonStr)

        assertTrue(response.movies.isEmpty())
        assertTrue(response.tvShows.isEmpty())
        assertTrue(response.liveTvChannels.isEmpty())
        assertEquals(0, response.counts.total)
    }
}
