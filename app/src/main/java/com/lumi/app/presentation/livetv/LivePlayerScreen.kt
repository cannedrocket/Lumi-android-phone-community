package com.lumi.app.presentation.livetv

import android.graphics.SurfaceTexture
import android.view.KeyEvent
import android.view.Surface
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import android.os.Handler
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.lumi.app.R
import com.lumi.app.core.network.RealtimeSubtitleSegmentDto
import com.lumi.app.data.remote.dto.EpgProgramDto
import com.lumi.app.data.remote.dto.PlaybackQualityOptionDto
import com.lumi.app.data.remote.dto.TimeshiftWindowDto
import com.lumi.app.player.ffmpeg.FFmpegPlayerEngine
import com.lumi.app.player.ffmpeg.SubtitleCue
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.theme.*
import kotlinx.coroutines.delay
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.net.URI
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.time.Instant
import java.time.OffsetDateTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

private const val MAX_RETRIES_PER_LEVEL = 2
private const val BUFFERING_TIMEOUT_MS = 15_000L
private const val UI_TIMESHIFT_LIVE_EDGE_TOLERANCE_MS = 4_000L

@OptIn(UnstableApi::class)
@Composable
fun LivePlayerScreen(
    onNavigateBack: () -> Unit,
    viewModel: LivePlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val latestState by rememberUpdatedState(state)
    val context = LocalContext.current


    @OptIn(UnstableApi::class)
    val exoPlayer = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                8_000,
                20_000,
                500,
                1_500,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioRenderers(
                context: android.content.Context,
                extensionRendererMode: Int,
                mediaCodecSelector: MediaCodecSelector,
                enableDecoderFallback: Boolean,
                audioSink: AudioSink,
                eventHandler: Handler,
                eventListener: AudioRendererEventListener,
                out: ArrayList<Renderer>,
            ) {
                val mpegCompatSelector = MediaCodecSelector {
                    mimeType, requiresSecure, requiresTunneling ->
                    val queryMime = when (mimeType) {
                        MimeTypes.AUDIO_MPEG_L1, MimeTypes.AUDIO_MPEG_L2 -> MimeTypes.AUDIO_MPEG
                        else -> mimeType
                    }
                    mediaCodecSelector.getDecoderInfos(queryMime, requiresSecure, requiresTunneling)
                }
                super.buildAudioRenderers(
                    context, extensionRendererMode, mpegCompatSelector,
                    enableDecoderFallback, audioSink, eventHandler, eventListener, out,
                )
            }
        }.setEnableDecoderFallback(true)

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setPreferredAudioLanguage("und")
                .build()
        }

        ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    /* handleAudioFocus= */ true,
                )
            }
    }

    val ffmpegEngine = remember { FFmpegPlayerEngine() }

    var activePlayer by remember { mutableStateOf(LiveStreamType.HLS) }

    var currentStreamUrl by remember { mutableStateOf<String?>(null) }
    var ffmpegVideoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }

    val activeSubtitles by ffmpegEngine.activeSubtitles.collectAsState()
    val audioStreams by ffmpegEngine.audioStreams.collectAsState()
    val subtitleStreams by ffmpegEngine.subtitleStreams.collectAsState()
    val selectedAudioIdx by ffmpegEngine.selectedAudioStreamIndex.collectAsState()
    val selectedSubtitleIdx by ffmpegEngine.selectedSubtitleStreamIndex.collectAsState()
    var showAudioPicker by remember { mutableStateOf(false) }
    var showSubtitlePicker by remember { mutableStateOf(false) }
    var restoredForChannel by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.channelId, audioStreams, subtitleStreams, activePlayer) {
        if (activePlayer != LiveStreamType.TS) return@LaunchedEffect
        if (audioStreams.isEmpty() && subtitleStreams.isEmpty()) return@LaunchedEffect
        if (restoredForChannel == state.channelId) return@LaunchedEffect
        val pref = viewModel.loadChannelPreference(state.channelId)
        restoredForChannel = state.channelId
        if (pref != null) {
            pref.audioTrack?.let { ffmpegEngine.selectAudio(it) }
            pref.subtitleIndex?.let { subtitleIndex ->
                when {
                    subtitleIndex == AI_LIVE_SUBTITLE_INDEX -> {
                        ffmpegEngine.selectSubtitle(-1)
                        viewModel.startAiRealtimeSubtitles(audioTrackIndex = selectedAudioIdx)
                    }
                    subtitleIndex >= 0 -> {
                        viewModel.stopAiRealtimeSubtitles(persistOff = false)
                        ffmpegEngine.selectSubtitle(subtitleIndex)
                    }
                    else -> {
                        viewModel.stopAiRealtimeSubtitles(persistOff = false)
                        ffmpegEngine.selectSubtitle(-1)
                    }
                }
            }
        }
    }
    LaunchedEffect(state.channelId) {
        if (restoredForChannel != null && restoredForChannel != state.channelId) {
            restoredForChannel = null
        }
    }

    var errorCount by remember { mutableIntStateOf(0) }
    var transientErrorMessage by remember { mutableStateOf<String?>(null) }

    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val rootFocusRequester = remember { FocusRequester() }
    val epgFocusRequester = remember { FocusRequester() }
    LaunchedEffect(controlsVisible) {
        if (controlsVisible) {
            delay(350)
            try { epgFocusRequester.requestFocus() } catch (_: Exception) {}
        } else {
            try { rootFocusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    LaunchedEffect(lastInteractionTime) {
        delay(5000)
        if (System.currentTimeMillis() - lastInteractionTime >= 5000) {
            controlsVisible = false
            viewModel.hideControls()
        }
    }

    val timeoutMessage = stringResource(R.string.live_playback_timeout)
    val timeoutRetryingMessage = stringResource(R.string.live_playback_timeout_retrying)
    LaunchedEffect(state.isBuffering, state.streamUrl, state.fallbackLevel, state.channelId, state.isTimeshiftMode) {
        if (!state.isBuffering || state.streamUrl.isNullOrBlank()) return@LaunchedEffect

        delay(BUFFERING_TIMEOUT_MS)

        if (!state.isBuffering || state.streamUrl.isNullOrBlank()) return@LaunchedEffect

        if (state.isTimeshiftMode) {
            viewModel.revertTimeshiftToLive()
            transientErrorMessage = timeoutRetryingMessage
            return@LaunchedEffect
        }

        val didFallback = viewModel.fallbackToNextLevel()
        transientErrorMessage = if (didFallback) timeoutRetryingMessage else timeoutMessage

        if (!didFallback) {
            viewModel.onBufferingChanged(false)
        }
    }

    LaunchedEffect(transientErrorMessage) {
        if (transientErrorMessage != null) {
            delay(4_000)
            transientErrorMessage = null
        }
    }

    LaunchedEffect(state.selectedLiveQuality) {
        if (state.streamType == LiveStreamType.HLS) {
            val maxBitrate = viewModel.getLiveQualityMaxBitrate()
            val ts = exoPlayer.trackSelector as? DefaultTrackSelector ?: return@LaunchedEffect
            ts.setParameters(
                ts.buildUponParameters()
                    .setMaxVideoBitrate(maxBitrate)
            )
        }
    }

    LaunchedEffect(state.streamUrl, state.streamType) {
        val streamUrl = state.streamUrl ?: return@LaunchedEffect
        val streamType = state.streamType

        if (streamUrl == currentStreamUrl && streamType == activePlayer) return@LaunchedEffect
        currentStreamUrl = streamUrl
        errorCount = 0

        activePlayer = streamType
        android.util.Log.d("LivePlayerScreen",
            "Loading stream: $streamUrl (type: $streamType, fallback: ${state.fallbackLevel})")

        when (streamType) {
            LiveStreamType.TS_HW -> {
                ffmpegVideoAspectRatio = 16f / 9f
                ffmpegEngine.stop()

                val clientBaseUrl = viewModel.clientBaseUrl
                val okHttpClient = createStreamingOkHttpClient(clientBaseUrl)
                val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)

                android.util.Log.d("LivePlayerScreen",
                    "Using ExoPlayer ProgressiveMediaSource for server-transcoded TS stream (hardware decode)")

                val extractorsFactory = DefaultExtractorsFactory()
                    .setTsExtractorMode(TsExtractor.MODE_SINGLE_PMT)
                    .setTsExtractorFlags(
                        DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES
                            or DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
                            or DefaultTsPayloadReaderFactory.FLAG_IGNORE_SPLICE_INFO_STREAM
                    )

                val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
                    .setContinueLoadingCheckIntervalBytes(128_000)
                    .createMediaSource(MediaItem.fromUri(streamUrl))

                exoPlayer.setMediaSource(mediaSource)
                exoPlayer.prepare()
            }
            LiveStreamType.TS -> {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()

                android.util.Log.d("LivePlayerScreen", "Using FFmpegPlayerEngine for TS stream (software decode)")
                ffmpegEngine.open(streamUrl, isTsStream = true)
            }
            LiveStreamType.HLS -> {
                ffmpegVideoAspectRatio = 16f / 9f
                ffmpegEngine.stop()

                val clientBaseUrl = viewModel.clientBaseUrl
                val okHttpClient = createStreamingOkHttpClient(clientBaseUrl)
                val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)

                android.util.Log.d("LivePlayerScreen", "Using ExoPlayer HlsMediaSource for HLS stream")
                val mediaSource = HlsMediaSource.Factory(dataSourceFactory)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(MediaItem.fromUri(streamUrl))

                exoPlayer.setMediaSource(mediaSource)
                exoPlayer.prepare()
            }
        }
    }

    DisposableEffect(ffmpegEngine) {
        ffmpegEngine.setStateListener { newState ->
            if (activePlayer != LiveStreamType.TS) return@setStateListener

            when (newState) {
                FFmpegPlayerEngine.State.PLAYING -> {
                    ffmpegVideoAspectRatio = ffmpegEngine.videoDisplayAspectRatio
                        .takeIf { it.isFinite() && it > 0.2f && it < 5f }
                        ?: 16f / 9f
                    viewModel.onPlayingChanged(true)
                    viewModel.onBufferingChanged(false)
                }
                FFmpegPlayerEngine.State.OPENING -> {
                    viewModel.onBufferingChanged(true)
                }
                FFmpegPlayerEngine.State.ERROR -> {
                    viewModel.onPlayingChanged(false)
                    viewModel.onBufferingChanged(false)
                    errorCount++
                    android.util.Log.e("LivePlayerScreen",
                        "FFmpeg error, count=$errorCount, rendered=${ffmpegEngine.renderedFrames}")

                    if (latestState.isTimeshiftMode) {
                        errorCount = 0
                        currentStreamUrl = null
                        viewModel.revertTimeshiftToLive()
                        return@setStateListener
                    }

                    if (errorCount <= MAX_RETRIES_PER_LEVEL) {
                        android.util.Log.i("LivePlayerScreen",
                            "FFmpeg retry (attempt $errorCount/$MAX_RETRIES_PER_LEVEL)...")
                        val url = currentStreamUrl
                        if (url != null) {
                            currentStreamUrl = null
                            ffmpegEngine.open(url, isTsStream = true)
                        }
                    } else {
                        android.util.Log.w("LivePlayerScreen",
                            "FFmpeg max retries reached, attempting fallback...")
                        errorCount = 0
                        ffmpegEngine.stop()
                        currentStreamUrl = null
                        viewModel.fallbackToNextLevel()
                    }
                }
                FFmpegPlayerEngine.State.IDLE -> {
                    val rendered = ffmpegEngine.renderedFrames
                    if (rendered == 0L && currentStreamUrl != null && !ffmpegEngine.stoppedByUser) {
                        android.util.Log.w("LivePlayerScreen",
                            "FFmpeg ended with 0 frames rendered, triggering fallback")
                        errorCount = 0
                        currentStreamUrl = null
                        if (latestState.isTimeshiftMode) {
                            viewModel.revertTimeshiftToLive()
                        } else {
                            viewModel.fallbackToNextLevel()
                        }
                    }
                }
            }
        }
        onDispose {
            ffmpegEngine.setStateListener(null)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                viewModel.onPlayingChanged(isPlaying)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                viewModel.onBufferingChanged(playbackState == Player.STATE_BUFFERING)

                if (playbackState == Player.STATE_ENDED) {
                    android.util.Log.w("LivePlayerScreen", "Live stream reached STATE_ENDED, seeking to live edge")
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                }

                if (playbackState == Player.STATE_READY) {
                    errorCount = 0
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                android.util.Log.e("LivePlayerScreen", "ExoPlayer error: ${error.message}", error)
                errorCount++

                if (errorCount <= MAX_RETRIES_PER_LEVEL) {
                    android.util.Log.i("LivePlayerScreen",
                        "Retrying (attempt $errorCount/$MAX_RETRIES_PER_LEVEL)...")
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                } else {
                    android.util.Log.w("LivePlayerScreen",
                        "Max retries ($MAX_RETRIES_PER_LEVEL) reached, attempting fallback...")
                    errorCount = 0
                    exoPlayer.stop()
                    val didFallback = viewModel.fallbackToNextLevel()
                    if (!didFallback) {
                        android.util.Log.e("LivePlayerScreen", "All fallback levels exhausted")
                    }
                }
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.release()
            ffmpegEngine.release()
            viewModel.releaseTimeshiftBuffer()
        }
    }

    // === UI ===
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false

                lastInteractionTime = System.currentTimeMillis()

                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                        if (state.isTimeshiftMode) {
                            viewModel.exitTimeshiftMode()
                        } else if (controlsVisible) {
                            controlsVisible = false
                            viewModel.hideControls()
                        } else {
                            exoPlayer.stop()
                            ffmpegEngine.stop()
                            onNavigateBack()
                        }
                        true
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
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            viewModel.showControls()
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!controlsVisible) {
                            if (state.isTimeshiftMode) {
                                viewModel.seekRelativeTimeshift(-30)
                            } else {
                                viewModel.switchToPrevChannel()
                            }
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!controlsVisible) {
                            if (state.isTimeshiftMode) {
                                viewModel.seekRelativeTimeshift(30)
                            } else {
                                viewModel.switchToNextChannel()
                            }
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
                    else -> false
                }
            }
            .onKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (controlsVisible) {
                            val newState = !exoPlayer.isPlaying
                            exoPlayer.playWhenReady = newState
                            viewModel.onPlayingChanged(newState)
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                lastInteractionTime = System.currentTimeMillis()
                if (controlsVisible) {
                    controlsVisible = false
                    viewModel.hideControls()
                } else {
                    controlsVisible = true
                    viewModel.showControls()
                }
            }
            .focusRequester(rootFocusRequester)
            .focusable()
            .semantics { contentDescription = "PlayerScreen" },
    ) {

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    keepScreenOn = true
                }
            },
            update = { playerView ->
                playerView.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (activePlayer == LiveStreamType.TS) {
            FFmpegVideoSurface(
                ffmpegEngine = ffmpegEngine,
                aspectRatio = ffmpegVideoAspectRatio,
            )
        }

        if (activePlayer == LiveStreamType.TS && activeSubtitles.isNotEmpty()) {
            LiveSubtitleOverlay(activeSubtitles)
        }

        if (state.aiRealtimeSubtitleEnabled) {
            LiveAiSubtitleOverlay(
                segment = state.currentAiRealtimeSubtitle,
                status = state.aiRealtimeSubtitleStatus,
                error = state.aiRealtimeSubtitleError,
                controlsVisible = controlsVisible || state.showControls,
            )
        }

        AnimatedVisibility(
            visible = controlsVisible || state.showControls,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            LivePlayerOverlay(
                channelName = state.channelName,
                channelLogoUrl = state.channelLogoUrl,
                groupName = state.groupName,
                currentProgram = state.currentProgram,
                nextProgram = state.nextProgram,
                isPlaying = state.isPlaying,
                onBack = onNavigateBack,
                onEpgClick = viewModel::toggleEpgPanel,
                onQualityClick = viewModel::toggleLiveQualityPanel,
                isHlsMode = state.streamType == LiveStreamType.HLS,
                isTimeshiftAvailable = state.isTimeshiftAvailable,
                isTimeshiftPreparing = state.isTimeshiftPreparing,
                isTimeshiftMode = state.isTimeshiftMode,
                timeshiftWindow = state.timeshiftWindow,
                timeshiftCursorEpochMs = state.timeshiftCursorEpochMs,
                onTimeshiftClick = { viewModel.enterTimeshiftMode() },
                onTimeshiftSeekTo = viewModel::enterTimeshiftMode,
                onTimeshiftBack = { viewModel.seekRelativeTimeshift(-30) },
                onTimeshiftForward = { viewModel.seekRelativeTimeshift(30) },
                onBackToLive = viewModel::exitTimeshiftMode,
                onRecordClick = {
                    state.currentProgram?.id?.let { viewModel.recordProgram(it) }
                },
                isRecording = state.currentProgram?.id in state.recordingProgramIds,
                epgFocusRequester = epgFocusRequester,
            )
        }

        AnimatedVisibility(
            visible = state.showEpgPanel,
            enter = fadeIn() + slideInHorizontally { it },
            exit = fadeOut() + slideOutHorizontally { it },
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            EpgPanel(
                programs = state.epgPrograms,
                currentProgramId = state.currentProgram?.id,
                recordingProgramIds = state.recordingProgramIds,
                onRecordClick = { programId -> viewModel.recordProgram(programId) },
                onDismiss = viewModel::hideEpgPanel,
            )
        }

        AnimatedVisibility(
            visible = state.showLiveQualityPanel,
            enter = fadeIn() + slideInHorizontally { it },
            exit = fadeOut() + slideOutHorizontally { it },
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            LiveQualityPanel(
                options = state.liveQualityOptions,
                selectedIndex = state.selectedLiveQuality,
                onSelect = { index -> viewModel.selectLiveQuality(index) },
                onDismiss = viewModel::hideLiveQualityPanel,
            )
        }

        AnimatedVisibility(
            visible = state.showChannelOsd && !controlsVisible,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ChannelSwitchOsd(
                channelName = state.channelName,
                channelLogoUrl = state.channelLogoUrl,
                channelNumber = state.currentChannelIndex + 1,
            )
        }

        LaunchedEffect(state.showChannelOsd) {
            if (state.showChannelOsd) {
                delay(3000)
                viewModel.dismissChannelOsd()
            }
        }

        if ((controlsVisible || state.showControls) && state.streamUrl != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 24.dp,
                        bottom = if (state.isTimeshiftAvailable || state.isTimeshiftMode) 104.dp else 24.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (activePlayer == LiveStreamType.TS && audioStreams.size > 1) {
                    LiveTrackButton(
                        icon = Icons.Default.MusicNote,
                        label = stringResource(R.string.audio_tracks),
                        onClick = {
                            showAudioPicker = true
                            lastInteractionTime = System.currentTimeMillis()
                        },
                    )
                }
                LiveTrackButton(
                    icon = Icons.Default.Subtitles,
                    label = stringResource(R.string.subtitles),
                    onClick = {
                        showSubtitlePicker = true
                        lastInteractionTime = System.currentTimeMillis()
                    },
                )
            }
        }

        if (showAudioPicker) {
            LiveTrackPickerDialog(
                title = stringResource(R.string.audio_tracks),
                items = audioStreams.map { meta ->
                    val codecLabel = meta.codec ?: ""
                    val chLabel = meta.channels?.let { "${it}ch" } ?: ""
                    val langLabel = meta.language ?: meta.title ?: stringResource(R.string.audio_track_num, meta.streamIndex)
                    meta.streamIndex to listOf(langLabel, codecLabel, chLabel).filter { it.isNotBlank() }.joinToString(" · ")
                },
                selectedIndex = selectedAudioIdx,
                allowClose = false,
                onSelect = { idx ->
                    ffmpegEngine.selectAudio(idx)
                    viewModel.persistAudioPreference(state.channelId, idx)
                    showAudioPicker = false
                },
                onDismiss = { showAudioPicker = false },
            )
        }

        if (showSubtitlePicker) {
            LiveSubtitlePickerDialog(
                title = stringResource(R.string.subtitles),
                items = subtitleStreams.map { meta ->
                    LiveSubtitlePickerItem(
                        index = meta.streamIndex,
                        label = meta.language ?: meta.title ?: stringResource(R.string.subtitle_track_num, meta.streamIndex),
                        detail = stringResource(R.string.subtitle_original_detail),
                        badges = listOfNotNull(subtitleCodecBadgeLabel(meta.codec)),
                    )
                },
                aiItem = LiveSubtitlePickerItem(
                    index = AI_LIVE_SUBTITLE_INDEX,
                    label = stringResource(R.string.ai_realtime_subtitles),
                    detail = stringResource(R.string.subtitle_ai_translate_detail),
                    badges = listOf("AI"),
                ),
                selectedIndex = if (state.aiRealtimeSubtitleEnabled) AI_LIVE_SUBTITLE_INDEX else selectedSubtitleIdx,
                closeLabel = stringResource(R.string.close_subtitle),
                onSelect = { idx ->
                    when (idx) {
                        AI_LIVE_SUBTITLE_INDEX -> {
                            ffmpegEngine.selectSubtitle(-1)
                            viewModel.startAiRealtimeSubtitles(audioTrackIndex = selectedAudioIdx)
                        }
                        -1 -> {
                            viewModel.stopAiRealtimeSubtitles(persistOff = true)
                            ffmpegEngine.selectSubtitle(-1)
                        }
                        else -> {
                            viewModel.stopAiRealtimeSubtitles(persistOff = false)
                            ffmpegEngine.selectSubtitle(idx)
                            viewModel.persistSubtitlePreference(state.channelId, idx)
                        }
                    }
                    showSubtitlePicker = false
                },
                onDismiss = { showSubtitlePicker = false },
            )
        }

        if (state.isLoading) {
            LoadingScreen()
        }
        if (state.errorMessage != null && state.streamUrl == null) {
            ErrorScreen(
                message = state.errorMessage ?: "",
                onRetry = viewModel::loadChannel,
            )
        } else {
            val nonBlockingError = state.errorMessage ?: transientErrorMessage
            if (nonBlockingError != null) {
                PlaybackErrorBanner(
                    message = nonBlockingError,
                    onDismiss = {
                        transientErrorMessage = null
                        viewModel.clearErrorMessage()
                    },
                    onRetry = {
                        transientErrorMessage = null
                        viewModel.clearErrorMessage()
                        if (!viewModel.fallbackToNextLevel()) {
                            viewModel.loadChannel()
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 20.dp, start = 16.dp, end = 16.dp),
                )
            }
        }

        AppiumLivePlayerProbe(
            state = state,
            selectedQuality = liveSelectedQualityToken(state),
            peakBitRate = viewModel.getLiveQualityMaxBitrate(),
            onShowControls = {
                controlsVisible = true
                viewModel.showControls()
                lastInteractionTime = System.currentTimeMillis()
            },
            onPreviousChannel = viewModel::switchToPrevChannel,
            onNextChannel = viewModel::switchToNextChannel,
            onToggleEpg = viewModel::toggleEpgPanel,
            onRecordCurrentProgram = {
                state.currentProgram?.id?.let { viewModel.recordProgram(it) }
            },
            onSelectQuality = viewModel::selectLiveQuality,
            onEnterTimeshift = { viewModel.enterTimeshiftMode() },
            onTimeshiftBack = { viewModel.seekRelativeTimeshift(-30) },
            onTimeshiftForward = { viewModel.seekRelativeTimeshift(30) },
            onBackToLive = viewModel::exitTimeshiftMode,
            onClose = {
                exoPlayer.stop()
                ffmpegEngine.stop()
                viewModel.releaseTimeshiftBuffer()
                onNavigateBack()
            },
        )
    }
}

@Composable
private fun BoxScope.FFmpegVideoSurface(
    ffmpegEngine: FFmpegPlayerEngine,
    aspectRatio: Float,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val safeAspectRatio = aspectRatio.takeIf { it.isFinite() && it > 0.2f && it < 5f } ?: 16f / 9f
        val containerAspectRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else safeAspectRatio
        val videoWidth = if (containerAspectRatio > safeAspectRatio) maxHeight * safeAspectRatio else maxWidth
        val videoHeight = if (containerAspectRatio > safeAspectRatio) maxHeight else maxWidth / safeAspectRatio

        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    keepScreenOn = true
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var surface: Surface? = null

                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            surface = Surface(surfaceTexture)
                            ffmpegEngine.setSurface(surface, width, height)
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            val currentSurface = surface ?: Surface(surfaceTexture).also { surface = it }
                            ffmpegEngine.setSurface(currentSurface, width, height)
                        }

                        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                            ffmpegEngine.setSurface(null)
                            surface?.release()
                            surface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = videoWidth, height = videoHeight),
        )
    }
}

@Composable
private fun PlaybackErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier,
        colors = CardDefaults.elevatedCardColors(
            containerColor = Color(0xCC8B1D1D),
            contentColor = Color.White,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onRetry) {
                Text(text = stringResource(R.string.retry), color = Color.White)
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun LivePlayerOverlay(
    channelName: String,
    channelLogoUrl: String?,
    groupName: String?,
    currentProgram: EpgProgramDto?,
    nextProgram: EpgProgramDto?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onEpgClick: () -> Unit,
    onQualityClick: () -> Unit,
    isHlsMode: Boolean,
    isTimeshiftAvailable: Boolean,
    isTimeshiftPreparing: Boolean,
    isTimeshiftMode: Boolean,
    timeshiftWindow: TimeshiftWindowDto?,
    timeshiftCursorEpochMs: Long?,
    onTimeshiftClick: () -> Unit,
    onTimeshiftSeekTo: (Long) -> Unit,
    onTimeshiftBack: () -> Unit,
    onTimeshiftForward: () -> Unit,
    onBackToLive: () -> Unit,
    onRecordClick: () -> Unit,
    isRecording: Boolean,
    epgFocusRequester: FocusRequester = FocusRequester(),
) {
    val timeshiftEnabled = isTimeshiftAvailable && timeshiftWindow != null

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent),
                    )
                )
                .align(Alignment.TopCenter)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "epg_channel" },
            ) {
                val compactTopBar = maxWidth < 600.dp
                val actionSpacing = if (compactTopBar) 6.dp else 8.dp
                val showRecordAction = !compactTopBar || currentProgram != null || isRecording

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )

                    Spacer(modifier = Modifier.width(if (compactTopBar) 12.dp else 16.dp))

                    if (channelLogoUrl != null && !compactTopBar) {
                        AsyncImage(
                            model = channelLogoUrl,
                            contentDescription = channelName,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            contentScale = ContentScale.Fit,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 0.dp),
                    ) {
                        Text(
                            text = channelName,
                            style = if (compactTopBar) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        groupName?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(if (compactTopBar) 8.dp else 12.dp))

                    LiveTopActionButton(
                        icon = Icons.Default.DateRange,
                        label = stringResource(R.string.epg_guide),
                        showLabel = !compactTopBar,
                        focusRequester = epgFocusRequester,
                        semanticsDescription = "now_playing",
                        onClick = onEpgClick,
                    )

                    if (isHlsMode) {
                        Spacer(modifier = Modifier.width(actionSpacing))
                        LiveTopActionButton(
                            icon = Icons.Default.Settings,
                            label = stringResource(R.string.quality),
                            showLabel = !compactTopBar,
                            onClick = onQualityClick,
                        )
                    }

                    if (isTimeshiftPreparing || isTimeshiftAvailable || isTimeshiftMode) {
                        Spacer(modifier = Modifier.width(actionSpacing))
                        LiveTopActionButton(
                            icon = Icons.Default.DateRange,
                            label = stringResource(R.string.timeshift),
                            selected = isTimeshiftMode,
                            enabled = timeshiftEnabled,
                            showLabel = !compactTopBar,
                            onClick = onTimeshiftClick,
                        )
                    }

                    if (showRecordAction) {
                        Spacer(modifier = Modifier.width(actionSpacing))
                        LiveTopActionButton(
                            icon = Icons.Default.FiberManualRecord,
                            label = stringResource(if (isRecording) R.string.recording else R.string.recordings),
                            selected = isRecording,
                            showLabel = !compactTopBar,
                            iconTint = if (isRecording) Color.White else LumiError,
                            onClick = onRecordClick,
                        )
                    }

                    if (!compactTopBar) {
                        Spacer(modifier = Modifier.width(actionSpacing))
                        LiveIndicatorPill()
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (timeshiftWindow != null && (isTimeshiftAvailable || isTimeshiftMode)) 190.dp else 140.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)),
                    )
                )
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart),
            ) {
                if (currentProgram != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = LumiSuccess,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.now_playing),
                            style = MaterialTheme.typography.labelMedium,
                            color = LumiSuccess,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = currentProgram.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (nextProgram != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.SkipNext,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.up_next),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = nextProgram.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (timeshiftWindow != null && (isTimeshiftAvailable || isTimeshiftMode)) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LiveTimeshiftTimeline(
                        window = timeshiftWindow,
                        currentProgram = currentProgram,
                        isTimeshiftMode = isTimeshiftMode,
                        cursorEpochMs = timeshiftCursorEpochMs,
                        onSeekTo = onTimeshiftSeekTo,
                        onSeekBack = onTimeshiftBack,
                        onSeekForward = onTimeshiftForward,
                        onBackToLive = onBackToLive,
                    )
                }

                if (!isPlaying) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Pause,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.paused),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTopActionButton(
    icon: ImageVector,
    label: String,
    showLabel: Boolean,
    onClick: () -> Unit,
    selected: Boolean = false,
    enabled: Boolean = true,
    iconTint: Color = Color.White,
    focusRequester: FocusRequester? = null,
    semanticsDescription: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val foreground = if (enabled || selected) Color.White else Color.White.copy(alpha = 0.45f)
    val background = when {
        selected -> LumiError.copy(alpha = 0.85f)
        focused -> Color.White.copy(alpha = 0.35f)
        else -> Color.White.copy(alpha = 0.15f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(40.dp)
            .then(if (showLabel) Modifier.wrapContentWidth() else Modifier.width(40.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(background)
            .then(
                if (focused) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
                else Modifier
            )
            .onFocusChanged { focused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusable(enabled = enabled)
            .clickable(enabled = enabled, onClick = onClick)
            .onPreviewKeyEvent { keyEvent ->
                if (enabled &&
                    keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .padding(horizontal = if (showLabel) 10.dp else 0.dp, vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = if (semanticsDescription != null) {
                Modifier.semantics { contentDescription = semanticsDescription }
            } else {
                Modifier
            },
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (enabled || selected) iconTint else Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(if (showLabel) 16.dp else 18.dp),
            )
            if (showLabel) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = foreground,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LiveIndicatorPill() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(LumiError)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.live_now),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
        )
    }
}

private data class LiveTimeshiftTimelineModel(
    val timelineStartEpochMs: Long,
    val timelineEndEpochMs: Long,
    val windowStartFraction: Float,
    val windowEndFraction: Float,
    val indicatorFraction: Float,
) {
    val windowWidthFraction: Float
        get() = (windowEndFraction - windowStartFraction).coerceAtLeast(0f)

    fun epochAtFraction(fraction: Float): Long {
        val clamped = fraction.coerceIn(0f, 1f)
        return timelineStartEpochMs + ((timelineEndEpochMs - timelineStartEpochMs) * clamped).toLong()
    }
}

@Composable
private fun LiveTimeshiftTimeline(
    window: TimeshiftWindowDto,
    currentProgram: EpgProgramDto?,
    isTimeshiftMode: Boolean,
    cursorEpochMs: Long?,
    onSeekTo: (Long) -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onBackToLive: () -> Unit,
) {
    val timeline = remember(window, currentProgram, isTimeshiftMode, cursorEpochMs) {
        buildLiveTimeshiftTimeline(window, currentProgram, isTimeshiftMode, cursorEpochMs)
    }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val indicatorLabel = if (isTimeshiftMode && cursorEpochMs != null) {
        timeFormatter.format(Date(cursorEpochMs))
    } else {
        stringResource(R.string.live_now)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .pointerInput(timeline, window) {
                    detectTapGestures { offset ->
                        val targetEpochMs = timeline.epochAtFraction(offset.x / size.width.toFloat())
                        when {
                            targetEpochMs >= window.endEpochMs - UI_TIMESHIFT_LIVE_EDGE_TOLERANCE_MS -> onBackToLive()
                            targetEpochMs >= window.startEpochMs -> onSeekTo(targetEpochMs)
                        }
                    }
                }
                .semantics {
                    contentDescription = "timeshift_seek_bar;value=${window.startEpochMs}-${window.endEpochMs};cursor=${cursorEpochMs ?: 0}"
                },
        ) {
            val redStart = maxWidth * timeline.windowStartFraction
            val redWidth = (maxWidth * timeline.windowWidthFraction).coerceAtLeast(4.dp)
            val indicatorOffset = (maxWidth * timeline.indicatorFraction - 5.dp)
                .coerceIn(0.dp, (maxWidth - 10.dp).coerceAtLeast(0.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
            )
            Box(
                modifier = Modifier
                    .offset(x = redStart)
                    .width(redWidth)
                    .height(6.dp)
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(3.dp))
                    .background(LumiError),
            )
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .size(width = 10.dp, height = 18.dp)
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.White),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = timeFormatter.format(Date(window.startEpochMs)),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f),
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = indicatorLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (isTimeshiftMode) LumiError else Color.White,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = timeFormatter.format(Date(window.endEpochMs)),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f),
            )
        }

        if (isTimeshiftMode) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveTimeshiftControlButton(label = "-30s", onClick = onSeekBack)
                LiveTimeshiftControlButton(label = "+30s", onClick = onSeekForward)
                LiveTimeshiftControlButton(label = stringResource(R.string.back_to_live), onClick = onBackToLive)
            }
        }
    }
}

@Composable
private fun LiveTimeshiftControlButton(
    label: String,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

private fun buildLiveTimeshiftTimeline(
    window: TimeshiftWindowDto,
    currentProgram: EpgProgramDto?,
    isTimeshiftMode: Boolean,
    cursorEpochMs: Long?,
): LiveTimeshiftTimelineModel {
    val programStartEpochMs = parseLiveProgramEpochMs(currentProgram?.startTime) ?: window.startEpochMs
    val programEndEpochMs = parseLiveProgramEpochMs(currentProgram?.endTime)
        ?: maxOf(window.endEpochMs, window.startEpochMs + 60_000L)
    val timelineStartEpochMs = minOf(programStartEpochMs, window.startEpochMs)
    val timelineEndEpochMs = maxOf(programEndEpochMs, window.endEpochMs, timelineStartEpochMs + 60_000L)
    val spanMs = (timelineEndEpochMs - timelineStartEpochMs).coerceAtLeast(1L)

    fun fraction(epochMs: Long): Float {
        return ((epochMs - timelineStartEpochMs).toFloat() / spanMs.toFloat()).coerceIn(0f, 1f)
    }

    val indicatorEpochMs = if (isTimeshiftMode) {
        cursorEpochMs?.coerceIn(window.startEpochMs, window.endEpochMs) ?: window.startEpochMs
    } else {
        window.endEpochMs
    }

    return LiveTimeshiftTimelineModel(
        timelineStartEpochMs = timelineStartEpochMs,
        timelineEndEpochMs = timelineEndEpochMs,
        windowStartFraction = fraction(window.startEpochMs),
        windowEndFraction = fraction(window.endEpochMs),
        indicatorFraction = fraction(indicatorEpochMs),
    )
}

private fun parseLiveProgramEpochMs(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return runCatching { Instant.parse(value).toEpochMilli() }.getOrElse {
        runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
    }
}

@Composable
private fun BoxScope.AppiumLivePlayerProbe(
    state: LivePlayerState,
    selectedQuality: String,
    peakBitRate: Int,
    onShowControls: () -> Unit,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onToggleEpg: () -> Unit,
    onRecordCurrentProgram: () -> Unit,
    onSelectQuality: (Int) -> Unit,
    onEnterTimeshift: () -> Unit,
    onTimeshiftBack: () -> Unit,
    onTimeshiftForward: () -> Unit,
    onBackToLive: () -> Unit,
    onClose: () -> Unit,
) {
    val currentProgramId = state.currentProgram?.id ?: "off"
    val isRecording = state.currentProgram?.id?.let { it in state.recordingProgramIds } == true
    val timeshiftMode = when {
        state.isTimeshiftMode -> "active"
        state.isTimeshiftPreparing -> "preparing"
        state.isTimeshiftAvailable -> "ready"
        else -> "unavailable"
    }
    val stateValue = listOf(
        "kind=live",
        "channelId=${liveAccessibilityToken(state.channelId)}",
        "channelName=${liveAccessibilityToken(state.channelName)}",
        "streamType=${state.streamType.name}",
        "fallback=${state.fallbackLevel.name}",
        "quality=${liveAccessibilityToken(selectedQuality)}",
        "peakBitRate=$peakBitRate",
        "buffering=${if (state.isLoading || state.isBuffering) "true" else "false"}",
        "playing=${if (state.isPlaying) "true" else "false"}",
        "error=${liveAccessibilityToken(state.errorMessage ?: "")}",
        "timeshift=$timeshiftMode",
        "timeshiftAvailable=${if (state.isTimeshiftAvailable) "true" else "false"}",
        "timeshiftPreparing=${if (state.isTimeshiftPreparing) "true" else "false"}",
        "timeshiftWindowStart=${state.timeshiftWindow?.startEpochMs ?: 0}",
        "timeshiftWindowEnd=${state.timeshiftWindow?.endEpochMs ?: 0}",
        "timeshiftCursor=${state.timeshiftCursorEpochMs ?: 0}",
        "timeshiftCurrent=${state.timeshiftCurrentSeconds}",
        "timeshiftDuration=${state.timeshiftDurationSeconds}",
        "timeshiftError=${liveAccessibilityToken(state.timeshiftError ?: "")}",
        "currentProgram=${liveAccessibilityToken(currentProgramId)}",
        "recording=${if (isRecording) "true" else "false"}",
        "epg=${if (state.showEpgPanel) "true" else "false"}",
        "qualityPanel=${if (state.showLiveQualityPanel) "true" else "false"}",
    ).joinToString(";")

    Column(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(top = 26.dp, start = 1.dp)
            .width(24.dp),
    ) {
        AppiumLiveStateProbe("live_player_state;$stateValue")
        AppiumLiveProbeButton("live_player_show_controls", "available", onShowControls)
        AppiumLiveProbeButton("live_player_previous_channel", "available", onPreviousChannel)
        AppiumLiveProbeButton("live_player_next_channel", "available", onNextChannel)
        AppiumLiveProbeButton(
            "live_player_record_current",
            if (currentProgramId == "off") "missing_program" else if (isRecording) "recording" else "available",
            onRecordCurrentProgram,
        )
        AppiumLiveProbeButton("live_player_epg", if (state.showEpgPanel) "selected" else "available", onToggleEpg)
        AppiumLiveProbeButton(
            "live_player_timeshift",
            timeshiftMode,
            onEnterTimeshift,
        )
        AppiumLiveProbeButton(
            "live_player_timeshift_back_30",
            if (state.isTimeshiftMode) "available" else "disabled",
            onTimeshiftBack,
        )
        AppiumLiveProbeButton(
            "live_player_timeshift_forward_30",
            if (state.isTimeshiftMode) "available" else "disabled",
            onTimeshiftForward,
        )
        AppiumLiveProbeButton(
            "live_player_back_to_live",
            if (state.isTimeshiftMode) "available" else "disabled",
            onBackToLive,
        )

        state.liveQualityOptions.forEachIndexed { index, quality ->
            AppiumLiveProbeButton(
                id = "live_player_quality_${quality.value}",
                value = if (selectedQuality == quality.value) "selected" else "not_selected",
                onClick = { onSelectQuality(index) },
            )
        }

        AppiumLiveProbeButton("live_player_close", "available", onClose)
    }
}

@Composable
private fun AppiumLiveStateProbe(contentDescription: String) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clearAndSetSemantics { this.contentDescription = contentDescription },
    )
}

@Composable
private fun AppiumLiveProbeButton(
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

private fun liveSelectedQualityToken(state: LivePlayerState): String {
    return state.liveQualityOptions.getOrNull(state.selectedLiveQuality)?.value ?: "auto"
}

private fun liveAccessibilityToken(value: String): String {
    return value.replace(";", ",").replace("=", ":")
}

@Composable
private fun LiveQualityPanel(
    options: List<PlaybackQualityOptionDto>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstItemFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(200)
        try { firstItemFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    Box(
        modifier = Modifier
            .width(300.dp)
            .fillMaxHeight()
            .background(Color.Black.copy(alpha = 0.9f))
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ESCAPE)) {
                    onDismiss()
                    true
                } else false
            }
            .focusable()
            .padding(vertical = 24.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.quality),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )

            Spacer(modifier = Modifier.height(8.dp))

            options.forEachIndexed { index, quality ->
                LiveQualityItem(
                    label = quality.label,
                    contentDescription = "live_quality_${quality.label}",
                    isSelected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    focusRequester = if (index == 0) firstItemFocusRequester else null,
                )
            }
        }
    }
}

@Composable
private fun LiveQualityItem(
    label: String,
    contentDescription: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .semantics { this.contentDescription = contentDescription }
            .background(
                if (isFocused) Color.White.copy(alpha = 0.15f) else Color.Transparent
            )
            .clickable(onClick = onClick)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                    onClick()
                    true
                } else false
            }
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isSelected) LumiPrimary else Color.White,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        )
        Spacer(modifier = Modifier.weight(1f))
        if (isSelected) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = LumiPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun EpgPanel(
    programs: List<com.lumi.app.data.remote.dto.EpgProgramDto>,
    currentProgramId: String?,
    recordingProgramIds: Set<String>,
    onRecordClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(400.dp)
            .fillMaxHeight()
            .background(Color.Black.copy(alpha = 0.9f))
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ESCAPE)) {
                    onDismiss()
                    true
                } else false
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.epg_guide),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (programs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.no_program),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.5f),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(programs, key = { it.id }) { program ->
                        val isCurrent = program.id == currentProgramId
                        val isRecording = program.id in recordingProgramIds

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isCurrent) LumiPrimary.copy(alpha = 0.2f)
                                    else Color.Transparent,
                                )
                                .then(
                                    if (isCurrent) Modifier.border(
                                        1.dp,
                                        LumiPrimary.copy(alpha = 0.5f),
                                        RoundedCornerShape(8.dp),
                                    ) else Modifier
                                )
                                .focusable()
                                .semantics { contentDescription = "live_epg_program_${program.id}" }
                                .clickable { onRecordClick(program.id) }
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                        (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                         keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)) {
                                        onRecordClick(program.id)
                                        true
                                    } else false
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val timeText = buildString {
                                    program.startTime?.let { start ->
                                        append(start.take(16).takeLast(5)) // HH:mm
                                    }
                                    append(" - ")
                                    program.endTime?.let { end ->
                                        append(end.take(16).takeLast(5))
                                    }
                                }
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCurrent) LumiPrimary else Color.White.copy(alpha = 0.5f),
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = program.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }

                            if (isRecording) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    Icons.Default.FiberManualRecord,
                                    contentDescription = stringResource(R.string.recording),
                                    tint = LumiError,
                                    modifier = Modifier.size(14.dp),
                                )
                            }

                            if (isCurrent) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.live_now),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LumiSuccess,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelSwitchOsd(
    channelName: String,
    channelLogoUrl: String?,
    channelNumber: Int,
) {
    Row(
        modifier = Modifier
            .padding(top = 32.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.75f))
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "$channelNumber",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )

        if (channelLogoUrl != null) {
            AsyncImage(
                model = channelLogoUrl,
                contentDescription = channelName,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(4.dp)),
                contentScale = ContentScale.Fit,
            )
        }

        Text(
            text = channelName,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ============================================================
// ============================================================

private fun createStreamingOkHttpClient(clientBaseUrl: String): OkHttpClient {
    val builder = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(createUrlRewriteInterceptor(clientBaseUrl))

    try {
        val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        })

        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, trustAllCerts, SecureRandom())

        builder.sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
        builder.hostnameVerifier { _, _ -> true }
    } catch (e: Exception) {
        android.util.Log.w("LivePlayerScreen", "Failed to configure trust-all SSL: ${e.message}")
    }

    return builder.build()
}

private fun createUrlRewriteInterceptor(clientBaseUrl: String): Interceptor {
    val clientUri = URI(clientBaseUrl)
    val clientHost = clientUri.host ?: "10.0.2.2"
    val clientPort = if (clientUri.port > 0) clientUri.port else 3000

    return Interceptor { chain ->
        val originalRequest = chain.request()
        val originalUrl = originalRequest.url

        // 1. Non-client host, possibly the server publicHost.
        val host = originalUrl.host
        val needsRewrite = host != clientHost && isPrivateOrLocalHost(host)

        if (needsRewrite) {
            val newUrl = originalUrl.newBuilder()
                .host(clientHost)
                .port(clientPort)
                .build()

            android.util.Log.d(
                "LivePlayerScreen",
                "URL rewrite: ${originalUrl.host}:${originalUrl.port} → $clientHost:$clientPort"
            )

            chain.proceed(originalRequest.newBuilder().url(newUrl).build())
        } else {
            chain.proceed(originalRequest)
        }
    }
}

private fun isPrivateOrLocalHost(host: String): Boolean {
    if (host == "localhost" || host.startsWith("127.")) return true
    if (host.startsWith("10.")) return true
    if (host.startsWith("192.168.")) return true
    if (host.startsWith("172.")) {
        // 172.16.0.0 - 172.31.255.255
        val parts = host.split(".")
        if (parts.size >= 2) {
            val second = parts[1].toIntOrNull() ?: return false
            if (second in 16..31) return true
        }
    }
    return false
}

// ===========================================================================
// ===========================================================================

@Composable
private fun LiveSubtitleOverlay(cues: List<SubtitleCue>) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val containerW = maxWidth
        val containerH = maxHeight

        cues.filterIsInstance<SubtitleCue.Bitmap>().forEach { bmp ->
            val imgBitmap = remember(bmp) {
                runCatching {
                    val abm = android.graphics.Bitmap.createBitmap(bmp.width, bmp.height, android.graphics.Bitmap.Config.ARGB_8888)
                    abm.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(bmp.rgba))
                    abm.asImageBitmap()
                }.getOrNull()
            }
            if (imgBitmap != null) {
                Image(
                    bitmap = imgBitmap,
                    contentDescription = null,
                    modifier = Modifier
                        .offset(
                            x = containerW * bmp.nx,
                            y = containerH * bmp.ny,
                        )
                        .size(width = containerW * bmp.nw, height = containerH * bmp.nh),
                    contentScale = ContentScale.Fit,
                )
            }
        }

        val texts = cues.filterIsInstance<SubtitleCue.Text>()
        if (texts.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 56.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                texts.forEach { t ->
                    Box(
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = t.text,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun LiveAiSubtitleOverlay(
    segment: RealtimeSubtitleSegmentDto?,
    status: String,
    error: String?,
    controlsVisible: Boolean,
) {
    val displayText = segment?.text?.takeIf { it.isNotBlank() }
    val sourceText = segment?.sourceText
        ?.takeIf { it.isNotBlank() && it != displayText }

    val fallbackText = when {
        !error.isNullOrBlank() -> stringResource(R.string.ai_realtime_subtitles_error)
        status == "starting" -> stringResource(R.string.ai_realtime_subtitles_starting)
        else -> null
    }

    val primaryText = displayText ?: fallbackText ?: return

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.82f)
                .padding(bottom = if (controlsVisible) 108.dp else 64.dp)
                .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(6.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = primaryText,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            if (sourceText != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = sourceText,
                    color = Color.White.copy(alpha = 0.78f),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// ===========================================================================
// ===========================================================================

@Composable
private fun LiveTrackButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (focused) Color.White.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.55f))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun LiveTrackPickerDialog(
    title: String,
    items: List<Pair<Int, String>>,
    selectedIndex: Int,
    allowClose: Boolean,
    closeLabel: String = "",
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn {
                if (allowClose) {
                    item {
                        TrackPickerRow(
                            label = closeLabel,
                            selected = selectedIndex == -1,
                            onClick = { onSelect(-1) },
                        )
                    }
                }
                items(items) { (idx, label) ->
                    TrackPickerRow(
                        label = label,
                        selected = idx == selectedIndex,
                        onClick = { onSelect(idx) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.semantics { contentDescription = "live_audio_picker_cancel_button" },
            ) { Text(stringResource(R.string.cancel)) }
        },
    )
}

private data class LiveSubtitlePickerItem(
    val index: Int,
    val label: String,
    val detail: String,
    val badges: List<String> = emptyList(),
)

@Composable
private fun LiveSubtitlePickerDialog(
    title: String,
    items: List<LiveSubtitlePickerItem>,
    aiItem: LiveSubtitlePickerItem,
    selectedIndex: Int,
    closeLabel: String,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn {
                item {
                    TrackPickerRow(
                        label = closeLabel,
                        selected = selectedIndex == -1,
                        onClick = { onSelect(-1) },
                    )
                }
                if (items.isNotEmpty()) {
                    item { TrackPickerSectionHeader(stringResource(R.string.subtitle_section_embedded)) }
                    items(items) { item ->
                        TrackPickerRow(
                            label = item.label,
                            detail = item.detail,
                            badges = item.badges,
                            selected = item.index == selectedIndex,
                            onClick = { onSelect(item.index) },
                        )
                    }
                }
                item { TrackPickerSectionHeader(stringResource(R.string.subtitle_section_ai)) }
                item {
                    TrackPickerRow(
                        label = aiItem.label,
                        detail = aiItem.detail,
                        badges = aiItem.badges,
                        selected = aiItem.index == selectedIndex,
                        onClick = { onSelect(aiItem.index) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.semantics { contentDescription = "live_subtitle_picker_cancel_button" },
            ) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun TrackPickerSectionHeader(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun TrackPickerRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    detail: String = "",
    badges: List<String> = emptyList(),
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
    ) {
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        } else {
            Spacer(modifier = Modifier.width(26.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        badges.forEach { badge ->
            Spacer(modifier = Modifier.width(8.dp))
            TrackPickerBadge(badge)
        }
    }
}

@Composable
private fun TrackPickerBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

private fun subtitleCodecBadgeLabel(codec: String?): String? {
    val normalized = codec?.trim()?.lowercase()?.replace('-', '_') ?: return null
    return when {
        normalized.contains("hdmv_pgs") || normalized == "pgs" -> "PGS"
        normalized.contains("dvd") || normalized.contains("vobsub") -> "DVD"
        normalized.contains("teletext") -> "TTX"
        normalized.contains("dvb") -> "DVB"
        normalized.contains("arib") -> "ARIB"
        normalized.contains("webvtt") || normalized == "vtt" -> "VTT"
        normalized == "subrip" || normalized == "srt" -> "SRT"
        normalized == "ass" || normalized.contains("ssa") -> "ASS"
        normalized.contains("ttml") || normalized.contains("mov_text") -> "TXT"
        normalized.contains("xsub") -> "XSUB"
        else -> codec.trim().uppercase().take(8)
    }
}
