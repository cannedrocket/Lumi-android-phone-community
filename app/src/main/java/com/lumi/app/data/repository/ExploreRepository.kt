package com.lumi.app.data.repository

import com.lumi.app.data.remote.api.ExploreApi
import com.lumi.app.data.remote.dto.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExploreRepository @Inject constructor(
    private val exploreApi: ExploreApi,
) {
    suspend fun getProwlarrStatus(): ProwlarrStatusDto {
        return exploreApi.getProwlarrStatus()
    }

    suspend fun getProwlarrIndexers(): List<ProwlarrIndexerDto> {
        return exploreApi.getProwlarrIndexers()
    }

    suspend fun search(
        query: String,
        categories: List<Int>? = null,
        limit: Int = 30,
    ): ProwlarrSearchResultPageDto {
        return exploreApi.searchProwlarr(query, categories, limit = limit)
    }

    fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1_073_741_824 -> "%.1f GB".format(bytes / 1_073_741_824.0)
            bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
            bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
