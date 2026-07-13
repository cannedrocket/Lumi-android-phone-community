package com.lumi.app.data.repository

import com.lumi.app.data.remote.api.MediaLibraryApi
import com.lumi.app.data.remote.dto.MediaLibraryDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaLibraryRepository @Inject constructor(
    private val mediaLibraryApi: MediaLibraryApi,
) {

    suspend fun getLibraries(): List<MediaLibraryDto> {
        return mediaLibraryApi.list().data
    }

    suspend fun getMovieLibraries(): List<MediaLibraryDto> {
        return getLibraries().filter { it.type == "MOVIE" || it.type == "MIXED" }
    }

    suspend fun getTvShowLibraries(): List<MediaLibraryDto> {
        return getLibraries().filter { it.type == "TV_SHOW" || it.type == "MIXED" }
    }

    suspend fun hasAnimeLibrary(): Boolean {
        return getLibraries().any { it.type == "ANIME" }
    }
}
