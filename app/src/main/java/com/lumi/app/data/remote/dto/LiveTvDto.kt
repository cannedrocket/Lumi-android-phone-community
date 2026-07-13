package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement


@Serializable
data class LiveTvPaginationDto(
    val total: Int = 0,
    val page: Int = 1,
    val limit: Int = 20,
    val totalPages: Int = 1,
    val nextCursor: Int? = null,
    val prevCursor: Int? = null,
)

@Serializable
data class LiveTvChannelDto(
    val id: String,
    val libraryId: String = "",
    val tvgId: String? = null,
    val tvgName: String? = null,
    val name: String,
    val logoUrl: String? = null,
    val localLogoPath: String? = null,
    val groupId: String? = null,
    val groupName: String? = null,
    val originalGroup: String? = null,
    val channelNumber: Int? = null,
    val country: String? = null,
    val language: String? = null,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val epgChannelId: String? = null,
    val isOnline: Boolean = true,
    val lastCheckedAt: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val streams: List<LiveTvStreamDto>? = null,
    val currentProgram: EpgProgramDto? = null,
    val nextProgram: EpgProgramDto? = null,
    val streaming: LiveTvStreamingInfoDto? = null,
)

@Serializable
data class LiveTvChannelPageDto(
    val data: List<LiveTvChannelDto> = emptyList(),
    val pagination: LiveTvPaginationDto = LiveTvPaginationDto(),
)

@Serializable
data class LiveTvStreamDto(
    val id: String,
    val channelId: String = "",
    val sourceId: String = "",
    val sourceName: String = "",
    val url: String = "",
    val name: String? = null,
    val quality: String? = null,
    val resolution: String? = null,
    val bitrate: Double? = null,
    val streamType: String = "HLS",
    val priority: Int = 0,
    val isOnline: Boolean = true,
    val lastCheckedAt: String? = null,
    val responseTimeMs: Int? = null,
    val failureCount: Int = 0,
)

@Serializable
data class LiveTvStreamingInfoDto(
    val hlsUrl: String = "",
    val hlsTranscodeUrl: String? = null,
    val directUrl: String? = null,
    val proxyUrl: String? = null,
    val token: String = "",
)

@Serializable
data class TimeshiftAvailabilityDto(
    val available: Boolean = false,
    val buffering: Boolean = false,
    val error: String? = null,
    val window: TimeshiftWindowDto? = null,
)

@Serializable
data class TimeshiftWindowDto(
    val startEpochMs: Long = 0L,
    val endEpochMs: Long = 0L,
    val durationSeconds: Double = 0.0,
    val segmentCount: Int = 0,
)

@Serializable
data class TimeshiftPrepareResultDto(
    val started: Boolean = false,
    val alreadyRunning: Boolean = false,
    val error: String? = null,
)


@Serializable
data class ChannelGroupDto(
    val id: String,
    val libraryId: String = "",
    val name: String,
    val displayOrder: Int = 0,
    val iconPath: String? = null,
    val isHidden: Boolean = false,
    val channelCount: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
)


@Serializable
data class EpgProgramDto(
    val id: String,
    val channelId: String = "",
    val epgSourceId: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val title: String = "",
    val subtitle: String? = null,
    val description: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val categories: List<String> = emptyList(),
    val iconUrl: String? = null,
    val rating: String? = null,
    val starRating: Float? = null,
    val isNew: Boolean = false,
    val isLive: Boolean = false,
    val isPremiere: Boolean = false,
    val isRepeat: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class MultiChannelEpgDto(
    val channels: Map<String, List<EpgProgramDto>> = emptyMap(),
)


@Serializable
data class DvrRecordingDto(
    val id: String,
    val channelId: String = "",
    val channelName: String = "",
    val programId: String? = null,
    val programTitle: String? = null,
    val userId: String = "",
    val name: String = "",
    val scheduledStart: String = "",
    val scheduledEnd: String = "",
    val actualStart: String? = null,
    val actualEnd: String? = null,
    val status: String = "SCHEDULED", // SCHEDULED | RECORDING | COMPLETED | FAILED | CANCELLED
    val prePadding: Int = 0,
    val postPadding: Int = 0,
    val priority: Int = 0,
    val filePath: String? = null,
    val fileSize: Long? = null,
    val duration: Int? = null,
    val errorMessage: String? = null,
    val seriesId: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class DvrRecordingPageDto(
    val data: List<DvrRecordingDto> = emptyList(),
    val pagination: LiveTvPaginationDto = LiveTvPaginationDto(),
)

@Serializable
data class DvrStatusDto(
    val isRunning: Boolean = false,
    val activeRecordings: Int = 0,
    val activeDetails: List<DvrActiveDetailDto> = emptyList(),
)

@Serializable
data class DvrActiveDetailDto(
    val recordingId: String = "",
    val channelName: String = "",
    val status: String = "",
    val startedAt: String? = null,
)


@Serializable
data class LiveTvStatsDto(
    val totalChannels: Int = 0,
    val onlineChannels: Int = 0,
    val offlineChannels: Int = 0,
    val totalSources: Int = 0,
    val totalGroups: Int = 0,
)

@Serializable
data class ChannelPreferenceDto(
    val audioTrack: Int? = null,
    val subtitleIndex: Int? = null,
)
