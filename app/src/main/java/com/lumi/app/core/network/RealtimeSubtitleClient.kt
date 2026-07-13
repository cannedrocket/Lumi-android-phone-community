package com.lumi.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class RealtimeSubtitleSegmentDto(
    val id: String = "",
    val text: String = "",
    val startTime: Double = 0.0,
    val endTime: Double = 0.0,
    val sourceText: String? = null,
    val sourceLanguage: String? = null,
    val targetLanguage: String? = null,
    val confidence: Double? = null,
)

@Serializable
data class RealtimeSubtitleStartResultDto(
    val success: Boolean = false,
    val sessionId: String? = null,
    val error: String? = null,
)

@Serializable
data class RealtimeSubtitleSegmentsResultDto(
    val sessionId: String = "",
    val segments: List<RealtimeSubtitleSegmentDto> = emptyList(),
    val status: String = "idle",
)

@Singleton
class RealtimeSubtitleClient @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun startLiveSession(
        channelId: String,
        sourceLanguage: String?,
        targetLanguage: String,
        mode: String,
        audioTrackIndex: Int?,
    ): RealtimeSubtitleStartResultDto {
        val input = buildJsonObject {
            put("channelId", channelId)
            sourceLanguage?.let { put("sourceLanguage", it) }
            put("targetLanguage", targetLanguage)
            put("mode", mode)
            audioTrackIndex?.let { put("audioTrackIndex", it) }
        }
        val result = trpcClient.mutate("realtimeSubtitle.start", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun updatePosition(sessionId: String, position: Double): JsonElement {
        val input = buildJsonObject {
            put("sessionId", sessionId)
            put("position", position)
        }
        return trpcClient.mutate("realtimeSubtitle.updatePosition", input)
    }

    suspend fun stop(sessionId: String): JsonElement {
        val input = buildJsonObject { put("sessionId", sessionId) }
        return trpcClient.mutate("realtimeSubtitle.stop", input)
    }

    suspend fun getSegments(sessionId: String): RealtimeSubtitleSegmentsResultDto {
        val input = buildJsonObject { put("sessionId", sessionId) }
        val result = trpcClient.query("realtimeSubtitle.segments", input)
        return json.decodeFromJsonElement(result)
    }
}
