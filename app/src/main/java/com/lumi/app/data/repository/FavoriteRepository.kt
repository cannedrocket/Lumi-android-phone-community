package com.lumi.app.data.repository

import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.util.ImageUrlBuilder
import com.lumi.app.data.remote.api.FavoriteApi
import com.lumi.app.data.remote.dto.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FavoriteRepository @Inject constructor(
    private val favoriteApi: FavoriteApi,
    private val apiConfig: ApiConfig,
) {
    suspend fun getAll(previewLimit: Int = 20): AllFavoritesDto {
        return favoriteApi.getAll(previewLimit)
    }

    suspend fun getCounts(): FavoriteCountsDto {
        return favoriteApi.getCounts()
    }

    suspend fun getMovies(
        page: Int = 1,
        limit: Int = 20,
        sortBy: String = "addedAt",
        sortOrder: String = "desc",
    ): PaginatedResponse<FavoriteMediaItemDto> {
        return favoriteApi.getMovies(page, limit, sortBy, sortOrder)
    }

    suspend fun getTvShows(
        page: Int = 1,
        limit: Int = 20,
        sortBy: String = "addedAt",
        sortOrder: String = "desc",
    ): PaginatedResponse<FavoriteMediaItemDto> {
        return favoriteApi.getTvShows(page, limit, sortBy, sortOrder)
    }

    fun getPosterUrl(posterPath: String?): String? {
        return ImageUrlBuilder.buildPosterUrl(posterPath, apiConfig)
    }
}
