package com.lumi.app.presentation.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.KeyEvent
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.material3.Text
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.lumi.app.R
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    onNavigateBack: () -> Unit,
    onPlayNextEpisode: (String, String) -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation != Configuration.ORIENTATION_LANDSCAPE

    var isLandscapeForced by rememberSaveable { mutableStateOf(false) }
    var isControlsLocked by rememberSaveable { mutableStateOf(false) }
    var showUnlockButton by remember { mutableStateOf(false) }
    var unlockButtonNonce by remember { mutableIntStateOf(0) }

    fun showUnlockButtonTemporarily() {
        showUnlockButton = true
        unlockButtonNonce++
    }

    fun lockControls() {
        isControlsLocked = true
        showUnlockButtonTemporarily()
    }

    fun unlockControls() {
        isControlsLocked = false
        showUnlockButton = false
    }

    fun toggleForceLandscape() {
        val next = !isLandscapeForced
        isLandscapeForced = next
        activity?.requestedOrientation = if (next) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun exitPlayer() {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        isLandscapeForced = false
        viewModel.cleanup()
        onNavigateBack()
    }

    val trackSelector = remember { DefaultTrackSelector(context) }
    val exoPlayer = remember {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    /* handleAudioFocus= */ true,
                )
            }
    }

    var currentMediaUrl by remember { mutableStateOf<String?>(null) }

    var tracksRevision by remember { mutableIntStateOf(0) }

    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var backDownConsumedByPanel by remember { mutableStateOf(false) }
    var backDownConsumedByLock by remember { mutableStateOf(false) }

    var lastRenderedFrameTime by remember { mutableLongStateOf(0L) }
    var videoSizeKnown by remember { mutableStateOf(false) }

    var progressivePrepareTime by remember { mutableLongStateOf(0L) }
    var progressiveReady by remember { mutableStateOf(false) }

    LaunchedEffect(exoPlayer) {
        while (true) {
            delay(500)
            if (exoPlayer.playbackState == Player.STATE_READY || exoPlayer.playbackState == Player.STATE_BUFFERING) {
                viewModel.onPositionChanged(
                    positionMs = exoPlayer.currentPosition,
                    durationMs = exoPlayer.duration.coerceAtLeast(0L),
                    bufferedMs = exoPlayer.bufferedPosition,
                )
            }
        }
    }

    LaunchedEffect(exoPlayer, videoSizeKnown, state.usesProgressiveSource) {
        if (!videoSizeKnown || !state.usesProgressiveSource) return@LaunchedEffect
        while (true) {
            delay(5000)
            val now = System.currentTimeMillis()
            val timeSinceLastFrame = now - lastRenderedFrameTime
            val isPlaying = exoPlayer.isPlaying && exoPlayer.playbackState == Player.STATE_READY
            if (isPlaying && timeSinceLastFrame > 5000) {
                android.util.Log.w("PlayerScreen", "Black screen detected: no frame for ${timeSinceLastFrame}ms, attempting recovery seek")
                exoPlayer.seekTo(exoPlayer.currentPosition)
                lastRenderedFrameTime = now
            }
        }
    }

    LaunchedEffect(progressivePrepareTime, state.usesProgressiveSource) {
        if (!state.usesProgressiveSource || progressivePrepareTime == 0L) return@LaunchedEffect
        delay(15_000)
        if (!progressiveReady && state.usesProgressiveSource) {
            android.util.Log.w("PlayerScreen", "Progressive buffering timeout (15s), falling back to HLS")
            viewModel.onProgressivePlaybackError("Buffering timeout - progressive stream too slow, switching to HLS")
        }
    }

    LaunchedEffect(lastInteractionTime) {
        if (isControlsLocked) return@LaunchedEffect
        delay(5000)
        val anyPanelOpen = state.showAudioPanel || state.showSubtitlePanel ||
                state.showSpeedPanel || state.showQualityPanel || state.showSubtitleSearchPanel
        if (!anyPanelOpen && System.currentTimeMillis() - lastInteractionTime >= 5000) {
            controlsVisible = false
            viewModel.hideControls()
        }
    }

    LaunchedEffect(isControlsLocked, unlockButtonNonce) {
        if (!isControlsLocked || !showUnlockButton) return@LaunchedEffect
        delay(3000)
        if (isControlsLocked) {
            showUnlockButton = false
        }
    }

    LaunchedEffect(isControlsLocked) {
        if (isControlsLocked) {
            controlsVisible = false
            viewModel.hideControls()
        } else {
            controlsVisible = true
            viewModel.showControls()
            lastInteractionTime = System.currentTimeMillis()
        }
    }

    DisposableEffect(activity) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(state.progressiveUrl, state.hlsUrl, state.playbackMethod) {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)

        if (state.usesProgressiveSource) {
            val progressiveUrl = state.progressiveUrl ?: return@LaunchedEffect
            if (progressiveUrl == currentMediaUrl) return@LaunchedEffect
            currentMediaUrl = progressiveUrl

            android.util.Log.d("PlayerScreen", "Loading Progressive URL: $progressiveUrl (${state.playbackMethod})")

            val mediaSource = DefaultMediaSourceFactory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(progressiveUrl))

            exoPlayer.setMediaSource(mediaSource)

            if (!state.hasResumed && state.resumePosition > 0) {
                android.util.Log.d("PlayerScreen", "Progressive: seeking to resume position ${state.resumePosition}ms before prepare()")
                exoPlayer.seekTo(state.resumePosition)
                viewModel.onResumed()
            } else {
                android.util.Log.d("PlayerScreen", "Progressive: no resume (hasResumed=${state.hasResumed}, resumePosition=${state.resumePosition})")
            }

            progressivePrepareTime = System.currentTimeMillis()
            progressiveReady = false
            exoPlayer.prepare()
        } else {
            val hlsUrl = state.hlsUrl ?: return@LaunchedEffect
            if (hlsUrl == currentMediaUrl) return@LaunchedEffect
            currentMediaUrl = hlsUrl

            android.util.Log.d("PlayerScreen", "Loading HLS URL: $hlsUrl")

            exoPlayer.stop()

            val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(MediaItem.fromUri(hlsUrl))

            exoPlayer.setMediaSource(hlsSource)

            if (!state.hasResumed && state.resumePosition > 0) {
                android.util.Log.d("PlayerScreen", "HLS: seeking to resume position ${state.resumePosition}ms before prepare()")
                exoPlayer.seekTo(state.resumePosition)
                viewModel.onResumed()
            } else {
                android.util.Log.d("PlayerScreen", "HLS: no resume (hasResumed=${state.hasResumed}, resumePosition=${state.resumePosition})")
            }

            exoPlayer.prepare()
        }
    }

    LaunchedEffect(state.playbackSpeed) {
        exoPlayer.setPlaybackSpeed(state.playbackSpeed)
    }

    LaunchedEffect(state.isPlaying) {
        if (exoPlayer.playbackState == Player.STATE_READY) {
            exoPlayer.playWhenReady = state.isPlaying
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                viewModel.onPlayingChanged(isPlaying)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val stateName = when (playbackState) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> "UNKNOWN($playbackState)"
                }
                android.util.Log.d("PlayerScreen", "Playback state: $stateName (method=${state.playbackMethod})")

                if (playbackState == Player.STATE_READY) {
                    progressiveReady = true
                }
                if (playbackState == Player.STATE_ENDED) {
                    viewModel.onPlaybackEnded()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                android.util.Log.e("PlayerScreen", "ExoPlayer error: ${error.message}", error)
                viewModel.onProgressivePlaybackError(error.message)
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (tracks.groups.isNotEmpty()) {
                    tracksRevision++
                    android.util.Log.d("PlayerScreen", "Tracks changed: ${tracks.groups.size} groups, revision=$tracksRevision")
                }
            }

            override fun onRenderedFirstFrame() {
                lastRenderedFrameTime = System.currentTimeMillis()
                videoSizeKnown = true
                android.util.Log.d("PlayerScreen", "Rendered first frame")
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    lastRenderedFrameTime = System.currentTimeMillis()
                    videoSizeKnown = true
                }
                android.util.Log.d("PlayerScreen", "Video size changed: ${videoSize.width}x${videoSize.height}")
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            viewModel.cleanup()
            exoPlayer.release()
        }
    }

    var lastSeekPosition by remember { mutableLongStateOf(-1L) }
    fun performSeek(offsetMs: Long) {
        val newPos = (exoPlayer.currentPosition + offsetMs).coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
        exoPlayer.seekTo(newPos)
        viewModel.onPositionChanged(newPos, exoPlayer.duration.coerceAtLeast(0L), exoPlayer.bufferedPosition)
    }

    LaunchedEffect(state.selectedAudioTrack, state.playbackMethod, tracksRevision) {
        if (state.playbackMethod != "DirectPlay") return@LaunchedEffect
        val audioGroups = exoPlayer.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        if (audioGroups.isEmpty()) return@LaunchedEffect
        val idx = state.selectedAudioTrack
        if (idx in audioGroups.indices) {
            trackSelector.setParameters(
                trackSelector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .addOverride(TrackSelectionOverride(audioGroups[idx].mediaTrackGroup, listOf(0)))
            )
            android.util.Log.d("PlayerScreen", "DirectPlay: selected audio track $idx/${audioGroups.size}")
        }
    }

    LaunchedEffect(state.selectedSubtitleTrack, state.playbackMethod, tracksRevision) {
        if (state.subtitleTracks.isEmpty()) return@LaunchedEffect
        val idx = state.selectedSubtitleTrack
        val track = if (idx >= 0) state.subtitleTracks.getOrNull(idx) else null

        if (track == null || idx < 0) {
            trackSelector.setParameters(
                trackSelector.buildUponParameters()
                    .setRendererDisabled(C.TRACK_TYPE_TEXT, true)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            )
            android.util.Log.d("PlayerScreen", "Subtitles disabled (idx=$idx)")
        } else if (track.isTextBased != false && track.requiresBurning != true) {
            if (state.playbackMethod == "DirectPlay") {
                val textGroups = exoPlayer.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }

                textGroups.forEachIndexed { i, group ->
                    val fmt = group.mediaTrackGroup.getFormat(0)
                    android.util.Log.d("PlayerScreen", "ExoPlayer textGroup[$i]: lang=${fmt.language}, label=${fmt.label}, codec=${fmt.sampleMimeType}, id=${fmt.id}")
                }
                android.util.Log.d("PlayerScreen", "Selecting subtitle: idx=$idx, track.lang=${track.language}, track.codec=${track.codec}, textGroups.size=${textGroups.size}")

                if (idx < textGroups.size) {
                    trackSelector.setParameters(
                        trackSelector.buildUponParameters()
                            .setRendererDisabled(C.TRACK_TYPE_TEXT, false)
                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                            .addOverride(TrackSelectionOverride(textGroups[idx].mediaTrackGroup, listOf(0)))
                    )
                    android.util.Log.d("PlayerScreen", "DirectPlay: selected subtitle track $idx/${textGroups.size}")
                } else if (textGroups.isNotEmpty()) {
                    val matched = textGroups.indexOfFirst { group ->
                        val fmt = group.mediaTrackGroup.getFormat(0)
                        fmt.language != null && fmt.language == track.language
                    }
                    if (matched >= 0) {
                        trackSelector.setParameters(
                            trackSelector.buildUponParameters()
                                .setRendererDisabled(C.TRACK_TYPE_TEXT, false)
                                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                .addOverride(TrackSelectionOverride(textGroups[matched].mediaTrackGroup, listOf(0)))
                        )
                        android.util.Log.d("PlayerScreen", "DirectPlay: fallback matched subtitle by lang '${track.language}' at group $matched")
                    } else {
                        android.util.Log.w("PlayerScreen", "Subtitle idx=$idx out of range (${textGroups.size} groups), no language match for '${track.language}'")
                    }
                } else {
                    android.util.Log.w("PlayerScreen", "No text track groups available, subtitle selection skipped")
                }
            } else {
                trackSelector.setParameters(
                    trackSelector.buildUponParameters()
                        .setRendererDisabled(C.TRACK_TYPE_TEXT, false)
                        .setPreferredTextLanguage(track.language ?: "und")
                )
            }
        }
    }

    LaunchedEffect(state.selectedQuality) {
        val maxBitrate = viewModel.getQualityMaxBitrate()
        trackSelector.setParameters(
            trackSelector.buildUponParameters()
                .setMaxVideoBitrate(maxBitrate)
        )
    }

    // === UI ===
    when {
        state.isLoading -> LoadingScreen()
        state.errorMessage != null -> ErrorScreen(
            message = state.errorMessage!!,
            onRetry = {  },
        )
        else -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .onPreviewKeyEvent { keyEvent ->
                        val isKeyDown = keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                        val isBackKey = keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK ||
                                keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ESCAPE
                        val anyPanelOpen = state.showAudioPanel || state.showSubtitlePanel ||
                                state.showSpeedPanel || state.showQualityPanel || state.showSubtitleSearchPanel

                        if (isControlsLocked) {
                            if (isBackKey) {
                                if (isKeyDown) {
                                    backDownConsumedByLock = true
                                    showUnlockButtonTemporarily()
                                    return@onPreviewKeyEvent true
                                }
                                if (!isKeyDown && backDownConsumedByLock) {
                                    backDownConsumedByLock = false
                                    return@onPreviewKeyEvent true
                                }
                            }

                            if (!isKeyDown) return@onPreviewKeyEvent false
                            lastInteractionTime = System.currentTimeMillis()
                            showUnlockButtonTemporarily()
                            return@onPreviewKeyEvent true
                        }

                        if (isBackKey) {
                            if (isKeyDown && anyPanelOpen) {
                                lastInteractionTime = System.currentTimeMillis()
                                backDownConsumedByPanel = true
                                when {
                                    state.showSubtitleSearchPanel -> viewModel.closeSubtitleSearchPanel()
                                    state.showAudioPanel -> viewModel.toggleAudioPanel()
                                    state.showSubtitlePanel -> viewModel.toggleSubtitlePanel()
                                    state.showSpeedPanel -> viewModel.toggleSpeedPanel()
                                }
                                return@onPreviewKeyEvent true
                            }
                            if (!isKeyDown && backDownConsumedByPanel) {
                                backDownConsumedByPanel = false
                                return@onPreviewKeyEvent true
                            }
                        }

                        if (!isKeyDown) return@onPreviewKeyEvent false

                        lastInteractionTime = System.currentTimeMillis()

                        if (anyPanelOpen) {
                            val isDirectional = keyEvent.nativeKeyEvent.keyCode in listOf(
                                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                            )
                            return@onPreviewKeyEvent false
                        }

                        when (keyEvent.nativeKeyEvent.keyCode) {
                            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                                if (state.showUpNext) {
                                    viewModel.dismissUpNext()
                                    true
                                } else if (controlsVisible) {
                                    controlsVisible = false
                                    viewModel.hideControls()
                                    true
                                } else {
                                    exitPlayer()
                                    true
                                }
                            }
                            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                                if (!controlsVisible) {
                                    controlsVisible = true
                                    viewModel.showControls()
                                    true
                                } else {
                                    false
                                }
                            }
                            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (!controlsVisible) {
                                    controlsVisible = true
                                    viewModel.showControls()
                                    val offset = if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT) -10_000L else 10_000L
                                    performSeek(offset)
                                    true
                                } else {
                                    false
                                }
                            }
                            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                                if (!controlsVisible) {
                                    controlsVisible = true
                                    viewModel.showControls()
                                    true
                                } else {
                                    false
                                }
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                                val newState = !exoPlayer.isPlaying
                                exoPlayer.playWhenReady = newState
                                viewModel.onPlayingChanged(newState)
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                exoPlayer.playWhenReady = true
                                viewModel.onPlayingChanged(true)
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                exoPlayer.playWhenReady = false
                                viewModel.onPlayingChanged(false)
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD -> {
                                performSeek(30_000L)
                                true
                            }
                            KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD -> {
                                performSeek(-30_000L)
                                true
                            }
                            else -> false
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        lastInteractionTime = System.currentTimeMillis()
                        if (isControlsLocked) {
                            showUnlockButtonTemporarily()
                        } else {
                            if (controlsVisible) {
                                controlsVisible = false
                                viewModel.hideControls()
                            } else {
                                controlsVisible = true
                                viewModel.showControls()
                            }
                        }
                    }
                    .focusable()
                    .semantics { contentDescription = "player_view" },
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                            subtitleView?.apply {
                                visibility = View.VISIBLE
                                setApplyEmbeddedStyles(true)
                                setApplyEmbeddedFontSizes(true)
                                setUserDefaultStyle()
                                setUserDefaultTextSize()
                            }
                        }
                    },
                    update = { playerView ->
                        if (playerView.player !== exoPlayer) {
                            playerView.player = exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                AppiumPlaybackProbe(
                    state = state,
                    exoPlayer = exoPlayer,
                    selectedQuality = playerSelectedQualityToken(state),
                    peakBitRate = viewModel.getQualityMaxBitrate(),
                    onShowControls = {
                        controlsVisible = true
                        viewModel.showControls()
                        lastInteractionTime = System.currentTimeMillis()
                    },
                    onSelectAudioTrack = viewModel::selectAudioTrack,
                    onSelectSubtitleTrack = viewModel::selectSubtitleTrack,
                    onSelectQuality = viewModel::selectQuality,
                    onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
                    onSeekToRatio = { ratio ->
                        val durationMs = exoPlayer.duration.coerceAtLeast(state.duration).coerceAtLeast(0L)
                        if (durationMs > 0L) {
                            val positionMs = (durationMs * ratio).toLong().coerceIn(0L, durationMs)
                            exoPlayer.seekTo(positionMs)
                            viewModel.onPositionChanged(positionMs, durationMs, exoPlayer.bufferedPosition)
                        }
                    },
                    onClose = ::exitPlayer,
                )

                if (state.mediaFileId != null || state.mediaItemId.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 56.dp, end = 24.dp),
                    ) {
                        CastButton(
                            mediaFileId = state.mediaFileId ?: state.mediaItemId,
                            startPosition = (exoPlayer.currentPosition.coerceAtLeast(0L) / 1000.0),
                        )
                    }
                }

                if ((controlsVisible || state.showControls) && !isControlsLocked) {
                    PlayerControlsOverlay(
                        state = state,
                        onPlayPause = {
                            val newState = !exoPlayer.isPlaying
                            exoPlayer.playWhenReady = newState
                            viewModel.onPlayingChanged(newState)
                            lastInteractionTime = System.currentTimeMillis()
                        },
                        onSeekBack = {
                            performSeek(-10_000L)
                            lastInteractionTime = System.currentTimeMillis()
                        },
                        onSeekForward = {
                            performSeek(10_000L)
                            lastInteractionTime = System.currentTimeMillis()
                        },
                        onSeekTo = { posMs ->
                            exoPlayer.seekTo(posMs)
                            viewModel.onPositionChanged(posMs, exoPlayer.duration.coerceAtLeast(0L), exoPlayer.bufferedPosition)
                            lastInteractionTime = System.currentTimeMillis()
                        },
                        onToggleAudio = { viewModel.toggleAudioPanel() },
                        onToggleSubtitle = { viewModel.toggleSubtitlePanel() },
                        onToggleSpeed = { viewModel.toggleSpeedPanel() },
                        onToggleQuality = { viewModel.toggleQualityPanel() },
                        onSelectAudioTrack = { viewModel.selectAudioTrack(it) },
                        onSelectSubtitleTrack = { viewModel.selectSubtitleTrack(it) },
                        onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
                        onSelectQuality = { viewModel.selectQuality(it) },
                        onSearchSubtitle = { viewModel.openSubtitleSearchPanel() },
                        onCloseSubtitleSearch = { viewModel.closeSubtitleSearchPanel() },
                        onDownloadSubtitle = { viewModel.downloadSubtitle(it) },
                        onToggleDoviPassthrough = { viewModel.toggleDoviPassthrough() },
                        showForceLandscapeButton = isPortrait || isLandscapeForced,
                        isLandscapeForced = isLandscapeForced,
                        onToggleForceLandscape = {
                            toggleForceLandscape()
                            lastInteractionTime = System.currentTimeMillis()
                        },
                        onToggleLock = {
                            lockControls()
                            lastInteractionTime = System.currentTimeMillis()
                        },
                        onBack = {
                            exitPlayer()
                        },
                    )
                }

                if (isControlsLocked && showUnlockButton) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 48.dp)
                            .background(
                                color = Color.Black.copy(alpha = 0.56f),
                                shape = RoundedCornerShape(999.dp),
                            )
                            .semantics { contentDescription = "player_unlock_controls_button" }
                            .clickable {
                                unlockControls()
                            }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.player_unlock_controls),
                            color = Color.White,
                        )
                    }
                }

                if (state.showUpNext && state.nextEpisode != null) {
                    UpNextOverlay(
                        nextEpisode = state.nextEpisode!!,
                        countdown = state.upNextCountdown,
                        onPlayNext = {
                            val next = viewModel.playNextEpisode()
                            if (next != null) {
                                exoPlayer.stop()
                                onPlayNextEpisode("episode", next.id)
                            }
                        },
                        onDismiss = { viewModel.dismissUpNext() },
                    )
                }

                if (state.autoPlayTriggered && state.nextEpisode != null) {
                    LaunchedEffect(Unit) {
                        val next = viewModel.playNextEpisode()
                        if (next != null) {
                            exoPlayer.stop()
                            onPlayNextEpisode("episode", next.id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.AppiumPlaybackProbe(
    state: PlayerState,
    exoPlayer: ExoPlayer,
    selectedQuality: String,
    peakBitRate: Int,
    onShowControls: () -> Unit,
    onSelectAudioTrack: (Int) -> Unit,
    onSelectSubtitleTrack: (Int) -> Unit,
    onSelectQuality: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSeekToRatio: (Double) -> Unit,
    onClose: () -> Unit,
) {
    val stateValue = buildPlayerSelectionProbeValue(
        state = state,
        exoPlayer = exoPlayer,
        selectedQuality = selectedQuality,
        peakBitRate = peakBitRate,
    )

    Column(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(1.dp)
            .width(24.dp),
    ) {
        AppiumStateProbe("player_selection_state;$stateValue")
        AppiumProbeButton("player_test_show_controls", "available", onShowControls)

        state.audioTracks.forEach { track ->
            AppiumProbeButton(
                id = "player_test_audio_${track.index}",
                value = if (state.selectedAudioTrack == track.index) "selected" else "not_selected",
                onClick = { onSelectAudioTrack(track.index) },
            )
        }

        AppiumProbeButton(
            id = "player_test_subtitle_off",
            value = if (state.selectedSubtitleTrack < 0) "selected" else "not_selected",
            onClick = { onSelectSubtitleTrack(-1) },
        )
        state.subtitleTracks.forEach { track ->
            AppiumProbeButton(
                id = "player_test_subtitle_${track.index}",
                value = if (state.selectedSubtitleTrack == track.index) "selected" else "not_selected",
                onClick = { onSelectSubtitleTrack(track.index) },
            )
        }

        state.qualityOptions.forEachIndexed { index, quality ->
            AppiumProbeButton(
                id = "player_test_quality_${quality.value}",
                value = if (selectedQuality == quality.value) "selected" else "not_selected",
                onClick = { onSelectQuality(index) },
            )
        }

        listOf(
            "0_50" to 0.5f,
            "1_00" to 1.0f,
            "1_25" to 1.25f,
            "1_50" to 1.5f,
            "2_00" to 2.0f,
        ).forEach { (id, speed) ->
            AppiumProbeButton(
                id = "player_test_speed_$id",
                value = if (state.playbackSpeed == speed) "selected" else "not_selected",
                onClick = { onSelectSpeed(speed) },
            )
        }

        listOf(
            "08" to 0.08,
            "18" to 0.18,
            "82" to 0.82,
            "90" to 0.90,
            "965" to 0.965,
        ).forEach { (id, ratio) ->
            AppiumProbeButton("player_test_seek_$id", "available") { onSeekToRatio(ratio) }
        }

        AppiumProbeButton("player_test_close", "available", onClose)
    }
}

@Composable
private fun AppiumStateProbe(contentDescription: String) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clearAndSetSemantics { this.contentDescription = contentDescription },
    )
}

@Composable
private fun AppiumProbeButton(
    id: String,
    value: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(24.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .clearAndSetSemantics {
                contentDescription = "$id;value=$value"
                onClick {
                    onClick()
                    true
                }
            },
    )
}

private fun buildPlayerSelectionProbeValue(
    state: PlayerState,
    exoPlayer: ExoPlayer,
    selectedQuality: String,
    peakBitRate: Int,
): String {
    return listOf(
        "kind=${accessibilityStateToken(state.mediaType)}",
        "mediaItemId=${accessibilityStateToken(state.mediaItemId)}",
        "fileId=${accessibilityStateToken(state.mediaFileId ?: "")}",
        "audio=${state.selectedAudioTrack}",
        "subtitle=${if (state.selectedSubtitleTrack >= 0) state.selectedSubtitleTrack.toString() else "off"}",
        "quality=${accessibilityStateToken(selectedQuality)}",
        "peakBitRate=$peakBitRate",
        "speed=${state.playbackSpeed}",
        "buffering=${if (state.isLoading || exoPlayer.playbackState == Player.STATE_BUFFERING) "true" else "false"}",
        "error=${accessibilityStateToken(state.errorMessage ?: "")}",
        "seeking=false",
        "playing=${if (exoPlayer.isPlaying || state.isPlaying) "true" else "false"}",
        "time=${(state.currentPosition / 1000).coerceAtLeast(0L)}",
        "duration=${(state.duration / 1000).coerceAtLeast(0L)}",
        "progress=${"%.4f".format(state.progressFraction)}",
        "upNext=${if (state.showUpNext) "true" else "false"}",
        "nextEpisode=${accessibilityStateToken(state.nextEpisode?.id ?: "off")}",
    ).joinToString(";")
}

private fun playerSelectedQualityToken(state: PlayerState): String {
    return if (state.selectedQuality < 0 || state.selectedQuality >= state.qualityOptions.size) {
        "auto"
    } else {
        state.qualityOptions[state.selectedQuality].value
    }
}

private fun accessibilityStateToken(value: String): String {
    return value.replace(";", ",").replace("=", ":")
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
