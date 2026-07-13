package com.lumi.app.data.repository

import com.lumi.app.data.remote.api.SearchPresetApi
import com.lumi.app.data.remote.dto.SearchPresetDto
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchPresetRepository @Inject constructor(
    private val searchPresetApi: SearchPresetApi,
) {
    suspend fun getAll(): List<SearchPresetDto> {
        return searchPresetApi.getAll()
    }

    suspend fun getById(id: String): SearchPresetDto {
        return searchPresetApi.getById(id)
    }

    suspend fun getDefault(): SearchPresetDto? {
        return searchPresetApi.getDefault()
    }

    suspend fun create(
        name: String,
        filters: JsonObject? = null,
        sortBy: String? = null,
        sortOrder: String? = null,
        isDefault: Boolean? = null,
    ): SearchPresetDto {
        return searchPresetApi.create(name, filters, sortBy, sortOrder, isDefault)
    }

    suspend fun update(
        id: String,
        name: String? = null,
        filters: JsonObject? = null,
        sortBy: String? = null,
        sortOrder: String? = null,
        isDefault: Boolean? = null,
    ): SearchPresetDto {
        return searchPresetApi.update(id, name, filters, sortBy, sortOrder, isDefault)
    }

    suspend fun delete(id: String) {
        searchPresetApi.delete(id)
    }

    suspend fun reorder(orderedIds: List<String>): List<SearchPresetDto> {
        return searchPresetApi.reorder(orderedIds)
    }
}
