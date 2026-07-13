package com.lumi.app.core.config

import android.content.Intent
import android.util.Base64
import com.lumi.app.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppiumDiscoveryServerOverride(
    val url: String,
    val name: String,
)

data class AppiumTestConfig(
    val discoveryMode: String? = null,
    val discoveryServers: List<AppiumDiscoveryServerOverride> = emptyList(),
    val qrInjectionEnabled: Boolean = false,
    val qrPayload: String? = null,
    val initialServerUrl: String? = null,
    val initialUsername: String? = null,
    val initialPassword: String? = null,
)

object AppiumTestOverrides {
    const val EXTRA_DISCOVERY_MODE = "LUMI_APPIUM_ANDROID_DISCOVERY_MODE"
    const val EXTRA_DISCOVERY_SERVER_1_URL = "LUMI_APPIUM_ANDROID_DISCOVERY_SERVER_1_URL"
    const val EXTRA_DISCOVERY_SERVER_1_NAME = "LUMI_APPIUM_ANDROID_DISCOVERY_SERVER_1_NAME"
    const val EXTRA_DISCOVERY_SERVER_2_URL = "LUMI_APPIUM_ANDROID_DISCOVERY_SERVER_2_URL"
    const val EXTRA_DISCOVERY_SERVER_2_NAME = "LUMI_APPIUM_ANDROID_DISCOVERY_SERVER_2_NAME"
    const val EXTRA_QR_INJECTION = "LUMI_APPIUM_ANDROID_QR_INJECTION"
    const val EXTRA_QR_PAYLOAD = "LUMI_APPIUM_ANDROID_QR_PAYLOAD"
    const val EXTRA_QR_PAYLOAD_BASE64 = "LUMI_APPIUM_ANDROID_QR_PAYLOAD_BASE64"
    const val EXTRA_INITIAL_SERVER_URL = "LUMI_APPIUM_ANDROID_INITIAL_SERVER_URL"
    const val EXTRA_INITIAL_USERNAME = "LUMI_APPIUM_ANDROID_INITIAL_USERNAME"
    const val EXTRA_INITIAL_PASSWORD = "LUMI_APPIUM_ANDROID_INITIAL_PASSWORD"
    const val EXTRA_CLEAR_INITIAL_CREDENTIALS = "LUMI_APPIUM_ANDROID_CLEAR_INITIAL_CREDENTIALS"

    private val _config = MutableStateFlow(AppiumTestConfig())
    val config: StateFlow<AppiumTestConfig> = _config.asStateFlow()

    val current: AppiumTestConfig
        get() = _config.value

    fun updateFromIntent(intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        if (!hasAppiumExtras(intent)) {
            _config.value = AppiumTestConfig()
            return
        }

        val servers = listOfNotNull(
            serverFromExtras(intent, EXTRA_DISCOVERY_SERVER_1_URL, EXTRA_DISCOVERY_SERVER_1_NAME),
            serverFromExtras(intent, EXTRA_DISCOVERY_SERVER_2_URL, EXTRA_DISCOVERY_SERVER_2_NAME),
        )

        _config.value = AppiumTestConfig(
            discoveryMode = intent?.stringExtra(EXTRA_DISCOVERY_MODE)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() },
            discoveryServers = servers,
            qrInjectionEnabled = intent?.stringExtra(EXTRA_QR_INJECTION) == "1",
            qrPayload = decodedStringExtra(intent, EXTRA_QR_PAYLOAD_BASE64)
                ?: intent?.stringExtra(EXTRA_QR_PAYLOAD)?.trim()?.takeIf { it.isNotEmpty() },
            initialServerUrl = intent?.stringExtra(EXTRA_INITIAL_SERVER_URL),
            initialUsername = if (intent?.stringExtra(EXTRA_CLEAR_INITIAL_CREDENTIALS) == "1") {
                ""
            } else {
                intent?.stringExtra(EXTRA_INITIAL_USERNAME)
            },
            initialPassword = if (intent?.stringExtra(EXTRA_CLEAR_INITIAL_CREDENTIALS) == "1") {
                ""
            } else {
                intent?.stringExtra(EXTRA_INITIAL_PASSWORD)
            },
        )
    }

    private fun hasAppiumExtras(intent: Intent?): Boolean {
        if (intent == null) return false
        return listOf(
            EXTRA_DISCOVERY_MODE,
            EXTRA_DISCOVERY_SERVER_1_URL,
            EXTRA_DISCOVERY_SERVER_2_URL,
            EXTRA_QR_INJECTION,
            EXTRA_QR_PAYLOAD,
            EXTRA_QR_PAYLOAD_BASE64,
            EXTRA_INITIAL_SERVER_URL,
            EXTRA_INITIAL_USERNAME,
            EXTRA_INITIAL_PASSWORD,
            EXTRA_CLEAR_INITIAL_CREDENTIALS,
        ).any { intent.hasExtra(it) }
    }

    private fun serverFromExtras(intent: Intent?, urlKey: String, nameKey: String): AppiumDiscoveryServerOverride? {
        val source = intent ?: return null
        val url = source.stringExtra(urlKey)?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
            ?: return null
        val name = source.stringExtra(nameKey)?.trim()?.takeIf { it.isNotEmpty() } ?: "LUMI Test Server"
        return AppiumDiscoveryServerOverride(url = url, name = name)
    }

    private fun decodedStringExtra(intent: Intent?, key: String): String? {
        val raw = intent?.stringExtra(key)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            String(Base64.decode(raw, Base64.DEFAULT), Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun Intent.stringExtra(key: String): String? = getStringExtra(key)
}
