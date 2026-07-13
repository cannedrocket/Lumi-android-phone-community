package com.lumi.app.core.config

import com.lumi.app.BuildConfig

object DebugDefaults {
    val serverUrl: String
        get() = if (BuildConfig.DEBUG) BuildConfig.DEBUG_SERVER_URL else ""

    val username: String
        get() = if (BuildConfig.DEBUG) BuildConfig.DEBUG_USERNAME else ""

    val password: String
        get() = if (BuildConfig.DEBUG) BuildConfig.DEBUG_PASSWORD else ""

    fun serverUrlOrDefault(savedServerUrl: String?): String? {
        if (!BuildConfig.DEBUG) return savedServerUrl
        return savedServerUrl ?: BuildConfig.DEBUG_SERVER_URL.takeIf { it.isNotBlank() }
    }
}
