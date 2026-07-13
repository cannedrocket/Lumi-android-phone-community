package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StreamingApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun getStreamToken(mediaFileId: String): String {
        val input = buildJsonObject { put("mediaFileId", mediaFileId) }
        val result = trpcClient.query("streaming.getStreamToken", input)
        return json.decodeFromJsonElement<StreamTokenDto>(result).token
    }

    suspend fun getStreamInfo(mediaFileId: String): StreamInfoDto {
        val input = buildJsonObject { put("mediaFileId", mediaFileId) }
        val result = trpcClient.query("streaming.getStreamInfo", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getAudioTracks(mediaFileId: String): List<AudioTrackDto> {
        val input = buildJsonObject { put("mediaFileId", mediaFileId) }
        val result = trpcClient.query("streaming.getAudioTracks", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getSubtitleTracks(mediaFileId: String): List<SubtitleTrackDto> {
        val input = buildJsonObject { put("mediaFileId", mediaFileId) }
        val result = trpcClient.query("streaming.getSubtitleTracks", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getQualityOptions(mediaFileId: String): List<String> {
        val input = buildJsonObject { put("mediaFileId", mediaFileId) }
        val result = trpcClient.query("streaming.getQualityOptions", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getQualityMenuOptions(mediaFileId: String): List<PlaybackQualityOptionDto> {
        val input = buildJsonObject { put("mediaFileId", mediaFileId) }
        val result = trpcClient.query("streaming.getQualityMenuOptions", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getPlaybackDecision(
        mediaFileId: String,
        clientType: String = "android",
        quality: String? = null,
        audioTrackIndex: Int? = null,
        subtitleTrackIndex: Int? = null,
        audioOutputMode: String? = null,
        clientAudioCapabilities: ClientAudioCapabilitiesDto? = null,
        clientVideoCapabilities: ClientVideoCapabilitiesDto? = null,
    ): PlaybackDecisionDto {
        val input = buildJsonObject {
            put("mediaFileId", mediaFileId)
            put("clientType", clientType)
            quality?.let { put("quality", it) }
            audioTrackIndex?.let { put("audioTrackIndex", it) }
            subtitleTrackIndex?.let { put("subtitleTrackIndex", it) }
            audioOutputMode?.let { put("audioOutputMode", it) }
            clientAudioCapabilities?.let {
                put("clientAudioCapabilities", json.encodeToJsonElement(it))
            }
            clientVideoCapabilities?.let {
                put("clientVideoCapabilities", json.encodeToJsonElement(it))
            }
        }
        val result = trpcClient.query("streaming.getPlaybackDecision", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun endSession(mediaFileId: String) {
        val input = buildJsonObject { put("mediaFileId", mediaFileId) }
        trpcClient.mutate("streaming.endSession", input)
    }
}
