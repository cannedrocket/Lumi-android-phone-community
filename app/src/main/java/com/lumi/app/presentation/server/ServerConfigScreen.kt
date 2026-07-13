package com.lumi.app.presentation.server

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.R
import com.lumi.app.core.config.DebugDefaults
import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.network.DiscoveredServer
import com.lumi.app.core.network.ServerDiscoveryService
import com.lumi.app.core.network.TrpcClient
import com.lumi.app.core.storage.UserPreferences
import com.lumi.app.core.util.normalizeUrl
import com.lumi.app.presentation.theme.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun ServerConfigScreen(
    onConfigured: () -> Unit,
    viewModel: ServerConfigViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val discoveredServers by viewModel.discoveredServers.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()

    DisposableEffect(Unit) {
        viewModel.startDiscovery()
        onDispose { viewModel.stopDiscovery() }
    }

    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) onConfigured()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "server_config_screen" },
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .padding(32.dp),
            colors = CardDefaults.cardColors(
                containerColor = LumiSurfaceVariant,
            ),
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(
                    text = "LUMI",
                    style = MaterialTheme.typography.displayMedium,
                    color = LumiPrimary,
                )

                Text(
                    text = stringResource(R.string.server_config),
                    style = MaterialTheme.typography.headlineMedium,
                    color = LumiOnSurface,
                )

                DiscoveredServersSection(
                    servers = discoveredServers,
                    isDiscovering = isDiscovering,
                    isConnecting = state.isConnecting,
                    onServerSelected = { server -> viewModel.connectToDiscovered(server) },
                    onRefresh = { viewModel.startDiscovery() },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = LumiOnSurface.copy(alpha = 0.2f),
                    )
                    Text(
                        text = stringResource(R.string.or_enter_manually),
                        modifier = Modifier.padding(horizontal = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiOnSurface.copy(alpha = 0.5f),
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = LumiOnSurface.copy(alpha = 0.2f),
                    )
                }

                OutlinedTextField(
                    value = state.serverUrl,
                    onValueChange = { viewModel.updateUrl(it) },
                    label = { Text(stringResource(R.string.server_address)) },
                    placeholder = { Text(stringResource(R.string.server_address_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "server_config_url" },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { viewModel.connect() },
                    ),
                    isError = state.errorMessage != null,
                    enabled = !state.isConnecting,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LumiPrimary,
                        cursorColor = LumiPrimary,
                    ),
                )

                if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage!!,
                        color = LumiError,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }

                Button(
                    onClick = { viewModel.connect() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "server_config_connect" },
                    enabled = state.serverUrl.isNotBlank() && !state.isConnecting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LumiPrimary,
                    ),
                ) {
                    if (state.isConnecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = LumiOnPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.connecting))
                    } else {
                        Text(stringResource(R.string.connect))
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveredServersSection(
    servers: List<DiscoveredServer>,
    isDiscovering: Boolean,
    isConnecting: Boolean,
    onServerSelected: (DiscoveredServer) -> Unit,
    onRefresh: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Wifi,
                    contentDescription = null,
                    tint = LumiPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.discovered_servers),
                    style = MaterialTheme.typography.titleSmall,
                    color = LumiOnSurface,
                )
            }

            if (isDiscovering) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = LumiPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.scanning_network),
                        style = MaterialTheme.typography.bodySmall,
                        color = LumiOnSurface.copy(alpha = 0.6f),
                    )
                }
            } else {
                TextButton(
                    onClick = onRefresh,
                    modifier = Modifier.semantics { contentDescription = "server_discovery_retry_button" },
                ) {
                    Text(
                        text = stringResource(R.string.retry),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        AnimatedContent(
            targetState = servers.isEmpty() && !isDiscovering,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "discovery_content",
        ) { isEmpty ->
            if (isEmpty) {
                Text(
                    text = stringResource(R.string.no_servers_found),
                    style = MaterialTheme.typography.bodySmall,
                    color = LumiOnSurface.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    textAlign = TextAlign.Center,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    servers.forEach { server ->
                        DiscoveredServerCard(
                            server = server,
                            enabled = !isConnecting,
                            onClick = { onServerSelected(server) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveredServerCard(
    server: DiscoveredServer,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onClick() },
        color = LumiSurface,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Dns,
                contentDescription = null,
                tint = LumiPrimary,
                modifier = Modifier.size(32.dp),
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = server.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = LumiOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = server.url,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = LumiOnSurface.copy(alpha = 0.6f),
                )
            }

            Text(
                text = "→",
                style = MaterialTheme.typography.titleLarge,
                color = LumiPrimary.copy(alpha = 0.7f),
            )
        }
    }
}

data class ServerConfigState(
    val serverUrl: String = DebugDefaults.serverUrl,
    val isConnecting: Boolean = false,
    val isSuccess: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class ServerConfigViewModel @Inject constructor(
    private val apiConfig: ApiConfig,
    private val trpcClient: TrpcClient,
    private val userPreferences: UserPreferences,
    private val discoveryService: ServerDiscoveryService,
) : ViewModel() {

    private val _state = MutableStateFlow(ServerConfigState())
    val state: StateFlow<ServerConfigState> = _state.asStateFlow()

    val discoveredServers: StateFlow<List<DiscoveredServer>> = discoveryService.discoveredServers

    val isDiscovering: StateFlow<Boolean> = discoveryService.isDiscovering

    fun updateUrl(url: String) {
        _state.value = _state.value.copy(serverUrl = url, errorMessage = null)
    }

    fun startDiscovery() {
        discoveryService.startDiscovery()
    }

    fun stopDiscovery() {
        discoveryService.stopDiscovery()
    }

    fun connectToDiscovered(server: DiscoveredServer) {
        _state.value = _state.value.copy(serverUrl = server.url, errorMessage = null)
        connectToUrl(server.url)
    }

    fun connect() {
        val url = _state.value.serverUrl.normalizeUrl()

        if (url.isBlank() || !url.startsWith("http")) {
            _state.value = _state.value.copy(errorMessage = "Invalid server address")
            return
        }

        connectToUrl(url)
    }

    private fun connectToUrl(url: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isConnecting = true, errorMessage = null)

            try {
                apiConfig.updateBaseUrl(url)

                val isHealthy = trpcClient.healthCheck()

                if (isHealthy) {
                    userPreferences.saveServerUrl(url)
                    _state.value = _state.value.copy(isConnecting = false, isSuccess = true)
                } else {
                    _state.value = _state.value.copy(
                        isConnecting = false,
                        errorMessage = "Unexpected server response. Check that the address is correct."
                    )
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isConnecting = false,
                    errorMessage = "Connection failed: ${e.message?.take(100)}"
                )
            }
        }
    }
}
