package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CollectionApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun list(
        search: String? = null,
        page: Int = 1,
        limit: Int = 24,
    ): CollectionListPageDto {
        val input = buildJsonObject {
            search?.let { put("search", it) }
            put("page", page)
            put("limit", limit)
        }
        val result = trpcClient.query("collection.list", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun get(
        id: String,
        includeAllMovies: Boolean = true,
        language: String = "zh",
    ): CollectionDto {
        val input = buildJsonObject {
            put("id", id)
            put("includeAllMovies", includeAllMovies)
            put("language", language)
        }
        val result = trpcClient.query("collection.get", input)
        return json.decodeFromJsonElement(result)
    }
}
