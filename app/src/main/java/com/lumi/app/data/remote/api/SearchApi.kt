package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun search(
        query: String? = null,
        types: List<String>? = null,
        genres: List<String>? = null,
        yearFrom: Int? = null,
        yearTo: Int? = null,
        countries: List<String>? = null,
        sortBy: String = "relevance",
        sortOrder: String = "desc",
        page: Int = 1,
        limit: Int = 24,
    ): SearchPageDto {
        val input = buildJsonObject {
            query?.let { put("query", it) }
            types?.let { put("types", JsonArray(it.map { t -> JsonPrimitive(t) })) }
            put("sortBy", sortBy)
            put("sortOrder", sortOrder)
            put("page", page)
            put("limit", limit)
            val hasFilters = genres != null || yearFrom != null || yearTo != null || countries != null
            if (hasFilters) {
                put("quickFilters", buildJsonObject {
                    genres?.let { put("genres", JsonArray(it.map { g -> JsonPrimitive(g) })) }
                    yearFrom?.let { put("yearFrom", it) }
                    yearTo?.let { put("yearTo", it) }
                    countries?.let { put("countries", JsonArray(it.map { c -> JsonPrimitive(c) })) }
                })
            }
        }
        val result = trpcClient.query("search.search", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun quickSearch(query: String, limit: Int = 10): List<QuickSearchResultDto> {
        val input = buildJsonObject {
            put("query", query)
            put("limit", limit)
        }
        val result = trpcClient.query("search.quickSearch", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getHistory(limit: Int = 10): List<SearchHistoryItemDto> {
        val input = buildJsonObject { put("limit", limit) }
        val result = trpcClient.query("search.history", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun clearHistory() {
        trpcClient.mutate("search.clearHistory", null)
    }
}
