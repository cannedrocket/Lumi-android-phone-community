package com.lumi.app.data.repository

import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.util.ImageUrlBuilder
import com.lumi.app.data.remote.api.LiveTvApi
import com.lumi.app.data.remote.dto.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Live TV repository.
 *
 * Wraps LiveTvApi and exposes channel, group, EPG, timeshift, and DVR data access.
 */
@Singleton
class LiveTvRepository @Inject constructor(
    private val liveTvApi: LiveTvApi,
    private val apiConfig: ApiConfig,
    private val okHttpClient: OkHttpClient,
) {
    // ===== Channels =====

    /** Returns a paginated channel list. */
    suspend fun listChannels(
        libraryId: String? = null,
        groupId: String? = null,
        search: String? = null,
        page: Int = 1,
        limit: Int = 30,
    ): LiveTvChannelPageDto {
        return liveTvApi.listChannels(
            libraryId = libraryId,
            groupId = groupId,
            search = search,
            page = page,
            limit = limit,
        )
    }

    /** Returns one channel. */
    suspend fun getChannel(id: String): LiveTvChannelDto {
        return liveTvApi.getChannel(id)
    }

    /** Returns live channel quality menu options. */
    suspend fun getQualityMenuOptions(channelId: String): List<PlaybackQualityOptionDto> {
        return liveTvApi.getQualityMenuOptions(channelId)
    }

    /** Checks whether the timeshift buffer can be played. */
    suspend fun checkTimeshiftAvailability(channelId: String): TimeshiftAvailabilityDto {
        return liveTvApi.checkTimeshiftAvailability(channelId)
    }

    /** Asks the server to prepare a timeshift buffer. */
    suspend fun prepareTimeshiftBuffer(channelId: String): TimeshiftPrepareResultDto {
        return liveTvApi.prepareTimeshiftBuffer(channelId)
    }

    /** Builds a direct MPEG-TS timeshift URL starting from the given wall-clock time. */
    fun buildTimeshiftDirectUrl(channelId: String, token: String, epochMs: Long): String {
        return "${apiConfig.streamBaseUrl}/live/$channelId/timeshift/direct.ts?at=$epochMs&token=$token"
    }

    /** Releases the timeshift watcher held by the current user on the server. */
    suspend fun releaseTimeshiftBuffer(channelId: String, token: String) {
        if (channelId.isBlank() || token.isBlank()) return
        val rawUrl = "${apiConfig.streamBaseUrl}/live/$channelId/timeshift/release?token=$token"
        val request = Request.Builder()
            .url(rawUrl)
            .post(ByteArray(0).toRequestBody())
            .build()
        withContext(Dispatchers.IO) {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Timeshift release failed: HTTP ${response.code}")
                }
            }
        }
    }

    /** Toggles a channel favorite. */
    suspend fun toggleChannelFavorite(channelId: String): JsonElement {
        return liveTvApi.toggleChannelFavorite(channelId)
    }

    // ===== Groups =====

    /** Returns channel groups. */
    suspend fun listGroups(): List<ChannelGroupDto> {
        return liveTvApi.listGroups()
    }

    // ===== EPG =====

    /** Returns EPG programs for one channel. */
    suspend fun getChannelPrograms(
        channelId: String,
        startTime: String? = null,
        endTime: String? = null,
    ): List<EpgProgramDto> {
        return liveTvApi.getChannelPrograms(channelId, startTime, endTime)
    }

    /** Returns EPG data for multiple channels. */
    suspend fun getMultiChannelEpg(
        channelIds: List<String>,
        startTime: String,
        endTime: String,
    ): JsonElement {
        return liveTvApi.getMultiChannelEpg(channelIds, startTime, endTime)
    }

    // ===== DVR =====

    /** Returns DVR recordings. */
    suspend fun listRecordings(
        status: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): DvrRecordingPageDto {
        return liveTvApi.listRecordings(status = status, page = page, limit = limit)
    }

    /** Returns DVR status. */
    suspend fun getDvrStatus(): DvrStatusDto {
        return liveTvApi.getDvrStatus()
    }

    /** Creates a recording from an EPG program. */
    suspend fun recordProgram(programId: String): DvrRecordingDto {
        return liveTvApi.recordProgram(programId)
    }

    /** Cancels a recording. */
    suspend fun cancelRecording(id: String): JsonElement {
        return liveTvApi.cancelRecording(id)
    }

    /** Deletes a recording. */
    suspend fun deleteRecording(id: String): JsonElement {
        return liveTvApi.deleteRecording(id)
    }

    // ===== User Channel Preferences =====

    /** Returns the current user's track preference for one channel. */
    suspend fun getChannelPreference(channelId: String): com.lumi.app.data.remote.dto.ChannelPreferenceDto? {
        return liveTvApi.getChannelPreference(channelId)
    }

    /** Updates only the audio-track preference. */
    suspend fun setChannelAudioPreference(channelId: String, audioTrack: Int?) {
        liveTvApi.setChannelPreference(
            channelId = channelId,
            audioTrack = audioTrack,
            updateAudio = true,
        )
    }

    /** Updates only the subtitle preference (-1 disables subtitles, -2 selects the AI live-subtitle virtual track). */
    suspend fun setChannelSubtitlePreference(channelId: String, subtitleIndex: Int?) {
        liveTvApi.setChannelPreference(
            channelId = channelId,
            subtitleIndex = subtitleIndex,
            updateSubtitle = true,
        )
    }

    // ===== Utilities =====

    /** Builds a channel logo URL. */
    fun getLogoUrl(logoUrl: String?): String? {
        return ImageUrlBuilder.buildUrl(logoUrl, apiConfig)
    }
}
