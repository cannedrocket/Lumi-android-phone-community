package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ConvertOptionsDto(
    val profile: String = "mobile",
    val outputContainer: String? = "mp4",
    val videoCodec: String? = "h264",
    val audioCodec: String? = "aac",
    val quality: String? = "4000000",
    val audioSelectionMode: String? = "default",
    val selectedAudioTracks: List<Int>? = null,
    val subtitleSelectionMode: String? = "none",
    val selectedSubtitleTracks: List<Int>? = null,
)

@Serializable
data class ConvertTaskCreateResponseDto(
    val taskId: String? = null,
    val id: String? = null,
)

@Serializable
data class SeriesConvertTaskCreateResponseDto(
    val created: Int = 0,
    val skipped: Int = 0,
)

@Serializable
data class ReadyConvertTaskDto(
    val id: String,
    val title: String,
    val profile: String,
    val outputContainer: String,
    val outputFileName: String? = null,
    val outputSize: Long? = null,
    val downloadReady: Boolean = false,
    val downloadPath: String? = null,
    val completedAt: String? = null,
)

@Serializable
data class OfflineDownloadItemDto(
    val id: String,
    val kind: String,
    val title: String,
    val subtitle: String? = null,
    val status: String,
    val progress: Double? = null,
    val size: Long? = null,
    val createdAt: String,
    val completedAt: String? = null,
    val sourceMediaItemId: String? = null,
    val sourceMediaFileId: String? = null,
    val downloadReady: Boolean = false,
    val downloadUrl: String? = null,
)

@Serializable
data class OfflineDownloadsResponseDto(
    val items: List<OfflineDownloadItemDto> = emptyList(),
    val total: Int = 0,
)
