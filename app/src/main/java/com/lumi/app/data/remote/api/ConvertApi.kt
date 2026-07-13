package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.ConvertOptionsDto
import com.lumi.app.data.remote.dto.ConvertTaskCreateResponseDto
import com.lumi.app.data.remote.dto.OfflineDownloadsResponseDto
import com.lumi.app.data.remote.dto.ReadyConvertTaskDto
import com.lumi.app.data.remote.dto.SeriesConvertTaskCreateResponseDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConvertApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    suspend fun createMovieTask(mediaItemId: String, mediaFileId: String?, options: ConvertOptionsDto): ConvertTaskCreateResponseDto {
        val input = buildJsonObject {
            put("mediaItemId", mediaItemId)
            mediaFileId?.let { put("mediaFileId", it) }
            put("options", options.toJsonObject())
        }
        return json.decodeFromJsonElement(trpcClient.mutate("convert.createMovieTask", input))
    }

    suspend fun createEpisodeTask(episodeId: String, mediaFileId: String?, options: ConvertOptionsDto): ConvertTaskCreateResponseDto {
        val input = buildJsonObject {
            put("episodeId", episodeId)
            mediaFileId?.let { put("mediaFileId", it) }
            put("options", options.toJsonObject())
        }
        return json.decodeFromJsonElement(trpcClient.mutate("convert.createEpisodeTask", input))
    }

    suspend fun createSeriesTasks(
        seriesId: String,
        seasonNumber: Int?,
        unwatchedOnly: Boolean,
        options: ConvertOptionsDto,
    ): SeriesConvertTaskCreateResponseDto {
        val input = buildJsonObject {
            put("seriesId", seriesId)
            seasonNumber?.let { put("seasonNumber", it) }
            if (unwatchedOnly) put("unwatchedOnly", true)
            put("options", options.toJsonObject())
        }
        return json.decodeFromJsonElement(trpcClient.mutate("convert.createSeriesTasks", input))
    }

    suspend fun listReadyForMedia(mediaItemId: String?, mediaFileId: String?, limit: Int = 20): List<ReadyConvertTaskDto> {
        val input = buildJsonObject {
            mediaItemId?.let { put("mediaItemId", it) }
            mediaFileId?.let { put("mediaFileId", it) }
            put("limit", limit)
        }
        return json.decodeFromJsonElement(trpcClient.query("convert.listReadyForMedia", input))
    }

    suspend fun listReadyForMediaItems(mediaItemIds: List<String>, limitPerItem: Int = 5): Map<String, List<ReadyConvertTaskDto>> {
        val input = buildJsonObject {
            put("mediaItemIds", JsonArray(mediaItemIds.distinct().map { JsonPrimitive(it) }))
            put("limitPerItem", limitPerItem)
        }
        return json.decodeFromJsonElement(trpcClient.query("convert.listReadyForMediaItems", input))
    }

    suspend fun listOfflineDownloads(kind: String? = null, status: String? = null, limit: Int = 100): OfflineDownloadsResponseDto {
        val input = buildJsonObject {
            kind?.let { put("kind", it) }
            status?.let { put("status", it) }
            put("limit", limit)
            put("offset", 0)
        }
        return json.decodeFromJsonElement(trpcClient.query("offlineDownloads.list", input))
    }

    private fun ConvertOptionsDto.toJsonObject(): JsonObject = buildJsonObject {
        put("profile", profile)
        outputContainer?.let { put("outputContainer", it) }
        videoCodec?.let { put("videoCodec", it) }
        audioCodec?.let { put("audioCodec", it) }
        quality?.let { put("quality", it) }
        audioSelectionMode?.let { put("audioSelectionMode", it) }
        selectedAudioTracks?.let { tracks ->
            put("selectedAudioTracks", JsonArray(tracks.map { JsonPrimitive(it) }))
        }
        subtitleSelectionMode?.let { put("subtitleSelectionMode", it) }
        selectedSubtitleTracks?.let { tracks ->
            put("selectedSubtitleTracks", JsonArray(tracks.map { JsonPrimitive(it) }))
        }
    }
}
