package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable


@Serializable
data class ProwlarrStatusDto(
    val isConfigured: Boolean = false,
    val isConnected: Boolean = false,
    val version: String? = null,
    val host: String = "",
    val port: Int = 0,
    val useSsl: Boolean = false,
    val enabled: Boolean = false,
)

@Serializable
data class ProwlarrSearchResultPageDto(
    val results: List<TorrentResultDto> = emptyList(),
    val total: Int? = null,
    val error: String? = null,
)

@Serializable
data class TorrentResultDto(
    val guid: String,
    val title: String,
    val downloadUrl: String = "",
    val magnetUrl: String? = null,
    val infoUrl: String? = null,
    val publishDate: String = "",
    val size: Long = 0,
    val categories: List<ProwlarrCategoryDto> = emptyList(),
    val indexerId: Int = 0,
    val indexerName: String = "",
    val seeders: Int? = null,
    val leechers: Int? = null,
    val grabs: Int? = null,
    val imdbId: String? = null,
    val tmdbId: Int? = null,
    val tvdbId: Int? = null,
    val year: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val resolution: String? = null,
    val codec: String? = null,
    val source: String? = null,
)

@Serializable
data class ProwlarrCategoryDto(
    val id: Int,
    val name: String,
    val subCategories: List<ProwlarrCategoryDto>? = null,
)

@Serializable
data class ProwlarrIndexerDto(
    val id: Int,
    val name: String,
    val enable: Boolean = true,
    val protocol: String = "",
    val categories: List<ProwlarrCategoryDto> = emptyList(),
)
