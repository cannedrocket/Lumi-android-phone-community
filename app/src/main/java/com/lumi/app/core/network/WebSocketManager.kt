package com.lumi.app.core.network

import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*
import okhttp3.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WebSocketManager @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val apiConfig: ApiConfig,
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0

    private val _events = MutableSharedFlow<WsEvent>(extraBufferCapacity = 64)

    val events: SharedFlow<WsEvent> = _events.asSharedFlow()

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private var authToken: String? = null

    fun connect(token: String) {
        authToken = token
        reconnectAttempts = 0
        doConnect()
    }

    fun disconnect() {
        reconnectJob?.cancel()
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    private fun doConnect() {
        val wsUrl = "${apiConfig.wsUrl}?token=${authToken ?: return}"
        Log.d(TAG, "Connecting WebSocket: $wsUrl")
        _connectionState.value = ConnectionState.CONNECTING

        val request = Request.Builder()
            .url(wsUrl)
            .build()

        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d(TAG, "WebSocket connected")
                _connectionState.value = ConnectionState.CONNECTED
                reconnectAttempts = 0
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val event = parseEvent(text)
                    if (event != null) {
                        scope.launch { _events.emit(event) }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to parse WS message: $text", e)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.d(TAG, "WebSocket closing: $code $reason")
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.d(TAG, "WebSocket closed: $code $reason")
                _connectionState.value = ConnectionState.DISCONNECTED
                if (code != 1000) scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "WebSocket failure", t)
                _connectionState.value = ConnectionState.DISCONNECTED
                scheduleReconnect()
            }
        })
    }

    private fun parseEvent(text: String): WsEvent? {
        val msg = json.parseToJsonElement(text) as? JsonObject ?: return null
        val eventType = (msg["type"] as? JsonPrimitive)?.content ?: return null
        val data = msg["data"] as? JsonObject ?: return null

        return when (eventType) {
            "dvr:progress" -> WsEvent.DvrProgress(
                id = data.getString("id"),
                name = data.getString("name"),
                channelName = data.getString("channelName"),
                elapsedSeconds = data.getInt("elapsedSeconds"),
                totalSeconds = data.getInt("totalSeconds"),
                fileSizeBytes = data.getLong("fileSizeBytes"),
            )
            "dvr:stateChanged" -> WsEvent.DvrStateChanged(
                id = data.getString("id"),
                name = data.getString("name"),
                status = data.getString("status"),
            )
            "collection:posterUpdated" -> WsEvent.CollectionPosterUpdated(
                collectionIds = data.getStringList("collectionIds"),
            )
            "person:profileUpdated" -> WsEvent.PersonProfileUpdated(
                personIds = data.getStringList("personIds"),
            )
            "mediaItem:castUpdated" -> WsEvent.MediaItemCastUpdated(
                mediaItemId = data.getString("mediaItemId"),
                personIds = data.getStringList("personIds"),
            )
            "realtime-subtitle:segment" -> {
                val segment = data["segment"] as? JsonObject ?: return null
                WsEvent.RealtimeSubtitleSegment(
                    sessionId = data.getString("sessionId"),
                    mediaFileId = data.getStringOrNull("mediaFileId"),
                    channelId = data.getStringOrNull("channelId"),
                    id = segment.getString("id"),
                    text = segment.getString("text"),
                    startTime = segment.getDouble("startTime"),
                    endTime = segment.getDouble("endTime"),
                    sourceText = segment.getStringOrNull("sourceText"),
                    sourceLanguage = segment.getStringOrNull("sourceLanguage"),
                    targetLanguage = segment.getStringOrNull("targetLanguage"),
                    confidence = segment.getDoubleOrNull("confidence"),
                )
            }
            "realtime-subtitle:status" -> WsEvent.RealtimeSubtitleStatus(
                sessionId = data.getString("sessionId"),
                mediaFileId = data.getStringOrNull("mediaFileId"),
                channelId = data.getStringOrNull("channelId"),
                status = data.getString("status"),
                error = data.getStringOrNull("error"),
            )
            "subtitle:alignment:progress" -> WsEvent.SubtitleAlignmentProgress(
                mediaFileId = data.getString("mediaFileId"),
                subtitleIndex = data.getInt("subtitleIndex"),
                progress = data.getInt("progress"),
            )
            "subtitle:alignment:completed" -> WsEvent.SubtitleAlignmentCompleted(
                mediaFileId = data.getString("mediaFileId"),
                subtitleIndex = data.getInt("subtitleIndex"),
                deltasCount = data.getInt("deltasCount"),
            )
            else -> {
                Log.d(TAG, "Unknown WS event: $eventType")
                null
            }
        }
    }

    private fun scheduleReconnect() {
        if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
            Log.w(TAG, "Max reconnect attempts reached")
            return
        }

        val delay = minOf(
            BASE_RECONNECT_DELAY * (1L shl reconnectAttempts),
            MAX_RECONNECT_DELAY
        )
        reconnectAttempts++

        Log.d(TAG, "Scheduling reconnect in ${delay}ms (attempt $reconnectAttempts)")
        reconnectJob = scope.launch {
            delay(delay)
            doConnect()
        }
    }

    companion object {
        private const val TAG = "WebSocketManager"
        private const val MAX_RECONNECT_ATTEMPTS = 10
        private const val BASE_RECONNECT_DELAY = 2000L  // 2s
        private const val MAX_RECONNECT_DELAY = 30000L   // 30s
    }
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
}

sealed class WsEvent {
    data class DvrProgress(
        val id: String,
        val name: String,
        val channelName: String,
        val elapsedSeconds: Int,
        val totalSeconds: Int,
        val fileSizeBytes: Long,
    ) : WsEvent()

    data class DvrStateChanged(
        val id: String,
        val name: String,
        val status: String,
    ) : WsEvent()

    data class CollectionPosterUpdated(
        val collectionIds: List<String>,
    ) : WsEvent()

    data class PersonProfileUpdated(
        val personIds: List<String>,
    ) : WsEvent()

    data class MediaItemCastUpdated(
        val mediaItemId: String,
        val personIds: List<String>,
    ) : WsEvent()

    data class RealtimeSubtitleSegment(
        val sessionId: String,
        val mediaFileId: String?,
        val channelId: String?,
        val id: String,
        val text: String,
        val startTime: Double,
        val endTime: Double,
        val sourceText: String?,
        val sourceLanguage: String?,
        val targetLanguage: String?,
        val confidence: Double?,
    ) : WsEvent()

    data class RealtimeSubtitleStatus(
        val sessionId: String,
        val mediaFileId: String?,
        val channelId: String?,
        val status: String,
        val error: String?,
    ) : WsEvent()

    data class SubtitleAlignmentProgress(
        val mediaFileId: String,
        val subtitleIndex: Int,
        val progress: Int,
    ) : WsEvent()

    data class SubtitleAlignmentCompleted(
        val mediaFileId: String,
        val subtitleIndex: Int,
        val deltasCount: Int,
    ) : WsEvent()
}


internal fun JsonObject.getString(key: String): String =
    (this[key] as? JsonPrimitive)?.content ?: ""

internal fun JsonObject.getStringOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.getInt(key: String): Int =
    (this[key] as? JsonPrimitive)?.intOrNull ?: 0

internal fun JsonObject.getLong(key: String): Long =
    (this[key] as? JsonPrimitive)?.longOrNull ?: 0L

internal fun JsonObject.getDouble(key: String): Double =
    (this[key] as? JsonPrimitive)?.doubleOrNull ?: 0.0

internal fun JsonObject.getDoubleOrNull(key: String): Double? =
    (this[key] as? JsonPrimitive)?.doubleOrNull

internal fun JsonObject.getBoolean(key: String): Boolean =
    (this[key] as? JsonPrimitive)?.booleanOrNull ?: false

internal fun JsonObject.getStringList(key: String): List<String> =
    (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content } ?: emptyList()
