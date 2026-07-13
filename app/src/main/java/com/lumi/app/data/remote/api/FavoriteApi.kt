package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FavoriteApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun getAll(previewLimit: Int = 20): AllFavoritesDto {
        val input = buildJsonObject { put("previewLimit", previewLimit) }
        val result = trpcClient.query("favorite.getAll", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getCounts(): FavoriteCountsDto {
        val result = trpcClient.query("favorite.getCounts", null)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getMovies(
        page: Int = 1,
        limit: Int = 20,
        sortBy: String = "addedAt",
        sortOrder: String = "desc",
    ): PaginatedResponse<FavoriteMediaItemDto> {
        val input = buildJsonObject {
            put("page", page)
            put("limit", limit)
            put("sortBy", sortBy)
            put("sortOrder", sortOrder)
        }
        val result = trpcClient.query("favorite.getMovies", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getTvShows(
        page: Int = 1,
        limit: Int = 20,
        sortBy: String = "addedAt",
        sortOrder: String = "desc",
    ): PaginatedResponse<FavoriteMediaItemDto> {
        val input = buildJsonObject {
            put("page", page)
            put("limit", limit)
            put("sortBy", sortBy)
            put("sortOrder", sortOrder)
        }
        val result = trpcClient.query("favorite.getTvShows", input)
        return json.decodeFromJsonElement(result)
    }
}
