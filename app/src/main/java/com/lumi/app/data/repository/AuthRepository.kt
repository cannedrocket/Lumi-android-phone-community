package com.lumi.app.data.repository

import android.util.Log
import com.lumi.app.core.network.AuthInterceptor
import com.lumi.app.core.storage.UserPreferences
import com.lumi.app.data.remote.api.AuthApi
import com.lumi.app.data.remote.dto.AuthResponse
import com.lumi.app.data.remote.dto.TvLoginAuthorizationResponse
import com.lumi.app.data.remote.dto.UserDto
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val authApi: AuthApi,
    private val userPreferences: UserPreferences,
) {

    val isLoggedIn: Flow<Boolean> = userPreferences.isLoggedIn

    val isAdmin: Flow<Boolean> = userPreferences.isAdmin

    val username: Flow<String?> = userPreferences.username

    suspend fun login(username: String, password: String): UserDto {
        val response = authApi.login(username, password)
        saveAuthData(response)
        Log.d(TAG, "Login successful: ${response.user.username}")
        return response.user
    }

    suspend fun loginWithClientPin(pin: String): UserDto {
        val response = authApi.loginWithClientPin(pin)
        saveAuthData(response)
        Log.d(TAG, "Client PIN login successful: ${response.user.username}")
        return response.user
    }

    suspend fun authorizeTvLoginSession(sessionId: String, secret: String): TvLoginAuthorizationResponse {
        val response = authApi.authorizeTvLoginSession(sessionId, secret)
        Log.d(TAG, "TV login authorization status: ${response.status}")
        return response
    }

    suspend fun authorizeTvLoginSessionByCode(code: String): TvLoginAuthorizationResponse {
        val response = authApi.authorizeTvLoginSessionByCode(code)
        Log.d(TAG, "TV login code authorization status: ${response.status}")
        return response
    }

    suspend fun register(username: String, email: String, password: String): UserDto {
        val response = authApi.register(username, email, password)
        saveAuthData(response)
        Log.d(TAG, "Register successful: ${response.user.username}")
        return response.user
    }

    suspend fun refreshToken(): String? {
        val refreshToken = userPreferences.getRefreshToken() ?: return null
        return try {
            val response = authApi.refreshToken(refreshToken)
            userPreferences.updateTokens(
                accessToken = response.tokens.accessToken,
                refreshToken = response.tokens.refreshToken,
            )
            Log.d(TAG, "Token refresh successful")
            response.tokens.accessToken
        } catch (e: Exception) {
            Log.e(TAG, "Token refresh failed", e)
            null
        }
    }

    suspend fun getCurrentUser(): UserDto = authApi.me()

    suspend fun logout() {
        userPreferences.clearAuth()
        Log.d(TAG, "Logged out")
    }

    fun createTokenRefresher(): AuthInterceptor.TokenRefresher {
        return object : AuthInterceptor.TokenRefresher {
            override suspend fun refresh(refreshToken: String): String? {
                return try {
                    val response = authApi.refreshToken(refreshToken)
                    userPreferences.updateTokens(
                        accessToken = response.tokens.accessToken,
                        refreshToken = response.tokens.refreshToken,
                    )
                    response.tokens.accessToken
                } catch (e: Exception) {
                    Log.e(TAG, "TokenRefresher: refresh failed", e)
                    null
                }
            }
        }
    }

    private suspend fun saveAuthData(response: AuthResponse) {
        userPreferences.saveAuth(
            accessToken = response.tokens.accessToken,
            refreshToken = response.tokens.refreshToken,
            userId = response.user.id,
            username = response.user.username,
            role = response.user.role,
        )
    }

    companion object {
        private const val TAG = "AuthRepository"
    }
}
