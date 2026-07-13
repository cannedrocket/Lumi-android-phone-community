package com.lumi.app.presentation.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.lumi.app.data.remote.api.CastApi
import com.lumi.app.data.remote.api.CastDeviceDto
import com.lumi.app.data.remote.api.CastStatusDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

// ================================================================
// Cast Session ViewModel
// ================================================================

data class CastSessionState(
    val castingDeviceId: String? = null,
    val castingDeviceName: String? = null,
    val status: CastStatusDto? = null,
    val devices: List<CastDeviceDto> = emptyList(),
    val isSearching: Boolean = false,
)

@Singleton
class CastSessionController @Inject constructor(
    private val castApi: CastApi,
) {

    private val _state = MutableStateFlow(CastSessionState())
    val state: StateFlow<CastSessionState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var discoveryJob: Job? = null
    private var statusPollJob: Job? = null

    val isCasting: Boolean get() = _state.value.castingDeviceId != null

    fun startDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = scope.launch {
            _state.update { it.copy(isSearching = true) }
            try {
                castApi.startDiscovery()
            } catch (_: Exception) { }
            var tick = 0L
            while (isActive) {
                try {
                    val devices = castApi.getDevices()
                    _state.update { it.copy(devices = devices, isSearching = false) }
                } catch (_: Exception) { }
                delay(3000)
                tick++
            }
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        scope.launch {
            try { castApi.stopDiscovery() } catch (_: Exception) { }
        }
    }

    fun refreshDevices() {
        scope.launch {
            _state.update { it.copy(isSearching = true) }
            try {
                castApi.startDiscovery()
                val devices = castApi.getDevices()
                _state.update { it.copy(devices = devices, isSearching = false) }
            } catch (_: Exception) {
                _state.update { it.copy(isSearching = false) }
            }
        }
    }

    fun startCasting(
        device: CastDeviceDto,
        mediaFileId: String,
        startPosition: Double,
        audioTrack: Int? = null,
        subtitleTrack: Int? = null,
        subtitleDelay: Double? = null,
    ) {
        scope.launch {
            try {
                castApi.play(
                    deviceId = device.id,
                    mediaFileId = mediaFileId,
                    startPosition = startPosition,
                    audioTrack = audioTrack,
                    subtitleTrack = subtitleTrack,
                    subtitleDelay = subtitleDelay,
                )
                _state.update {
                    it.copy(
                        castingDeviceId = device.id,
                        castingDeviceName = device.name,
                        status = CastStatusDto(state = "loading", position = startPosition)
                    )
                }
                startStatusPolling()
            } catch (_: Exception) { }
        }
    }

    fun stopCasting() {
        val deviceId = _state.value.castingDeviceId ?: return
        scope.launch {
            try {
                castApi.stop(deviceId)
            } catch (_: Exception) { }
            statusPollJob?.cancel()
            _state.update {
                it.copy(castingDeviceId = null, castingDeviceName = null, status = null)
            }
        }
    }

    private fun startStatusPolling() {
        statusPollJob?.cancel()
        statusPollJob = scope.launch {
            while (isActive) {
                val deviceId = _state.value.castingDeviceId ?: break
                try {
                    val s = castApi.getStatus(deviceId)
                    _state.update { it.copy(status = s) }
                } catch (_: Exception) { }
                delay(2000)
            }
        }
    }
}

@HiltViewModel
class CastSessionViewModel @Inject constructor(
    private val controller: CastSessionController,
) : ViewModel() {

    val state: StateFlow<CastSessionState> = controller.state
    val isCasting: Boolean get() = controller.isCasting

    fun startDiscovery() = controller.startDiscovery()

    fun stopDiscovery() = controller.stopDiscovery()

    fun refreshDevices() = controller.refreshDevices()

    fun startCasting(
        device: CastDeviceDto,
        mediaFileId: String,
        startPosition: Double,
        audioTrack: Int? = null,
        subtitleTrack: Int? = null,
        subtitleDelay: Double? = null,
    ) = controller.startCasting(
        device = device,
        mediaFileId = mediaFileId,
        startPosition = startPosition,
        audioTrack = audioTrack,
        subtitleTrack = subtitleTrack,
        subtitleDelay = subtitleDelay,
    )

    fun stopCasting() = controller.stopCasting()
}

// ================================================================
// ================================================================

@Composable
fun CastButton(
    mediaFileId: String,
    startPosition: Double = 0.0,
    audioTrack: Int? = null,
    subtitleTrack: Int? = null,
    subtitleDelay: Double? = null,
    modifier: Modifier = Modifier,
) {
    val castSession: CastSessionViewModel = hiltViewModel()
    val state by castSession.state.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    val isCasting = state.castingDeviceId != null

    GlassIconButton(
        icon = if (isCasting) Icons.Outlined.CastConnected else Icons.Outlined.Cast,
        contentDescription = if (isCasting) "Stop casting" else "Cast",
        isActive = isCasting,
        onClick = {
            if (isCasting) {
                castSession.stopCasting()
            } else {
                showDialog = true
            }
        },
        modifier = modifier,
    )

    if (showDialog) {
        CastDeviceDialogContent(
            castSession = castSession,
            mediaFileId = mediaFileId,
            startPosition = startPosition,
            audioTrack = audioTrack,
            subtitleTrack = subtitleTrack,
            subtitleDelay = subtitleDelay,
            onDismiss = { showDialog = false },
        )
    }
}

// ================================================================
// ================================================================

@Composable
fun CastDeviceDialogContent(
    castSession: CastSessionViewModel,
    mediaFileId: String,
    startPosition: Double,
    audioTrack: Int? = null,
    subtitleTrack: Int? = null,
    subtitleDelay: Double? = null,
    onDismiss: () -> Unit,
) {
    val state by castSession.state.collectAsState()

    LaunchedEffect(Unit) {
        castSession.startDiscovery()
    }
    DisposableEffect(Unit) {
        onDispose { castSession.stopDiscovery() }
    }

    AlertDialog(
        onDismissRequest = {
            onDismiss()
        },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Cast to Device",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = { castSession.refreshDevices() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (state.isSearching && state.devices.isEmpty()) {
                    searchingView()
                } else if (state.devices.isEmpty()) {
                    emptyView()
                } else {
                    if (state.isSearching) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Searching…", fontSize = 12.sp, color = Color.Gray)
                        }
                    }

                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(state.devices) { device ->
                            val isCasting = state.castingDeviceId == device.id
                            DeviceRow(
                                device = device,
                                isCasting = isCasting,
                                disabled = state.castingDeviceId != null && !isCasting,
                                onClick = {
                                    if (isCasting) {
                                        castSession.stopCasting()
                                    } else {
                                        castSession.startCasting(
                                            device = device,
                                            mediaFileId = mediaFileId,
                                            startPosition = startPosition,
                                            audioTrack = audioTrack,
                                            subtitleTrack = subtitleTrack,
                                            subtitleDelay = subtitleDelay,
                                        )
                                        onDismiss()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.semantics { contentDescription = "cast_device_done_button" },
            ) { Text("Done") }
        },
    )
}

// ================================================================
// ================================================================

@Composable
private fun searchingView() {
    Box(
        modifier = Modifier.fillMaxWidth().height(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(modifier = Modifier.size(32.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text("Searching for devices…", color = Color.Gray)
        }
    }
}

@Composable
private fun emptyView() {
    Box(
        modifier = Modifier.fillMaxWidth().height(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No Devices Found", fontWeight = FontWeight.Medium, color = Color.Gray)
            Text(
                "Make sure your device is on the same network.",
                fontSize = 12.sp,
                color = Color.Gray.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun DeviceRow(
    device: CastDeviceDto,
    isCasting: Boolean,
    disabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !disabled) { onClick() },
        color = if (isCasting) Color(0x2200BFFF) else Color(0x10FFFFFF),
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isCasting) Color(0x3300BFFF) else Color(0x15FFFFFF)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (device.protocol == "airplay") Icons.Outlined.Cast else Icons.Outlined.Tv,
                    contentDescription = null,
                    tint = if (isCasting) Color(0xFF00BFFF) else Color.Gray,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(device.protocol.uppercase())
                        if (device.model != null) append(" · ${device.model}")
                    },
                    fontSize = 12.sp,
                    color = Color.Gray,
                )
            }

            if (isCasting) {
                Text(
                    text = "Active",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF00BFFF),
                )
            }
        }
    }
}

// MutableStateFlow.update helper (added in kotlinx.coroutines 1.9+; fallback for earlier)
private inline fun <T> MutableStateFlow<T>.update(block: (T) -> T) {
    while (true) {
        val current = value
        val next = block(current)
        if (compareAndSet(current, next)) break
    }
}
