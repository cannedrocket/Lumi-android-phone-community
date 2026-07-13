package com.lumi.app.presentation.player

import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumi.app.core.util.getEpisodeDisplayTitle
import com.lumi.app.data.remote.dto.NextEpisodeDto
import com.lumi.app.presentation.common.LumiImage
import com.lumi.app.presentation.common.LumiImagePlaceholderKind
import com.lumi.app.presentation.theme.*

@Composable
fun UpNextOverlay(
    nextEpisode: NextEpisodeDto,
    countdown: Int,
    onPlayNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val playFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        playFocusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Card(
            modifier = Modifier
                .width(420.dp)
                .semantics {
                    contentDescription = "player_up_next_overlay;nextEpisode=${nextEpisode.id};countdown=$countdown"
                },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.Black.copy(alpha = 0.85f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LumiImage(
                    model = nextEpisode.stillPath,
                    contentDescription = nextEpisode.title,
                    placeholderKind = LumiImagePlaceholderKind.THUMBNAIL,
                    modifier = Modifier
                        .width(140.dp)
                        .height(80.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                    iconSize = 34.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Playing in ${formatCountdown(countdown)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f),
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val episodeLabel = buildString {
                        nextEpisode.seasonNumber?.let { append("S$it") }
                        nextEpisode.episodeNumber?.let {
                            if (isNotEmpty()) append(":")
                            append("E$it")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (episodeLabel.isNotBlank()) {
                            Text(
                                text = episodeLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.7f),
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = getEpisodeDisplayTitle(nextEpisode.title, nextEpisode.seasonNumber, nextEpisode.episodeNumber, nextEpisode.showTitle),
                            style = MaterialTheme.typography.titleSmall,
                            color = LumiOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        var playFocused by remember { mutableStateOf(false) }
                        val playScale by animateFloatAsState(
                            targetValue = if (playFocused) 1.05f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "upnext-play-scale",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .focusRequester(playFocusRequester)
                                .semantics { contentDescription = "next_episode" }
                                .onFocusChanged { playFocused = it.isFocused }
                                .focusable()
                                .graphicsLayer { scaleX = playScale; scaleY = playScale }
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (playFocused) Color.White else Color.White.copy(alpha = 0.9f))
                                .onPreviewKeyEvent {
                                    if (it.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER &&
                                        it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                                    ) {
                                        onPlayNext()
                                        true
                                    } else false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Play Now",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        var closeFocused by remember { mutableStateOf(false) }
                        val closeScale by animateFloatAsState(
                            targetValue = if (closeFocused) 1.1f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "upnext-close-scale",
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .onFocusChanged { closeFocused = it.isFocused }
                                .focusable()
                                .graphicsLayer { scaleX = closeScale; scaleY = closeScale }
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (closeFocused) Color.White.copy(alpha = 0.2f)
                                    else Color.White.copy(alpha = 0.1f)
                                )
                                .onPreviewKeyEvent {
                                    if (it.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER &&
                                        it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                                    ) {
                                        onDismiss()
                                        true
                                    } else false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = if (closeFocused) Color.White else Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatCountdown(seconds: Int): String {
    val secs = seconds.coerceAtLeast(0)
    return if (secs >= 60) {
        val mins = secs / 60
        val rem = secs % 60
        "$mins:${rem.toString().padStart(2, '0')}"
    } else {
        "$secs"
    }
}
