package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun login(username: String, password: String): AuthResponse {
        val input = buildJsonObject {
            put("username", username)
            put("password", password)
        }
        val result = trpcClient.mutate("user.login", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun loginWithClientPin(pin: String): AuthResponse {
        val input = buildJsonObject {
            put("pin", pin)
        }
        val result = trpcClient.mutate("user.loginWithClientPin", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun authorizeTvLoginSession(sessionId: String, secret: String): TvLoginAuthorizationResponse {
        val input = buildJsonObject {
            put("sessionId", sessionId)
            put("secret", secret)
        }
        val result = trpcClient.mutate("user.authorizeTvLoginSession", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun authorizeTvLoginSessionByCode(code: String): TvLoginAuthorizationResponse {
        val input = buildJsonObject {
            put("code", code)
        }
        val result = trpcClient.mutate("user.authorizeTvLoginSessionByCode", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun register(username: String, email: String, password: String): AuthResponse {
        val input = buildJsonObject {
            put("username", username)
            put("email", email)
            put("password", password)
        }
        val result = trpcClient.mutate("user.register", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun refreshToken(refreshToken: String): AuthResponse {
        val input = buildJsonObject {
            put("refreshToken", refreshToken)
        }
        val result = trpcClient.mutate("user.refresh", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun me(): UserDto {
        val result = trpcClient.query("user.me")
        return json.decodeFromJsonElement(result)
    }

    suspend fun getSettings(): UserPreferencesDto {
        return try {
            val result = trpcClient.query("user.getSettings")
            json.decodeFromJsonElement(result)
        } catch (_: Exception) {
            UserPreferencesDto()
        }
    }

    suspend fun updateSettings(preferences: UserPreferencesDto): UserPreferencesDto {
        val input = json.encodeToJsonElement(UserPreferencesDto.serializer(), preferences)
        val result = trpcClient.mutate("user.updateSettings", input.jsonObject)
        return json.decodeFromJsonElement(result)
    }
}
