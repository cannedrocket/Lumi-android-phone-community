package com.lumi.app.data.repository

import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.util.ImageUrlBuilder
import com.lumi.app.data.remote.api.MediaItemApi
import com.lumi.app.data.remote.api.RecommendationApi
import com.lumi.app.data.remote.dto.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaRepository @Inject constructor(
    private val mediaItemApi: MediaItemApi,
    private val recommendationApi: RecommendationApi,
    private val apiConfig: ApiConfig,
) {

    suspend fun getMovies(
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
        audioLanguage: String? = null,
        subtitleLanguage: String? = null,
        libraryId: String? = null,
    ): PaginatedResponse<MediaItemDto> {
        return mediaItemApi.listMovies(
            page = page,
            pageSize = pageSize,
            sortBy = sortBy,
            sortOrder = sortOrder,
            genre = genre,
            year = year,
            yearFrom = yearFrom,
            yearTo = yearTo,
            country = country,
            watchStatus = watchStatus,
            resolution = resolution,
            libraryId = libraryId,
        )
    }

    suspend fun getTvShows(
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
        return mediaItemApi.listTvShows(
            page = page,
            pageSize = pageSize,
            sortBy = sortBy,
            sortOrder = sortOrder,
            genre = genre,
            year = year,
            country = country,
            watchStatus = watchStatus,
            libraryId = libraryId,
        )
    }

    suspend fun getAnime(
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
        return mediaItemApi.listAnime(
            page = page,
            pageSize = pageSize,
            sortBy = sortBy,
            sortOrder = sortOrder,
            genre = genre,
            yearFrom = yearFrom,
            yearTo = yearTo,
            watchStatus = watchStatus,
            animeSeason = animeSeason,
            animeSeasonYear = animeSeasonYear,
        )
    }

    suspend fun getAnimeFranchise(id: String): AnimeFranchiseDetailDto {
        return mediaItemApi.getAnimeFranchise(id)
    }

    suspend fun getMediaDetail(id: String): MediaItemDto {
        return mediaItemApi.getById(id)
    }

    suspend fun getSeasons(tvShowId: String): List<SeasonDto> {
        return mediaItemApi.getSeasons(tvShowId)
    }

    suspend fun getEpisodes(seasonId: String): List<EpisodeDto> {
        return mediaItemApi.getEpisodes(seasonId)
    }

    suspend fun getRecentlyAdded(limit: Int = 20, type: String? = null): List<MediaItemDto> {
        return mediaItemApi.recentlyAdded(limit, type)
    }

    suspend fun getHeroItems(limit: Int = 8): List<HeroItemDto> {
        return recommendationApi.getHeroItems(limit)
    }

    suspend fun getPopular(limit: Int = 20): List<MediaItemDto> {
        return recommendationApi.getPopular(limit = limit)
    }

    suspend fun getTrending(limit: Int = 20): List<MediaItemDto> {
        return recommendationApi.getTrending(limit)
    }

    suspend fun getSimilar(mediaItemId: String, limit: Int = 20): List<MediaItemDto> {
        return recommendationApi.getSimilar(mediaItemId, limit)
    }

    suspend fun toggleFavorite(id: String): MediaItemDto {
        return mediaItemApi.toggleFavorite(id)
    }

    suspend fun markWatched(id: String) {
        mediaItemApi.markWatched(id)
    }

    suspend fun deleteMediaItem(id: String, deleteFiles: Boolean = false): DeleteResultDto {
        return mediaItemApi.delete(id, deleteFiles)
    }

    suspend fun searchMovieMetadata(query: String, year: Int? = null, language: String = "zh-CN"): List<MetadataSearchResultDto> {
        return mediaItemApi.searchMovieMetadata(query, year, language)
    }

    suspend fun searchTvShowMetadata(query: String, year: Int? = null, language: String = "zh-CN"): List<MetadataSearchResultDto> {
        return mediaItemApi.searchTvShowMetadata(query, year, language)
    }

    suspend fun updateItemMetadata(mediaItemId: String, externalId: String, type: String, language: String = "zh-CN") {
        mediaItemApi.updateItemMetadata(mediaItemId, externalId, type, language)
    }

    fun getPosterUrl(item: MediaItemDto): String? {
        return ImageUrlBuilder.buildPosterUrl(item.posterPath, apiConfig)
    }

    fun getFanartUrl(item: MediaItemDto): String? {
        return ImageUrlBuilder.buildFanartUrl(item.fanartPath, apiConfig)
    }

    fun getLogoUrl(logoPath: String?): String? {
        return ImageUrlBuilder.buildUrl(logoPath, apiConfig)
    }

    fun buildImageUrl(path: String?): String? {
        return ImageUrlBuilder.buildUrl(path, apiConfig)
    }

    suspend fun getSeasonMetadata(
        showId: String,
        seasonNumber: Int,
        language: String = "en-US",
    ): TmdbSeasonMetadataDto? {
        return mediaItemApi.getSeasonMetadata(showId, seasonNumber, language)
    }
}
