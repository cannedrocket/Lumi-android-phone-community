package com.lumi.app.core.network

import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor
import okhttp3.Response
import com.lumi.app.core.storage.UserPreferences
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor(
    private val userPreferences: UserPreferences,
) : Interceptor {

    private val refreshMutex = Mutex()

    @Volatile
    private var isRefreshing = false

    private val _sessionExpiredEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpiredEvent: SharedFlow<Unit> = _sessionExpiredEvent.asSharedFlow()

    @Volatile
    private var cachedDeviceId: String? = null

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        val deviceId = cachedDeviceId ?: runBlocking {
            userPreferences.getDeviceId().also { cachedDeviceId = it }
        }
        val requestBuilder = originalRequest.newBuilder()
            .header("X-Client-Id", deviceId)
        val requestWithDeviceId = requestBuilder.build()

        val path = requestWithDeviceId.url.encodedPath
        if (isPublicEndpoint(path)) {
            return chain.proceed(requestWithDeviceId)
        }

        // Attach the user JWT when present.
        val token = runBlocking { userPreferences.getAccessToken() }
        val authenticatedRequest = if (!token.isNullOrBlank()) {
            requestWithDeviceId.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            requestWithDeviceId
        }

        val response = chain.proceed(authenticatedRequest)

        if (response.code == 401 && token.isNullOrBlank()) {
            Log.w(TAG, "Protected request returned 401 without a user token, returning to login")
            clearAuthAndNotifySessionExpired()
            return response
        }

        if (response.code == 401) {
            Log.d(TAG, "Received 401, attempting token refresh")
            response.close()

            val newToken = runBlocking {
                refreshMutex.withLock {
                    val currentToken = userPreferences.getAccessToken()
                    if (currentToken != null && currentToken != token) {
                        Log.d(TAG, "Token already refreshed by another thread")
                        return@withLock currentToken
                    }
                    tryRefreshToken()
                }
            }

            if (newToken != null) {
                val retryRequest = requestWithDeviceId.newBuilder()
                    .header("Authorization", "Bearer $newToken")
                    .build()
                val retryResponse = chain.proceed(retryRequest)
                if (retryResponse.code == 401) {
                    Log.w(TAG, "Retried request still returned 401, triggering logout")
                    clearAuthAndNotifySessionExpired()
                }
                return retryResponse
            } else {
                Log.w(TAG, "Token refresh failed, triggering logout")
                clearAuthAndNotifySessionExpired()
                return chain.proceed(authenticatedRequest)
            }
        }

        return response
    }

    private fun clearAuthAndNotifySessionExpired() {
        runBlocking { userPreferences.clearAuth() }
        _sessionExpiredEvent.tryEmit(Unit)
    }

    private suspend fun tryRefreshToken(): String? {
        val refreshToken = userPreferences.getRefreshToken() ?: return null

        return try {
            tokenRefresher?.refresh(refreshToken)
        } catch (e: Exception) {
            Log.e(TAG, "Token refresh failed", e)
            null
        }
    }

    private fun isPublicEndpoint(path: String): Boolean {
        val publicPaths = listOf(
            "user.login",
            "user.register",
            "user.refresh",
            "health.check",
            "health.ping",
        )
        return publicPaths.any { path.contains(it) }
    }

    var tokenRefresher: TokenRefresher? = null

    interface TokenRefresher {
        suspend fun refresh(refreshToken: String): String?
    }

    companion object {
        private const val TAG = "AuthInterceptor"
    }
}
