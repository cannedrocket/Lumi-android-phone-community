package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaItemApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun listMovies(
        page: Int = 1,
        pageSize: Int = 20,
        sortBy: String? = null,
        sortOrder: String? = null,
        genre: String? = null,
        year: Int? = null,
        yearFrom: Int? = null,
        yearTo: Int? = null,
        country: String? = null,
        watchStatus: String? = null,
        resolution: String? = null,
        libraryId: String? = null,
    ): PaginatedResponse<MediaItemDto> {
        val input = buildJsonObject {
            put("page", page)
            put("pageSize", pageSize)
            sortBy?.let { put("sortBy", it) }
            sortOrder?.let { put("sortOrder", it) }
            genre?.let { put("genre", it) }
            year?.let { put("year", it) }
            yearFrom?.let { put("yearFrom", it) }
            yearTo?.let { put("yearTo", it) }
            country?.let { put("region", it) }
            watchStatus?.let { put("watchStatus", it) }
            resolution?.let { put("resolution", it) }
            libraryId?.let { put("libraryId", it) }
        }
        val result = trpcClient.query("mediaItem.listMovies", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun listTvShows(
        page: Int = 1,
        pageSize: Int = 20,
        sortBy: String? = null,
        sortOrder: String? = null,
        genre: String? = null,
        year: Int? = null,
        country: String? = null,
        watchStatus: String? = null,
        libraryId: String? = null,
    ): PaginatedResponse<MediaItemDto> {
        val input = buildJsonObject {
            put("page", page)
            put("pageSize", pageSize)
            sortBy?.let { put("sortBy", it) }
            sortOrder?.let { put("sortOrder", it) }
            genre?.let { put("genre", it) }
            year?.let { put("year", it) }
            country?.let { put("region", it) }
            watchStatus?.let { put("watchStatus", it) }
            libraryId?.let { put("libraryId", it) }
        }
        val result = trpcClient.query("mediaItem.listTvShows", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun listAnime(
        page: Int = 1,
        pageSize: Int = 30,
        sortBy: String? = null,
        sortOrder: String? = null,
        genre: String? = null,
        yearFrom: Int? = null,
        yearTo: Int? = null,
        watchStatus: String? = null,
        animeSeason: String? = null,
        animeSeasonYear: Int? = null,
    ): PaginatedResponse<AnimeFranchiseDto> {
        val input = buildJsonObject {
            put("page", page)
            put("pageSize", pageSize)
            sortBy?.let { put("sortBy", it) }
            sortOrder?.let { put("sortOrder", it) }
            genre?.let { put("genre", it) }
            yearFrom?.let { put("yearFrom", it) }
            yearTo?.let { put("yearTo", it) }
            watchStatus?.let { put("watchStatus", it) }
            animeSeason?.let { put("animeSeason", it) }
            animeSeasonYear?.let { put("animeSeasonYear", it) }
        }
        val result = trpcClient.query("mediaItem.listAnime", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getAnimeFranchise(id: String): AnimeFranchiseDetailDto {
        val input = buildJsonObject { put("id", id) }
        val result = trpcClient.query("mediaItem.getAnimeFranchise", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getById(id: String): MediaItemDto {
        val input = buildJsonObject { put("id", id) }
        val result = trpcClient.query("mediaItem.get", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getSeasons(tvShowId: String): List<SeasonDto> {
        val input = buildJsonObject { put("tvShowId", tvShowId) }
        val result = trpcClient.query("mediaItem.getSeasons", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getEpisodes(seasonId: String): List<EpisodeDto> {
        val input = buildJsonObject {
            put("seasonId", seasonId)
        }
        val result = trpcClient.query("mediaItem.getEpisodes", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun recentlyAdded(
        limit: Int = 20,
        type: String? = null,
        libraryId: String? = null,
    ): List<MediaItemDto> {
        val input = buildJsonObject {
            put("limit", limit)
            type?.let { put("type", it) }
            libraryId?.let { put("libraryId", it) }
        }
        val result = trpcClient.query("mediaItem.recentlyAdded", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun toggleFavorite(id: String): MediaItemDto {
        val input = buildJsonObject { put("id", id) }
        val result = trpcClient.mutate("mediaItem.toggleFavorite", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun getNextEpisodeInShow(episodeId: String): NextEpisodeDto? {
        val input = buildJsonObject { put("episodeId", episodeId) }
        return try {
            val result = trpcClient.query("mediaItem.getNextEpisodeInShow", input)
            when {
                result is JsonNull -> null
                result is JsonObject && result["episode"] is JsonObject -> json.decodeFromJsonElement(result["episode"]!!)
                else -> json.decodeFromJsonElement(result)
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun markWatched(id: String) {
        val input = buildJsonObject { put("id", id) }
        trpcClient.mutate("mediaItem.markWatched", input)
    }

    suspend fun delete(id: String, deleteFiles: Boolean = false): DeleteResultDto {
        val input = buildJsonObject {
            put("id", id)
            put("deleteFiles", deleteFiles)
        }
        val result = trpcClient.mutate("mediaItem.delete", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun searchMovieMetadata(query: String, year: Int? = null, language: String = "zh-CN"): List<MetadataSearchResultDto> {
        val input = buildJsonObject {
            put("query", query)
            year?.let { put("year", it) }
            put("language", language)
        }
        val result = trpcClient.query("metadata.searchMovies", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun searchTvShowMetadata(query: String, year: Int? = null, language: String = "zh-CN"): List<MetadataSearchResultDto> {
        val input = buildJsonObject {
            put("query", query)
            year?.let { put("year", it) }
            put("language", language)
        }
        val result = trpcClient.query("metadata.searchTvShows", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun updateItemMetadata(
        mediaItemId: String,
        externalId: String,
        type: String,
        language: String = "zh-CN",
    ) {
        val input = buildJsonObject {
            put("mediaItemId", mediaItemId)
            put("externalId", externalId)
            put("type", type)
            put("language", language)
            put("provider", "TMDB")
        }
        trpcClient.mutate("metadata.updateItemMetadata", input)
    }

    suspend fun getSeasonMetadata(
        showId: String,
        seasonNumber: Int,
        language: String = "en-US",
    ): TmdbSeasonMetadataDto? {
        val input = buildJsonObject {
            put("showId", showId)
            put("seasonNumber", seasonNumber)
            put("provider", "TMDB")
            put("language", language)
        }
        return try {
            val result = trpcClient.query("metadata.getSeason", input)
            json.decodeFromJsonElement(result)
        } catch (_: Exception) {
            null
        }
    }
}
