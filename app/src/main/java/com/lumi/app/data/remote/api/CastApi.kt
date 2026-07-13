package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.decodeFromJsonElement
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CastApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    // ============================================================
    // ============================================================

    suspend fun startDiscovery() {
        trpcClient.mutate("cast.startDiscovery")
    }

    suspend fun stopDiscovery() {
        trpcClient.mutate("cast.stopDiscovery")
    }

    suspend fun getDevices(protocol: String? = null): List<CastDeviceDto> {
        val input = protocol?.let {
            buildJsonObject { put("protocol", it) }
        }
        val result = trpcClient.query("cast.getDevices", input)
        return json.decodeFromJsonElement(result)
    }

    // ============================================================
    // ============================================================

    suspend fun play(
        deviceId: String,
        mediaFileId: String,
        startPosition: Double = 0.0,
        audioTrack: Int? = null,
        subtitleTrack: Int? = null,
        subtitleDelay: Double? = null,
    ): CastStatusDto {
        val input = buildJsonObject {
            put("deviceId", deviceId)
            put("mediaFileId", mediaFileId)
            put("startPosition", startPosition)
            audioTrack?.takeIf { it >= 0 }?.let { put("audioTrack", it) }
            subtitleTrack?.takeIf { it >= 0 }?.let { put("subtitleTrack", it) }
            subtitleDelay?.takeIf { it != 0.0 }?.let { put("subtitleDelay", it) }
        }
        val result = trpcClient.mutate("cast.play", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun pause(deviceId: String) {
        val input = buildJsonObject { put("deviceId", deviceId) }
        trpcClient.mutate("cast.pause", input)
    }

    suspend fun resume(deviceId: String) {
        val input = buildJsonObject { put("deviceId", deviceId) }
        trpcClient.mutate("cast.resume", input)
    }

    suspend fun stop(deviceId: String) {
        val input = buildJsonObject { put("deviceId", deviceId) }
        trpcClient.mutate("cast.stop", input)
    }

    suspend fun seek(deviceId: String, position: Double) {
        val input = buildJsonObject {
            put("deviceId", deviceId)
            put("position", position)
        }
        trpcClient.mutate("cast.seek", input)
    }

    suspend fun getStatus(deviceId: String): CastStatusDto {
        val input = buildJsonObject { put("deviceId", deviceId) }
        val result = trpcClient.query("cast.getStatus", input)
        return json.decodeFromJsonElement(result)
    }
}

// ============================================================
// DTOs
// ============================================================

@Serializable
data class CastDeviceDto(
    val id: String,
    val name: String,
    val protocol: String = "airplay",
    val host: String = "",
    val port: Int = 0,
    val model: String? = null,
)

@Serializable
data class CastStatusDto(
    val state: String = "idle",
    val position: Double = 0.0,
    val duration: Double = 0.0,
    val progress: Double = 0.0,
    @SerialName("mediaUrl")
    val mediaUrl: String? = null,
)
