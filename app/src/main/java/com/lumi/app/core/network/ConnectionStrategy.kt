package com.lumi.app.core.network

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

sealed class ConnectionMode {
    data class Direct(val url: String) : ConnectionMode()
    data object Disconnected : ConnectionMode()
}

data class ConnectionResult(
    val mode: ConnectionMode,
    val message: String,
) {
    val isConnected: Boolean get() = mode !is ConnectionMode.Disconnected
}

data class ProbeConfig(
    val requestTimeoutSec: Long = 2L,
    val retryCount: Int = 3,
    val retryDelayMs: Long = 500L,
    val failConfirmRounds: Int = 2,
    val recoveryConfirmCount: Int = 2,
    val monitorIntervalMs: Long = 30_000L,
    val monitorRetryCount: Int = 2,
)

@Singleton
class ConnectionStrategy @Inject constructor(
    @ApplicationContext private val appContext: Context,
) {
    private val _currentMode = MutableStateFlow<ConnectionMode>(ConnectionMode.Disconnected)
    val currentMode: StateFlow<ConnectionMode> = _currentMode.asStateFlow()

    private val _statusMessage = MutableStateFlow("")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _isProbing = MutableStateFlow(false)
    val isProbing: StateFlow<Boolean> = _isProbing.asStateFlow()

    var probeConfig = ProbeConfig()
    var onModeChanged: ((ConnectionMode) -> Unit)? = null

    @Volatile
    var cachedDeviceId: String? = null

    private var savedServerUrl: String = ""
    private var monitorJob: kotlinx.coroutines.Job? = null
    private val monitorScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val generation = AtomicLong(0)
    private val json = Json { ignoreUnknownKeys = true }

    private var hasEverConnected: Boolean
        get() = appContext.getSharedPreferences("com.lumi.connection", Context.MODE_PRIVATE)
            .getBoolean("hasEverConnected", false)
        set(value) {
            appContext.getSharedPreferences("com.lumi.connection", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("hasEverConnected", value)
                .apply()
        }

    suspend fun detectBestConnection(serverUrl: String): ConnectionResult = withContext(Dispatchers.IO) {
        val startGeneration = generation.get()
        savedServerUrl = serverUrl
        _isProbing.value = true
        _statusMessage.value = "Connecting to server..."

        try {
            if (probeWithRetry(serverUrl, probeConfig.retryCount)) {
                if (generation.get() != startGeneration) return@withContext staleConnectionResult()
                val mode = ConnectionMode.Direct(serverUrl)
                _currentMode.value = mode
                _statusMessage.value = ""
                hasEverConnected = true
                startConnectionMonitor()
                ConnectionResult(mode = mode, message = "Connected")
            } else {
                if (generation.get() != startGeneration) return@withContext staleConnectionResult()
                _currentMode.value = ConnectionMode.Disconnected
                _statusMessage.value = if (hasEverConnected) {
                    "The server is not reachable. Check the address and network connection."
                } else {
                    "Could not reach the server. Make sure this device can access the configured server URL."
                }
                ConnectionResult(mode = ConnectionMode.Disconnected, message = _statusMessage.value)
            }
        } finally {
            if (generation.get() == startGeneration) {
                _isProbing.value = false
            }
        }
    }

    fun requestImmediateCheck() {
        if (_isProbing.value || savedServerUrl.isBlank()) return
        monitorScope.launch {
            detectBestConnection(savedServerUrl)
        }
    }

    fun stopMonitor() {
        val job = monitorJob ?: return
        monitorJob = null
        monitorScope.launch { job.cancelAndJoin() }
    }

    fun reset() {
        generation.incrementAndGet()
        monitorJob?.cancel()
        monitorJob = null
        _currentMode.value = ConnectionMode.Disconnected
        _statusMessage.value = ""
        _isProbing.value = false
    }

    private fun startConnectionMonitor() {
        monitorJob?.cancel()
        monitorJob = monitorScope.launch {
            val monitorGeneration = generation.get()
            var failCount = 0
            var recoveryCount = 0

            while (isActive) {
                delay(probeConfig.monitorIntervalMs)
                if (!isActive || generation.get() != monitorGeneration) break

                val reachable = probeWithRetry(savedServerUrl, probeConfig.monitorRetryCount)
                if (!isActive || generation.get() != monitorGeneration) break

                if (reachable) {
                    failCount = 0
                    recoveryCount++
                    if (_currentMode.value is ConnectionMode.Disconnected &&
                        recoveryCount >= probeConfig.recoveryConfirmCount
                    ) {
                        val mode = ConnectionMode.Direct(savedServerUrl)
                        _currentMode.value = mode
                        _statusMessage.value = ""
                        onModeChanged?.invoke(mode)
                        recoveryCount = 0
                    }
                } else {
                    recoveryCount = 0
                    failCount++
                    if (_currentMode.value is ConnectionMode.Direct &&
                        failCount >= probeConfig.failConfirmRounds
                    ) {
                        val mode = ConnectionMode.Disconnected
                        _currentMode.value = mode
                        _statusMessage.value = "The server is not reachable."
                        onModeChanged?.invoke(mode)
                        failCount = 0
                    }
                }
            }
        }
    }

    private suspend fun probeWithRetry(url: String, retryCount: Int): Boolean {
        repeat(retryCount) { attempt ->
            if (probeServer(url)) return true
            if (attempt < retryCount - 1) {
                delay(probeConfig.retryDelayMs)
            }
        }
        return false
    }

    private fun probeServer(url: String): Boolean {
        return try {
            val response = buildProbeClient()
                .newCall(
                    Request.Builder()
                        .url("${url.trimEnd('/')}/health")
                        .get()
                        .build()
                )
                .execute()
            response.use {
                if (!it.isSuccessful) return false
                val body = it.body?.string() ?: return false
                val jsonObj = try { json.parseToJsonElement(body) as? JsonObject } catch (_: Exception) { null }
                if (jsonObj != null) {
                    return jsonObj["status"]?.jsonPrimitive?.content == "ok"
                }
                body.trim().equals("OK", ignoreCase = true)
            }
        } catch (e: Exception) {
            Log.d(TAG, "Probe failed for $url: ${e.message}")
            false
        }
    }

    private fun buildProbeClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(probeConfig.requestTimeoutSec, TimeUnit.SECONDS)
        .readTimeout(probeConfig.requestTimeoutSec, TimeUnit.SECONDS)
        .writeTimeout(probeConfig.requestTimeoutSec, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private fun staleConnectionResult(): ConnectionResult =
        ConnectionResult(ConnectionMode.Disconnected, "")

    companion object {
        private const val TAG = "ConnectionStrategy"
    }
}
