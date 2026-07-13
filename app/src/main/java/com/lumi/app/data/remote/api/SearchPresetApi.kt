package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.SearchPresetDto
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchPresetApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun getAll(): List<SearchPresetDto> {
        val result = trpcClient.query("searchPreset.getAll", null)
        return json.decodeFromJsonElement(ListSerializer(SearchPresetDto.serializer()), result)
    }

    suspend fun getById(id: String): SearchPresetDto {
        val input = buildJsonObject { put("id", id) }
        val result = trpcClient.query("searchPreset.getById", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getDefault(): SearchPresetDto? {
        val result = trpcClient.query("searchPreset.getDefault", null)
        if (result is JsonNull) return null
        return json.decodeFromJsonElement(result)
    }

    suspend fun create(
        name: String,
        filters: JsonObject? = null,
        sortBy: String? = null,
        sortOrder: String? = null,
        isDefault: Boolean? = null,
    ): SearchPresetDto {
        val input = buildJsonObject {
            put("name", name)
            filters?.let { put("filters", it) }
            sortBy?.let { put("sortBy", it) }
            sortOrder?.let { put("sortOrder", it) }
            isDefault?.let { put("isDefault", it) }
        }
        val result = trpcClient.mutate("searchPreset.create", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun update(
        id: String,
        name: String? = null,
        filters: JsonObject? = null,
        sortBy: String? = null,
        sortOrder: String? = null,
        isDefault: Boolean? = null,
    ): SearchPresetDto {
        val input = buildJsonObject {
            put("id", id)
            name?.let { put("name", it) }
            filters?.let { put("filters", it) }
            sortBy?.let { put("sortBy", it) }
            sortOrder?.let { put("sortOrder", it) }
            isDefault?.let { put("isDefault", it) }
        }
        val result = trpcClient.mutate("searchPreset.update", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun delete(id: String): JsonElement {
        val input = buildJsonObject { put("id", id) }
        return trpcClient.mutate("searchPreset.delete", input)
    }

    suspend fun reorder(orderedIds: List<String>): List<SearchPresetDto> {
        val input = buildJsonObject {
            putJsonArray("orderedIds") { orderedIds.forEach { add(it) } }
        }
        val result = trpcClient.mutate("searchPreset.reorder", input)
        return json.decodeFromJsonElement(ListSerializer(SearchPresetDto.serializer()), result)
    }
}
