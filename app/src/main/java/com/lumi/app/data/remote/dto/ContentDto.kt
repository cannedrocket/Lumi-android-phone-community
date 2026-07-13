package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable


@Serializable
data class SearchResultDto(
    val id: String,
    val title: String,
    val type: String, // "MOVIE" | "TV_SHOW"
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val year: Int? = null,
    val endYear: Int? = null,
    val rating: Double? = null,
    val overview: String? = null,
    val isWatched: Boolean? = null,
    val isFavorite: Boolean? = null,
    val genres: List<String>? = null,
)

@Serializable
data class SearchPageDto(
    val data: List<SearchResultDto> = emptyList(),
    val pagination: SearchPaginationDto = SearchPaginationDto(),
) {
    val page: Int get() = pagination.page
    val totalPages: Int get() = pagination.totalPages
    val total: Int get() = pagination.total
}

@Serializable
data class SearchPaginationDto(
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val totalPages: Int = 1,
)

@Serializable
data class QuickSearchResultDto(
    val id: String,
    val title: String,
    val type: String,
    val posterPath: String? = null,
    val year: Int? = null,
    val endYear: Int? = null,
)

@Serializable
data class SearchHistoryItemDto(
    val query: String,
    val timestamp: String? = null,
)


@Serializable
data class AllFavoritesDto(
    val movies: List<FavoriteMediaItemDto> = emptyList(),
    val tvShows: List<FavoriteMediaItemDto> = emptyList(),
    val liveTvChannels: List<FavoriteLiveTvChannelDto> = emptyList(),
    val counts: FavoriteCountsDto = FavoriteCountsDto(),
)

@Serializable
data class FavoriteMediaItemDto(
    val id: String,
    val mediaItemId: String? = null,
    val title: String,
    val posterPath: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val type: String? = null,
    val isWatched: Boolean? = null,
    val addedAt: String? = null,
)

@Serializable
data class FavoriteLiveTvChannelDto(
    val id: String,
    val channelId: String? = null,
    val name: String,
    val logoUrl: String? = null,
    val groupTitle: String? = null,
    val addedAt: String? = null,
)

@Serializable
data class FavoriteCountsDto(
    val total: Int = 0,
    val movies: Int = 0,
    val tvShows: Int = 0,
    val liveTv: Int = 0,
)


@Serializable
data class CollectionDto(
    val id: String,
    val name: String,
    val originalName: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val movieCount: Int? = null,
    val watchedCount: Int? = null,
    val totalRuntime: Int? = null,
    val averageRating: Double? = null,
    val items: List<CollectionItemDto>? = null,
    val allMovies: List<CollectionMovieDto>? = null,
)

@Serializable
data class CollectionItemDto(
    val id: String,
    val title: String = "",
    val posterPath: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val mediaItemId: String? = null,
    val isWatched: Boolean? = null,
    val isFavorite: Boolean? = null,
    val mediaItem: CollectionItemMediaDto? = null,
)

@Serializable
data class CollectionItemMediaDto(
    val id: String,
    val title: String = "",
    val originalTitle: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val overview: String? = null,
    val runtime: Int? = null,
    val isWatched: Boolean? = null,
    val isFavorite: Boolean? = null,
)

@Serializable
data class CollectionMovieDto(
    val id: String,
    val title: String,
    val originalTitle: String? = null,
    val posterPath: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val overview: String? = null,
    val mediaItemId: String? = null,
    val isLocal: Boolean = false,
    val isWatched: Boolean? = null,
    val isFavorite: Boolean? = null,
    val runtime: Int? = null,
    val order: Int? = null,
)

@Serializable
data class CollectionListPageDto(
    val data: List<CollectionDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto(),
)


@Serializable
data class PersonDto(
    val id: String,
    val name: String,
    val profilePath: String? = null,
    val biography: String? = null,
    val birthday: String? = null,
    val deathday: String? = null,
    val placeOfBirth: String? = null,
    val knownForDepartment: String? = null,
    val alsoKnownAs: List<String>? = null,
    val popularity: Double? = null,
    val gender: Int? = null,
    val knownFor: List<KnownForItemDto>? = null,
    val filmography: List<TmdbFilmographyItemDto>? = null,
)

@Serializable
data class KnownForItemDto(
    val id: String,
    val title: String,
    val type: String? = null,
    val posterPath: String? = null,
)

@Serializable
data class TmdbFilmographyItemDto(
    val id: String,
    val title: String,
    val originalTitle: String? = null,
    val type: String,
    val posterPath: String? = null,
    val character: String? = null,
    val job: String? = null,
    val releaseDate: String? = null,
    val voteAverage: Double? = null,
    val voteCount: Int? = null,
    val popularity: Double? = null,
)

@Serializable
data class LibraryCheckItemDto(
    val id: String,
    val posterPath: String? = null,
    val type: String? = null,
)

@Serializable
data class ImdbPersonDto(
    val id: String,
    val name: String,
    val photoUrl: String? = null,
    val birthYear: Int? = null,
    val deathYear: Int? = null,
    val primaryProfession: String? = null,
    val biography: String? = null,
    val filmography: List<ImdbFilmographyItemDto>? = null,
)

@Serializable
data class ImdbFilmographyItemDto(
    val id: String,
    val title: String,
    val year: Int? = null,
    val category: String? = null,
    val characters: String? = null,
    val rating: Double? = null,
    val posterUrl: String? = null,
    val isLocal: Boolean = false,
    val mediaItemId: String? = null,
)
