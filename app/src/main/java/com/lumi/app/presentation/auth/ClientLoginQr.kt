package com.lumi.app.presentation.auth

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ClientLoginQrPayload(
    val type: String,
    val version: Int,
    val serverUrl: String,
    val pin: String,
    val expiresAt: String? = null,
)

@Serializable
data class TvLoginQrPayload(
    val type: String,
    val version: Int,
    val sessionId: String,
    val secret: String,
    val code: String = "",
    val serverUrl: String,
    val deviceName: String? = null,
    val deviceType: String = "tv",
    val expiresAt: String? = null,
)

object ClientLoginQrParser {
    private const val CLIENT_LOGIN_PAYLOAD_TYPE = "lumi.client-login"
    private const val TV_LOGIN_PAYLOAD_TYPE = "lumi.tv-login"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(rawValue: String): Result<ClientLoginQrPayload> = runCatching {
        val payload = json.decodeFromString<ClientLoginQrPayload>(rawValue)
        require(payload.type == CLIENT_LOGIN_PAYLOAD_TYPE) { "invalid_type" }
        require(payload.version == 1) { "invalid_version" }
        val normalizedServerUrl = normalizeServerUrl(payload.serverUrl)
            ?: throw IllegalArgumentException("invalid_server_url")
        val normalizedPin = normalizePin(payload.pin)
            ?: throw IllegalArgumentException("invalid_pin")
        payload.copy(serverUrl = normalizedServerUrl, pin = normalizedPin)
    }

    fun parseTvLogin(rawValue: String): Result<TvLoginQrPayload> = runCatching {
        val payload = json.decodeFromString<TvLoginQrPayload>(rawValue)
        require(payload.type == TV_LOGIN_PAYLOAD_TYPE) { "invalid_type" }
        require(payload.version == 1) { "invalid_version" }
        require(payload.sessionId.isNotBlank() && payload.secret.length >= 16) { "invalid_session" }
        val normalizedServerUrl = normalizeServerUrl(payload.serverUrl)
            ?: throw IllegalArgumentException("invalid_server_url")
        payload.copy(serverUrl = normalizedServerUrl)
    }

    fun normalizePin(value: String): String? {
        val digits = value.filter { it.isDigit() }
        return digits.takeIf { it.length == 6 }
    }

    fun formatPin(value: String): String {
        val digits = value.filter { it.isDigit() }.take(6)
        return if (digits.length <= 3) {
            digits
        } else {
            "${digits.take(3)} ${digits.drop(3)}"
        }
    }

    fun normalizeServerUrl(value: String): String? {
        val trimmed = value.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
        return trimmed
    }
}
