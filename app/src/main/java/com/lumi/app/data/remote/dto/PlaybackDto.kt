package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable


@Serializable
data class PlaybackProgressDto(
    val id: String? = null,
    val mediaItemId: String,
    val fileId: String? = null,
    val position: Double,
    val duration: Double,
    val completed: Boolean = false,
    val audioTrack: Int? = null,
    val subtitleTrack: Int? = null,
    val playbackSpeed: Double? = null,
    val updatedAt: String? = null,
)

@Serializable
data class ContinueWatchingDto(
    val mediaItemId: String,
    val position: Double,
    val duration: Double,
    val progress: Double,
    val lastPlayedAt: String? = null,
    val mediaItem: ContinueWatchingMediaItemDto? = null,
)

@Serializable
data class ContinueWatchingMediaItemDto(
    val id: String,
    val title: String,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val type: String,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val showId: String? = null,
    val showTitle: String? = null,
    val showFanartPath: String? = null,
    val showIsFavorite: Boolean? = null,
    val isWatched: Boolean? = null,
    val isFavorite: Boolean? = null,
)


@Serializable
data class StreamTokenDto(
    val token: String,
)

@Serializable
data class StreamInfoDto(
    val mediaFileId: String,
    val container: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val duration: Double? = null,
    val bitrate: Double? = null,
    val isHDR: Boolean? = null,
    val isDolbyVision: Boolean? = null,
    val audioTracks: List<AudioTrackDto>? = null,
    val subtitleTracks: List<SubtitleTrackDto>? = null,
)

@Serializable
data class PlaybackQualityOptionDto(
    val value: String,
    val label: String,
    val width: Int? = null,
    val height: Int? = null,
    val videoBitrate: Int? = null,
    val audioBitrate: Int? = null,
    val maxBitrate: Int? = null,
    val isAuto: Boolean = false,
    val isOriginal: Boolean = false,
    val requiresTranscode: Boolean = false,
)

@Serializable
data class ClientAudioCapabilitiesDto(
    val maxChannels: Int,
    val passthroughCodecs: List<String> = emptyList(),
    val decodeCodecs: List<String> = emptyList(),
    val hasHdmiOutput: Boolean,
    val supportsAtmos: Boolean = false,
    val supportsDtsHd: Boolean = false,
)

@Serializable
data class ClientVideoCapabilitiesDto(
    val hardwareDecodeCodecs: List<String> = emptyList(),
    val hdrFormats: List<String> = emptyList(),
    val dolbyVisionProfiles: List<Int> = emptyList(),
    val maxWidth: Int? = null,
    val maxHeight: Int? = null,
    val maxBitDepth: Int? = null,
)


@Serializable
data class PlaybackDecisionDto(
    val method: String,
    val reasons: List<String> = emptyList(),
    val streamUrl: String,
    val mediaType: String? = null,
    val container: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val videoBitrate: Double? = null,
    val audioBitrate: Double? = null,
    val width: Int? = null,
    val height: Int? = null,
    val duration: Double? = null,
    val requiresTranscoding: Boolean = false,
    val transcodeReasons: List<String>? = null,
    val directPlaySupported: Boolean? = null,
    val directStreamSupported: Boolean? = null,
    val hlsUrl: String? = null,
    val downloadUrl: String? = null,
    val chapters: List<ChapterDto> = emptyList(),
    val audioStreams: List<AudioTrackDto> = emptyList(),
    val subtitleStreams: List<SubtitleTrackDto> = emptyList(),
    val selectedAudioIndex: Int? = null,
    val selectedSubtitleIndex: Int? = null,
    val preferredAudioIndex: Int? = null,
    val preferredSubtitleIndex: Int? = null,
    val hdrMode: String? = null,
)

@Serializable
data class ChapterDto(
    val id: String? = null,
    val title: String? = null,
    val startTime: Double? = null,
    val endTime: Double? = null,
    val startTimeMs: Int? = null,
    val endTimeMs: Int? = null,
)


@Serializable
data class TvShowResumeInfoDto(
    val type: String, // "none" | "inProgress" | "nextEpisode" | "completed"
    val episode: ResumeEpisodeDto? = null,
)

@Serializable
data class ResumeEpisodeDto(
    val id: String,
    val title: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val absoluteNumber: Int? = null,
    val specialType: String? = null,
    val overview: String? = null,
    val stillPath: String? = null,
    val runtime: Int? = null,
    val position: Double? = null,
    val duration: Double? = null,
    val fileId: String? = null,
    val audioTrack: Int? = null,
    val subtitleTrack: Int? = null,
    val playbackSpeed: Double? = null,
)


@Serializable
data class NextEpisodeDto(
    val id: String,
    val title: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val absoluteNumber: Int? = null,
    val specialType: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val stillPath: String? = null,
    val runtime: Int? = null,
    val showTitle: String? = null,
    val files: List<NextEpisodeFileDto>? = null,
    val bestFile: NextEpisodeFileDto? = null,
)

@Serializable
data class NextEpisodeFileDto(
    val id: String,
    val fileName: String? = null,
    val fileSize: Long? = null,
)



@Serializable
data class HeroItemDto(
    val id: String,
    val title: String,
    val overview: String? = null,
    val type: String,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val rating: Double? = null,
    val year: Int? = null,
    val genres: List<String>? = null,
    val isWatched: Boolean? = null,
    val runtime: Int? = null,
    val logoPath: String? = null,
)


@Serializable
data class SubtitleSearchResultDto(
    val id: String,
    val provider: String,
    val title: String,
    val language: String,
    val languageName: String,
    val format: String,
    val downloadCount: Int? = null,
    val uploadDate: String? = null,
    val uploader: String? = null,
    val isHashMatch: Boolean? = null,
    val aiTranslated: Boolean? = null,
    val machineTranslated: Boolean? = null,
    val hearingImpaired: Boolean? = null,
    val isForced: Boolean? = null,
    val fps: Double? = null,
    val rating: Double? = null,
    val votes: Int? = null,
    val release: String? = null,
    val comments: String? = null,
    val featureId: Int? = null,
    val fileId: Int? = null,
)

@Serializable
data class SubtitleDownloadResultDto(
    val success: Boolean,
    val filePath: String? = null,
    val error: String? = null,
)

@Serializable
data class SubtitleQuickAlignResultDto(
    val needsAlignment: Boolean,
    val offset: Int,
    val alignedVtt: String? = null,
    val cached: Boolean = false,
)

@Serializable
data class SubtitlePreciseAlignResultDto(
    val deltas: List<Int> = emptyList(),
    val alignedVtt: String,
)
