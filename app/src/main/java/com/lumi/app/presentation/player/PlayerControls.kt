package com.lumi.app.presentation.player

import android.view.KeyEvent
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.lumi.app.R
import com.lumi.app.data.remote.dto.AudioTrackDto
import com.lumi.app.data.remote.dto.PlaybackQualityOptionDto
import com.lumi.app.data.remote.dto.SubtitleSearchResultDto
import com.lumi.app.data.remote.dto.SubtitleTrackDto
import com.lumi.app.presentation.theme.*
import java.util.Calendar

@Composable
fun PlayerControlsOverlay(
    state: PlayerState,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleAudio: () -> Unit,
    onToggleSubtitle: () -> Unit,
    onToggleSpeed: () -> Unit,
    onToggleQuality: () -> Unit,
    onSelectAudioTrack: (Int) -> Unit,
    onSelectSubtitleTrack: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectQuality: (Int) -> Unit,
    onSearchSubtitle: () -> Unit,
    onCloseSubtitleSearch: () -> Unit,
    onDownloadSubtitle: (SubtitleSearchResultDto) -> Unit,
    onToggleDoviPassthrough: () -> Unit = {},
    showForceLandscapeButton: Boolean = false,
    isLandscapeForced: Boolean = false,
    onToggleForceLandscape: () -> Unit = {},
    onToggleLock: () -> Unit = {},
    onBack: () -> Unit,
) {
    val playFocusRequester = remember { FocusRequester() }
    val audioFocusRequester = remember { FocusRequester() }
    val subtitleFocusRequester = remember { FocusRequester() }
    val speedFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(100)
        try { playFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    val anyPanelOpen = state.showAudioPanel || state.showSubtitlePanel || state.showSpeedPanel || state.showQualityPanel || state.showSubtitleSearchPanel
    var wasPanelOpen by remember { mutableStateOf(false) }
    LaunchedEffect(anyPanelOpen) {
        if (wasPanelOpen && !anyPanelOpen) {
            kotlinx.coroutines.delay(450)
            try {
                playFocusRequester.requestFocus()
            } catch (_: Exception) {
                kotlinx.coroutines.delay(300)
                try { playFocusRequester.requestFocus() } catch (_: Exception) {}
            }
        }
        wasPanelOpen = anyPanelOpen
    }

    Box(modifier = Modifier.fillMaxSize()) {

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(24.dp),
        ) {
            GlassBackButton(onClick = onBack)
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showForceLandscapeButton) {
                GlassIconButton(
                    icon = Icons.Default.ScreenRotation,
                    contentDescription = stringResource(R.string.player_force_landscape),
                    isActive = isLandscapeForced,
                    onClick = onToggleForceLandscape,
                )
            }

            GlassIconButton(
                icon = Icons.Default.Lock,
                contentDescription = stringResource(R.string.player_lock_controls),
                onClick = onToggleLock,
            )
        }

        val isCompact = LocalConfiguration.current.screenWidthDp < 600
        val controlsPadH = if (isCompact) 16.dp else 48.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.15f to Color.Black.copy(alpha = 0.2f),
                            0.4f to Color.Black.copy(alpha = 0.5f),
                            1.0f to Color.Black.copy(alpha = 0.8f),
                        ),
                    )
                )
                .padding(start = controlsPadH, end = controlsPadH, top = 80.dp, bottom = if (isCompact) 16.dp else 32.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    state.subtitle?.let { sub ->
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.6f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Text(
                        text = state.title,
                        style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .onPreviewKeyEvent { keyEvent ->
                            when (keyEvent.nativeKeyEvent.keyCode) {
                                KeyEvent.KEYCODE_DPAD_DOWN -> {
                                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                        try { playFocusRequester.requestFocus() } catch (_: Exception) {}
                                    }
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_UP -> {
                                    true
                                }
                                else -> false
                            }
                        }
                        .focusGroup(),
                ) {
                    if (state.audioTracks.size > 1) {
                        FunctionIconButton(
                            icon = Icons.Default.Audiotrack,
                            contentDescription = "audio_track",
                            isActive = state.showAudioPanel,
                            onClick = onToggleAudio,
                            focusRequester = audioFocusRequester,
                        )
                    }
                    if (state.subtitleTracks.isNotEmpty()) {
                        FunctionIconButton(
                            icon = Icons.Default.Subtitles,
                            contentDescription = "Subtitles",
                            isActive = state.showSubtitlePanel,
                            onClick = onToggleSubtitle,
                            focusRequester = subtitleFocusRequester,
                        )
                    }
                    FunctionPillButton(
                        label = "${state.playbackSpeed}x",
                        isActive = state.showSpeedPanel,
                        onClick = onToggleSpeed,
                        focusRequester = speedFocusRequester,
                    )
                    if (state.qualityOptions.isNotEmpty()) {
                        val qualityLabel = state.qualityOptions.getOrNull(state.selectedQuality)?.label ?: "Auto"
                        FunctionPillButton(
                            label = qualityLabel,
                            isActive = state.showQualityPanel,
                            onClick = onToggleQuality,
                        )
                    }
                    if (state.isDolbyVision) {
                        FunctionPillButton(
                            label = if (state.doviPassthrough) "DoVi" else "SDR",
                            isActive = state.doviPassthrough,
                            onClick = onToggleDoviPassthrough,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            ProgressBar(
                currentPosition = state.currentPosition,
                duration = state.duration,
                bufferedPosition = state.bufferedPosition,
                onSeekTo = onSeekTo,
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (isCompact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TransportButton(
                        icon = Icons.Default.Replay30,
                        contentDescription = "Rewind 30 seconds",
                        onClick = { onSeekTo((state.currentPosition - 30_000L).coerceAtLeast(0L)) },
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    PlayPauseButton(
                        isPlaying = state.isPlaying,
                        onClick = onPlayPause,
                        focusRequester = playFocusRequester,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    TransportButton(
                        icon = Icons.Default.Forward30,
                        contentDescription = "Forward 30 seconds",
                        onClick = { onSeekTo((state.currentPosition + 30_000L).coerceAtMost(state.duration)) },
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                val remainingMs = (state.duration - state.currentPosition).coerceAtLeast(0L)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.clearAndSetSemantics { contentDescription = "time_display" },
                    ) {
                        Text(
                            text = formatTime(state.currentPosition),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                        Text(
                            text = " / ",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.4f),
                        )
                        Text(
                            text = formatTime(state.duration),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.5f),
                        )
                    }
                    Text(
                        text = "-${formatTime(remainingMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.5f),
                    )
                }
            } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .width(140.dp)
                        .clearAndSetSemantics { contentDescription = "time_display" },
                ) {
                    Text(
                        text = formatTime(state.currentPosition),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Text(
                        text = " / ",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.4f),
                    )
                    Text(
                        text = formatTime(state.duration),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.5f),
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .onPreviewKeyEvent { keyEvent ->
                            when (keyEvent.nativeKeyEvent.keyCode) {
                                KeyEvent.KEYCODE_DPAD_LEFT -> {
                                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                        onSeekTo((state.currentPosition - 10_000L).coerceAtLeast(0L))
                                    }
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                        onSeekTo((state.currentPosition + 10_000L).coerceAtMost(state.duration))
                                    }
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_UP -> {
                                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                        try {
                                            if (state.audioTracks.isNotEmpty()) {
                                                audioFocusRequester.requestFocus()
                                            } else {
                                                subtitleFocusRequester.requestFocus()
                                            }
                                        } catch (_: Exception) {}
                                    }
                                    true
                                }
                                else -> false
                            }
                        }
                        .focusGroup(),
                ) {
                    TransportButton(
                        icon = Icons.Default.Replay30,
                        contentDescription = "Rewind 30 seconds",
                        onClick = { onSeekTo((state.currentPosition - 30_000L).coerceAtLeast(0L)) },
                    )
                    PlayPauseButton(
                        isPlaying = state.isPlaying,
                        onClick = onPlayPause,
                        focusRequester = playFocusRequester,
                    )
                    TransportButton(
                        icon = Icons.Default.Forward30,
                        contentDescription = "Forward 30 seconds",
                        onClick = { onSeekTo((state.currentPosition + 30_000L).coerceAtMost(state.duration)) },
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                val remainingMs = (state.duration - state.currentPosition).coerceAtLeast(0L)
                val endTimeStr = remember(remainingMs / 60_000) {
                    if (remainingMs <= 0L) "" else {
                        val cal = Calendar.getInstance()
                        cal.timeInMillis = cal.timeInMillis + remainingMs
                        "%d:%02d".format(
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                        )
                    }
                }
                Row(
                    modifier = Modifier.width(140.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "-${formatTime(remainingMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.5f),
                    )
                    if (endTimeStr.isNotEmpty()) {
                        Text(
                            text = " ($endTimeStr)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.3f),
                        )
                    }
                }
            }
            }
        }

        AnimatedVisibility(
            visible = state.showAudioPanel,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            AudioPanel(
                tracks = state.audioTracks,
                selectedIndex = state.selectedAudioTrack,
                onSelect = onSelectAudioTrack,
            )
        }

        AnimatedVisibility(
            visible = state.showSubtitlePanel,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            SubtitlePanel(
                tracks = state.subtitleTracks,
                selectedIndex = state.selectedSubtitleTrack,
                onSelect = onSelectSubtitleTrack,
                onSearchSubtitle = onSearchSubtitle,
            )
        }

        AnimatedVisibility(
            visible = state.showSpeedPanel,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            SpeedPanel(
                currentSpeed = state.playbackSpeed,
                onSelect = onSelectSpeed,
            )
        }

        AnimatedVisibility(
            visible = state.showQualityPanel,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            QualityPanel(
                options = state.qualityOptions,
                selectedIndex = state.selectedQuality,
                onSelect = onSelectQuality,
            )
        }

        AnimatedVisibility(
            visible = state.showSubtitleSearchPanel,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            SubtitleSearchPanel(
                results = state.subtitleSearchResults,
                isSearching = state.isSearchingSubtitles,
                errorMessage = state.subtitleSearchError,
                downloadingIds = state.downloadingSubtitleIds,
                downloadedIds = state.downloadedSubtitleIds,
                onDownload = onDownloadSubtitle,
                onClose = onCloseSubtitleSearch,
            )
        }
    }
}

// ==========================================
// ==========================================

@Composable
private fun GlassBackButton(onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.1f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "back-scale",
    )
    Box(
        modifier = Modifier
            .size(44.dp)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(CircleShape)
            .background(
                if (isFocused) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.3f)
            )
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) Color.White.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f),
                shape = CircleShape,
            )
            .semantics { contentDescription = "player_back_button" }
            .clickable { onClick() }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) {
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) onClick()
                    true
                } else false
            }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.1f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "glass-icon-scale",
    )

    Box(
        modifier = modifier
            .size(44.dp)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(CircleShape)
            .background(
                when {
                    isActive -> Color.White.copy(alpha = 0.2f)
                    isFocused -> Color.White.copy(alpha = 0.15f)
                    else -> Color.Black.copy(alpha = 0.3f)
                }
            )
            .border(
                width = if (isFocused || isActive) 1.5.dp else 1.dp,
                color = if (isFocused || isActive) Color.White.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f),
                shape = CircleShape,
            )
            .clickable { onClick() }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) {
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) onClick()
                    true
                } else false
            }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun FunctionIconButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean = false,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.1f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "func-icon-scale",
    )
    Box(
        modifier = Modifier
            .size(36.dp)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(CircleShape)
            .background(
                when {
                    isActive -> Color.White.copy(alpha = 0.25f)
                    isFocused -> Color.White.copy(alpha = 0.2f)
                    else -> Color.White.copy(alpha = 0.08f)
                }
            )
            .border(
                width = 1.dp,
                color = when {
                    isFocused || isActive -> Color.White.copy(alpha = 0.3f)
                    else -> Color.White.copy(alpha = 0.06f)
                },
                shape = CircleShape,
            )
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) {
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) onClick()
                    true
                } else false
            }
            .onFocusChanged { isFocused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun FunctionPillButton(
    label: String,
    isActive: Boolean = false,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.1f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "func-pill-scale",
    )
    Box(
        modifier = Modifier
            .height(36.dp)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(RoundedCornerShape(18.dp))
            .background(
                when {
                    isActive -> Color.White.copy(alpha = 0.25f)
                    isFocused -> Color.White.copy(alpha = 0.2f)
                    else -> Color.White.copy(alpha = 0.08f)
                }
            )
            .border(
                width = 1.dp,
                color = when {
                    isFocused || isActive -> Color.White.copy(alpha = 0.3f)
                    else -> Color.White.copy(alpha = 0.06f)
                },
                shape = RoundedCornerShape(18.dp),
            )
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) {
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) onClick()
                    true
                } else false
            }
            .onFocusChanged { isFocused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusable()
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.9f),
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ProgressBar(
    currentPosition: Long,
    duration: Long,
    bufferedPosition: Long,
    onSeekTo: (Long) -> Unit,
) {
    val progress = if (duration > 0) currentPosition.toFloat() / duration else 0f
    val buffered = if (duration > 0) bufferedPosition.toFloat() / duration else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .semantics { contentDescription = "progress_bar" },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(Color.White.copy(alpha = 0.2f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = buffered)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = progress)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.White.copy(alpha = 0.9f)),
            )
        }

        if (progress > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = progress)
                    .wrapContentWidth(Alignment.End)
                    .size(12.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = Color.White,
                        spotColor = Color.White,
                    )
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.15f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "play-scale",
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(CircleShape)
            .background(
                if (isFocused) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.1f)
            )
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.08f),
                shape = CircleShape,
            )
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) {
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) onClick()
                    true
                } else false
            }
            .onFocusChanged { isFocused = it.isFocused }
            .focusRequester(focusRequester)
            .semantics { contentDescription = "play_pause" }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = Color.White,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun TransportButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.1f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "transport-scale",
    )
    Box(
        modifier = Modifier
            .size(40.dp)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(CircleShape)
            .background(
                if (isFocused) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f)
            )
            .border(
                width = 1.dp,
                color = if (isFocused) Color.White.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.06f),
                shape = CircleShape,
            )
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) {
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) onClick()
                    true
                } else false
            }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(24.dp),
        )
    }
}

// ==========================================
// ==========================================

@Composable
private fun AudioPanel(
    tracks: List<AudioTrackDto>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val firstItemFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        try { firstItemFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    SidePanel(title = "Audio Tracks") {
        tracks.forEachIndexed { index, track ->
            val label = buildString {
                append(track.language ?: "Track ${index + 1}")
                track.codec?.let { append(" · $it") }
                track.channels?.let { ch ->
                    val channelName = when (ch) {
                        1 -> "Mono"
                        2 -> "Stereo"
                        6 -> "5.1"
                        8 -> "7.1"
                        else -> "${ch}ch"
                    }
                    append(" · $channelName")
                }
            }
            val detail = track.title ?: ""

            PanelItem(
                label = label,
                detail = detail,
                isSelected = index == selectedIndex,
                onClick = { onSelect(index) },
                focusRequester = if (index == 0) firstItemFocusRequester else null,
            )
        }
    }
}

@Composable
private fun SubtitlePanel(
    tracks: List<SubtitleTrackDto>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onSearchSubtitle: () -> Unit,
) {
    val firstItemFocusRequester = remember { FocusRequester() }
    val embeddedTracks = tracks.withIndex().filter { it.value.isExternal != true }
    val externalTracks = tracks.withIndex().filter { it.value.isExternal == true }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        try { firstItemFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    SidePanel(title = stringResource(R.string.subtitles)) {
        PanelItem(
            label = stringResource(R.string.close_subtitle),
            detail = "",
            isSelected = selectedIndex == -1,
            onClick = { onSelect(-1) },
            focusRequester = firstItemFocusRequester,
        )

        @Composable
        fun renderTrackSection(title: String, indexedTracks: List<IndexedValue<SubtitleTrackDto>>) {
            if (indexedTracks.isEmpty()) return
            SubtitlePanelSectionHeader(title)
            indexedTracks.forEach { indexedTrack ->
                val track = indexedTrack.value
                val index = indexedTrack.index
                val isGraphic = track.isTextBased == false || isGraphicSubtitleCodec(track.codec)
                val defaultLabel = stringResource(R.string.default_label)
                val forcedLabel = stringResource(R.string.forced_label)
                val graphicLabel = stringResource(R.string.subtitle_graphic_label)
                val badges = buildList {
                    subtitleCodecBadgeLabel(track.codec)?.let { add(it) }
                    if (track.isDefault) add(defaultLabel)
                    if (track.isForced) add(forcedLabel)
                    if (isGraphic) add(graphicLabel)
                }
                val detail = listOfNotNull(
                    track.title?.takeIf { it.isNotBlank() && it != track.language },
                    stringResource(if (isGraphic) R.string.subtitle_graphic_burn_detail else R.string.subtitle_original_detail),
                ).joinToString(" · ")

                PanelItem(
                    label = subtitleTrackPrimaryLabel(track, stringResource(R.string.subtitle_track_num, index + 1)),
                    detail = detail,
                    badges = badges,
                    isSelected = index == selectedIndex,
                    onClick = { onSelect(index) },
                )
            }
        }

        renderTrackSection(stringResource(R.string.subtitle_section_embedded), embeddedTracks)
        renderTrackSection(stringResource(R.string.subtitle_section_external), externalTracks)

        Spacer(modifier = Modifier.height(8.dp))
        SubtitlePanelSectionHeader(stringResource(R.string.subtitle_section_search))
        PanelItem(
            label = stringResource(R.string.subtitle_search),
            detail = stringResource(R.string.subtitle_search_external_detail),
            isSelected = false,
            onClick = onSearchSubtitle,
        )
    }
}

@Composable
private fun SubtitlePanelSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.55f),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 4.dp),
    )
}

private fun subtitleTrackPrimaryLabel(track: SubtitleTrackDto, fallback: String): String {
    return track.language?.takeIf { it.isNotBlank() }
        ?: track.title?.takeIf { it.isNotBlank() }
        ?: fallback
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

private fun isGraphicSubtitleCodec(codec: String?): Boolean {
    val normalized = codec?.trim()?.lowercase()?.replace('-', '_') ?: return false
    return normalized.contains("hdmv_pgs") ||
        normalized == "pgs" ||
        normalized.contains("dvd") ||
        normalized.contains("vobsub") ||
        normalized.contains("dvb") ||
        normalized.contains("teletext") ||
        normalized.contains("xsub") ||
        normalized.contains("arib")
}

@Composable
private fun SubtitleSearchPanel(
    results: List<SubtitleSearchResultDto>,
    isSearching: Boolean,
    errorMessage: String?,
    downloadingIds: Set<String>,
    downloadedIds: Set<String>,
    onDownload: (SubtitleSearchResultDto) -> Unit,
    onClose: () -> Unit,
) {
    val firstItemFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearching, results.size) {
        if (!isSearching && results.isNotEmpty()) {
            kotlinx.coroutines.delay(200)
            try { firstItemFocusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    SidePanel(title = "Search Subtitles") {
        if (isSearching) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = LumiPrimary,
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Searching subtitles...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }
        } else if (errorMessage != null) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Red.copy(alpha = 0.8f),
                )
            }
        } else if (results.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No subtitles found",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.5f),
                )
            }
        } else {
            results.forEachIndexed { index, subtitle ->
                val isDownloading = downloadingIds.contains(subtitle.id)
                val isDownloaded = downloadedIds.contains(subtitle.id)

                val label = buildString {
                    append(subtitle.languageName)
                    append(" · ${subtitle.format.uppercase()}")
                    if (subtitle.isHashMatch == true) append(" ★")
                }
                val detail = buildString {
                    append(subtitle.title)
                    if (subtitle.release != null) append(" [${subtitle.release}]")
                }

                val statusDetail = when {
                    isDownloaded -> "Downloaded"
                    isDownloading -> "Downloading..."
                    else -> detail
                }

                PanelItem(
                    label = label,
                    detail = statusDetail,
                    isSelected = isDownloaded,
                    onClick = {
                        if (!isDownloading && !isDownloaded) {
                            onDownload(subtitle)
                        }
                    },
                    focusRequester = if (index == 0) firstItemFocusRequester else null,
                )
            }
        }
    }
}

@Composable
private fun SpeedPanel(
    currentSpeed: Float,
    onSelect: (Float) -> Unit,
) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    val firstItemFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        try { firstItemFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    SidePanel(title = "Playback Speed") {
        speeds.forEachIndexed { index, speed ->
            PanelItem(
                label = if (speed == 1.0f) "Normal (1x)" else "${speed}x",
                detail = "",
                isSelected = speed == currentSpeed,
                onClick = { onSelect(speed) },
                focusRequester = if (index == 0) firstItemFocusRequester else null,
            )
        }
    }
}

@Composable
private fun QualityPanel(
    options: List<PlaybackQualityOptionDto>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val firstItemFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        try { firstItemFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    SidePanel(title = "Quality") {
        options.forEachIndexed { index, quality ->
            PanelItem(
                label = quality.label,
                detail = "",
                isSelected = index == selectedIndex,
                onClick = { onSelect(index) },
                focusRequester = if (index == 0) firstItemFocusRequester else null,
            )
        }
    }
}

@Composable
private fun SidePanel(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .width(320.dp)
            .fillMaxHeight()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.85f),
                        Color.Black.copy(alpha = 0.92f),
                    )
                )
            )
            .onPreviewKeyEvent { keyEvent ->
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> true
                    else -> false
                }
            }
            .focusGroup()
            .padding(24.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
        ) {
            content()
        }
    }
}

@Composable
private fun PanelItem(
    label: String,
    detail: String,
    badges: List<String> = emptyList(),
    isSelected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var isFocused by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        isSelected -> LumiPrimary.copy(alpha = 0.3f)
                        isFocused -> Color.White.copy(alpha = 0.1f)
                        else -> Color.Transparent
                    }
                )
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) {
                        if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) onClick()
                        true
                    } else false
                }
                .onFocusChanged { isFocused = it.isFocused }
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .focusable()
                .semantics { contentDescription = "player_panel_item_${label.hashCode()}" }
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = LumiPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isSelected) LumiPrimary else Color.White,
                )
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.5f),
                    )
                }
            }

            badges.forEach { badge ->
                Spacer(modifier = Modifier.width(8.dp))
                PanelBadge(text = badge, selected = isSelected)
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 8.dp),
            thickness = 0.5.dp,
            color = Color.White.copy(alpha = 0.06f),
        )
    }
}

@Composable
private fun PanelBadge(text: String, selected: Boolean) {
    val color = if (selected) LumiPrimary else Color.White.copy(alpha = 0.62f)
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.14f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

// ==========================================
// ==========================================

fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
