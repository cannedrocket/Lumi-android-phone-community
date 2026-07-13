package com.lumi.app.presentation.dvr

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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.DvrRecordingDto
import com.lumi.app.presentation.common.ErrorScreen
import com.lumi.app.presentation.common.LoadingScreen
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiCardBorderFocused
import com.lumi.app.presentation.theme.LumiOnSurface
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiSurfaceHigh
import com.lumi.app.presentation.theme.LumiSurfaceVariant
import com.lumi.app.presentation.theme.SidebarActiveIcon

@Composable
fun DvrScreen(
    onNavigateBack: () -> Unit,
    viewModel: DvrViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    when {
        state.isLoading && state.recordings.isEmpty() -> LoadingScreen()
        state.errorMessage != null && state.recordings.isEmpty() -> {
            ErrorScreen(
                message = state.errorMessage ?: "",
                onRetry = viewModel::loadRecordings,
            )
        }
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LumiBackground)
                    .semantics { contentDescription = "DVR" },
            ) {
                DvrHeader(status = state.dvrStatus)

                FilterRow(
                    currentFilter = state.currentFilter,
                    onFilterChange = viewModel::setFilter,
                )

                if (state.recordings.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.no_recordings),
                            style = MaterialTheme.typography.bodyLarge,
                            color = LumiOnSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(
                            items = state.recordings,
                            key = { it.id },
                        ) { recording ->
                            RecordingItem(
                                recording = recording,
                                onCancel = { viewModel.cancelRecording(recording.id) },
                                onDelete = { viewModel.deleteRecording(recording.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DvrHeader(status: com.lumi.app.data.remote.dto.DvrStatusDto?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            text = stringResource(R.string.dvr),
            style = MaterialTheme.typography.headlineMedium,
            color = LumiOnSurface,
            fontWeight = FontWeight.Bold,
        )

        if (status != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatusChip(
                    icon = Icons.Default.FiberManualRecord,
                    label = stringResource(R.string.dvr_active),
                    value = status.activeRecordings.toString(),
                    color = if (status.isRunning) Color.Green else Color.Gray,
                )
            }
        }
    }
}

@Composable
private fun StatusChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    color: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LumiSurfaceVariant, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.bodySmall,
            color = LumiOnSurface,
        )
    }
}

@Composable
private fun FilterRow(
    currentFilter: DvrFilter,
    onFilterChange: (DvrFilter) -> Unit,
) {
    LazyRow(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(DvrFilter.entries) { filter ->
            val label = when (filter) {
                DvrFilter.ALL -> stringResource(R.string.all_content)
                DvrFilter.SCHEDULED -> stringResource(R.string.scheduled)
                DvrFilter.RECORDING -> stringResource(R.string.recording)
                DvrFilter.COMPLETED -> stringResource(R.string.completed)
                DvrFilter.FAILED -> stringResource(R.string.failed)
            }
            DvrFilterChip(
                label = label,
                contentDescription = "dvr_filter_${filter.name.lowercase()}",
                isSelected = currentFilter == filter,
                onClick = { onFilterChange(filter) },
            )
        }
    }
}

@Composable
private fun DvrFilterChip(
    label: String,
    contentDescription: String,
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
        label = "dvr-filter-chip-scale",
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
            .semantics { this.contentDescription = contentDescription }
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
private fun RecordingItem(
    recording: DvrRecordingDto,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = if (isFocused) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "recording-item-scale",
    )

    val statusColor = when (recording.status) {
        "RECORDING" -> Color.Red
        "SCHEDULED" -> SidebarActiveIcon
        "COMPLETED" -> Color.Green
        "FAILED" -> Color(0xFFFF6B6B)
        "CANCELLED" -> Color.Gray
        else -> LumiOnSurfaceVariant
    }
    val statusIcon = when (recording.status) {
        "RECORDING" -> Icons.Default.FiberManualRecord
        "SCHEDULED" -> Icons.Default.Schedule
        "COMPLETED" -> Icons.Default.CheckCircle
        "FAILED" -> Icons.Default.Error
        "CANCELLED" -> Icons.Default.Cancel
        else -> Icons.Default.Info
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isFocused) LumiSurfaceHigh else LumiSurfaceVariant,
                RoundedCornerShape(8.dp),
            )
            .then(
                if (isFocused) Modifier.border(1.dp, LumiCardBorderFocused, RoundedCornerShape(8.dp))
                else Modifier
            )
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onCancel() }
            .semantics { contentDescription = "recording" }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            statusIcon,
            contentDescription = recording.status,
            tint = statusColor,
            modifier = Modifier.size(20.dp),
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = recording.name,
                style = MaterialTheme.typography.bodyMedium,
                color = LumiOnSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = recording.channelName,
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant,
                )
                Text(
                    text = "·",
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant,
                )
                Text(
                    text = formatScheduleTime(recording.scheduledStart),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurfaceVariant,
                )
            }
        }

        Text(
            text = recording.status,
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            fontWeight = FontWeight.Medium,
        )

        recording.fileSize?.let { size ->
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = formatFileSize(size),
                style = MaterialTheme.typography.labelSmall,
                color = LumiOnSurfaceVariant,
            )
        }
    }
}

private fun formatScheduleTime(isoTime: String): String {
    return isoTime.substringAfter("T").take(5)
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1_073_741_824 -> String.format("%.1f GB", bytes / 1_073_741_824.0)
        bytes >= 1_048_576 -> String.format("%.0f MB", bytes / 1_048_576.0)
        else -> String.format("%.0f KB", bytes / 1024.0)
    }
}
