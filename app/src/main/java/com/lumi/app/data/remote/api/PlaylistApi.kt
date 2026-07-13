package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaylistApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun list(
        search: String? = null,
        page: Int = 1,
        limit: Int = 24,
    ): PlaylistPageDto {
        val input = buildJsonObject {
            search?.let { put("search", it) }
            put("page", page)
            put("limit", limit)
        }
        val result = trpcClient.query("playlist.list", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun listPublic(
        search: String? = null,
        page: Int = 1,
        limit: Int = 24,
    ): PlaylistPageDto {
        val input = buildJsonObject {
            search?.let { put("search", it) }
            put("page", page)
            put("limit", limit)
        }
        val result = trpcClient.query("playlist.listPublic", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun get(id: String): PlaylistDetailDto {
        val input = buildJsonObject { put("id", id) }
        val result = trpcClient.query("playlist.get", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun create(
        name: String,
        description: String? = null,
        isPublic: Boolean = false,
    ): PlaylistDetailDto {
        val input = buildJsonObject {
            put("name", name)
            description?.let { put("description", it) }
            put("isPublic", isPublic)
        }
        val result = trpcClient.mutate("playlist.create", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun delete(id: String): JsonElement {
        val input = buildJsonObject { put("id", id) }
        return trpcClient.mutate("playlist.delete", input)
    }
}
