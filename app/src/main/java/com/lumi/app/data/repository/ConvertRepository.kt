package com.lumi.app.data.repository

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.storage.UserPreferences
import com.lumi.app.data.remote.api.ConvertApi
import com.lumi.app.data.remote.dto.ConvertOptionsDto
import com.lumi.app.data.remote.dto.OfflineDownloadsResponseDto
import com.lumi.app.data.remote.dto.ReadyConvertTaskDto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.runBlocking
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class LocalOfflineDownloadStatus {
    Idle,
    Queued,
    Downloading,
    Paused,
    Completed,
    Failed,
}

data class LocalOfflineDownloadState(
    val status: LocalOfflineDownloadStatus = LocalOfflineDownloadStatus.Idle,
    val downloadId: Long? = null,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long? = null,
    val fileName: String? = null,
    val localPath: String? = null,
    val reason: Int? = null,
) {
    val progress: Float?
        get() = totalBytes
            ?.takeIf { it > 0 }
            ?.let { (bytesDownloaded.toFloat() / it.toFloat()).coerceIn(0f, 1f) }
}

@Serializable
private data class OfflineDownloadRecord(
    val downloadId: Long,
    val fileName: String,
    val localPath: String,
)

@Singleton
class ConvertRepository @Inject constructor(
    private val convertApi: ConvertApi,
    private val apiConfig: ApiConfig,
    private val userPreferences: UserPreferences,
    @ApplicationContext private val context: Context,
) {
    private val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val prefs = context.getSharedPreferences("lumi_offline_downloads", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun createMovieTask(mediaItemId: String, mediaFileId: String?, options: ConvertOptionsDto = ConvertOptionsDto()) =
        convertApi.createMovieTask(mediaItemId, mediaFileId, options)

    suspend fun createEpisodeTask(episodeId: String, mediaFileId: String?, options: ConvertOptionsDto = ConvertOptionsDto()) =
        convertApi.createEpisodeTask(episodeId, mediaFileId, options)

    suspend fun createSeriesTasks(
        seriesId: String,
        seasonNumber: Int?,
        unwatchedOnly: Boolean,
        options: ConvertOptionsDto = ConvertOptionsDto(),
    ) = convertApi.createSeriesTasks(seriesId, seasonNumber, unwatchedOnly, options)

    suspend fun listReadyForMedia(mediaItemId: String?, mediaFileId: String?): List<ReadyConvertTaskDto> =
        convertApi.listReadyForMedia(mediaItemId, mediaFileId)

    suspend fun listReadyForMediaItems(mediaItemIds: List<String>): Map<String, List<ReadyConvertTaskDto>> =
        convertApi.listReadyForMediaItems(mediaItemIds)

    suspend fun listOfflineDownloads(kind: String? = null, status: String? = null): OfflineDownloadsResponseDto =
        convertApi.listOfflineDownloads(kind, status)

    fun enqueueDownload(downloadUrl: String, fileName: String, localKey: String? = null): Long {
        val safeFileName = sanitizeFileName(fileName)
        localKey?.let { key ->
            val existing = loadRecord(key)
            val existingState = existing?.let { queryState(it) }
            if (existingState?.status == LocalOfflineDownloadStatus.Completed) {
                return existing.downloadId
            }
            if (existingState?.status == LocalOfflineDownloadStatus.Queued
                || existingState?.status == LocalOfflineDownloadStatus.Downloading
                || existingState?.status == LocalOfflineDownloadStatus.Paused
            ) {
                return existing.downloadId
            }
        }

        val absoluteUrl = if (downloadUrl.startsWith("http://") || downloadUrl.startsWith("https://")) {
            downloadUrl
        } else {
            "${apiConfig.baseUrl.value.trimEnd('/')}/${downloadUrl.trimStart('/')}"
        }
        val destination = destinationFile(safeFileName)
        if (destination.exists()) {
            destination.delete()
        }

        val request = DownloadManager.Request(Uri.parse(absoluteUrl))
            .setTitle(safeFileName)
            .setDescription("LUMI offline file")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationUri(Uri.fromFile(destination))
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        runBlocking { userPreferences.getAccessToken() }?.let { token ->
            request.addRequestHeader("Authorization", "Bearer $token")
        }

        val downloadId = downloadManager.enqueue(request)
        localKey?.let { key ->
            saveRecord(key, OfflineDownloadRecord(downloadId, safeFileName, destination.absolutePath))
        }
        return downloadId
    }

    fun getDownloadState(localKey: String): LocalOfflineDownloadState =
        loadRecord(localKey)?.let { queryState(it) } ?: LocalOfflineDownloadState()

    fun getDownloadStates(localKeys: Collection<String>): Map<String, LocalOfflineDownloadState> =
        localKeys.associateWith { getDownloadState(it) }

    fun cancelDownload(localKey: String) {
        val record = loadRecord(localKey) ?: return
        downloadManager.remove(record.downloadId)
        prefs.edit().remove(recordPrefsKey(localKey)).apply()
    }

    private fun queryState(record: OfflineDownloadRecord): LocalOfflineDownloadState {
        val cursor = downloadManager.query(DownloadManager.Query().setFilterById(record.downloadId))
        cursor.use {
            if (it == null || !it.moveToFirst()) {
                return if (File(record.localPath).exists()) {
                    LocalOfflineDownloadState(
                        status = LocalOfflineDownloadStatus.Completed,
                        downloadId = record.downloadId,
                        fileName = record.fileName,
                        localPath = record.localPath,
                    )
                } else {
                    LocalOfflineDownloadState(
                        status = LocalOfflineDownloadStatus.Failed,
                        downloadId = record.downloadId,
                        fileName = record.fileName,
                        localPath = record.localPath,
                    )
                }
            }

            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)).takeIf { value -> value > 0 }
            val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)).takeIf { value -> value > 0 }
            val mappedStatus = when (status) {
                DownloadManager.STATUS_PENDING -> LocalOfflineDownloadStatus.Queued
                DownloadManager.STATUS_RUNNING -> LocalOfflineDownloadStatus.Downloading
                DownloadManager.STATUS_PAUSED -> LocalOfflineDownloadStatus.Paused
                DownloadManager.STATUS_SUCCESSFUL -> LocalOfflineDownloadStatus.Completed
                DownloadManager.STATUS_FAILED -> LocalOfflineDownloadStatus.Failed
                else -> LocalOfflineDownloadStatus.Idle
            }
            return LocalOfflineDownloadState(
                status = mappedStatus,
                downloadId = record.downloadId,
                bytesDownloaded = downloaded.coerceAtLeast(0),
                totalBytes = total,
                fileName = record.fileName,
                localPath = record.localPath,
                reason = reason,
            )
        }
    }

    private fun destinationFile(fileName: String): File {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: throw IllegalStateException("App download directory is unavailable")
        val dir = File(baseDir, "LUMI Downloads")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return File(dir, fileName)
    }

    private fun sanitizeFileName(fileName: String): String {
        val safe = fileName
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
        return safe.ifBlank { "lumi-download" }
    }

    private fun loadRecord(localKey: String): OfflineDownloadRecord? =
        prefs.getString(recordPrefsKey(localKey), null)?.let { value ->
            runCatching { json.decodeFromString<OfflineDownloadRecord>(value) }.getOrNull()
        }

    private fun saveRecord(localKey: String, record: OfflineDownloadRecord) {
        prefs.edit().putString(recordPrefsKey(localKey), json.encodeToString(record)).apply()
    }

    private fun recordPrefsKey(localKey: String): String = "download:$localKey"
}
