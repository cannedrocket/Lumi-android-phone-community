package com.lumi.app.data.repository

import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.util.ImageUrlBuilder
import com.lumi.app.data.remote.api.PlaylistApi
import com.lumi.app.data.remote.dto.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaylistRepository @Inject constructor(
    private val playlistApi: PlaylistApi,
    private val apiConfig: ApiConfig,
) {
    suspend fun list(
        search: String? = null,
        page: Int = 1,
        limit: Int = 24,
    ): PlaylistPageDto {
        return playlistApi.list(search, page, limit)
    }

    suspend fun listPublic(
        search: String? = null,
        page: Int = 1,
        limit: Int = 24,
    ): PlaylistPageDto {
        return playlistApi.listPublic(search, page, limit)
    }

    suspend fun get(id: String): PlaylistDetailDto {
        return playlistApi.get(id)
    }

    suspend fun create(
        name: String,
        description: String? = null,
        isPublic: Boolean = false,
    ): PlaylistDetailDto {
        return playlistApi.create(name, description, isPublic)
    }

    suspend fun delete(id: String) {
        playlistApi.delete(id)
    }

    fun getCoverUrl(coverPath: String?): String? {
        return ImageUrlBuilder.buildUrl(coverPath, apiConfig)
    }

    fun getPosterUrl(posterPath: String?): String? {
        return ImageUrlBuilder.buildPosterUrl(posterPath, apiConfig)
    }
}
