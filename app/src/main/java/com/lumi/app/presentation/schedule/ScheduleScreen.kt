package com.lumi.app.presentation.schedule

import android.view.KeyEvent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.lumi.app.R
import com.lumi.app.data.remote.dto.EpgProgramDto
import com.lumi.app.data.remote.dto.LiveTvChannelDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.common.TvScrollOptimized
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiCardBorderFocused
import com.lumi.app.presentation.theme.LumiOnSurface
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiSurfaceHigh
import com.lumi.app.presentation.theme.LumiSurfaceVariant
import com.lumi.app.presentation.theme.SidebarActiveIcon
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ScheduleScreen(
    onNavigateBack: () -> Unit,
    viewModel: ScheduleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    when {
        state.isLoading && state.channels.isEmpty() -> LoadingScreen()
        state.errorMessage != null && state.channels.isEmpty() -> {
            ErrorScreen(
                message = state.errorMessage ?: "",
                onRetry = viewModel::loadChannels,
            )
        }
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LumiBackground)
                    .semantics { contentDescription = "Schedule" },
            ) {
                ScheduleHeader(
                    selectedDate = state.selectedDate,
                    onDateSelect = viewModel::selectDate,
                )

                if (state.isLoadingEpg) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = SidebarActiveIcon)
                    }
                } else {
                    TvScrollOptimized(enableRowLevelScroll = false) { scrollModifier ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().then(scrollModifier),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(
                            items = state.channels,
                            key = { it.id },
                        ) { channel ->
                            ChannelProgramRow(
                                channel = channel,
                                logoUrl = viewModel.getLogoUrl(channel),
                                programs = state.channelPrograms[channel.id] ?: emptyList(),
                                isSelected = state.selectedChannel?.id == channel.id,
                                onClick = { viewModel.selectChannel(channel) },
                            )
                        }
                    }
                    } // TvScrollOptimized
                }
            }
        }
    }
}

@Composable
private fun ScheduleHeader(
    selectedDate: LocalDate,
    onDateSelect: (LocalDate) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.schedule),
            style = MaterialTheme.typography.headlineMedium,
            color = LumiOnSurface,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.width(24.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val dates = getAvailableDates()
            items(dates) { date ->
                val label = when {
                    date == LocalDate.now() -> stringResource(R.string.today)
                    date == LocalDate.now().plusDays(1) -> stringResource(R.string.tomorrow)
                    else -> date.format(DateTimeFormatter.ofPattern("MM/dd"))
                }
                DateChip(
                    label = label,
                    isSelected = date == selectedDate,
                    onClick = { onDateSelect(date) },
                )
            }
        }
    }
}

@Composable
private fun DateChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "date-chip-scale",
    )

    val bgColor = when {
        isSelected -> SidebarActiveIcon.copy(alpha = 0.2f)
        isFocused -> LumiSurfaceHigh
        else -> LumiSurfaceVariant
    }
    val textColor = when {
        isSelected -> SidebarActiveIcon
        isFocused -> LumiOnSurface
        else -> LumiOnSurfaceVariant
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor, RoundedCornerShape(16.dp))
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(16.dp))
                else Modifier
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .semantics { contentDescription = "schedule_date_${label.hashCode()}" }
            .clickable(onClick = onClick)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) { onClick(); true } else false
            }
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun ChannelProgramRow(
    channel: LiveTvChannelDto,
    logoUrl: String?,
    programs: List<EpgProgramDto>,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "program-row-scale",
    )

    val bgColor = when {
        isFocused -> LumiSurfaceHigh
        isSelected -> LumiSurfaceVariant
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor, RoundedCornerShape(8.dp))
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                     keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) { onClick(); true } else false
            }
            .semantics { contentDescription = "program" }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(LumiSurfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (logoUrl != null) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = channel.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text(
                    text = channel.name.take(2),
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiOnSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.width(120.dp)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (channel.channelNumber != null) {
                Text(
                    text = "CH ${channel.channelNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LumiOnSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (programs.isEmpty()) {
            Text(
                text = stringResource(R.string.no_programs),
                style = MaterialTheme.typography.bodySmall,
                color = LumiOnSurfaceVariant.copy(alpha = 0.5f),
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(programs) { program ->
                    ProgramChip(program = program)
                }
            }
        }
    }
}

@Composable
private fun ProgramChip(program: EpgProgramDto) {
    val isLive = program.isLive

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(
                if (isLive) SidebarActiveIcon.copy(alpha = 0.15f)
                else LumiSurfaceVariant,
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (isLive) {
            Icon(
                Icons.Default.FiberManualRecord,
                contentDescription = null,
                tint = Color.Red,
                modifier = Modifier.size(8.dp),
            )
        }
        val timeRange = formatTimeRange(program.startTime, program.endTime)
        Text(
            text = timeRange,
            style = MaterialTheme.typography.labelSmall,
            color = if (isLive) SidebarActiveIcon else LumiOnSurfaceVariant,
            fontSize = 10.sp,
        )
        Text(
            text = program.title,
            style = MaterialTheme.typography.labelSmall,
            color = if (isLive) LumiOnSurface else LumiOnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp),
        )
    }
}

private fun formatTimeRange(start: String, end: String): String {
    val startTime = start.substringAfter("T").take(5)
    val endTime = end.substringAfter("T").take(5)
    return "$startTime-$endTime"
}
