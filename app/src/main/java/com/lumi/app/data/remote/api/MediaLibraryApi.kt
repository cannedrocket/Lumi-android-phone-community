package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.MediaLibraryDto
import com.lumi.app.data.remote.dto.PaginatedResponse
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaLibraryApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun list(): PaginatedResponse<MediaLibraryDto> {
        val result = trpcClient.query("mediaLibrary.list")
        return json.decodeFromJsonElement(result)
    }
}
