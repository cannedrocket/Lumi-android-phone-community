package com.lumi.app.presentation.skin

import android.content.Context
import com.lumi.app.core.network.TrpcClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement

class SkinBundleStore(
    context: Context,
    private val client: String = "androidTablet",
    private val deviceClass: String = "tablet",
) {
    private val preferences = context.getSharedPreferences("lumi_skin", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    fun loadOrDefault(): ResolvedSkinBundle {
        val raw = preferences.getString(STORAGE_KEY, null) ?: return ResolvedSkinBundle.builtIn(client, deviceClass)
        return decodeOrNull(raw) ?: ResolvedSkinBundle.builtIn(client, deviceClass)
    }

    suspend fun refreshOrDefault(trpcClient: TrpcClient, appVersion: String): ResolvedSkinBundle {
        val cached = loadOrDefault()
        return try {
            val response = trpcClient.query("skin.getResolvedBundle", skinResolveInput(client, deviceClass, appVersion))
            val resolved = json.decodeFromJsonElement(ResolvedSkinBundle.serializer(), response)
            if (resolved.isRuntimeValid(client, deviceClass)) {
                save(resolved)
                resolved
            } else {
                ResolvedSkinBundle.builtIn(client, deviceClass)
            }
        } catch (_: Exception) {
            cached
        }
    }

    fun decodeOrNull(raw: String): ResolvedSkinBundle? {
        return try {
            json.decodeFromString(ResolvedSkinBundle.serializer(), raw)
                .takeIf { it.isRuntimeValid(client, deviceClass) }
                ?: run {
                    clear()
                    null
                }
        } catch (_: Exception) {
            clear()
            null
        }
    }

    private suspend fun save(bundle: ResolvedSkinBundle) = withContext(Dispatchers.IO) {
        preferences.edit().putString(STORAGE_KEY, json.encodeToString(bundle)).apply()
    }

    fun clear() {
        preferences.edit().remove(STORAGE_KEY).apply()
    }

    private companion object {
        const val STORAGE_KEY = "resolved_bundle_v1"
    }
}
