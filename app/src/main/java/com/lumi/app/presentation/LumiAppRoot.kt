package com.lumi.app.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.compose.rememberNavController
import com.lumi.app.core.config.DebugDefaults
import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.network.AuthInterceptor
import com.lumi.app.core.network.ConnectionMode
import com.lumi.app.core.network.ConnectionStrategy
import com.lumi.app.core.network.TrpcException
import com.lumi.app.core.storage.UserPreferences
import com.lumi.app.data.repository.AuthRepository
import com.lumi.app.data.repository.MediaLibraryRepository
import com.lumi.app.presentation.navigation.LumiNavGraph
import com.lumi.app.presentation.navigation.Screen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun LumiAppRoot(
    viewModel: AppRootViewModel = hiltViewModel(),
) {
    val startDestination by viewModel.startDestination.collectAsState()
    val hasAnime by viewModel.hasAnimeLibrary.collectAsState()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    val connectionMode by viewModel.connectionMode.collectAsState()
    val connectionMessage by viewModel.connectionMessage.collectAsState()
    val isProbing by viewModel.isProbing.collectAsState()
    val sessionExpiredEvent = viewModel.sessionExpiredEvent
    var currentRoute by remember { mutableStateOf<String?>(null) }

    Box {
        if (startDestination != null) {
            val navController = rememberNavController()

            LaunchedEffect(navController, startDestination) {
                currentRoute = navController.currentBackStackEntry?.destination?.route ?: startDestination
                navController.currentBackStackEntryFlow.collect { entry ->
                    currentRoute = entry.destination.route
                }
            }

            LaunchedEffect(navController) {
                sessionExpiredEvent.collect {
                    currentRoute = Screen.Login.route
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }

            LaunchedEffect(isLoggedIn) {
                viewModel.refreshLibraryAvailability(isLoggedIn)
            }

            LumiNavGraph(
                navController = navController,
                startDestination = startDestination!!,
                hasAnime = hasAnime,
            )
        }

        if (isLoggedIn &&
            currentRoute != null &&
            currentRoute != Screen.Login.route &&
            currentRoute != Screen.Register.route &&
            currentRoute != Screen.ServerConfig.route
        ) {
            ConnectionStatusBanner(
                isProbing = isProbing,
                connectionMode = connectionMode,
                statusMessage = connectionMessage,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun ConnectionStatusBanner(
    isProbing: Boolean,
    connectionMode: ConnectionMode,
    statusMessage: String,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = isProbing || (connectionMode is ConnectionMode.Disconnected && statusMessage.isNotEmpty()),
        modifier = modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp),
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
    ) {
        val bgColor = if (isProbing) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.errorContainer
        }
        val contentColor = if (isProbing) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onErrorContainer
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(bgColor)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (isProbing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = contentColor,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    text = statusMessage,
                    color = contentColor,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { contentDescription = "connection_status_message" },
                )
            }
        }
    }
}

@HiltViewModel
class AppRootViewModel @Inject constructor(
    private val userPreferences: UserPreferences,
    private val apiConfig: ApiConfig,
    private val authInterceptor: AuthInterceptor,
    private val authRepository: AuthRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val connectionStrategy: ConnectionStrategy,
) : ViewModel() {

    private val _startDestination = MutableStateFlow<String?>(null)
    val startDestination: StateFlow<String?> = _startDestination.asStateFlow()

    private val _hasAnimeLibrary = MutableStateFlow(false)
    val hasAnimeLibrary: StateFlow<Boolean> = _hasAnimeLibrary.asStateFlow()

    val isLoggedIn: StateFlow<Boolean> = userPreferences.isLoggedIn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val connectionMode: StateFlow<ConnectionMode> = connectionStrategy.currentMode
    val connectionMessage: StateFlow<String> = connectionStrategy.statusMessage
    val isProbing: StateFlow<Boolean> = connectionStrategy.isProbing
    val sessionExpiredEvent: SharedFlow<Unit> = authInterceptor.sessionExpiredEvent

    init {
        authInterceptor.tokenRefresher = authRepository.createTokenRefresher()

        viewModelScope.launch {
            sessionExpiredEvent.collect {
                connectionStrategy.stopMonitor()
                connectionStrategy.reset()
                _startDestination.value = Screen.Login.route
            }
        }

        viewModelScope.launch {
            val savedServerUrl = userPreferences.getServerUrl()
            val serverUrl = DebugDefaults.serverUrlOrDefault(savedServerUrl)
            if (!serverUrl.isNullOrBlank() && serverUrl != savedServerUrl) {
                userPreferences.saveServerUrl(serverUrl)
            }

            if (serverUrl.isNullOrBlank()) {
                _startDestination.value = Screen.ServerConfig.route
                return@launch
            }

            apiConfig.updateBaseUrl(serverUrl)

            val loggedIn = userPreferences.isLoggedIn.first()
            if (loggedIn && !verifySavedSession()) {
                handleSessionExpiredLocally()
                _startDestination.value = Screen.Login.route
                return@launch
            }

            _startDestination.value = if (loggedIn) {
                launchStartupChecks(serverUrl)
                Screen.Home.route
            } else {
                Screen.Login.route
            }
        }
    }

    private fun launchStartupChecks(serverUrl: String) {
        viewModelScope.launch {
            connectionStrategy.onModeChanged = { mode ->
                if (mode is ConnectionMode.Direct) {
                    apiConfig.updateBaseUrl(mode.url)
                }
            }
            connectionStrategy.cachedDeviceId = userPreferences.getDeviceId()
            connectionStrategy.detectBestConnection(serverUrl)
        }

        viewModelScope.launch {
            try {
                _hasAnimeLibrary.value = mediaLibraryRepository.hasAnimeLibrary()
            } catch (_: Exception) {
                // Library availability can refresh after the first successful API call.
            }
        }
    }

    private suspend fun verifySavedSession(): Boolean {
        return try {
            authRepository.getCurrentUser()
            userPreferences.isLoggedIn.first()
        } catch (_: TrpcException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun handleSessionExpiredLocally() {
        connectionStrategy.stopMonitor()
        connectionStrategy.reset()
        userPreferences.clearAuth()
    }

    fun refreshLibraryAvailability(isLoggedIn: Boolean) {
        if (!isLoggedIn) {
            _hasAnimeLibrary.value = false
            return
        }

        viewModelScope.launch {
            try {
                _hasAnimeLibrary.value = mediaLibraryRepository.hasAnimeLibrary()
            } catch (_: Exception) {
                // This refresh is opportunistic and should not interrupt navigation.
            }
        }
    }
}
