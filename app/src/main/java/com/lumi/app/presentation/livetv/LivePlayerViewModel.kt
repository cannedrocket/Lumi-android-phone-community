package com.lumi.app.presentation.livetv

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.network.AuthInterceptor
import com.lumi.app.core.network.ConnectionState
import com.lumi.app.core.network.RealtimeSubtitleClient
import com.lumi.app.core.network.RealtimeSubtitleSegmentDto
import com.lumi.app.core.network.WebSocketManager
import com.lumi.app.core.network.WsEvent
import com.lumi.app.core.storage.UserPreferences
import com.lumi.app.data.remote.dto.EpgProgramDto
import com.lumi.app.data.remote.dto.LiveTvChannelDto
import com.lumi.app.data.remote.dto.LiveTvStreamingInfoDto
import com.lumi.app.data.remote.dto.PlaybackQualityOptionDto
import com.lumi.app.data.remote.dto.TimeshiftWindowDto
import com.lumi.app.data.repository.LiveTvRepository
import com.lumi.app.player.HardwareDecodeDetector
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

const val AI_LIVE_SUBTITLE_INDEX = -2

private const val AI_LIVE_SUBTITLE_MODE = "translate"
private const val AI_LIVE_SUBTITLE_TARGET_LANGUAGE = "zh"
private const val TIMESHIFT_DEFAULT_LIVE_OFFSET_MS = 30_000L
private const val TIMESHIFT_LIVE_EDGE_TOLERANCE_MS = 4_000L

enum class LiveStreamType {
    HLS,
    TS_HW,
    TS,
}

enum class LiveFallbackLevel {
    DIRECT_HW,
    DIRECT_SW,
    HLS_REMUX,
    HLS_TRANSCODE,
}

data class LivePlayerState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,

    val channelId: String = "",
    val channelName: String = "",
    val channelLogoUrl: String? = null,
    val channelLanguage: String? = null,
    val groupName: String? = null,

    val streamUrl: String? = null,
    val streamType: LiveStreamType = LiveStreamType.HLS,
    val liveStreamUrl: String? = null,
    val liveStreamType: LiveStreamType = LiveStreamType.HLS,
    val liveFallbackLevel: LiveFallbackLevel = LiveFallbackLevel.DIRECT_HW,

    val currentProgram: EpgProgramDto? = null,
    val nextProgram: EpgProgramDto? = null,

    val showControls: Boolean = true,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,

    // === EPG ===
    val epgPrograms: List<EpgProgramDto> = emptyList(),
    val showEpgPanel: Boolean = false,

    // === DVR ===
    val recordingProgramIds: Set<String> = emptySet(),

    val fallbackLevel: LiveFallbackLevel = LiveFallbackLevel.DIRECT_HW,

    val isTimeshiftAvailable: Boolean = false,
    val isTimeshiftPreparing: Boolean = false,
    val isTimeshiftMode: Boolean = false,
    val timeshiftWindow: TimeshiftWindowDto? = null,
    val timeshiftError: String? = null,
    val timeshiftCursorEpochMs: Long? = null,
    val timeshiftCurrentSeconds: Long = 0L,
    val timeshiftDurationSeconds: Long = 0L,

    val libraryId: String = "",
    val channels: List<LiveTvChannelDto> = emptyList(),
    val currentChannelIndex: Int = -1,
    val showChannelOsd: Boolean = false,

    val liveQualityOptions: List<PlaybackQualityOptionDto> = emptyList(),
    val selectedLiveQuality: Int = 0,
    val showLiveQualityPanel: Boolean = false,

    val aiRealtimeSubtitleEnabled: Boolean = false,
    val aiRealtimeSubtitleStatus: String = "idle",
    val aiRealtimeSubtitleError: String? = null,
    val aiRealtimeSubtitleSegments: List<RealtimeSubtitleSegmentDto> = emptyList(),
    val currentAiRealtimeSubtitle: RealtimeSubtitleSegmentDto? = null,
)

@HiltViewModel
class LivePlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val liveTvRepository: LiveTvRepository,
    private val realtimeSubtitleClient: RealtimeSubtitleClient,
    private val webSocketManager: WebSocketManager,
    private val userPreferences: UserPreferences,
    private val apiConfig: ApiConfig,
    private val authInterceptor: AuthInterceptor,
) : ViewModel() {

    private val channelId: String = savedStateHandle["id"] ?: ""

    private val _state = MutableStateFlow(LivePlayerState(channelId = channelId))
    val state: StateFlow<LivePlayerState> = _state.asStateFlow()

    private var switchJob: Job? = null
    private var timeshiftPrepareJob: Job? = null
    private var timeshiftAvailabilityJob: Job? = null
    private var timeshiftCursorJob: Job? = null
    private var timeshiftPreparedChannelId: String? = null
    private var timeshiftPreparedToken: String? = null
    private var realtimeSubtitleJob: Job? = null
    private var realtimeSubtitlePositionJob: Job? = null
    private var realtimeSubtitleSessionId: String? = null
    private var realtimeSubtitleChannelId: String? = null
    private var realtimeSubtitleStartedAtMs: Long = 0L

    val clientBaseUrl: String
        get() = apiConfig.baseUrl.value

    init {
        loadChannel()

        viewModelScope.launch {
            apiConfig.baseUrl
                .drop(1)
                .collect { loadChannel() }
        }
    }

    fun loadChannel() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                val channel = liveTvRepository.getChannel(channelId)
                val streaming = channel.streaming

                if (streaming == null) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "No stream is available for this channel",
                            channelName = channel.name,
                        )
                    }
                    return@launch
                }

                val qualityOptions = try {
                    liveTvRepository.getQualityMenuOptions(channelId)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to load live quality menu: ${e.message}")
                    emptyList()
                }
                val initialQualityIndex = qualityOptions.indexOfFirst { it.isAuto }
                    .takeIf { it >= 0 } ?: 0

                val (streamUrl, streamType, initialFallbackLevel) = buildStreamUrl(channelId, streaming)

                val logoUrl = liveTvRepository.getLogoUrl(
                    channel.logoUrl ?: channel.localLogoPath
                )

                Log.d(TAG, "Stream URL: $streamUrl (type: $streamType, fallback: $initialFallbackLevel)")
                Log.d(TAG, "Channel: ${channel.name}, online: ${channel.isOnline}")
                Log.d(TAG, "directUrl: ${streaming.directUrl}")
                Log.d(TAG, "Client base URL: ${apiConfig.baseUrl.value}")

                _state.update {
                    it.copy(
                        isLoading = false,
                        channelName = channel.name,
                        channelLogoUrl = logoUrl,
                        channelLanguage = channel.language,
                        groupName = channel.groupName,
                        streamUrl = streamUrl,
                        streamType = streamType,
                        liveStreamUrl = streamUrl,
                        liveStreamType = streamType,
                        liveFallbackLevel = initialFallbackLevel,
                        fallbackLevel = initialFallbackLevel,
                        currentProgram = channel.currentProgram,
                        nextProgram = channel.nextProgram,
                        libraryId = channel.libraryId,
                        liveQualityOptions = qualityOptions,
                        selectedLiveQuality = initialQualityIndex,
                        isTimeshiftMode = false,
                        isTimeshiftAvailable = false,
                        isTimeshiftPreparing = false,
                        timeshiftWindow = null,
                        timeshiftError = null,
                        timeshiftCursorEpochMs = null,
                        timeshiftCurrentSeconds = 0L,
                        timeshiftDurationSeconds = 0L,
                    )
                }

                loadChannelList(channel.libraryId)
                startTimeshiftPreparation(channel.id, streaming.token)
                restoreAiSubtitlePreference(channel.id)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load channel: ${e.message}", e)
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to load",
                    )
                }
            }
        }
    }

    private fun buildStreamUrl(
        channelId: String,
        streaming: LiveTvStreamingInfoDto,
    ): Triple<String, LiveStreamType, LiveFallbackLevel> {
        val directUrl = streaming.directUrl ?: ""
        val baseUrl = apiConfig.streamBaseUrl

        val isHls = directUrl.contains(".m3u8") || directUrl.contains(".m3u")

        val (rawUrl, streamType, fallbackLevel) = if (isHls) {
            val url = "$baseUrl/live/$channelId/playlist.m3u8?token=${streaming.token}"
            Log.d(TAG, "HLS source detected, using playlist.m3u8: $url")
            Triple(url, LiveStreamType.HLS, LiveFallbackLevel.DIRECT_HW)
        } else {
            val hwInfo = HardwareDecodeDetector.getInfo()
            if (hwInfo.canHardwareDecodeTsStream) {
                val url = "$baseUrl/live/$channelId/proxy?token=${streaming.token}&deinterlace=1"
                Log.d(TAG, "TS source + HW decode, using server-side TS transcode: $url")
                Log.d(TAG, "Hardware decoders: ${hwInfo.hardwareDecoders}")
                Triple(url, LiveStreamType.TS_HW, LiveFallbackLevel.DIRECT_HW)
            } else {
                val url = "$baseUrl/live/$channelId/proxy?token=${streaming.token}"
                Log.d(TAG, "TS source + no HW decode, using FFmpeg software decode: $url")
                Triple(url, LiveStreamType.TS, LiveFallbackLevel.DIRECT_SW)
            }
        }
        return Triple(rawUrl, streamType, fallbackLevel)
    }

    private fun startTimeshiftPreparation(channelId: String, token: String) {
        if (channelId.isBlank() || token.isBlank()) return

        timeshiftPrepareJob?.cancel()
        timeshiftPreparedChannelId = channelId
        timeshiftPreparedToken = token
        _state.update { current ->
            if (current.channelId != channelId) {
                current
            } else {
                current.copy(
                    isTimeshiftAvailable = false,
                    isTimeshiftPreparing = true,
                    timeshiftWindow = null,
                    timeshiftError = null,
                    timeshiftCursorEpochMs = null,
                    timeshiftCurrentSeconds = 0L,
                    timeshiftDurationSeconds = 0L,
                )
            }
        }

        timeshiftPrepareJob = viewModelScope.launch {
            val prepareResult = runCatching { liveTvRepository.prepareTimeshiftBuffer(channelId) }
            val error = prepareResult.exceptionOrNull()?.message
                ?: prepareResult.getOrNull()?.error

            if (prepareResult.isFailure) {
                Log.w(TAG, "Failed to prepare timeshift buffer for $channelId: $error")
            }

            _state.update { current ->
                if (current.channelId != channelId) {
                    current
                } else {
                    current.copy(
                        isTimeshiftPreparing = false,
                        timeshiftError = error,
                    )
                }
            }
            startTimeshiftAvailabilityPolling(channelId)
        }
    }

    private fun startTimeshiftAvailabilityPolling(channelId: String) {
        timeshiftAvailabilityJob?.cancel()
        timeshiftAvailabilityJob = viewModelScope.launch {
            refreshTimeshiftAvailability(channelId)
            while (isActive) {
                delay(3_000)
                refreshTimeshiftAvailability(channelId)
            }
        }
    }

    private suspend fun refreshTimeshiftAvailability(channelId: String) {
        if (_state.value.channelId != channelId) return
        val availability = runCatching {
            liveTvRepository.checkTimeshiftAvailability(channelId)
        }.getOrElse { error ->
            Log.w(TAG, "Timeshift availability check failed for $channelId: ${error.message}")
            if (!_state.value.isTimeshiftMode) {
                _state.update { current ->
                    if (current.channelId == channelId) {
                        current.copy(
                            isTimeshiftAvailable = false,
                            timeshiftWindow = null,
                            timeshiftError = error.message,
                        )
                    } else {
                        current
                    }
                }
            }
            return
        }

        _state.update { current ->
            if (current.channelId != channelId) {
                current
            } else {
                val nextCursor = current.timeshiftCursorEpochMs?.let { cursor ->
                    availability.window?.let { clampTimeshiftEpoch(it, cursor) }
                }
                current.copy(
                    isTimeshiftAvailable = availability.available,
                    timeshiftWindow = availability.window,
                    timeshiftError = availability.error,
                    timeshiftCursorEpochMs = nextCursor ?: current.timeshiftCursorEpochMs,
                    timeshiftCurrentSeconds = timeshiftCurrentSeconds(availability.window, nextCursor ?: current.timeshiftCursorEpochMs),
                    timeshiftDurationSeconds = timeshiftDurationSeconds(availability.window),
                )
            }
        }
    }

    fun enterTimeshiftMode(targetEpochMs: Long? = null) {
        val current = _state.value
        val window = current.timeshiftWindow ?: return
        if (!current.isTimeshiftAvailable || current.channelId.isBlank()) return
        val token = timeshiftPreparedToken ?: extractTokenFromUrl(current.liveStreamUrl ?: current.streamUrl ?: "")
        if (token.isBlank()) return

        val seekEpochMs = clampTimeshiftEpoch(
            window,
            targetEpochMs ?: defaultTimeshiftEpoch(window),
        )
        val timeshiftUrl = liveTvRepository.buildTimeshiftDirectUrl(current.channelId, token, seekEpochMs)
        Log.d(TAG, "Entering timeshift mode at $seekEpochMs: $timeshiftUrl")

        viewModelScope.launch { stopRealtimeSubtitleSession(resetState = true) }
        _state.update {
            it.copy(
                isTimeshiftMode = true,
                isTimeshiftPreparing = false,
                timeshiftError = null,
                timeshiftCursorEpochMs = seekEpochMs,
                timeshiftCurrentSeconds = timeshiftCurrentSeconds(window, seekEpochMs),
                timeshiftDurationSeconds = timeshiftDurationSeconds(window),
                streamUrl = timeshiftUrl,
                streamType = LiveStreamType.TS,
                fallbackLevel = LiveFallbackLevel.DIRECT_SW,
                isBuffering = true,
                errorMessage = null,
                showEpgPanel = false,
                showLiveQualityPanel = false,
                showChannelOsd = false,
            )
        }
        startTimeshiftCursorTracking()
    }

    fun seekRelativeTimeshift(seconds: Long) {
        val current = _state.value
        val window = current.timeshiftWindow ?: return
        val baseEpochMs = current.timeshiftCursorEpochMs ?: defaultTimeshiftEpoch(window)
        val targetEpochMs = baseEpochMs + seconds * 1000
        if (targetEpochMs >= window.endEpochMs - TIMESHIFT_LIVE_EDGE_TOLERANCE_MS) {
            exitTimeshiftMode()
            return
        }
        enterTimeshiftMode(clampTimeshiftEpoch(window, targetEpochMs))
    }

    fun exitTimeshiftMode() {
        val current = _state.value
        val liveUrl = current.liveStreamUrl ?: return
        timeshiftCursorJob?.cancel()
        timeshiftCursorJob = null
        _state.update {
            it.copy(
                isTimeshiftMode = false,
                streamUrl = liveUrl,
                streamType = current.liveStreamType,
                fallbackLevel = current.liveFallbackLevel,
                timeshiftCursorEpochMs = null,
                timeshiftCurrentSeconds = 0L,
                timeshiftDurationSeconds = timeshiftDurationSeconds(current.timeshiftWindow),
                isBuffering = true,
                errorMessage = null,
            )
        }
    }

    fun revertTimeshiftToLive() {
        if (_state.value.isTimeshiftMode) {
            exitTimeshiftMode()
        }
    }

    fun releaseTimeshiftBuffer() {
        releasePreparedTimeshift()
    }

    private fun releasePreparedTimeshift(exceptChannelId: String? = null) {
        val preparedChannelId = timeshiftPreparedChannelId
        val preparedToken = timeshiftPreparedToken
        if (preparedChannelId.isNullOrBlank() || preparedToken.isNullOrBlank()) return
        if (exceptChannelId != null && preparedChannelId == exceptChannelId) return

        timeshiftPrepareJob?.cancel()
        timeshiftPrepareJob = null
        timeshiftAvailabilityJob?.cancel()
        timeshiftAvailabilityJob = null
        timeshiftCursorJob?.cancel()
        timeshiftCursorJob = null
        timeshiftPreparedChannelId = null
        timeshiftPreparedToken = null
        viewModelScope.launch {
            runCatching { liveTvRepository.releaseTimeshiftBuffer(preparedChannelId, preparedToken) }
                .onFailure { Log.w(TAG, "Failed to release timeshift buffer: ${it.message}") }
        }
    }

    private fun startTimeshiftCursorTracking() {
        timeshiftCursorJob?.cancel()
        timeshiftCursorJob = viewModelScope.launch {
            var lastUpdateMs = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(500)
                val nowMs = SystemClock.elapsedRealtime()
                val elapsedMs = (nowMs - lastUpdateMs).coerceAtLeast(0L)
                lastUpdateMs = nowMs
                _state.update { current ->
                    val window = current.timeshiftWindow
                    val cursor = current.timeshiftCursorEpochMs
                    if (!current.isTimeshiftMode || window == null || cursor == null || !current.isPlaying) {
                        current
                    } else {
                        val nextCursor = clampTimeshiftEpoch(window, cursor + elapsedMs)
                        current.copy(
                            timeshiftCursorEpochMs = nextCursor,
                            timeshiftCurrentSeconds = timeshiftCurrentSeconds(window, nextCursor),
                            timeshiftDurationSeconds = timeshiftDurationSeconds(window),
                        )
                    }
                }
            }
        }
    }

    private fun clampTimeshiftEpoch(window: TimeshiftWindowDto, epochMs: Long): Long {
        val latestSeekableEpochMs = maxOf(window.startEpochMs, window.endEpochMs - 1)
        return epochMs.coerceIn(window.startEpochMs, latestSeekableEpochMs)
    }

    private fun defaultTimeshiftEpoch(window: TimeshiftWindowDto): Long {
        return clampTimeshiftEpoch(window, window.endEpochMs - TIMESHIFT_DEFAULT_LIVE_OFFSET_MS)
    }

    private fun timeshiftCurrentSeconds(window: TimeshiftWindowDto?, cursorEpochMs: Long?): Long {
        if (window == null || cursorEpochMs == null) return 0L
        return ((cursorEpochMs - window.startEpochMs).coerceAtLeast(0L) / 1000L)
    }

    private fun timeshiftDurationSeconds(window: TimeshiftWindowDto?): Long {
        if (window == null) return 0L
        return ((window.endEpochMs - window.startEpochMs).coerceAtLeast(0L) / 1000L)
    }

    fun onPlayingChanged(isPlaying: Boolean) {
        _state.update { current ->
            current.copy(
                isPlaying = isPlaying,
                errorMessage = if (isPlaying) null else current.errorMessage,
            )
        }
    }

    fun onBufferingChanged(isBuffering: Boolean) {
        _state.update { it.copy(isBuffering = isBuffering) }
    }

    fun toggleControls() {
        _state.update { it.copy(showControls = !it.showControls) }
    }

    fun clearErrorMessage() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun showControls() {
        _state.update { it.copy(showControls = true) }
    }

    fun hideControls() {
        _state.update { it.copy(showControls = false) }
    }

    // ===== EPG =====

    fun loadEpg() {
        val channelId = _state.value.channelId
        if (channelId.isBlank()) return
        viewModelScope.launch {
            try {
                val programs = liveTvRepository.getChannelPrograms(channelId)
                _state.update { it.copy(epgPrograms = programs) }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load EPG: ${e.message}")
            }
        }
    }

    fun toggleEpgPanel() {
        val show = !_state.value.showEpgPanel
        _state.update { it.copy(showEpgPanel = show) }
        if (show) loadEpg()
    }

    fun hideEpgPanel() {
        _state.update { it.copy(showEpgPanel = false) }
    }

    // ===== DVR =====

    fun recordProgram(programId: String) {
        viewModelScope.launch {
            try {
                liveTvRepository.recordProgram(programId)
                _state.update {
                    it.copy(recordingProgramIds = it.recordingProgramIds + programId)
                }
                Log.d(TAG, "Recording started for program: $programId")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to record program: ${e.message}")
            }
        }
    }


    fun toggleLiveQualityPanel() {
        val s = _state.value
        if (s.streamType != LiveStreamType.HLS) return
        if (s.liveQualityOptions.isEmpty()) return
        _state.update { it.copy(showLiveQualityPanel = !it.showLiveQualityPanel, showEpgPanel = false) }
    }

    fun hideLiveQualityPanel() {
        _state.update { it.copy(showLiveQualityPanel = false) }
    }

    fun selectLiveQuality(index: Int) {
        val lastIndex = _state.value.liveQualityOptions.lastIndex
        if (lastIndex < 0) return
        _state.update { it.copy(selectedLiveQuality = index.coerceIn(0, lastIndex), showLiveQualityPanel = false) }
    }

    fun getLiveQualityMaxBitrate(): Int {
        val current = _state.value
        return current.liveQualityOptions
            .getOrNull(current.selectedLiveQuality)
            ?.maxBitrate
            ?: Int.MAX_VALUE
    }


    private fun loadChannelList(libraryId: String) {
        viewModelScope.launch {
            try {
                val allChannels = mutableListOf<LiveTvChannelDto>()
                var currentPage = 1
                val pageSize = 5000

                while (true) {
                    val page = liveTvRepository.listChannels(
                        libraryId = libraryId,
                        page = currentPage,
                        limit = pageSize,
                    )
                    allChannels.addAll(page.data)

                    if (currentPage >= page.pagination.totalPages) break
                    currentPage++
                }

                val currentIndex = allChannels.indexOfFirst { it.id == channelId }
                Log.d(TAG, "Loaded ${allChannels.size} channels from library $libraryId, current index: $currentIndex")

                _state.update { it.copy(
                    channels = allChannels,
                    currentChannelIndex = if (currentIndex >= 0) currentIndex else 0,
                ) }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load channel list for switching: ${e.message}")
            }
        }
    }

    fun switchToNextChannel() {
        val current = _state.value
        if (current.channels.isEmpty()) return
        val nextIndex = (current.currentChannelIndex + 1) % current.channels.size
        switchToChannel(nextIndex)
    }

    fun switchToPrevChannel() {
        val current = _state.value
        if (current.channels.isEmpty()) return
        val prevIndex = if (current.currentChannelIndex <= 0) current.channels.size - 1
                        else current.currentChannelIndex - 1
        switchToChannel(prevIndex)
    }

    private fun switchToChannel(index: Int) {
        val channel = _state.value.channels.getOrNull(index) ?: return

        switchJob?.cancel()

        switchJob = viewModelScope.launch {
            try {
                releasePreparedTimeshift(exceptChannelId = channel.id)
                val detail = liveTvRepository.getChannel(channel.id)
                val streaming = detail.streaming ?: run {
                    Log.w(TAG, "Channel ${channel.name} has no streaming info")
                    return@launch
                }
                val (streamUrl, streamType, initialFallbackLevel) = buildStreamUrl(channel.id, streaming)
                val logoUrl = liveTvRepository.getLogoUrl(detail.logoUrl ?: detail.localLogoPath)

                Log.d(TAG, "Switching to channel: ${detail.name} (index=$index, type=$streamType, fallback=$initialFallbackLevel)")

                _state.update { it.copy(
                    channelId = channel.id,
                    channelName = detail.name,
                    channelLogoUrl = logoUrl,
                    channelLanguage = detail.language,
                    groupName = detail.groupName,
                    streamUrl = streamUrl,
                    streamType = streamType,
                    liveStreamUrl = streamUrl,
                    liveStreamType = streamType,
                    liveFallbackLevel = initialFallbackLevel,
                    currentProgram = detail.currentProgram,
                    nextProgram = detail.nextProgram,
                    currentChannelIndex = index,
                    showChannelOsd = true,
                    fallbackLevel = initialFallbackLevel,
                    isTimeshiftMode = false,
                    isTimeshiftAvailable = false,
                    isTimeshiftPreparing = false,
                    timeshiftWindow = null,
                    timeshiftError = null,
                    timeshiftCursorEpochMs = null,
                    timeshiftCurrentSeconds = 0L,
                    timeshiftDurationSeconds = 0L,
                    errorMessage = null,
                    aiRealtimeSubtitleEnabled = false,
                    aiRealtimeSubtitleStatus = "idle",
                    aiRealtimeSubtitleError = null,
                    aiRealtimeSubtitleSegments = emptyList(),
                    currentAiRealtimeSubtitle = null,
                ) }
                stopRealtimeSubtitleSession()
                startTimeshiftPreparation(channel.id, streaming.token)
                restoreAiSubtitlePreference(channel.id)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to switch channel: ${e.message}")
                _state.update { it.copy(isBuffering = false, errorMessage = e.message) }
            }
        }
    }

    fun dismissChannelOsd() {
        _state.update { it.copy(showChannelOsd = false) }
    }

    fun fallbackToNextLevel(): Boolean {
        val current = _state.value
        if (current.isTimeshiftMode) {
            Log.w(TAG, "Timeshift playback failed, returning to live stream")
            exitTimeshiftMode()
            return true
        }

        val channelId = current.channelId
        val baseUrl = apiConfig.streamBaseUrl

        val token = extractTokenFromUrl(current.streamUrl ?: "")
        if (token.isEmpty()) {
            Log.e(TAG, "Cannot fallback: no token found in current stream URL")
            return false
        }

        val isTsSource = current.streamType == LiveStreamType.TS_HW || current.streamType == LiveStreamType.TS

        val nextLevel = when (current.fallbackLevel) {
            LiveFallbackLevel.DIRECT_HW -> {
                if (isTsSource) {
                    LiveFallbackLevel.DIRECT_SW
                } else {
                    LiveFallbackLevel.HLS_REMUX
                }
            }
            LiveFallbackLevel.DIRECT_SW -> LiveFallbackLevel.HLS_REMUX
            LiveFallbackLevel.HLS_REMUX -> LiveFallbackLevel.HLS_TRANSCODE
            LiveFallbackLevel.HLS_TRANSCODE -> {
                Log.e(TAG, "All fallback levels exhausted for channel $channelId")
                _state.update { it.copy(errorMessage = "Playback failed after trying all playback methods") }
                return false
            }
        }

        val (newUrl, newType) = when (nextLevel) {
            LiveFallbackLevel.DIRECT_SW -> {
                Log.w(TAG, "Falling back to FFmpeg software decode for channel $channelId")
                Pair(
                    "$baseUrl/live/$channelId/proxy?token=$token",
                    LiveStreamType.TS,
                )
            }
            LiveFallbackLevel.HLS_REMUX -> {
                Log.w(TAG, "Falling back to HLS remux for channel $channelId")
                Pair(
                    "$baseUrl/live/$channelId/playlist.m3u8?token=$token",
                    LiveStreamType.HLS,
                )
            }
            LiveFallbackLevel.HLS_TRANSCODE -> {
                Log.w(TAG, "Falling back to HLS transcode for channel $channelId")
                Pair(
                    "$baseUrl/live/$channelId/playlist.m3u8?token=$token&transcode=true",
                    LiveStreamType.HLS,
                )
            }
            else -> return false
        }

        _state.update {
            it.copy(
                streamUrl = newUrl,
                streamType = newType,
                liveStreamUrl = newUrl,
                liveStreamType = newType,
                liveFallbackLevel = nextLevel,
                fallbackLevel = nextLevel,
            )
        }
        return true
    }

    private fun extractTokenFromUrl(url: String): String {
        val idx = url.indexOf("token=")
        if (idx < 0) return ""
        val start = idx + 6 // "token=".length
        val end = url.indexOf('&', start).let { if (it < 0) url.length else it }
        return url.substring(start, end)
    }


    fun startAiRealtimeSubtitles(
        audioTrackIndex: Int? = null,
        mode: String = AI_LIVE_SUBTITLE_MODE,
        targetLanguage: String = AI_LIVE_SUBTITLE_TARGET_LANGUAGE,
    ) {
        viewModelScope.launch {
            val current = _state.value
            if (current.channelId.isBlank()) return@launch

            if (
                realtimeSubtitleSessionId != null &&
                realtimeSubtitleChannelId == current.channelId &&
                current.aiRealtimeSubtitleEnabled
            ) {
                return@launch
            }

            stopRealtimeSubtitleSession(resetState = false)
            _state.update {
                it.copy(
                    aiRealtimeSubtitleEnabled = true,
                    aiRealtimeSubtitleStatus = "starting",
                    aiRealtimeSubtitleError = null,
                    aiRealtimeSubtitleSegments = emptyList(),
                    currentAiRealtimeSubtitle = null,
                )
            }

            runCatching { liveTvRepository.setChannelSubtitlePreference(current.channelId, AI_LIVE_SUBTITLE_INDEX) }
                .onFailure { Log.w(TAG, "Failed to persist AI subtitle preference: ${it.message}") }

            ensureRealtimeSubtitleWebSocket()

            val startResult = try {
                realtimeSubtitleClient.startLiveSession(
                    channelId = current.channelId,
                    sourceLanguage = current.channelLanguage,
                    targetLanguage = targetLanguage,
                    mode = mode,
                    audioTrackIndex = audioTrackIndex?.takeIf { it >= 0 },
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start AI realtime subtitle: ${e.message}", e)
                _state.update {
                    it.copy(
                        aiRealtimeSubtitleEnabled = false,
                        aiRealtimeSubtitleStatus = "error",
                        aiRealtimeSubtitleError = e.message,
                    )
                }
                return@launch
            }

            val sessionId = startResult.sessionId
            if (!startResult.success || sessionId.isNullOrBlank()) {
                _state.update {
                    it.copy(
                        aiRealtimeSubtitleEnabled = false,
                        aiRealtimeSubtitleStatus = "error",
                        aiRealtimeSubtitleError = startResult.error ?: "AI subtitle start failed",
                    )
                }
                return@launch
            }

            realtimeSubtitleSessionId = sessionId
            realtimeSubtitleChannelId = current.channelId
            _state.update { it.copy(aiRealtimeSubtitleStatus = "processing") }
            startRealtimeSubtitleReceivers(sessionId, current.channelId)
            startRealtimeSubtitleClock(sessionId)
        }
    }

    fun stopAiRealtimeSubtitles(persistOff: Boolean = true) {
        viewModelScope.launch {
            val activeChannelId = _state.value.channelId
            stopRealtimeSubtitleSession(resetState = true)
            if (persistOff && activeChannelId.isNotBlank()) {
                runCatching { liveTvRepository.setChannelSubtitlePreference(activeChannelId, -1) }
                    .onFailure { Log.w(TAG, "Failed to persist subtitle off preference: ${it.message}") }
            }
        }
    }

    private suspend fun restoreAiSubtitlePreference(channelId: String) {
        try {
            val preference = liveTvRepository.getChannelPreference(channelId)
            if (preference?.subtitleIndex == AI_LIVE_SUBTITLE_INDEX) {
                startAiRealtimeSubtitles()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to restore AI subtitle preference: ${e.message}")
        }
    }

    private suspend fun stopRealtimeSubtitleSession(resetState: Boolean = true) {
        val sessionId = realtimeSubtitleSessionId
        realtimeSubtitleJob?.cancel()
        realtimeSubtitleJob = null
        realtimeSubtitlePositionJob?.cancel()
        realtimeSubtitlePositionJob = null
        realtimeSubtitleSessionId = null
        realtimeSubtitleChannelId = null

        if (!sessionId.isNullOrBlank()) {
            runCatching { realtimeSubtitleClient.stop(sessionId) }
                .onFailure { Log.w(TAG, "Failed to stop AI realtime subtitle session: ${it.message}") }
        }

        if (resetState) {
            _state.update {
                it.copy(
                    aiRealtimeSubtitleEnabled = false,
                    aiRealtimeSubtitleStatus = "idle",
                    aiRealtimeSubtitleError = null,
                    aiRealtimeSubtitleSegments = emptyList(),
                    currentAiRealtimeSubtitle = null,
                )
            }
        }
    }

    private suspend fun ensureRealtimeSubtitleWebSocket() {
        if (webSocketManager.connectionState.value == ConnectionState.CONNECTED ||
            webSocketManager.connectionState.value == ConnectionState.CONNECTING
        ) {
            return
        }

        val token = userPreferences.getAccessToken()
        if (token.isNullOrBlank()) return
        webSocketManager.connect(token)
    }

    private fun startRealtimeSubtitleReceivers(sessionId: String, channelId: String) {
        realtimeSubtitleJob?.cancel()
        realtimeSubtitleJob = viewModelScope.launch {
            launch {
                webSocketManager.events.collect { event ->
                    when (event) {
                        is WsEvent.RealtimeSubtitleSegment -> handleRealtimeSubtitleSegment(sessionId, channelId, event)
                        is WsEvent.RealtimeSubtitleStatus -> handleRealtimeSubtitleStatus(sessionId, channelId, event)
                        else -> Unit
                    }
                }
            }

            launch {
                while (isActive) {
                    delay(3_000)
                    try {
                        val result = realtimeSubtitleClient.getSegments(sessionId)
                        mergeRealtimeSubtitleSegments(result.segments)
                        _state.update { it.copy(aiRealtimeSubtitleStatus = result.status) }
                    } catch (e: Exception) {
                        Log.d(TAG, "AI subtitle polling skipped: ${e.message}")
                    }
                }
            }
        }
    }

    private fun startRealtimeSubtitleClock(sessionId: String) {
        realtimeSubtitlePositionJob?.cancel()
        realtimeSubtitleStartedAtMs = SystemClock.elapsedRealtime()
        realtimeSubtitlePositionJob = viewModelScope.launch {
            var lastPositionSyncMs = 0L
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val positionSeconds = (now - realtimeSubtitleStartedAtMs) / 1000.0
                updateCurrentRealtimeSubtitle(positionSeconds)

                if (now - lastPositionSyncMs >= 1_000) {
                    lastPositionSyncMs = now
                    runCatching { realtimeSubtitleClient.updatePosition(sessionId, positionSeconds) }
                        .onFailure { Log.d(TAG, "AI subtitle position sync skipped: ${it.message}") }
                }

                delay(250)
            }
        }
    }

    private fun handleRealtimeSubtitleSegment(
        sessionId: String,
        channelId: String,
        event: WsEvent.RealtimeSubtitleSegment,
    ) {
        if (event.sessionId != sessionId) return
        if (event.channelId != null && event.channelId != channelId) return
        mergeRealtimeSubtitleSegments(
            listOf(
                RealtimeSubtitleSegmentDto(
                    id = event.id,
                    text = event.text,
                    startTime = event.startTime,
                    endTime = event.endTime,
                    sourceText = event.sourceText,
                    sourceLanguage = event.sourceLanguage,
                    targetLanguage = event.targetLanguage,
                    confidence = event.confidence,
                ),
            ),
        )
    }

    private fun handleRealtimeSubtitleStatus(
        sessionId: String,
        channelId: String,
        event: WsEvent.RealtimeSubtitleStatus,
    ) {
        if (event.sessionId != sessionId) return
        if (event.channelId != null && event.channelId != channelId) return
        _state.update {
            it.copy(
                aiRealtimeSubtitleStatus = event.status,
                aiRealtimeSubtitleError = event.error,
            )
        }
    }

    private fun mergeRealtimeSubtitleSegments(incomingSegments: List<RealtimeSubtitleSegmentDto>) {
        if (incomingSegments.isEmpty()) return
        _state.update { current ->
            val mergedById = current.aiRealtimeSubtitleSegments.associateBy { it.id }.toMutableMap()
            incomingSegments.forEach { incoming ->
                if (incoming.id.isBlank()) return@forEach
                val existing = mergedById[incoming.id]
                mergedById[incoming.id] = if (existing == null) {
                    incoming
                } else {
                    existing.copy(
                        text = incoming.text.ifBlank { existing.text },
                        startTime = if (incoming.startTime > 0.0) incoming.startTime else existing.startTime,
                        endTime = if (incoming.endTime > 0.0) incoming.endTime else existing.endTime,
                        sourceText = incoming.sourceText ?: existing.sourceText,
                        sourceLanguage = incoming.sourceLanguage ?: existing.sourceLanguage,
                        targetLanguage = incoming.targetLanguage ?: existing.targetLanguage,
                        confidence = incoming.confidence ?: existing.confidence,
                    )
                }
            }

            current.copy(
                aiRealtimeSubtitleSegments = mergedById.values
                    .sortedBy { it.startTime }
                    .takeLast(48),
            )
        }
    }

    private fun updateCurrentRealtimeSubtitle(positionSeconds: Double) {
        _state.update { current ->
            val activeSegment = current.aiRealtimeSubtitleSegments.lastOrNull { segment ->
                segment.text.isNotBlank() &&
                    positionSeconds + 0.45 >= segment.startTime &&
                    positionSeconds <= segment.endTime + 1.25
            }
            if (activeSegment == current.currentAiRealtimeSubtitle) current else current.copy(currentAiRealtimeSubtitle = activeSegment)
        }
    }


    suspend fun loadChannelPreference(channelId: String): com.lumi.app.data.remote.dto.ChannelPreferenceDto? {
        return try {
            liveTvRepository.getChannelPreference(channelId)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load channel preference: ${e.message}")
            null
        }
    }

    fun persistAudioPreference(channelId: String, audioTrack: Int) {
        viewModelScope.launch {
            try {
                liveTvRepository.setChannelAudioPreference(channelId, audioTrack)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save audio preference: ${e.message}")
            }
        }
    }

    fun persistSubtitlePreference(channelId: String, subtitleIndex: Int) {
        viewModelScope.launch {
            try {
                liveTvRepository.setChannelSubtitlePreference(channelId, subtitleIndex)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save subtitle preference: ${e.message}")
            }
        }
    }

    override fun onCleared() {
        releasePreparedTimeshift()
        realtimeSubtitleJob?.cancel()
        realtimeSubtitlePositionJob?.cancel()
        val sessionId = realtimeSubtitleSessionId
        if (!sessionId.isNullOrBlank()) {
            viewModelScope.launch {
                runCatching { realtimeSubtitleClient.stop(sessionId) }
            }
        }
        super.onCleared()
    }

    companion object {
        private const val TAG = "LivePlayerVM"
    }
}
