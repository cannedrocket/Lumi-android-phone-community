package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubtitleApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun searchByMediaItem(
        mediaItemId: String,
        languages: List<String>,
        fileId: String? = null,
    ): List<SubtitleSearchResultDto> {
        val input = buildJsonObject {
            put("mediaItemId", mediaItemId)
            putJsonArray("languages") {
                languages.forEach { add(it) }
            }
            fileId?.let { put("fileId", it) }
        }
        val result = trpcClient.query("subtitle.searchByMediaItem", input)
        val resultsArray = (result as? JsonObject)?.get("results")
            ?: return emptyList()
        return json.decodeFromJsonElement(resultsArray)
    }

    suspend fun download(
        subtitle: SubtitleSearchResultDto,
        mediaFileId: String,
    ): SubtitleDownloadResultDto {
        val input = buildJsonObject {
            putJsonObject("subtitle") {
                put("id", subtitle.id)
                put("provider", subtitle.provider)
                put("title", subtitle.title)
                put("language", subtitle.language)
                put("languageName", subtitle.languageName)
                put("format", subtitle.format)
                subtitle.downloadCount?.let { put("downloadCount", it) }
                subtitle.uploadDate?.let { put("uploadDate", it) }
                subtitle.uploader?.let { put("uploader", it) }
                subtitle.isHashMatch?.let { put("isHashMatch", it) }
                subtitle.aiTranslated?.let { put("aiTranslated", it) }
                subtitle.machineTranslated?.let { put("machineTranslated", it) }
                subtitle.hearingImpaired?.let { put("hearingImpaired", it) }
                subtitle.isForced?.let { put("isForced", it) }
                subtitle.fps?.let { put("fps", it) }
                subtitle.rating?.let { put("rating", it) }
                subtitle.votes?.let { put("votes", it) }
                subtitle.release?.let { put("release", it) }
                subtitle.comments?.let { put("comments", it) }
                subtitle.featureId?.let { put("featureId", it) }
                subtitle.fileId?.let { put("fileId", it) }
            }
            put("mediaFileId", mediaFileId)
        }
        val result = trpcClient.mutate("subtitle.download", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun quickAlign(
        mediaFileId: String,
        externalSubtitleIndex: Int,
    ): SubtitleQuickAlignResultDto {
        val input = buildJsonObject {
            put("mediaFileId", mediaFileId)
            put("externalSubtitleIndex", externalSubtitleIndex)
        }
        val result = trpcClient.mutate("subtitleAlignment.quickAlign", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun preciseAlign(
        mediaFileId: String,
        externalSubtitleIndex: Int,
    ): SubtitlePreciseAlignResultDto? {
        val input = buildJsonObject {
            put("mediaFileId", mediaFileId)
            put("externalSubtitleIndex", externalSubtitleIndex)
        }
        val result = trpcClient.mutate("subtitleAlignment.preciseAlign", input)
        if (result is JsonNull) return null
        return json.decodeFromJsonElement(result)
    }
}
