package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable


@Serializable
data class PlaylistSummaryDto(
    val id: String,
    val name: String,
    val coverPath: String? = null,
    val isPublic: Boolean = false,
    val itemCount: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class PlaylistPageDto(
    val data: List<PlaylistSummaryDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto(),
)

@Serializable
data class PlaylistDetailDto(
    val id: String,
    val userId: String = "",
    val name: String,
    val description: String? = null,
    val coverPath: String? = null,
    val isPublic: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
    val itemCount: Int = 0,
    val totalDuration: Int = 0,
    val items: List<PlaylistItemDto> = emptyList(),
)

@Serializable
data class PlaylistItemDto(
    val id: String,
    val sortOrder: Int = 0,
    val note: String? = null,
    val addedAt: String = "",
    val mediaItem: PlaylistMediaItemDto = PlaylistMediaItemDto(),
)

@Serializable
data class PlaylistMediaItemDto(
    val id: String = "",
    val type: String = "",
    val title: String = "",
    val originalTitle: String? = null,
    val year: Int? = null,
    val posterPath: String? = null,
    val fanartPath: String? = null,
    val rating: Float? = null,
    val runtime: Int? = null,
    val isWatched: Boolean = false,
    val isFavorite: Boolean = false,
)
