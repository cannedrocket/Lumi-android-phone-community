package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun getProgress(mediaItemId: String): PlaybackProgressDto? {
        val input = buildJsonObject { put("mediaItemId", mediaItemId) }
        return try {
            val result = trpcClient.query("playback.getProgress", input)
            android.util.Log.d("PlaybackApi", "getProgress raw result: $result")
            if (result is JsonNull) null
            else json.decodeFromJsonElement(result)
        } catch (e: Exception) {
            android.util.Log.e("PlaybackApi", "getProgress failed for $mediaItemId", e)
            null
        }
    }

    suspend fun updateProgress(
        mediaItemId: String,
        fileId: String? = null,
        position: Double,
        duration: Double,
        completed: Boolean = false,
        audioTrack: Int? = null,
        subtitleTrack: Int? = null,
        playbackSpeed: Double? = null,
    ) {
        val input = buildJsonObject {
            put("mediaItemId", mediaItemId)
            fileId?.let { put("fileId", it) }
            put("position", position)
            put("duration", duration)
            put("completed", completed)
            audioTrack?.let { put("audioTrack", it) }
            subtitleTrack?.let { put("subtitleTrack", it) }
            playbackSpeed?.let { put("playbackSpeed", it) }
            put("clientType", "android")
        }
        trpcClient.mutate("playback.updateProgress", input)
    }

    suspend fun continueWatching(limit: Int = 20): List<ContinueWatchingDto> {
        val input = buildJsonObject { put("limit", limit) }
        val result = trpcClient.query("playback.continueWatching", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun markWatched(mediaItemId: String) {
        val input = buildJsonObject { put("mediaItemId", mediaItemId) }
        trpcClient.mutate("playback.markWatched", input)
    }

    suspend fun markUnwatched(mediaItemId: String) {
        val input = buildJsonObject { put("mediaItemId", mediaItemId) }
        trpcClient.mutate("playback.markUnwatched", input)
    }

    suspend fun getTvShowResumeInfo(tvShowId: String): TvShowResumeInfoDto? {
        val input = buildJsonObject { put("tvShowId", tvShowId) }
        return try {
            val result = trpcClient.query("playback.getTvShowResumeInfo", input)
            if (result is JsonNull) null
            else json.decodeFromJsonElement(result)
        } catch (e: Exception) {
            null
        }
    }

}
