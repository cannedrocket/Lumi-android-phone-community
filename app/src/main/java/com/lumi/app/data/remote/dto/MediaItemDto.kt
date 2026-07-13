package com.lumi.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive


@Serializable
data class MediaItemDto(
    val id: String,
    val title: String,
    val originalTitle: String? = null,
    val type: String, // "MOVIE" | "TV_SHOW"
    val year: Int? = null,
    val endYear: Int? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val rating: Double? = null,
    val voteCount: Int? = null,
    val runtime: Int? = null,
    val genres: List<String>? = null,
    val country: String? = null,
    val language: String? = null,
    val tmdbId: Int? = null,
    val imdbId: String? = null,
    val status: String? = null,
    val tagline: String? = null,
    val certification: String? = null,
    val resolution: String? = null,
    val releaseDate: String? = null,
    val addedAt: String? = null,
    val updatedAt: String? = null,
    val libraryId: String? = null,

    val isWatched: Boolean? = null,
    val isFavorite: Boolean? = null,
    val watchProgress: Double? = null, // 0.0 ~ 1.0
    val playbackProgress: PlaybackProgressDto? = null,

    val files: List<MediaFileDto>? = null,
    val extras: List<MediaFileDto>? = null,
    val trailers: List<MediaTrailerDto>? = null,
    val trailerUrl: String? = null,

    val seasonCount: Int? = null,
    val episodeCount: Int? = null,

    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val absoluteNumber: Int? = null,
    val specialType: String? = null,
    val grandparentId: String? = null,
    val showTitle: String? = null,

    val cast: List<CastMemberDto>? = null,

    val crew: List<CrewMemberDto>? = null,
    val directors: List<CrewMemberDto>? = null,
    val writers: List<CrewMemberDto>? = null,

    val logoPath: String? = null,

    val collections: List<CollectionBriefDto>? = null,

    val metadataLanguage: String? = null,
)

@Serializable
data class MediaFileDto(
    val id: String,
    val mediaItemId: String? = null,
    val filePath: String? = null,
    val fileName: String? = null,
    val fileSize: Long? = null,
    val container: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val resolution: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val duration: Double? = null,
    val bitrate: Double? = null,
    val audioChannels: Int? = null,
    val isHDR: Boolean? = null,
    val isDolbyVision: Boolean? = null,
    val audioStreams: List<MediaAudioStreamDto>? = null,
    val subtitleStreams: List<MediaSubtitleStreamDto>? = null,
    val audioTracks: List<AudioTrackDto>? = null,
    val subtitleTracks: List<SubtitleTrackDto>? = null,
    val storageType: String? = null,
    val isExtra: Boolean? = null,
    val extraType: String? = null,
)

@Serializable
data class MediaTrailerDto(
    val id: String,
    val source: String? = null,
    val title: String? = null,
    val mediaItemId: String? = null,
    val fileId: String? = null,
    val url: String? = null,
    val extraType: String? = null,
    val resolution: String? = null,
    val duration: Int? = null,
)

@Serializable
data class MediaAudioStreamDto(
    val index: Int,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null,
    val channels: Int? = null,
    val channelLayout: String? = null,
    val bitrate: Double? = null,
    val sampleRate: Int? = null,
    val isDefault: Boolean = false,
    val isUserPreferred: Boolean = false,
)

@Serializable
data class MediaSubtitleStreamDto(
    val index: Int,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null,
    val isDefault: Boolean = false,
    val isForced: Boolean = false,
    val isExternal: Boolean = false,
    val isHearingImpaired: Boolean = false,
    val isUserPreferred: Boolean = false,
    val path: String? = null,
) {
    val isTextBased: Boolean
        get() {
            val c = codec?.lowercase() ?: return true
            val graphicCodecs = listOf(
                "hdmv_pgs_subtitle",
                "pgs",
                "pgssub",
                "dvd_subtitle",
                "dvdsub",
                "vobsub",
                "dvb_subtitle",
                "dvbsub",
                "dvb_teletext",
                "teletext",
                "xsub",
                "arib_caption",
                "aribcaption",
            )
            return graphicCodecs.none { c.contains(it) }
        }
}

@Serializable
data class AudioTrackDto(
    val index: Int,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null,
    val channels: Int? = null,
    val channelLayout: String? = null,
    val sampleRate: Int? = null,
    val bitrate: Double? = null,
    val isDefault: Boolean = false,
    val isForced: Boolean = false,
    val isUserPreferred: Boolean = false,
)

@Serializable
data class SubtitleTrackDto(
    val index: Int,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null,
    val isDefault: Boolean = false,
    val isForced: Boolean = false,
    val isExternal: Boolean = false,
    val isUserPreferred: Boolean = false,
    val isTextBased: Boolean? = null,
    val requiresBurning: Boolean? = null,
    val path: String? = null,
)

@Serializable
data class CastMemberDto(
    val id: String? = null,
    val name: String,
    val character: String? = null,
    val profilePath: String? = null,
    val order: Int? = null,
    val imdbId: String? = null,
    val tmdbId: Int? = null,
)


@Serializable
data class AnimeFranchiseDto(
    val id: String,
    val name: String? = null,
    val title: String? = null,
    val year: Int? = null,
    val endYear: Int? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val rating: Double? = null,
    val genres: List<String>? = null,
    val itemCount: Int? = null,
    val animeSeason: String? = null,
    val animeSeasonYear: Int? = null,
    val isWatched: Boolean? = null,
    val isFavorite: Boolean? = null,
) {
    val displayTitle: String get() = name ?: title ?: id
}

@Serializable
data class AnimeFranchiseDetailDto(
    val id: String,
    val name: String,
    val title: String? = null,
    val year: Int? = null,
    val endYear: Int? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val rating: Double? = null,
    val genres: List<String>? = null,
    val studios: List<String>? = null,
    val networks: List<String>? = null,
    val cast: List<AnimeCastMemberDto>? = null,
    val crew: List<AnimeCrewMemberDto>? = null,
    val items: List<AnimeIncludedItemDto> = emptyList(),
) {
    val displayTitle: String get() = name.ifBlank { title ?: id }
}

@Serializable
data class AnimeIncludedItemDto(
    val id: String,
    val type: String,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val endYear: Int? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val rating: Double? = null,
    val genres: List<String>? = null,
    val cast: List<AnimeCastMemberDto>? = null,
    val crew: List<AnimeCrewMemberDto>? = null,
    val runtime: Int? = null,
    val seasonCount: Int? = null,
    val episodeCount: Int? = null,
)

@Serializable
data class AnimeCastMemberDto(
    val id: JsonElement? = null,
    val name: String,
    val character: String? = null,
    val characterId: JsonElement? = null,
    val characterName: String? = null,
    val characterImage: String? = null,
    val role: String? = null,
    val profilePath: String? = null,
    val order: Int? = null,
    val voiceActorId: JsonElement? = null,
    val voiceActorName: String? = null,
    val voiceActorImage: String? = null,
    val voiceActorLanguage: String? = null,
)

@Serializable
data class AnimeCrewMemberDto(
    val id: JsonElement? = null,
    val name: String,
    val job: String? = null,
    val department: String? = null,
    val profilePath: String? = null,
)

@Serializable
data class CrewMemberDto(
    val id: String? = null,
    val name: String,
    val job: String? = null,
    val department: String? = null,
    val profilePath: String? = null,
)

@Serializable
data class CollectionBriefDto(
    val id: String,
    val name: String,
    val originalName: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val tmdbId: Int? = null,
)

@Serializable
data class SeasonDto(
    val id: String? = null,
    val seasonNumber: Int = 0,
    @SerialName("title")
    val name: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val episodeCount: Int? = null,
    val airDate: String? = null,
    val extras: List<MediaFileDto>? = null,
    val trailers: List<MediaTrailerDto>? = null,
    val trailerUrl: String? = null,
)

@Serializable
data class EpisodeDto(
    val id: String,
    val title: String? = null,
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val overview: String? = null,
    val stillPath: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val airDate: String? = null,
    val runtime: Int? = null,
    val rating: Double? = null,
    val isWatched: Boolean? = null,
    val watchProgress: JsonElement? = null,
    val bestFile: MediaFileDto? = null,
    val extras: List<MediaFileDto>? = null,
    val trailers: List<MediaTrailerDto>? = null,
    val trailerUrl: String? = null,
) {
    val thumbnailPath: String? get() = stillPath ?: posterPath

    val computedWatchProgress: Double? get() {
        if (watchProgress == null) return null
        return when (watchProgress) {
            is JsonPrimitive -> watchProgress.doubleOrNull?.let { it / 100.0 }
            is JsonObject -> {
                val progressVal = watchProgress.jsonObject["progress"]?.jsonPrimitive?.doubleOrNull
                progressVal?.let { it / 100.0 }
            }
            else -> null
        }
    }

    val computedIsWatched: Boolean get() {
        if (isWatched == true) return true
        if (watchProgress is JsonObject) {
            val watched = watchProgress.jsonObject["watched"]?.jsonPrimitive
            return watched?.content == "true"
        }
        return false
    }
}


@Serializable
data class PaginatedResponse<T>(
    val data: List<T>,
    val pagination: PaginationDto? = null,
)

@Serializable
data class PaginationDto(
    val page: Int? = null,
    val limit: Int? = null,
    val total: Int? = null,
    val totalPages: Int? = null,
    val hasMore: Boolean? = null,
    val nextCursor: Int? = null,
)


@Serializable
data class DeleteResultDto(
    val success: Boolean,
    val filesDeleted: Int = 0,
    val foldersDeleted: Int = 0,
    val errors: List<String> = emptyList(),
)


@Serializable
data class MetadataSearchResultDto(
    val id: String,
    val title: String? = null,
    val name: String? = null,
    val originalTitle: String? = null,
    val originalName: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val voteAverage: Double? = null,
) {
    val displayTitle: String get() = title ?: name ?: originalTitle ?: originalName ?: "Unknown"

    val displayDate: String? get() = releaseDate ?: firstAirDate

    val displayYear: Int? get() = displayDate?.take(4)?.toIntOrNull()
}


@Serializable
data class TmdbSeasonMetadataDto(
    val id: String,
    val showId: String,
    val seasonNumber: Int,
    val name: String? = null,
    val overview: String? = null,
    val airDate: String? = null,
    val posterPath: String? = null,
    val episodes: List<TmdbEpisodeMetadataDto>? = null,
)

@Serializable
data class TmdbEpisodeMetadataDto(
    val id: String,
    val showId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String? = null,
    val overview: String? = null,
    val airDate: String? = null,
    val runtime: Int? = null,
    val stillPath: String? = null,
    val voteAverage: Double? = null,
    val voteCount: Int? = null,
)
