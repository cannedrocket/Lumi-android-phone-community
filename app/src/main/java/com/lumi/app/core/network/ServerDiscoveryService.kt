package com.lumi.app.core.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import com.lumi.app.core.config.AppiumDiscoveryServerOverride
import com.lumi.app.core.config.AppiumTestOverrides
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

data class DiscoveredServer(
    val name: String,
    val host: String,
    val port: Int,
    val version: String = "1",
) {
    val url: String
        get() = if (host.contains(":") && !host.startsWith("["))
            "http://[$host]:$port" else "http://$host:$port"
}

@Singleton
class ServerDiscoveryService @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        private const val TAG = "ServerDiscovery"

        private const val SERVICE_TYPE = "_lumi-server._tcp."

        private const val DISCOVERY_TIMEOUT_S = 8L
    }

    private val nsdManager: NsdManager by lazy {
        context.getSystemService(Context.NSD_SERVICE) as NsdManager
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _discoveredServers = MutableStateFlow<List<DiscoveredServer>>(emptyList())

    val discoveredServers: StateFlow<List<DiscoveredServer>> = _discoveredServers.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)

    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var timeoutJob: Job? = null

    fun startDiscovery() {
        if (_isDiscovering.value) {
            Log.d(TAG, "Discovery already in progress, restarting...")
            stopDiscovery()
        }

        val appiumOverride = AppiumTestOverrides.current
        if (appiumOverride.discoveryMode != null) {
            applyAppiumDiscoveryOverride(appiumOverride.discoveryMode, appiumOverride.discoveryServers)
            return
        }

        _discoveredServers.value = emptyList()
        _isDiscovering.value = true

        startNsdDiscovery()

        timeoutJob = scope.launch {
            delay(DISCOVERY_TIMEOUT_S * 1000)
            Log.d(TAG, "Discovery timeout reached (${DISCOVERY_TIMEOUT_S}s)")
            _isDiscovering.value = false
        }
    }

    private fun applyAppiumDiscoveryOverride(
        mode: String,
        serverOverrides: List<AppiumDiscoveryServerOverride>,
    ) {
        timeoutJob?.cancel()
        timeoutJob = null
        discoveryListener = null

        val servers = when (mode) {
            "one" -> serverOverrides.take(1)
            "multiple" -> serverOverrides.take(2)
            else -> emptyList()
        }.mapNotNull { it.toDiscoveredServer() }

        _discoveredServers.value = servers
        _isDiscovering.value = mode == "scanning"
        Log.d(TAG, "Appium discovery override mode=$mode servers=${servers.size}")
    }

    fun stopDiscovery() {
        discoveryListener?.let { listener ->
            try {
                nsdManager.stopServiceDiscovery(listener)
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping NSD discovery: ${e.message}")
            }
        }
        discoveryListener = null

        timeoutJob?.cancel()
        timeoutJob = null

        _isDiscovering.value = false
    }


    private fun startNsdDiscovery() {
        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {
                Log.d(TAG, "NSD discovery started for $serviceType")
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "NSD service found: ${serviceInfo.serviceName}")
                resolveService(serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "NSD service lost: ${serviceInfo.serviceName}")
                _discoveredServers.value = _discoveredServers.value.filter {
                    it.name != serviceInfo.serviceName
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                Log.d(TAG, "NSD discovery stopped for $serviceType")
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "NSD start failed: errorCode=$errorCode")
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "NSD stop failed: errorCode=$errorCode")
            }
        }

        try {
            nsdManager.discoverServices(
                SERVICE_TYPE,
                NsdManager.PROTOCOL_DNS_SD,
                discoveryListener,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start NSD discovery", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveService(serviceInfo: NsdServiceInfo) {
        nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "NSD resolve failed for ${serviceInfo.serviceName}: errorCode=$errorCode")
            }

            override fun onServiceResolved(resolvedInfo: NsdServiceInfo) {
                val host = resolvedInfo.host?.hostAddress ?: return
                val port = resolvedInfo.port
                val name = resolvedInfo.serviceName

                val version = try {
                    resolvedInfo.attributes["version"]?.let { String(it) } ?: "1"
                } catch (_: Exception) { "1" }

                Log.i(TAG, "NSD resolved: $name -> $host:$port (v$version)")
                addServer(DiscoveredServer(name, host, port, version))
            }
        })
    }


    @Synchronized
    private fun addServer(server: DiscoveredServer) {
        _discoveredServers.value = _discoveredServers.value
            .filter { it.host != server.host || it.port != server.port }
            .plus(server)
    }

    private fun AppiumDiscoveryServerOverride.toDiscoveredServer(): DiscoveredServer? {
        return runCatching {
            val uri = URI(url)
            val host = uri.host ?: return null
            val port = when {
                uri.port > 0 -> uri.port
                uri.scheme == "https" -> 443
                else -> 80
            }
            DiscoveredServer(name = name, host = host, port = port)
        }.getOrNull()
    }
}
