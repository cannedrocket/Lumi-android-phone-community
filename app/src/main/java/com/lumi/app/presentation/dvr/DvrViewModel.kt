package com.lumi.app.presentation.dvr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.DvrRecordingDto
import com.lumi.app.data.remote.dto.DvrStatusDto
import com.lumi.app.data.repository.LiveTvRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DvrViewModel @Inject constructor(
    private val liveTvRepository: LiveTvRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(DvrState())
    val state: StateFlow<DvrState> = _state.asStateFlow()

    init {
        loadStatus()
        loadRecordings()
    }

    private fun loadStatus() {
        viewModelScope.launch {
            try {
                val status = liveTvRepository.getDvrStatus()
                _state.update { it.copy(dvrStatus = status) }
            } catch (_: Exception) {}
        }
    }

    fun loadRecordings() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val statusFilter = when (_state.value.currentFilter) {
                    DvrFilter.ALL -> null
                    DvrFilter.SCHEDULED -> "SCHEDULED"
                    DvrFilter.RECORDING -> "RECORDING"
                    DvrFilter.COMPLETED -> "COMPLETED"
                    DvrFilter.FAILED -> "FAILED"
                }
                val page = liveTvRepository.listRecordings(
                    status = statusFilter,
                    page = 1,
                    limit = PAGE_SIZE,
                )
                _state.update {
                    it.copy(
                        isLoading = false,
                        recordings = page.data,
                        hasMore = page.pagination.page < page.pagination.totalPages,
                        currentPage = 1,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    fun setFilter(filter: DvrFilter) {
        _state.update { it.copy(currentFilter = filter) }
        loadRecordings()
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoadingMore || !current.hasMore) return

        viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true) }
            try {
                val statusFilter = when (current.currentFilter) {
                    DvrFilter.ALL -> null
                    DvrFilter.SCHEDULED -> "SCHEDULED"
                    DvrFilter.RECORDING -> "RECORDING"
                    DvrFilter.COMPLETED -> "COMPLETED"
                    DvrFilter.FAILED -> "FAILED"
                }
                val nextPage = current.currentPage + 1
                val page = liveTvRepository.listRecordings(
                    status = statusFilter,
                    page = nextPage,
                    limit = PAGE_SIZE,
                )
                _state.update {
                    it.copy(
                        recordings = it.recordings + page.data,
                        hasMore = page.pagination.page < page.pagination.totalPages,
                        currentPage = nextPage,
                        isLoadingMore = false,
                    )
                }
            } catch (_: Exception) {
                _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun cancelRecording(id: String) {
        viewModelScope.launch {
            try {
                liveTvRepository.cancelRecording(id)
                loadRecordings()
            } catch (_: Exception) {}
        }
    }

    fun deleteRecording(id: String) {
        viewModelScope.launch {
            try {
                liveTvRepository.deleteRecording(id)
                _state.update { st ->
                    st.copy(recordings = st.recordings.filter { it.id != id })
                }
            } catch (_: Exception) {}
        }
    }

    companion object {
        private const val PAGE_SIZE = 20
    }
}

enum class DvrFilter { ALL, SCHEDULED, RECORDING, COMPLETED, FAILED }

data class DvrState(
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val recordings: List<DvrRecordingDto> = emptyList(),
    val dvrStatus: DvrStatusDto? = null,
    val currentFilter: DvrFilter = DvrFilter.ALL,
    val currentPage: Int = 1,
    val hasMore: Boolean = false,
)
