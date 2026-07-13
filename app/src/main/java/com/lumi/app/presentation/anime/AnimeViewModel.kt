package com.lumi.app.presentation.anime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.AnimeFranchiseDetailDto
import com.lumi.app.data.remote.dto.AnimeFranchiseDto
import com.lumi.app.data.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val ANIME_PAGE_SIZE = 30

data class AnimeUiState(
    val items: List<AnimeFranchiseDto> = emptyList(),
    val selectedDetail: AnimeFranchiseDetailDto? = null,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val errorMessage: String? = null,
    val detailErrorMessage: String? = null,
    val currentPage: Int = 1,
    val hasMore: Boolean = true,
)

@HiltViewModel
class AnimeViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AnimeUiState())
    val state: StateFlow<AnimeUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        loadPage(page = 1)
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoading || current.isLoadingMore || !current.hasMore) return
        loadPage(page = current.currentPage + 1)
    }

    fun openFranchise(id: String) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoadingDetail = true,
                    detailErrorMessage = null,
                    selectedDetail = null,
                )
            }
            try {
                val detail = mediaRepository.getAnimeFranchise(id)
                _state.update {
                    it.copy(
                        selectedDetail = detail,
                        isLoadingDetail = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoadingDetail = false,
                        detailErrorMessage = e.message ?: "Failed to load anime details",
                    )
                }
            }
        }
    }

    fun closeDetail() {
        _state.update {
            it.copy(
                selectedDetail = null,
                detailErrorMessage = null,
                isLoadingDetail = false,
            )
        }
    }

    fun buildImageUrl(path: String?): String? {
        return mediaRepository.buildImageUrl(path)
    }

    private fun loadPage(page: Int) {
        viewModelScope.launch {
            if (page == 1) {
                _state.update {
                    it.copy(
                        isLoading = true,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            } else {
                _state.update { it.copy(isLoadingMore = true) }
            }

            try {
                val result = mediaRepository.getAnime(
                    page = page,
                    pageSize = ANIME_PAGE_SIZE,
                    sortBy = "addedAt",
                    sortOrder = "desc",
                )
                val nextItems = result.data
                _state.update {
                    it.copy(
                        items = if (page == 1) nextItems else it.items + nextItems,
                        isLoading = false,
                        isLoadingMore = false,
                        currentPage = page,
                        hasMore = result.pagination?.hasMore
                            ?: (nextItems.size >= ANIME_PAGE_SIZE),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = e.message ?: "Failed to load anime list",
                    )
                }
            }
        }
    }
}
