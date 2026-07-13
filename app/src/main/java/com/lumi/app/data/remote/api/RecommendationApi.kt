package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecommendationApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun getHeroItems(limit: Int = 8): List<HeroItemDto> {
        val input = buildJsonObject { put("limit", limit) }
        val result = trpcClient.query("recommendation.getHeroItems", input)
        return extractItems(result)
    }

    suspend fun getPopular(
        mediaType: String? = null,
        limit: Int = 20,
    ): List<MediaItemDto> {
        val input = buildJsonObject {
            mediaType?.let { put("mediaType", it) }
            put("limit", limit)
        }
        val result = trpcClient.query("recommendation.getPopular", input)
        return extractItems(result)
    }

    suspend fun getSimilar(mediaItemId: String, limit: Int = 10): List<MediaItemDto> {
        val input = buildJsonObject {
            put("mediaItemId", mediaItemId)
            put("limit", limit)
        }
        val result = trpcClient.query("recommendation.getSimilar", input)
        return extractItems(result)
    }

    suspend fun getTrending(limit: Int = 20): List<MediaItemDto> {
        val input = buildJsonObject { put("limit", limit) }
        val result = trpcClient.query("recommendation.getTrending", input)
        return extractItems(result)
    }

    private inline fun <reified T> extractItems(result: JsonElement): List<T> {
        val itemsElement = when (result) {
            is JsonObject -> result["items"] ?: result
            else -> result
        }
        return json.decodeFromJsonElement(itemsElement)
    }
}
