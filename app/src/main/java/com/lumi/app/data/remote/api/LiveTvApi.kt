package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LiveTvApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }


    suspend fun listChannels(
        libraryId: String? = null,
        groupId: String? = null,
        search: String? = null,
        favoriteFirst: Boolean = true,
        showHidden: Boolean = false,
        page: Int = 1,
        limit: Int = 30,
    ): LiveTvChannelPageDto {
        val input = buildJsonObject {
            libraryId?.let { put("libraryId", it) }
            groupId?.let { put("groupId", it) }
            search?.let { put("search", it) }
            put("favoriteFirst", favoriteFirst)
            put("showHidden", showHidden)
            put("page", page)
            put("limit", limit)
        }
        val result = trpcClient.query("liveTv.listChannels", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getChannel(id: String): LiveTvChannelDto {
        val input = buildJsonObject { put("id", id) }
        val result = trpcClient.query("liveTv.getChannel", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getQualityMenuOptions(channelId: String): List<PlaybackQualityOptionDto> {
        val input = buildJsonObject { put("channelId", channelId) }
        val result = trpcClient.query("liveTv.getQualityMenuOptions", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun checkTimeshiftAvailability(channelId: String): TimeshiftAvailabilityDto {
        val input = buildJsonObject { put("channelId", channelId) }
        val result = trpcClient.query("liveTv.checkTimeshiftAvailability", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun prepareTimeshiftBuffer(channelId: String): TimeshiftPrepareResultDto {
        val input = buildJsonObject { put("channelId", channelId) }
        val result = trpcClient.mutate("liveTv.prepareTimeshiftBuffer", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun toggleChannelFavorite(channelId: String): JsonElement {
        val input = buildJsonObject { put("channelId", channelId) }
        return trpcClient.mutate("liveTv.toggleChannelFavorite", input)
    }


    suspend fun listGroups(libraryId: String? = null): List<ChannelGroupDto> {
        val input = buildJsonObject {
            libraryId?.let { put("libraryId", it) }
        }
        val result = trpcClient.query("liveTv.listGroups", input)
        return json.decodeFromJsonElement(result)
    }


    suspend fun getChannelPrograms(
        channelId: String,
        startTime: String? = null,
        endTime: String? = null,
    ): List<EpgProgramDto> {
        val input = buildJsonObject {
            put("channelId", channelId)
            startTime?.let { put("startTime", it) }
            endTime?.let { put("endTime", it) }
        }
        val result = trpcClient.query("liveTv.getChannelPrograms", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getCurrentProgram(channelId: String): EpgProgramDto? {
        val input = buildJsonObject { put("channelId", channelId) }
        return try {
            val result = trpcClient.query("liveTv.getCurrentProgram", input)
            json.decodeFromJsonElement(result)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getMultiChannelEpg(
        channelIds: List<String>,
        startTime: String,
        endTime: String,
    ): JsonElement {
        val input = buildJsonObject {
            put("channelIds", JsonArray(channelIds.map { JsonPrimitive(it) }))
            put("startTime", startTime)
            put("endTime", endTime)
        }
        return trpcClient.query("liveTv.getMultiChannelEpg", input)
    }


    suspend fun listRecordings(
        status: String? = null,
        channelId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): DvrRecordingPageDto {
        val input = buildJsonObject {
            status?.let { put("status", it) }
            channelId?.let { put("channelId", it) }
            put("page", page)
            put("limit", limit)
        }
        val result = trpcClient.query("liveTv.listRecordings", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getDvrStatus(): DvrStatusDto {
        val result = trpcClient.query("liveTv.getDvrStatus")
        return json.decodeFromJsonElement(result)
    }

    suspend fun recordProgram(programId: String): DvrRecordingDto {
        val input = buildJsonObject { put("programId", programId) }
        val result = trpcClient.mutate("liveTv.recordProgram", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun cancelRecording(id: String): JsonElement {
        val input = buildJsonObject { put("id", id) }
        return trpcClient.mutate("liveTv.cancelRecording", input)
    }

    suspend fun deleteRecording(id: String): JsonElement {
        val input = buildJsonObject { put("id", id) }
        return trpcClient.mutate("liveTv.deleteRecording", input)
    }


    suspend fun getStats(libraryId: String? = null): LiveTvStatsDto {
        val input = buildJsonObject {
            libraryId?.let { put("libraryId", it) }
        }
        val result = trpcClient.query("liveTv.getStats", input)
        return json.decodeFromJsonElement(result)
    }


    suspend fun getChannelPreference(channelId: String): ChannelPreferenceDto? {
        val input = buildJsonObject { put("channelId", channelId) }
        val result = trpcClient.query("liveTv.getChannelPreference", input)
        if (result is JsonNull) return null
        return json.decodeFromJsonElement(result)
    }

    suspend fun setChannelPreference(
        channelId: String,
        audioTrack: Int? = null,
        subtitleIndex: Int? = null,
        updateAudio: Boolean = false,
        updateSubtitle: Boolean = false,
    ): JsonElement {
        val input = buildJsonObject {
            put("channelId", channelId)
            if (updateAudio) {
                if (audioTrack == null) put("audioTrack", JsonNull) else put("audioTrack", audioTrack)
            }
            if (updateSubtitle) {
                if (subtitleIndex == null) put("subtitleIndex", JsonNull) else put("subtitleIndex", subtitleIndex)
            }
        }
        return trpcClient.mutate("liveTv.setChannelPreference", input)
    }
}
