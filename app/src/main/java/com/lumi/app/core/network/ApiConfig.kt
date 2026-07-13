package com.lumi.app.core.network

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiConfig @Inject constructor() {

    private val _baseUrl = MutableStateFlow("")

    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    val isConfigured: Boolean
        get() = _baseUrl.value.isNotBlank()

    fun updateBaseUrl(url: String) {
        val normalized = url.trimEnd('/')
        Log.d(TAG, "API base URL updated: $normalized")
        _baseUrl.value = normalized
    }

    val trpcBaseUrl: String
        get() = "${_baseUrl.value}/trpc"

    val streamBaseUrl: String
        get() = "${_baseUrl.value}/stream"

    val imageBaseUrl: String
        get() = "${_baseUrl.value}/api/v1/images"

    /** WebSocket URL */
    val wsUrl: String
        get() {
            val httpUrl = _baseUrl.value
            return httpUrl
                .replace("https://", "wss://")
                .replace("http://", "ws://") + "/ws"
        }

    companion object {
        private const val TAG = "ApiConfig"
    }
}
