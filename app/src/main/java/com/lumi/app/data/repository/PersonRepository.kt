package com.lumi.app.data.repository

import com.lumi.app.core.network.ApiConfig
import com.lumi.app.data.remote.api.PersonApi
import com.lumi.app.data.remote.dto.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PersonRepository @Inject constructor(
    private val personApi: PersonApi,
    private val apiConfig: ApiConfig,
) {
    suspend fun getPerson(personId: String, language: String = "zh-CN"): PersonDto {
        return personApi.getPerson(personId, language)
    }

    suspend fun checkByTmdbIds(tmdbIds: List<Map<String, String>>): Map<String, LibraryCheckItemDto> {
        return personApi.checkByTmdbIds(tmdbIds)
    }

    fun resolveImageUrl(path: String?): String? {
        if (path.isNullOrBlank()) return null
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        if (path.startsWith("/")) {
            val base = apiConfig.baseUrl.value.trimEnd('/')
            return "${base}${path}"
        }
        return null
    }

    fun resolveProfileUrl(path: String?): String? {
        return resolveImageUrl(path)
    }
}
