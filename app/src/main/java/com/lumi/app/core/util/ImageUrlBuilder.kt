package com.lumi.app.core.util

import com.lumi.app.core.network.ApiConfig

object ImageUrlBuilder {

    fun buildUrl(path: String?, apiConfig: ApiConfig): String? {
        if (path.isNullOrBlank()) return null

        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path
        }

        val baseUrl = apiConfig.baseUrl.value
        if (baseUrl.isBlank()) return null

        if (path.startsWith("/")) {
            return "${baseUrl.trimEnd('/')}$path"
        }

        return null
    }

    fun buildPosterUrl(
        posterPath: String?,
        apiConfig: ApiConfig,
    ): String? {
        return buildUrl(posterPath, apiConfig)
    }

    fun buildFanartUrl(
        fanartPath: String?,
        apiConfig: ApiConfig,
    ): String? {
        return buildUrl(fanartPath, apiConfig)
    }
}
