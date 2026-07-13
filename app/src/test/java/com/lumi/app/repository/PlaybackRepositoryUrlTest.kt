package com.lumi.app.data.repository

import android.util.Log
import com.lumi.app.core.network.ApiConfig
import com.lumi.app.data.remote.api.MediaItemApi
import com.lumi.app.data.remote.api.PlaybackApi
import com.lumi.app.data.remote.api.StreamingApi
import com.lumi.app.data.remote.api.SubtitleApi
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PlaybackRepositoryUrlTest {
    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.d(any(), any()) } returns 0
    }

    @Test
    fun `buildStreamUrl carries prewarmPosition separately from startPosition`() {
        val repository = makeRepository()

        val url = repository.buildStreamUrl(
            relativePath = "/stream/file-1/hls/master.m3u8",
            token = "stream-token",
            quality = "original",
            audioTrack = 1,
            subtitleTrack = 2,
            startPosition = 42,
            prewarmPosition = 72,
            cacheBuster = "reload-1",
        )

        assertTrue(url.startsWith("http://media.local:8080/stream/file-1/hls/master.m3u8?token=stream-token"))
        assertTrue(url.contains("&quality=original"))
        assertTrue(url.contains("&audioTrack=1"))
        assertTrue(url.contains("&subtitleTrack=2"))
        assertTrue(url.contains("&startPosition=42"))
        assertTrue(url.contains("&prewarmPosition=72"))
        assertTrue(url.contains("&_cb=reload-1"))
    }

    @Test
    fun `buildStreamUrl can prewarm without changing startPosition`() {
        val repository = makeRepository()

        val url = repository.buildStreamUrl(
            relativePath = "/stream/file-1/hls/master.m3u8",
            token = "stream-token",
            prewarmPosition = 72,
        )

        assertTrue(url.contains("&prewarmPosition=72"))
        assertFalse(url.contains("startPosition="))
    }

    private fun makeRepository(): PlaybackRepository {
        val apiConfig = ApiConfig()
        apiConfig.updateBaseUrl("http://media.local:8080")

        return PlaybackRepository(
            playbackApi = mockk<PlaybackApi>(relaxed = true),
            streamingApi = mockk<StreamingApi>(relaxed = true),
            mediaItemApi = mockk<MediaItemApi>(relaxed = true),
            subtitleApi = mockk<SubtitleApi>(relaxed = true),
            apiConfig = apiConfig,
        )
    }
}
