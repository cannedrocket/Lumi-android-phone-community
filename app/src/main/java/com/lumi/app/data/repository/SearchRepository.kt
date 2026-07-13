package com.lumi.app.data.repository

import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.util.ImageUrlBuilder
import com.lumi.app.data.remote.api.SearchApi
import com.lumi.app.data.remote.dto.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchRepository @Inject constructor(
    private val searchApi: SearchApi,
    private val apiConfig: ApiConfig,
) {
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
        return searchApi.search(
            query = query,
            types = types,
            genres = genres,
            yearFrom = yearFrom,
            yearTo = yearTo,
            countries = countries,
            sortBy = sortBy,
            sortOrder = sortOrder,
            page = page,
            limit = limit,
        )
    }

    suspend fun quickSearch(query: String, limit: Int = 10): List<QuickSearchResultDto> {
        return searchApi.quickSearch(query, limit)
    }

    suspend fun getHistory(limit: Int = 10): List<SearchHistoryItemDto> {
        return searchApi.getHistory(limit)
    }

    suspend fun clearHistory() {
        searchApi.clearHistory()
    }

    fun getPosterUrl(item: SearchResultDto): String? {
        return ImageUrlBuilder.buildPosterUrl(item.posterPath, apiConfig)
    }
}
