package com.lumi.app.presentation.offline

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lumi.app.R
import com.lumi.app.data.remote.dto.OfflineDownloadItemDto
import com.lumi.app.data.repository.LocalOfflineDownloadState
import com.lumi.app.data.repository.LocalOfflineDownloadStatus
import com.lumi.app.presentation.theme.LumiPrimary

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun OfflineDownloadsScreen(
    onNavigateBack: () -> Unit,
    viewModel: OfflineDownloadsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val completedMessage = state.completedTitle?.let {
        stringResource(R.string.download_complete_message, it)
    }

    LaunchedEffect(completedMessage) {
        if (completedMessage != null) {
            snackbarHostState.showSnackbar(completedMessage)
            viewModel.clearCompletionMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.offline_files)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "offline_downloads_screen" }
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.kind == "conversion",
                    onClick = { viewModel.setKind("conversion") },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) { Text(stringResource(R.string.converted_files)) }
                SegmentedButton(
                    selected = state.kind == "dvr",
                    onClick = { viewModel.setKind("dvr") },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) { Text(stringResource(R.string.dvr_files)) }
            }

            when {
                state.isLoading && state.items.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = LumiPrimary)
                    }
                }
                state.items.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.no_offline_files))
                    }
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.items, key = { it.id }) { item ->
                            OfflineDownloadCard(
                                item = item,
                                localState = state.downloadStates[item.localDownloadKey()] ?: LocalOfflineDownloadState(),
                                onDownload = { viewModel.download(item) },
                                onCancel = { viewModel.cancelDownload(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineDownloadCard(
    item: OfflineDownloadItemDto,
    localState: LocalOfflineDownloadState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    val isActive = localState.status == LocalOfflineDownloadStatus.Queued ||
        localState.status == LocalOfflineDownloadStatus.Downloading ||
        localState.status == LocalOfflineDownloadStatus.Paused
    val isCompleted = localState.status == LocalOfflineDownloadStatus.Completed

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = if (item.kind == "conversion") Icons.Default.Movie else Icons.Default.RadioButtonChecked,
                    contentDescription = null,
                    tint = LumiPrimary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, fontWeight = FontWeight.SemiBold)
                    Text(
                        listOfNotNull(
                            item.subtitle,
                            statusLabel(item.status, localState.status),
                            item.size?.let { formatBytes(it) },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when {
                    isActive -> {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    }
                    isCompleted -> {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.download_status_completed),
                            tint = LumiPrimary,
                        )
                    }
                    else -> {
                        IconButton(onClick = onDownload, enabled = item.downloadReady && item.downloadUrl != null) {
                            Icon(Icons.Default.Download, contentDescription = stringResource(R.string.download))
                        }
                    }
                }
            }

            if (isActive) {
                val progress = localState.progress
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = LumiPrimary,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = LumiPrimary,
                        )
                    }
                    Text(
                        downloadProgressText(localState),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun statusLabel(remoteStatus: String, localStatus: LocalOfflineDownloadStatus): String =
    when (localStatus) {
        LocalOfflineDownloadStatus.Queued -> stringResource(R.string.download_status_queued)
        LocalOfflineDownloadStatus.Downloading -> stringResource(R.string.download_status_downloading)
        LocalOfflineDownloadStatus.Paused -> stringResource(R.string.download_status_paused)
        LocalOfflineDownloadStatus.Completed -> stringResource(R.string.download_status_completed)
        LocalOfflineDownloadStatus.Failed -> stringResource(R.string.download_status_failed)
        LocalOfflineDownloadStatus.Idle -> when (remoteStatus) {
            "ready" -> stringResource(R.string.download_status_ready)
            "processing" -> stringResource(R.string.download_status_processing)
            else -> stringResource(R.string.download_status_unavailable)
        }
    }

private fun downloadProgressText(state: LocalOfflineDownloadState): String {
    val total = state.totalBytes
    return if (total != null && total > 0) {
        "${formatBytes(state.bytesDownloaded)} / ${formatBytes(total)}"
    } else {
        formatBytes(state.bytesDownloaded)
    }
}

private fun formatBytes(bytes: Long): String {
    val units = listOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return "%.1f %s".format(value, units[index])
}
