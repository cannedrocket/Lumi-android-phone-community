package com.lumi.app.presentation.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.OfflineDownloadItemDto
import com.lumi.app.data.repository.ConvertRepository
import com.lumi.app.data.repository.LocalOfflineDownloadState
import com.lumi.app.data.repository.LocalOfflineDownloadStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OfflineDownloadsState(
    val kind: String = "conversion",
    val isLoading: Boolean = true,
    val items: List<OfflineDownloadItemDto> = emptyList(),
    val downloadStates: Map<String, LocalOfflineDownloadState> = emptyMap(),
    val errorMessage: String? = null,
    val completedTitle: String? = null,
)

@HiltViewModel
class OfflineDownloadsViewModel @Inject constructor(
    private val convertRepository: ConvertRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(OfflineDownloadsState())
    val state: StateFlow<OfflineDownloadsState> = _state.asStateFlow()
    private var progressJob: Job? = null

    init {
        load()
        startProgressPolling()
    }

    fun setKind(kind: String) {
        if (_state.value.kind == kind) return
        _state.update { it.copy(kind = kind) }
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val response = convertRepository.listOfflineDownloads(kind = _state.value.kind)
                val states = convertRepository.getDownloadStates(response.items.map { it.localDownloadKey() })
                _state.update { it.copy(isLoading = false, items = response.items, downloadStates = states) }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load") }
            }
        }
    }

    fun download(item: OfflineDownloadItemDto) {
        val url = item.downloadUrl ?: return
        val fileName = item.title.replace(Regex("[\\\\/:*?\"<>|]"), "_") +
            if (item.kind == "conversion") ".mp4" else ".ts"
        convertRepository.enqueueDownload(url, fileName, item.localDownloadKey())
        refreshDownloadStates()
    }

    fun cancelDownload(item: OfflineDownloadItemDto) {
        convertRepository.cancelDownload(item.localDownloadKey())
        refreshDownloadStates()
    }

    fun clearCompletionMessage() {
        _state.update { it.copy(completedTitle = null) }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                refreshDownloadStates()
                delay(1000)
            }
        }
    }

    private fun refreshDownloadStates() {
        val items = _state.value.items
        if (items.isEmpty()) return

        val previous = _state.value.downloadStates
        val next = convertRepository.getDownloadStates(items.map { it.localDownloadKey() })
        val completedItem = items.firstOrNull { item ->
            val key = item.localDownloadKey()
            previous[key]?.status != LocalOfflineDownloadStatus.Completed &&
                next[key]?.status == LocalOfflineDownloadStatus.Completed
        }

        _state.update {
            it.copy(
                downloadStates = next,
                completedTitle = completedItem?.title ?: it.completedTitle,
            )
        }
    }
}

fun OfflineDownloadItemDto.localDownloadKey(): String = "$kind:$id"
