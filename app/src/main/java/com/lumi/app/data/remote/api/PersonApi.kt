package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PersonApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun getPerson(personId: String, language: String = "zh-CN"): PersonDto {
        val input = buildJsonObject {
            put("personId", personId)
            put("language", language)
        }
        val result = trpcClient.query("metadata.getPerson", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun checkByTmdbIds(tmdbIds: List<Map<String, String>>): Map<String, LibraryCheckItemDto> {
        val input = buildJsonObject {
            putJsonArray("tmdbIds") {
                tmdbIds.forEach { item ->
                    addJsonObject {
                        put("id", item["id"] ?: "")
                        put("type", item["type"] ?: "")
                    }
                }
            }
        }
        val result = trpcClient.query("mediaItem.checkByTmdbIds", input)
        return json.decodeFromJsonElement(result)
    }
}
