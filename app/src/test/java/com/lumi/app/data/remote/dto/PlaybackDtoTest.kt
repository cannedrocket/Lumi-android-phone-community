package com.lumi.app.data.remote.dto

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class PlaybackDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    // =========================================================================
    // PlaybackProgressDto
    // =========================================================================

    @Test
    fun `PlaybackProgressDto decodes complete payload`() {
        val jsonStr = """
        {
            "id": "pb-1",
            "mediaItemId": "m1",
            "fileId": "f1",
            "position": 120.5,
            "duration": 7200.0,
            "completed": false,
            "audioTrack": 1,
            "subtitleTrack": 2,
            "playbackSpeed": 1.5,
            "updatedAt": "2025-03-01T12:00:00Z"
        }
        """

        val progress = json.decodeFromString<PlaybackProgressDto>(jsonStr)

        assertEquals("pb-1", progress.id)
        assertEquals("m1", progress.mediaItemId)
        assertEquals("f1", progress.fileId)
        assertEquals(120.5, progress.position, 0.01)
        assertEquals(7200.0, progress.duration, 0.01)
        assertFalse(progress.completed)
        assertEquals(1, progress.audioTrack)
        assertEquals(2, progress.subtitleTrack)
        assertEquals(1.5, progress.playbackSpeed!!, 0.01)
    }

    @Test
    fun `PlaybackProgressDto decodes minimal payload`() {
        val jsonStr = """
        {"mediaItemId": "m1", "position": 0.0, "duration": 3600.0}
        """

        val progress = json.decodeFromString<PlaybackProgressDto>(jsonStr)

        assertEquals("m1", progress.mediaItemId)
        assertEquals(0.0, progress.position, 0.01)
        assertNull(progress.id)
        assertNull(progress.fileId)
        assertFalse(progress.completed)
        assertNull(progress.audioTrack)
        assertNull(progress.subtitleTrack)
        assertNull(progress.playbackSpeed)
    }

    @Test
    fun `PlaybackProgressDto handles completed true`() {
        val jsonStr = """
        {"mediaItemId": "m1", "position": 7100.0, "duration": 7200.0, "completed": true}
        """

        val progress = json.decodeFromString<PlaybackProgressDto>(jsonStr)
        assertTrue(progress.completed)
    }

    @Test
    fun `PlaybackProgressDto round trips through encode and decode`() {
        val original = PlaybackProgressDto(
            id = "pb-rt",
            mediaItemId = "m1",
            fileId = "f1",
            position = 500.0,
            duration = 7200.0,
            completed = false,
            audioTrack = 0,
            subtitleTrack = null,
            playbackSpeed = 1.0,
            updatedAt = "2025-01-01T00:00:00Z",
        )

        val encoded = json.encodeToString(PlaybackProgressDto.serializer(), original)
        val decoded = json.decodeFromString<PlaybackProgressDto>(encoded)

        assertEquals(original.mediaItemId, decoded.mediaItemId)
        assertEquals(original.position, decoded.position, 0.01)
        assertEquals(original.audioTrack, decoded.audioTrack)
    }

    // =========================================================================
    // ContinueWatchingDto
    // =========================================================================

    @Test
    fun `ContinueWatchingDto decodes complete payload`() {
        val jsonStr = """
        {
            "mediaItemId": "m1",
            "position": 600.0,
            "duration": 7200.0,
            "progress": 8.33,
            "lastPlayedAt": "2025-03-01T12:00:00Z",
            "mediaItem": {
                "id": "m1",
                "title": "Inception",
                "type": "movie",
                "posterPath": "/poster.jpg"
            }
        }
        """

        val item = json.decodeFromString<ContinueWatchingDto>(jsonStr)

        assertEquals("m1", item.mediaItemId)
        assertEquals(600.0, item.position, 0.01)
        assertEquals(8.33, item.progress, 0.01)
        assertNotNull(item.mediaItem)
        assertEquals("Inception", item.mediaItem?.title)
        assertEquals("movie", item.mediaItem?.type)
    }

    @Test
    fun `ContinueWatchingDto allows missing nested mediaItem`() {
        val jsonStr = """
        {"mediaItemId": "m1", "position": 100.0, "duration": 3600.0, "progress": 2.78}
        """

        val item = json.decodeFromString<ContinueWatchingDto>(jsonStr)
        assertNull(item.mediaItem)
        assertNull(item.lastPlayedAt)
    }

    @Test
    fun `ContinueWatchingMediaItemDto carries show id and title for episodes`() {
        val jsonStr = """
        {
            "id": "ep1",
            "title": "Episode 1",
            "type": "episode",
            "seasonNumber": 1,
            "episodeNumber": 1,
            "showId": "show-1",
            "showTitle": "Breaking Bad",
            "showFanartPath": "/fanart.jpg",
            "showIsFavorite": true,
            "isWatched": false,
            "isFavorite": false
        }
        """

        val mediaItem = json.decodeFromString<ContinueWatchingMediaItemDto>(jsonStr)

        assertEquals("ep1", mediaItem.id)
        assertEquals("episode", mediaItem.type)
        assertEquals(1, mediaItem.seasonNumber)
        assertEquals(1, mediaItem.episodeNumber)
        assertEquals("show-1", mediaItem.showId)
        assertEquals("Breaking Bad", mediaItem.showTitle)
        assertTrue(mediaItem.showIsFavorite!!)
        assertFalse(mediaItem.isWatched!!)
    }

    // =========================================================================
    // TvShowResumeInfoDto
    // =========================================================================

    @Test
    fun `TvShowResumeInfoDto handles none type`() {
        val jsonStr = """{"type": "none"}"""

        val info = json.decodeFromString<TvShowResumeInfoDto>(jsonStr)
        assertEquals("none", info.type)
        assertNull(info.episode)
    }

    @Test
    fun `TvShowResumeInfoDto handles inProgress type`() {
        val jsonStr = """
        {
            "type": "inProgress",
            "episode": {
                "id": "ep-5",
                "title": "Episode 5",
                "seasonNumber": 2,
                "episodeNumber": 5,
                "position": 1500.0,
                "duration": 3600.0
            }
        }
        """

        val info = json.decodeFromString<TvShowResumeInfoDto>(jsonStr)
        assertEquals("inProgress", info.type)
        assertNotNull(info.episode)
        assertEquals("ep-5", info.episode?.id)
        assertEquals(2, info.episode?.seasonNumber)
        assertEquals(5, info.episode?.episodeNumber)
        assertEquals(1500.0, info.episode?.position!!, 0.01)
    }

    @Test
    fun `TvShowResumeInfoDto handles completed type`() {
        val jsonStr = """{"type": "completed", "episode": null}"""

        val info = json.decodeFromString<TvShowResumeInfoDto>(jsonStr)
        assertEquals("completed", info.type)
        assertNull(info.episode)
    }
}
