package com.lumi.app.data.repository

import com.lumi.app.core.network.ApiConfig
import com.lumi.app.data.remote.api.MediaItemApi
import com.lumi.app.data.remote.api.PlaybackApi
import com.lumi.app.data.remote.api.StreamingApi
import com.lumi.app.data.remote.api.SubtitleApi
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Playback repository.
 *
 * Aggregates playback progress and streaming metadata APIs.
 */
@Singleton
class PlaybackRepository @Inject constructor(
    private val playbackApi: PlaybackApi,
    private val streamingApi: StreamingApi,
    private val mediaItemApi: MediaItemApi,
    private val subtitleApi: SubtitleApi,
    private val apiConfig: ApiConfig,
) {
    private val json = Json { encodeDefaults = true }

    /** Returns playback progress for one media item. */
    suspend fun getProgress(mediaItemId: String): PlaybackProgressDto? {
        return playbackApi.getProgress(mediaItemId)
    }

    /** Updates playback progress, including track and playback-speed state. */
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
        playbackApi.updateProgress(
            mediaItemId = mediaItemId,
            fileId = fileId,
            position = position,
            duration = duration,
            completed = completed,
            audioTrack = audioTrack,
            subtitleTrack = subtitleTrack,
            playbackSpeed = playbackSpeed,
        )
    }

    /** Returns the continue-watching list. */
    suspend fun getContinueWatching(limit: Int = 20): List<ContinueWatchingDto> {
        return playbackApi.continueWatching(limit)
    }

    /** Returns a stream token. */
    suspend fun getStreamToken(mediaFileId: String): String {
        return streamingApi.getStreamToken(mediaFileId)
    }

    /** Returns stream information. */
    suspend fun getStreamInfo(mediaFileId: String): StreamInfoDto {
        return streamingApi.getStreamInfo(mediaFileId)
    }

    /** Returns audio tracks. */
    suspend fun getAudioTracks(mediaFileId: String): List<AudioTrackDto> {
        return streamingApi.getAudioTracks(mediaFileId)
    }

    /** Returns subtitle tracks. */
    suspend fun getSubtitleTracks(mediaFileId: String): List<SubtitleTrackDto> {
        return streamingApi.getSubtitleTracks(mediaFileId)
    }

    /** Returns legacy quality options. */
    suspend fun getQualityOptions(mediaFileId: String): List<String> {
        return streamingApi.getQualityOptions(mediaFileId)
    }

    /** Returns server-normalized quality menu options. */
    suspend fun getQualityMenuOptions(mediaFileId: String): List<PlaybackQualityOptionDto> {
        return streamingApi.getQualityMenuOptions(mediaFileId)
    }

    /** Returns the server playback decision for the current client capabilities. */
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
        return streamingApi.getPlaybackDecision(
            mediaFileId = mediaFileId,
            clientType = clientType,
            quality = quality,
            audioTrackIndex = audioTrackIndex,
            subtitleTrackIndex = subtitleTrackIndex,
            audioOutputMode = audioOutputMode,
            clientAudioCapabilities = clientAudioCapabilities,
            clientVideoCapabilities = clientVideoCapabilities,
        )
    }

    fun buildHlsUrl(
        fileId: String,
        token: String,
        quality: String? = null,
        audioTrack: Int? = null,
        subtitleTrack: Int? = null,
        startPosition: Long? = null,
        prewarmPosition: Long? = null,
        hdrMode: String? = null,
    ): String {
        return buildStreamUrl(
            relativePath = "/stream/$fileId/hls/master.m3u8",
            token = token,
            quality = quality,
            audioTrack = audioTrack,
            subtitleTrack = subtitleTrack,
            startPosition = startPosition,
            prewarmPosition = prewarmPosition,
            hdrMode = hdrMode,
        )
    }

    fun buildSubtitleUrl(fileId: String, subtitleIndex: Int, token: String): String {
        return "${apiConfig.streamBaseUrl}/$fileId/subtitle/$subtitleIndex.vtt?token=$token"
    }

    /** Marks an item as watched. */
    suspend fun markWatched(mediaItemId: String) {
        playbackApi.markWatched(mediaItemId)
    }

    /** Marks an item as unwatched. */
    suspend fun markUnwatched(mediaItemId: String) {
        playbackApi.markUnwatched(mediaItemId)
    }

    /** Ends a streaming session by file id. */
    suspend fun endStreamSession(mediaFileId: String) {
        streamingApi.endSession(mediaFileId)
    }

    /**
     * Builds a complete playback URL from a server-relative stream path.
     *
     * @param relativePath Server-returned relative path, such as /stream/{fileId}/direct.
     * @return Complete URL, such as http://your-server:4001/stream/{fileId}/direct?token=xxx.
     */
    fun buildStreamUrl(
        relativePath: String,
        token: String,
        hdrMode: String? = null,
        quality: String? = null,
        audioTrack: Int? = null,
        subtitleTrack: Int? = null,
        subtitleDelay: Double? = null,
        startPosition: Long? = null,
        prewarmPosition: Long? = null,
        cacheBuster: String? = null,
        audioOutputMode: String? = null,
        clientAudioCapabilities: ClientAudioCapabilitiesDto? = null,
        clientVideoCapabilities: ClientVideoCapabilitiesDto? = null,
    ): String {
        val base = apiConfig.baseUrl.value.trimEnd('/')
        val separator = if (relativePath.contains("?")) "&" else "?"
        val url = StringBuilder("$base$relativePath${separator}token=$token")

        hdrMode?.let { url.append("&hdrMode=$it") }
        quality?.takeIf { it.isNotBlank() }?.let { appendEncodedQuery(url, "quality", it) }
        audioTrack?.takeIf { it >= 0 }?.let { url.append("&audioTrack=$it") }
        subtitleTrack?.takeIf { it >= 0 }?.let { url.append("&subtitleTrack=$it") }
        subtitleDelay?.takeIf { it != 0.0 }?.let { url.append("&subtitleDelay=$it") }
        startPosition?.takeIf { it > 0 }?.let { url.append("&startPosition=$it") }
        prewarmPosition?.takeIf { it > 0 }?.let { url.append("&prewarmPosition=$it") }
        audioOutputMode?.let { appendEncodedQuery(url, "audioOutputMode", it) }
        clientAudioCapabilities?.let {
            appendEncodedQuery(url, "clientAudioCapabilities", json.encodeToString(it))
        }
        clientVideoCapabilities?.let {
            appendEncodedQuery(url, "clientVideoCapabilities", json.encodeToString(it))
        }
        cacheBuster?.let { url.append("&_cb=$it") }

        return url.toString()
    }

    private fun appendEncodedQuery(url: StringBuilder, key: String, value: String) {
        url.append("&")
            .append(key)
            .append("=")
            .append(URLEncoder.encode(value, Charsets.UTF_8.name()))
    }

    /** Returns resume information for a TV show. */
    suspend fun getTvShowResumeInfo(tvShowId: String): TvShowResumeInfoDto? {
        return playbackApi.getTvShowResumeInfo(tvShowId)
    }

    /** Returns the next episode after the current episode. */
    suspend fun getNextEpisodeInShow(episodeId: String): NextEpisodeDto? {
        return mediaItemApi.getNextEpisodeInShow(episodeId)
    }

    /** Returns media item details. */
    suspend fun getMediaItem(mediaItemId: String): MediaItemDto {
        return mediaItemApi.getById(mediaItemId)
    }

    /**
     * Searches subtitles by media item id.
     *
     * @param mediaItemId Media item id.
     * @param languages Language code list.
     * @param fileId Optional file id for precise hash matching.
     */
    suspend fun searchSubtitles(
        mediaItemId: String,
        languages: List<String>,
        fileId: String? = null,
    ): List<SubtitleSearchResultDto> {
        return subtitleApi.searchByMediaItem(mediaItemId, languages, fileId)
    }

    /**
     * Downloads a subtitle into the media file directory.
     *
     * @param subtitle Subtitle search result.
     * @param mediaFileId Media file id.
     */
    suspend fun downloadSubtitle(
        subtitle: SubtitleSearchResultDto,
        mediaFileId: String,
    ): SubtitleDownloadResultDto {
        return subtitleApi.download(subtitle, mediaFileId)
    }

    /**
     * Runs quick subtitle alignment.
     */
    suspend fun quickAlignSubtitle(
        mediaFileId: String,
        externalSubtitleIndex: Int,
    ): SubtitleQuickAlignResultDto {
        return subtitleApi.quickAlign(mediaFileId, externalSubtitleIndex)
    }

    /**
     * Runs precise subtitle alignment.
     */
    suspend fun preciseAlignSubtitle(
        mediaFileId: String,
        externalSubtitleIndex: Int,
    ): SubtitlePreciseAlignResultDto? {
        return subtitleApi.preciseAlign(mediaFileId, externalSubtitleIndex)
    }
}
