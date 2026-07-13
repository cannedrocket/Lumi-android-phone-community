package com.lumi.app.data.repository

import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.util.ImageUrlBuilder
import com.lumi.app.data.remote.api.CollectionApi
import com.lumi.app.data.remote.dto.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CollectionRepository @Inject constructor(
    private val collectionApi: CollectionApi,
    private val apiConfig: ApiConfig,
) {
    suspend fun list(
        search: String? = null,
        page: Int = 1,
        limit: Int = 24,
    ): CollectionListPageDto {
        return collectionApi.list(search, page, limit)
    }

    suspend fun get(
        id: String,
        includeAllMovies: Boolean = true,
        language: String = "zh",
    ): CollectionDto {
        return collectionApi.get(id, includeAllMovies, language)
    }

    fun getPosterUrl(posterPath: String?): String? {
        return ImageUrlBuilder.buildPosterUrl(posterPath, apiConfig)
    }

    fun getFanartUrl(fanartPath: String?): String? {
        return ImageUrlBuilder.buildFanartUrl(fanartPath, apiConfig)
    }
}
