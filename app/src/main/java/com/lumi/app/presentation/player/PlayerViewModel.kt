package com.lumi.app.presentation.player

import android.content.Context
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.core.network.ConnectionMode
import com.lumi.app.core.network.ConnectionStrategy
import com.lumi.app.core.storage.UserPreferences
import com.lumi.app.data.remote.dto.*
import com.lumi.app.data.repository.PlaybackRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import com.lumi.app.core.util.isGenericEpisodeTitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.lumi.app.player.VideoCapabilityDetector
import com.lumi.app.player.audio.AudioCapabilityDetector
import com.lumi.app.player.audio.preferredAudioOutputMode

private const val PLAYBACK_METHOD_DIRECT_PLAY = "DirectPlay"
private const val PLAYBACK_METHOD_DIRECT_STREAM = "DirectStream"
private const val PLAYBACK_METHOD_TRANSCODE = "Transcode"

private data class ResolvedPlaybackUrl(
    val method: String,
    val url: String,
) {
    val usesProgressiveSource: Boolean
        get() = method == PLAYBACK_METHOD_DIRECT_PLAY || method == PLAYBACK_METHOD_DIRECT_STREAM
}

data class PlayerState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,

    val mediaItemId: String = "",
    val mediaType: String = "", // "movie" | "episode"
    val title: String = "",
    val subtitle: String? = null, // "S1E3 - Episode Title"
    val mediaFileId: String? = null,

    val playbackMethod: String? = null,
    val progressiveUrl: String? = null,
    val hlsUrl: String? = null,
    val streamToken: String? = null,

    val isPlaying: Boolean = false,
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val bufferedPosition: Long = 0L,
    val playbackSpeed: Float = 1.0f,

    val audioTracks: List<AudioTrackDto> = emptyList(),
    val selectedAudioTrack: Int = 0,

    val subtitleTracks: List<SubtitleTrackDto> = emptyList(),
    val selectedSubtitleTrack: Int = -1,

    val qualityOptions: List<PlaybackQualityOptionDto> = emptyList(),
    val selectedQuality: Int = 0,

    // === DoVi/HDR ===
    val isDolbyVision: Boolean = false,
    val doviPassthrough: Boolean = false,

    val showControls: Boolean = true,
    val showAudioPanel: Boolean = false,
    val showSubtitlePanel: Boolean = false,
    val showSpeedPanel: Boolean = false,
    val showQualityPanel: Boolean = false,
    val showSubtitleSearchPanel: Boolean = false,

    val subtitleSearchResults: List<SubtitleSearchResultDto> = emptyList(),
    val isSearchingSubtitles: Boolean = false,
    val subtitleSearchError: String? = null,
    val downloadingSubtitleIds: Set<String> = emptySet(),
    val downloadedSubtitleIds: Set<String> = emptySet(),

    val nextEpisode: NextEpisodeDto? = null,
    val showUpNext: Boolean = false,
    val upNextCountdown: Int = 0,
    val autoPlayTriggered: Boolean = false,

    val resumePosition: Long = 0L,
    val hasResumed: Boolean = false,

    val audioCapabilities: ClientAudioCapabilitiesDto? = null,
    val audioOutputMode: String = "stereo",
    val videoCapabilities: ClientVideoCapabilitiesDto? = null,
) {
    val progressFraction: Float
        get() = if (duration > 0) (currentPosition.toFloat() / duration) else 0f

    val bufferedFraction: Float
        get() = if (duration > 0) (bufferedPosition.toFloat() / duration) else 0f

    val remainingTime: Long
        get() = (duration - currentPosition).coerceAtLeast(0L)

    val usesProgressiveSource: Boolean
        get() = playbackMethod == PLAYBACK_METHOD_DIRECT_PLAY ||
            playbackMethod == PLAYBACK_METHOD_DIRECT_STREAM

    val usesRemuxSource: Boolean
        get() = playbackMethod == PLAYBACK_METHOD_DIRECT_STREAM
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val playbackRepository: PlaybackRepository,
    private val userPreferences: UserPreferences,
    private val connectionStrategy: ConnectionStrategy,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val mediaType: String = savedStateHandle["type"] ?: ""
    private val mediaItemId: String = savedStateHandle["id"] ?: ""
    private val routeFileId: String? = savedStateHandle["fileId"]
    private val routePositionSeconds: Double? = savedStateHandle.get<String>("position")?.toDoubleOrNull()
    private val routeAudioTrack: Int? = savedStateHandle.get<String>("audioTrack")?.toIntOrNull()
    private val routeSubtitleTrack: Int? = savedStateHandle.get<String>("subtitleTrack")?.toIntOrNull()
    private val routePlaybackSpeed: Float? = savedStateHandle.get<String>("playbackSpeed")
        ?.toFloatOrNull()
        ?.takeIf { it in 0.25f..4.0f }
    private val routeIsExtra: Boolean = savedStateHandle.get<String>("isExtra").isTruthyRouteFlag()
    private val routeNoProgress: Boolean = routeIsExtra || savedStateHandle.get<String>("noProgress").isTruthyRouteFlag()

    private val _state = MutableStateFlow(PlayerState(
        mediaItemId = mediaItemId,
        mediaType = mediaType,
    ))
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var progressSaveJob: Job? = null

    private var upNextShown = false

    private var isSwitchingEpisode = false

    private var cleanupStarted = false

    private companion object {
        private const val TAG = "PlayerViewModel"
        private const val PROGRESS_SAVE_INTERVAL_MS = 30_000L
        private const val UP_NEXT_THRESHOLD = 0.95
        private const val UP_NEXT_MIN_REMAINING_MS = 20_000L
        private const val UP_NEXT_MIN_DURATION_MS = 600_000L
        private const val SUBTITLE_AUTO_ALIGN_ENABLED = true
    }

    init {
        loadStreamData()
    }

    private fun loadStreamData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                Log.d(TAG, "Loading stream data: type=$mediaType, id=$mediaItemId")
                val mediaItem = playbackRepository.getMediaItem(mediaItemId)
                Log.d(TAG, "MediaItem loaded: title=${mediaItem.title}, type=${mediaItem.type}, files=${mediaItem.files?.size ?: 0}")
                val progress = if (routeNoProgress) null else safeCall { playbackRepository.getProgress(mediaItemId) }
                Log.d(TAG, "Progress loaded: fileId=${progress?.fileId}, position=${progress?.position}, duration=${progress?.duration}, completed=${progress?.completed}, audioTrack=${progress?.audioTrack}, subtitleTrack=${progress?.subtitleTrack}, playbackSpeed=${progress?.playbackSpeed}")
                val mainMediaFiles = mediaItem.files.orEmpty().filter { it.isExtra != true }
                val extraMediaFiles = (mediaItem.extras.orEmpty() + mediaItem.files.orEmpty().filter { it.isExtra == true })
                    .distinctBy { it.id }
                val mediaFiles = if (routeIsExtra) {
                    mainMediaFiles + extraMediaFiles
                } else {
                    mainMediaFiles
                }
                val progressFraction = if (progress != null && progress.duration > 0) {
                    progress.position / progress.duration
                } else 0.0
                val canRestoreProgress = !routeNoProgress && progress != null && !progress.completed && progressFraction in 0.05..0.95
                val requestedFileId = routeFileId?.takeIf { requested ->
                    mediaFiles.any { it.id == requested }
                }
                val progressFileId = progress?.fileId?.takeIf { savedFileId ->
                    canRestoreProgress && mediaFiles.any { it.id == savedFileId }
                }
                val fallbackFileId = if (routeIsExtra) {
                    extraMediaFiles.firstOrNull()?.id
                } else {
                    mediaFiles.firstOrNull()?.id
                }
                val fileId = requestedFileId ?: progressFileId ?: fallbackFileId
                    ?: throw IllegalStateException("No media file available for mediaItem ${mediaItem.id} (type=${mediaItem.type}, title=${mediaItem.title})")

                val displayTitle = if (mediaType == "episode") {
                    mediaItem.showTitle ?: if (isGenericEpisodeTitle(mediaItem.title)) {
                        buildString {
                            val s = mediaItem.seasonNumber; val e = mediaItem.episodeNumber
                            if (s != null) append("S${s.toString().padStart(2, '0')}")
                            if (e != null) append("E${e.toString().padStart(2, '0')}")
                        }.ifEmpty { mediaItem.title }
                    } else mediaItem.title
                } else mediaItem.title
                val displaySubtitle = when (mediaType) {
                    "episode" -> buildEpisodeSubtitle(mediaItem)
                    else -> null
                }

                _state.update {
                    it.copy(
                        title = displayTitle,
                        subtitle = displaySubtitle,
                        mediaFileId = fileId,
                    )
                }

                val token = playbackRepository.getStreamToken(fileId)

                val resumePos = routePositionSeconds?.let { (it.coerceAtLeast(0.0) * 1000).toLong() }
                    ?: if (canRestoreProgress) {
                        Log.d(TAG, "Progress fraction: $progressFraction (range 0.05..0.95)")
                        (progress!!.position * 1000).toLong()
                    } else 0L
                Log.d(TAG, "Resume position: ${resumePos}ms")

                val progressForSelection = progress.takeUnless { routeNoProgress }
                val savedAudioTrack = routeAudioTrack ?: progressForSelection?.audioTrack
                val savedSubtitleTrack = routeSubtitleTrack ?: progressForSelection?.subtitleTrack
                val progressPlaybackSpeed = progressForSelection?.playbackSpeed?.toFloat()?.takeIf { it in 0.25f..4.0f }
                val initialPlaybackSpeed: Float = routePlaybackSpeed
                    ?: progressPlaybackSpeed
                    ?: userPreferences.getPlaybackSpeedPreference()
                    ?: 1.0f
                val qualityOptions = safeCall { playbackRepository.getQualityMenuOptions(fileId) } ?: emptyList()
                val initialQualitySelection = resolveInitialQualitySelection(qualityOptions)
                val initialQualityOption = qualityOptionAt(qualityOptions, initialQualitySelection)
                val audioCapabilities = AudioCapabilityDetector(appContext).detect()
                val audioOutputMode = preferredAudioOutputMode(audioCapabilities)
                val videoCapabilities = VideoCapabilityDetector(appContext).detect()
                var decision = playbackRepository.getPlaybackDecision(
                    mediaFileId = fileId,
                    clientType = "android",
                    audioOutputMode = audioOutputMode,
                    clientAudioCapabilities = audioCapabilities,
                    clientVideoCapabilities = videoCapabilities,
                )
                var audioTracks = decision.audioStreams
                var subtitleTracks = decision.subtitleStreams

                var selectedAudioTrack = savedAudioTrack
                    ?: decision.preferredAudioIndex
                    ?: decision.selectedAudioIndex
                    ?: 0
                if (savedAudioTrack == null && decision.preferredAudioIndex == null) {
                    val preferredAudioLanguage = userPreferences.getPreferredAudioLanguage()
                    val preferredAudioTrack = audioTracks.firstOrNull {
                        languageMatchesPreference(it.language, preferredAudioLanguage)
                    }
                    if (preferredAudioTrack != null) {
                        selectedAudioTrack = preferredAudioTrack.index
                    }
                }
                val selectedSubtitleTrack = resolveInitialSubtitleTrack(
                    savedSubtitleTrack = savedSubtitleTrack,
                    metadataLanguage = mediaItem.metadataLanguage,
                    subtitleTracks = subtitleTracks,
                    decision = decision,
                    preferredSubtitleLanguage = userPreferences.getPreferredSubtitleLanguage(),
                )
                val selectedSubtitleForDecision = selectedSubtitleTrack.takeIf { it >= 0 }
                val qualityForDecision = playbackDecisionQualityParameter(initialQualityOption)

                if (qualityForDecision != null ||
                    selectedAudioTrack != (decision.selectedAudioIndex ?: 0) ||
                    selectedSubtitleForDecision != decision.selectedSubtitleIndex
                ) {
                    decision = playbackRepository.getPlaybackDecision(
                        mediaFileId = fileId,
                        clientType = "android",
                        quality = qualityForDecision,
                        audioTrackIndex = selectedAudioTrack,
                        subtitleTrackIndex = selectedSubtitleForDecision,
                        audioOutputMode = audioOutputMode,
                        clientAudioCapabilities = audioCapabilities,
                        clientVideoCapabilities = videoCapabilities,
                    )
                    audioTracks = decision.audioStreams.ifEmpty { audioTracks }
                    subtitleTracks = decision.subtitleStreams.ifEmpty { subtitleTracks }
                }

                val streamInfo = safeCall { playbackRepository.getStreamInfo(fileId) }
                val resolvedPlayback = resolvePlaybackUrl(
                    fileId = fileId,
                    token = token,
                    decision = decision,
                    selectedQualityRequiresTranscode = initialQualityOption?.requiresTranscode == true,
                    selectedQualityOption = initialQualityOption,
                    selectedAudioTrack = selectedAudioTrack,
                    selectedSubtitleTrack = selectedSubtitleTrack,
                    subtitleTracks = subtitleTracks,
                    startPositionMs = resumePos,
                    useHdrPassthrough = false,
                    audioOutputMode = audioOutputMode,
                    clientAudioCapabilities = audioCapabilities,
                    clientVideoCapabilities = videoCapabilities,
                )

                Log.d(TAG, "Playback decision: method=${decision.method}, url=${resolvedPlayback.url}")

                _state.update {
                    it.copy(
                        isLoading = false,
                        playbackMethod = resolvedPlayback.method,
                        progressiveUrl = resolvedPlayback.url.takeIf { resolvedPlayback.usesProgressiveSource },
                        hlsUrl = resolvedPlayback.url.takeUnless { resolvedPlayback.usesProgressiveSource },
                        streamToken = token,
                        audioTracks = audioTracks,
                        subtitleTracks = subtitleTracks,
                        qualityOptions = qualityOptions,
                        selectedQuality = initialQualitySelection,
                        selectedAudioTrack = selectedAudioTrack,
                        selectedSubtitleTrack = selectedSubtitleTrack,
                        resumePosition = resumePos,
                        playbackSpeed = initialPlaybackSpeed,
                        isDolbyVision = streamInfo?.isDolbyVision == true,
                        audioCapabilities = audioCapabilities,
                        audioOutputMode = audioOutputMode,
                        videoCapabilities = videoCapabilities,
                    )
                }

                if (selectedSubtitleTrack >= 0) {
                    triggerSubtitleAutoAlignment(selectedSubtitleTrack)
                }

                if (mediaType == "episode") {
                    loadNextEpisode()
                }

                if (!routeNoProgress) {
                    startProgressSaveTimer()
                }

            } catch (e: Exception) {
                Log.e(TAG, "Failed to load stream data", e)
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to load playback data",
                    )
                }
            }
        }
    }

    private fun resolveInitialSubtitleTrack(
        savedSubtitleTrack: Int?,
        metadataLanguage: String?,
        subtitleTracks: List<SubtitleTrackDto>,
        decision: PlaybackDecisionDto,
        preferredSubtitleLanguage: String?,
    ): Int {
        if (savedSubtitleTrack != null) return savedSubtitleTrack
        if (subtitleTracks.isEmpty()) return decision.selectedSubtitleIndex ?: -1
        decision.preferredSubtitleIndex?.let { return it }

        subtitleTracks.firstOrNull {
            languageMatchesPreference(it.language, preferredSubtitleLanguage)
        }?.let { return it.index }

        if (metadataLanguage != null) {
            val primaryLang = metadataLanguage.split("-").first().lowercase()
            val metaLang = metadataLanguage.lowercase()
            val matched = subtitleTracks.firstOrNull { track ->
                val lang = track.language?.lowercase() ?: ""
                lang == primaryLang || lang.startsWith("$primaryLang-") || lang == metaLang
            }
            if (matched != null) return matched.index
        }

        return decision.selectedSubtitleIndex ?: -1
    }

    private fun languageMatchesPreference(trackLanguage: String?, preferredLanguage: String?): Boolean {
        if (trackLanguage.isNullOrBlank() || preferredLanguage.isNullOrBlank()) return false
        return trackLanguage.trim().equals(preferredLanguage.trim(), ignoreCase = true)
    }

    private fun resolvePlaybackUrl(
        fileId: String,
        token: String,
        decision: PlaybackDecisionDto,
        selectedQualityRequiresTranscode: Boolean,
        selectedQualityOption: PlaybackQualityOptionDto?,
        selectedAudioTrack: Int,
        selectedSubtitleTrack: Int,
        subtitleTracks: List<SubtitleTrackDto>,
        startPositionMs: Long,
        useHdrPassthrough: Boolean,
        audioOutputMode: String? = null,
        clientAudioCapabilities: ClientAudioCapabilitiesDto? = null,
        clientVideoCapabilities: ClientVideoCapabilitiesDto? = null,
        cacheBuster: String? = null,
        forceHls: Boolean = false,
    ): ResolvedPlaybackUrl {
        val shouldUseHls = forceHls || requiresHlsForSelectedOptions(
            decisionMethod = decision.method,
            selectedQualityRequiresTranscode = selectedQualityRequiresTranscode,
            selectedSubtitleTrack = selectedSubtitleTrack,
            subtitleTracks = subtitleTracks,
        )
        val method = if (shouldUseHls) PLAYBACK_METHOD_TRANSCODE else decision.method
        val relativePath = if (shouldUseHls) {
            "/stream/$fileId/hls/master.m3u8"
        } else {
            decision.streamUrl
        }
        val url = playbackRepository.buildStreamUrl(
            relativePath = relativePath,
            token = token,
            quality = if (shouldUseHls) hlsQualityQueryValue(selectedQualityOption) else null,
            audioTrack = selectedAudioTrack,
            subtitleTrack = selectedSubtitleTrack.takeIf { it >= 0 },
            startPosition = if (method == PLAYBACK_METHOD_TRANSCODE && startPositionMs > 0) startPositionMs / 1000 else null,
            prewarmPosition = if (shouldUseHls && startPositionMs > 0) startPositionMs / 1000 else null,
            hdrMode = if (useHdrPassthrough) "passthrough" else null,
            audioOutputMode = audioOutputMode,
            clientAudioCapabilities = clientAudioCapabilities,
            clientVideoCapabilities = clientVideoCapabilities,
            cacheBuster = cacheBuster,
        )
        return ResolvedPlaybackUrl(method = method, url = url)
    }

    private fun requiresHlsForSelectedOptions(
        decisionMethod: String?,
        selectedQualityRequiresTranscode: Boolean,
        selectedSubtitleTrack: Int,
        subtitleTracks: List<SubtitleTrackDto>,
    ): Boolean {
        if (selectedQualityRequiresTranscode) return true
        val track = findSubtitleTrack(subtitleTracks, selectedSubtitleTrack) ?: return false
        return subtitleTrackRequiresHls(track, decisionMethod)
    }

    private fun subtitleTrackRequiresHls(track: SubtitleTrackDto, decisionMethod: String?): Boolean {
        return track.requiresBurning == true ||
            track.isTextBased == false ||
            track.isExternal ||
            decisionMethod == PLAYBACK_METHOD_DIRECT_STREAM
    }

    private fun findSubtitleTrack(tracks: List<SubtitleTrackDto>, index: Int): SubtitleTrackDto? {
        if (index < 0) return null
        return tracks.firstOrNull { it.index == index } ?: tracks.getOrNull(index)
    }

    private fun loadNextEpisode() {
        viewModelScope.launch {
            val nextEp = safeCall { playbackRepository.getNextEpisodeInShow(mediaItemId) }
            _state.update { it.copy(nextEpisode = nextEp) }
        }
    }

    private fun buildEpisodeSubtitle(item: MediaItemDto): String? {
        val season = item.seasonNumber ?: return null
        val episode = item.episodeNumber
        val label = buildString {
            append("S$season")
            if (episode != null) append("E$episode")
        }
        val episodeTitle = if (item.showTitle != null && !isGenericEpisodeTitle(item.title)) item.title else null
        return if (episodeTitle != null) "$label · $episodeTitle" else label
    }

    // ========================
    // ========================

    fun onPlayingChanged(isPlaying: Boolean) {
        _state.update { it.copy(isPlaying = isPlaying) }
    }

    fun onPositionChanged(positionMs: Long, durationMs: Long, bufferedMs: Long) {
        _state.update {
            it.copy(
                currentPosition = positionMs,
                duration = durationMs,
                bufferedPosition = bufferedMs,
            )
        }
        checkUpNext(positionMs, durationMs)
    }

    fun onResumed() {
        _state.update { it.copy(hasResumed = true) }
    }

    // ========================
    // ========================

    fun togglePlayPause() {
        _state.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun seekBy(offsetMs: Long) {
        val current = _state.value.currentPosition
        val duration = _state.value.duration
        val newPos = (current + offsetMs).coerceIn(0L, duration)
        _state.update { it.copy(currentPosition = newPos) }
    }

    fun seekTo(positionMs: Long) {
        val duration = _state.value.duration
        val newPos = positionMs.coerceIn(0L, duration)
        _state.update { it.copy(currentPosition = newPos) }
    }

    fun setPlaybackSpeed(speed: Float) {
        _state.update { it.copy(playbackSpeed = speed, showSpeedPanel = false) }
        viewModelScope.launch {
            userPreferences.savePlaybackSpeedPreference(speed)
        }
        saveProgress()
    }

    fun selectAudioTrack(index: Int) {
        val previousState = _state.value
        if (index == previousState.selectedAudioTrack) return
        _state.update { it.copy(selectedAudioTrack = index, showAudioPanel = false) }
        previousState.audioTracks.firstOrNull { it.index == index }?.language?.let { language ->
            viewModelScope.launch {
                userPreferences.savePreferredAudioLanguage(language)
            }
        }

        if (_state.value.playbackMethod != PLAYBACK_METHOD_DIRECT_PLAY) {
            reloadStreamForPlaybackOptions()
        }
        saveProgress()
    }

    fun selectSubtitleTrack(index: Int) {
        val previousState = _state.value
        val previousTrack = findSubtitleTrack(previousState.subtitleTracks, previousState.selectedSubtitleTrack)
        val previousRequiresHls = previousTrack?.let {
            subtitleTrackRequiresHls(it, previousState.playbackMethod)
        } == true

        val track = findSubtitleTrack(previousState.subtitleTracks, index)
        val currentRequiresHls = track?.let {
            subtitleTrackRequiresHls(it, previousState.playbackMethod)
        } == true

        _state.update { it.copy(selectedSubtitleTrack = index, showSubtitlePanel = false) }
        track?.language?.let { language ->
            viewModelScope.launch {
                userPreferences.savePreferredSubtitleLanguage(language)
            }
        }

        if (previousState.playbackMethod != PLAYBACK_METHOD_DIRECT_PLAY || previousRequiresHls || currentRequiresHls) {
            reloadStreamForPlaybackOptions()
        }

        if (index >= 0) {
            triggerSubtitleAutoAlignment(index)
        }
        saveProgress()
    }

    private fun triggerSubtitleAutoAlignment(subtitleIndex: Int) {
        if (!SUBTITLE_AUTO_ALIGN_ENABLED) return

        val s = _state.value
        val mediaFileId = s.mediaFileId ?: return
        val track = findSubtitleTrack(s.subtitleTracks, subtitleIndex) ?: return
        if (!track.isExternal || track.isTextBased == false || track.requiresBurning == true) return

        viewModelScope.launch {
            try {
                val quick = playbackRepository.quickAlignSubtitle(mediaFileId, subtitleIndex)
                if (quick.needsAlignment) {
                    playbackRepository.preciseAlignSubtitle(mediaFileId, subtitleIndex)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Subtitle auto-alignment failed for index=$subtitleIndex", e)
            }
        }
    }

    fun onProgressivePlaybackError(errorMessage: String?) {
        if (!_state.value.usesProgressiveSource) return
        Log.w(TAG, "Progressive playback failed, falling back to HLS: $errorMessage")
        reloadStreamForPlaybackOptions(forceHls = true)
    }

    private fun reloadStreamForPlaybackOptions(forceHls: Boolean = false) {
        val s = _state.value
        val fileId = s.mediaFileId ?: return
        val token = s.streamToken ?: return
        val startPositionMs = if (s.currentPosition > 0) s.currentPosition else s.resumePosition

        viewModelScope.launch {
            try {
                val selectedQualityOption = qualityOptionAt(s.qualityOptions, s.selectedQuality)
                val audioCapabilities = s.audioCapabilities ?: AudioCapabilityDetector(appContext).detect()
                val audioOutputMode = preferredAudioOutputMode(audioCapabilities)
                val videoCapabilities = s.videoCapabilities ?: VideoCapabilityDetector(appContext).detect()
                val decision = playbackRepository.getPlaybackDecision(
                    mediaFileId = fileId,
                    clientType = "android",
                    quality = playbackDecisionQualityParameter(selectedQualityOption),
                    audioTrackIndex = s.selectedAudioTrack,
                    subtitleTrackIndex = s.selectedSubtitleTrack.takeIf { it >= 0 },
                    audioOutputMode = audioOutputMode,
                    clientAudioCapabilities = audioCapabilities,
                    clientVideoCapabilities = videoCapabilities,
                )
                val audioTracks = decision.audioStreams.ifEmpty { s.audioTracks }
                val subtitleTracks = decision.subtitleStreams.ifEmpty { s.subtitleTracks }
                val resolvedPlayback = resolvePlaybackUrl(
                    fileId = fileId,
                    token = token,
                    decision = decision,
                    selectedQualityRequiresTranscode = selectedQualityOption?.requiresTranscode == true,
                    selectedQualityOption = selectedQualityOption,
                    selectedAudioTrack = s.selectedAudioTrack,
                    selectedSubtitleTrack = s.selectedSubtitleTrack,
                    subtitleTracks = subtitleTracks,
                    startPositionMs = startPositionMs,
                    useHdrPassthrough = s.doviPassthrough,
                    audioOutputMode = audioOutputMode,
                    clientAudioCapabilities = audioCapabilities,
                    clientVideoCapabilities = videoCapabilities,
                    cacheBuster = System.currentTimeMillis().toString(),
                    forceHls = forceHls,
                )

                _state.update {
                    it.copy(
                        playbackMethod = resolvedPlayback.method,
                        progressiveUrl = resolvedPlayback.url.takeIf { resolvedPlayback.usesProgressiveSource },
                        hlsUrl = resolvedPlayback.url.takeUnless { resolvedPlayback.usesProgressiveSource },
                        audioTracks = audioTracks,
                        subtitleTracks = subtitleTracks,
                        hasResumed = false,
                        resumePosition = startPositionMs,
                        audioCapabilities = audioCapabilities,
                        audioOutputMode = audioOutputMode,
                        videoCapabilities = videoCapabilities,
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to reload stream for playback options", e)
                _state.update {
                    it.copy(errorMessage = e.message ?: "Failed to switch playback options")
                }
            }
        }
    }

    private fun rebuildCurrentStream() {
        reloadStreamForPlaybackOptions()
    }

    fun toggleDoviPassthrough() {
        _state.update { it.copy(doviPassthrough = !it.doviPassthrough) }
        rebuildCurrentStream()
    }

    // ========================
    // ========================

    fun toggleControls() {
        _state.update { it.copy(showControls = !it.showControls) }
    }

    fun showControls() {
        _state.update { it.copy(showControls = true) }
    }

    fun hideControls() {
        _state.update {
            it.copy(
                showControls = false,
                showAudioPanel = false,
                showSubtitlePanel = false,
                showSpeedPanel = false,
                showQualityPanel = false,
                showSubtitleSearchPanel = false,
            )
        }
    }

    fun toggleAudioPanel() {
        _state.update {
            it.copy(
                showAudioPanel = !it.showAudioPanel,
                showSubtitlePanel = false,
                showSpeedPanel = false,
                showQualityPanel = false,
            )
        }
    }

    fun toggleSubtitlePanel() {
        _state.update {
            it.copy(
                showSubtitlePanel = !it.showSubtitlePanel,
                showAudioPanel = false,
                showSpeedPanel = false,
                showQualityPanel = false,
            )
        }
    }

    fun toggleSpeedPanel() {
        _state.update {
            it.copy(
                showSpeedPanel = !it.showSpeedPanel,
                showAudioPanel = false,
                showSubtitlePanel = false,
                showQualityPanel = false,
            )
        }
    }

    fun toggleQualityPanel() {
        _state.update {
            it.copy(
                showQualityPanel = !it.showQualityPanel,
                showAudioPanel = false,
                showSubtitlePanel = false,
                showSpeedPanel = false,
            )
        }
    }

    fun selectQuality(index: Int) {
        val selectedQualityOption = qualityOptionAt(_state.value.qualityOptions, index)
        val selectedQualityName = selectedQualityOption?.value ?: "auto"

        _state.update {
            it.copy(
                selectedQuality = index.coerceIn(0, (_state.value.qualityOptions.size - 1).coerceAtLeast(0)),
                showQualityPanel = false,
            )
        }

        reloadStreamForPlaybackOptions()

        viewModelScope.launch {
            userPreferences.savePlaybackQualityPreference(selectedQualityName)
        }
    }

    /**
     * Initial quality selection:
     * 1. Use the explicit user preference when present.
     * 2. Prefer original quality on a reachable direct server.
     * 3. Fall back to the server auto option.
     */
    private suspend fun resolveInitialQualitySelection(options: List<PlaybackQualityOptionDto>): Int {
        if (options.isEmpty()) return 0

        val hasExplicitPreference = userPreferences.hasExplicitPlaybackQualityPreference()
        if (hasExplicitPreference) {
            val preferredQuality = userPreferences.getPlaybackQualityPreference() ?: return autoQualityIndex(options)
            val preferredIndex = options.indexOfFirst { it.value.equals(preferredQuality, ignoreCase = true) }
            return if (preferredIndex >= 0) preferredIndex else autoQualityIndex(options)
        }

        val isDirect = connectionStrategy.currentMode.value is ConnectionMode.Direct
        if (isDirect) {
            val originalIndex = options.indexOfFirst { it.isOriginal }
            if (originalIndex >= 0) return originalIndex
        }

        return autoQualityIndex(options)
    }

    private fun autoQualityIndex(options: List<PlaybackQualityOptionDto>): Int {
        return options.indexOfFirst { it.isAuto }.takeIf { it >= 0 } ?: 0
    }

    private fun qualityOptionAt(options: List<PlaybackQualityOptionDto>, index: Int): PlaybackQualityOptionDto? {
        return options.getOrNull(index)
    }

    private fun playbackDecisionQualityParameter(option: PlaybackQualityOptionDto?): String? {
        return if (option?.requiresTranscode == true) option.value else null
    }

    private fun hlsQualityQueryValue(option: PlaybackQualityOptionDto?): String? {
        return option?.takeUnless { it.isAuto }?.value
    }

    fun getQualityMaxBitrate(): Int {
        val options = _state.value.qualityOptions
        val index = _state.value.selectedQuality
        return options.getOrNull(index)?.maxBitrate ?: Int.MAX_VALUE
    }

    fun openSubtitleSearchPanel() {
        _state.update {
            it.copy(
                showSubtitlePanel = false,
                showSubtitleSearchPanel = true,
                showAudioPanel = false,
                showSpeedPanel = false,
                showQualityPanel = false,
            )
        }
        searchSubtitles()
    }

    fun closeSubtitleSearchPanel() {
        _state.update {
            it.copy(
                showSubtitleSearchPanel = false,
                subtitleSearchResults = emptyList(),
                subtitleSearchError = null,
            )
        }
    }

    fun searchSubtitles(languages: List<String> = listOf("zh-cn", "en")) {
        val s = _state.value
        viewModelScope.launch {
            _state.update { it.copy(isSearchingSubtitles = true, subtitleSearchError = null, subtitleSearchResults = emptyList()) }
            try {
                val results = playbackRepository.searchSubtitles(
                    mediaItemId = s.mediaItemId,
                    languages = languages,
                    fileId = s.mediaFileId,
                ).filter { it.provider != "whisper_llm" }
                _state.update { it.copy(isSearchingSubtitles = false, subtitleSearchResults = results) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to search subtitles", e)
                _state.update { it.copy(isSearchingSubtitles = false, subtitleSearchError = e.message ?: "Failed to search subtitles") }
            }
        }
    }

    fun downloadSubtitle(subtitle: SubtitleSearchResultDto) {
        val fileId = _state.value.mediaFileId ?: return
        if (_state.value.downloadingSubtitleIds.contains(subtitle.id)) return

        viewModelScope.launch {
            _state.update { it.copy(downloadingSubtitleIds = it.downloadingSubtitleIds + subtitle.id) }
            try {
                val result = playbackRepository.downloadSubtitle(subtitle, fileId)
                if (result.success) {
                    _state.update {
                        it.copy(
                            downloadingSubtitleIds = it.downloadingSubtitleIds - subtitle.id,
                            downloadedSubtitleIds = it.downloadedSubtitleIds + subtitle.id,
                        )
                    }
                    refreshSubtitleTracks()
                } else {
                    _state.update { it.copy(downloadingSubtitleIds = it.downloadingSubtitleIds - subtitle.id) }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to download subtitle", e)
                _state.update { it.copy(downloadingSubtitleIds = it.downloadingSubtitleIds - subtitle.id) }
            }
        }
    }

    private fun refreshSubtitleTracks() {
        val fileId = _state.value.mediaFileId ?: return
        viewModelScope.launch {
            try {
                val tracks = playbackRepository.getSubtitleTracks(fileId)
                _state.update { it.copy(subtitleTracks = tracks) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to refresh subtitle tracks", e)
            }
        }
    }

    // ========================
    // ========================

    private fun startProgressSaveTimer() {
        progressSaveJob?.cancel()
        progressSaveJob = viewModelScope.launch {
            while (true) {
                delay(PROGRESS_SAVE_INTERVAL_MS)
                saveProgress()
            }
        }
    }

    fun saveProgress() {
        val s = _state.value
        if (routeNoProgress) return
        if (s.duration <= 0 || s.mediaFileId == null) return

        val subtitleToReport: Int? = if (s.selectedSubtitleTrack >= 0) s.selectedSubtitleTrack else null

        viewModelScope.launch {
            try {
                playbackRepository.updateProgress(
                    mediaItemId = s.mediaItemId,
                    fileId = s.mediaFileId,
                    position = s.currentPosition / 1000.0,
                    duration = s.duration / 1000.0,
                    completed = s.progressFraction >= 0.90,
                    audioTrack = s.selectedAudioTrack,
                    subtitleTrack = subtitleToReport,
                    playbackSpeed = s.playbackSpeed.toDouble(),
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save progress", e)
            }
        }
    }

    // ========================
    // === Up Next ===
    // ========================

    private fun checkUpNext(positionMs: Long, durationMs: Long) {
        if (routeNoProgress) return
        if (isSwitchingEpisode) return
        if (mediaType != "episode") return
        if (_state.value.nextEpisode == null) return
        if (durationMs < UP_NEXT_MIN_DURATION_MS) return

        val remainingMs = durationMs - positionMs
        val remainingSec = (remainingMs / 1000).toInt().coerceAtLeast(0)
        val progressFraction = positionMs.toDouble() / durationMs

        if (progressFraction >= UP_NEXT_THRESHOLD && remainingMs >= UP_NEXT_MIN_REMAINING_MS) {
            if (!upNextShown) {
                upNextShown = true
                _state.update { it.copy(showUpNext = true, upNextCountdown = remainingSec) }
            } else if (_state.value.showUpNext) {
                _state.update { it.copy(upNextCountdown = remainingSec) }
            }
        }

        if (upNextShown && _state.value.showUpNext && remainingSec <= 0) {
            _state.update { it.copy(upNextCountdown = 0, autoPlayTriggered = true) }
        }
    }

    fun playNextEpisode(): NextEpisodeDto? {
        isSwitchingEpisode = true
        val next = _state.value.nextEpisode ?: return null

        val s = _state.value
        if (!routeNoProgress && s.mediaFileId != null && s.duration > 0) {
            viewModelScope.launch {
                try {
                    playbackRepository.updateProgress(
                        mediaItemId = s.mediaItemId,
                        fileId = s.mediaFileId,
                        position = s.duration / 1000.0,
                        duration = s.duration / 1000.0,
                        completed = true,
                        audioTrack = s.selectedAudioTrack,
                        subtitleTrack = if (s.selectedSubtitleTrack >= 0) s.selectedSubtitleTrack else null,
                        playbackSpeed = s.playbackSpeed.toDouble(),
                    )
                } catch (_: Exception) {}
            }
        }

        dismissUpNext()
        return next
    }

    fun dismissUpNext() {
        _state.update { it.copy(showUpNext = false, autoPlayTriggered = false) }
    }

    fun onPlaybackEnded() {
        if (routeNoProgress) return
        saveProgress()
        if (mediaType == "episode" && _state.value.nextEpisode != null && !isSwitchingEpisode) {
            _state.update { it.copy(autoPlayTriggered = true) }
        }
    }

    // ========================
    // ========================

    fun cleanup() {
        if (isSwitchingEpisode) return
        saveProgress()

        val fileId = _state.value.mediaFileId
        if (fileId != null) {
            if (cleanupStarted) return
            cleanupStarted = true

            // viewModelScope may already be cancelling during navigation teardown.
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    playbackRepository.endStreamSession(fileId)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to end stream session", e)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        progressSaveJob?.cancel()
    }

    private suspend fun <T> safeCall(block: suspend () -> T): T? {
        return try {
            block()
        } catch (e: Exception) {
            Log.w(TAG, "safeCall failed: ${e.message}")
            null
        }
    }

    private fun String?.isTruthyRouteFlag(): Boolean {
        return this == "1" || equals("true", ignoreCase = true)
    }
}
