package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExploreApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun getProwlarrStatus(): ProwlarrStatusDto {
        val result = trpcClient.query("recommendation.getProwlarrStatus")
        return json.decodeFromJsonElement(result)
    }

    suspend fun getProwlarrIndexers(): List<ProwlarrIndexerDto> {
        val result = trpcClient.query("recommendation.getProwlarrIndexers")
        return json.decodeFromJsonElement(result)
    }

    suspend fun searchProwlarr(
        query: String,
        categories: List<Int>? = null,
        indexerIds: List<Int>? = null,
        limit: Int = 30,
    ): ProwlarrSearchResultPageDto {
        val input = buildJsonObject {
            put("query", query)
            categories?.let {
                put("categories", JsonArray(it.map { c -> JsonPrimitive(c) }))
            }
            indexerIds?.let {
                put("indexerIds", JsonArray(it.map { i -> JsonPrimitive(i) }))
            }
            put("limit", limit)
        }
        val result = trpcClient.query("recommendation.searchProwlarr", input)
        return json.decodeFromJsonElement(result)
    }
}
