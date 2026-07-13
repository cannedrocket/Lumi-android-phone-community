package com.lumi.app.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lumi_prefs")

@Singleton
class UserPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore = context.dataStore


    suspend fun getAccessToken(): String? =
        dataStore.data.first()[ACCESS_TOKEN]

    suspend fun getRefreshToken(): String? =
        dataStore.data.first()[REFRESH_TOKEN]

    suspend fun saveAuth(
        accessToken: String,
        refreshToken: String,
        userId: String,
        username: String,
        role: String,
    ) {
        dataStore.edit { prefs ->
            prefs[ACCESS_TOKEN] = accessToken
            prefs[REFRESH_TOKEN] = refreshToken
            prefs[USER_ID] = userId
            prefs[USERNAME] = username
            prefs[USER_ROLE] = role
        }
    }

    suspend fun updateTokens(accessToken: String, refreshToken: String) {
        dataStore.edit { prefs ->
            prefs[ACCESS_TOKEN] = accessToken
            prefs[REFRESH_TOKEN] = refreshToken
        }
    }

    suspend fun clearAuth() {
        dataStore.edit { prefs ->
            prefs.remove(ACCESS_TOKEN)
            prefs.remove(REFRESH_TOKEN)
            prefs.remove(USER_ID)
            prefs.remove(USERNAME)
            prefs.remove(USER_ROLE)
        }
    }

    val isLoggedIn: Flow<Boolean> = dataStore.data.map { prefs ->
        !prefs[ACCESS_TOKEN].isNullOrBlank()
    }

    val userId: Flow<String?> = dataStore.data.map { it[USER_ID] }

    val username: Flow<String?> = dataStore.data.map { it[USERNAME] }

    val userRole: Flow<String?> = dataStore.data.map { it[USER_ROLE] }

    val isAdmin: Flow<Boolean> = dataStore.data.map { it[USER_ROLE] == "ADMIN" }


    suspend fun saveServerUrl(url: String) {
        dataStore.edit { prefs ->
            prefs[SERVER_URL] = url
        }
    }

    suspend fun getServerUrl(): String? =
        dataStore.data.first()[SERVER_URL]

    val serverUrl: Flow<String?> = dataStore.data.map { it[SERVER_URL] }


    suspend fun saveTheme(theme: String) {
        dataStore.edit { prefs ->
            prefs[THEME] = theme
        }
    }

    val theme: Flow<String> = dataStore.data.map {
        it[THEME] ?: "dark"
    }

    suspend fun saveLocale(locale: String) {
        dataStore.edit { prefs ->
            prefs[LOCALE] = locale
        }
    }

    val locale: Flow<String> = dataStore.data.map {
        it[LOCALE] ?: "zh-CN"
    }


    suspend fun savePlaybackQualityPreference(quality: String) {
        dataStore.edit { prefs ->
            prefs[PLAYBACK_QUALITY] = quality
            prefs[PLAYBACK_QUALITY_EXPLICIT] = true
        }
    }

    suspend fun getPlaybackQualityPreference(): String? = dataStore.data.first()[PLAYBACK_QUALITY]

    suspend fun hasExplicitPlaybackQualityPreference(): Boolean =
        dataStore.data.first()[PLAYBACK_QUALITY_EXPLICIT] ?: false

    suspend fun savePlaybackSpeedPreference(speed: Float) {
        if (speed !in 0.25f..4.0f) return
        dataStore.edit { prefs ->
            prefs[PLAYBACK_SPEED] = speed
        }
    }

    suspend fun getPlaybackSpeedPreference(): Float? =
        dataStore.data.first()[PLAYBACK_SPEED]?.takeIf { it in 0.25f..4.0f }

    suspend fun savePreferredAudioLanguage(language: String) {
        if (language.isBlank()) return
        dataStore.edit { prefs ->
            prefs[PREFERRED_AUDIO_LANGUAGE] = language
        }
    }

    suspend fun getPreferredAudioLanguage(): String? =
        dataStore.data.first()[PREFERRED_AUDIO_LANGUAGE]

    suspend fun savePreferredSubtitleLanguage(language: String) {
        if (language.isBlank()) return
        dataStore.edit { prefs ->
            prefs[PREFERRED_SUBTITLE_LANGUAGE] = language
        }
    }

    suspend fun getPreferredSubtitleLanguage(): String? =
        dataStore.data.first()[PREFERRED_SUBTITLE_LANGUAGE]


    suspend fun getDeviceId(): String {
        val existing = dataStore.data.first()[DEVICE_ID]
        if (existing != null) return existing
        val newId = UUID.randomUUID().toString()
        dataStore.edit { prefs -> prefs[DEVICE_ID] = newId }
        return newId
    }

    companion object {
        private val ACCESS_TOKEN = stringPreferencesKey("access_token")
        private val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        private val USER_ID = stringPreferencesKey("user_id")
        private val USERNAME = stringPreferencesKey("username")
        private val USER_ROLE = stringPreferencesKey("user_role")

        private val SERVER_URL = stringPreferencesKey("server_url")

        // UI
        private val THEME = stringPreferencesKey("theme")
        private val LOCALE = stringPreferencesKey("locale")
        private val PLAYBACK_QUALITY = stringPreferencesKey("playback_quality")
        private val PLAYBACK_QUALITY_EXPLICIT = booleanPreferencesKey("playback_quality_explicit")
        private val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        private val PREFERRED_AUDIO_LANGUAGE = stringPreferencesKey("preferred_audio_language")
        private val PREFERRED_SUBTITLE_LANGUAGE = stringPreferencesKey("preferred_subtitle_language")

        private val DEVICE_ID = stringPreferencesKey("device_id")

    }
}
