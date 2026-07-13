package com.lumi.app.presentation.livetv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.ChannelGroupDto
import com.lumi.app.data.remote.dto.LiveTvChannelDto
import com.lumi.app.data.repository.LiveTvRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LiveTvViewModel @Inject constructor(
    private val liveTvRepository: LiveTvRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LiveTvState())
    val state: StateFlow<LiveTvState> = _state.asStateFlow()

    init {
        loadGroups()
        loadChannels()
    }

    private fun loadGroups() {
        viewModelScope.launch {
            try {
                val groups = liveTvRepository.listGroups()
                _state.update { it.copy(groups = groups) }
            } catch (_: Exception) {
                _state.update { it.copy(groups = emptyList(), selectedGroupId = null) }
            }
        }
    }

    fun refresh() {
        _state.update { it.copy(isRefreshing = true) }
        loadGroups()
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val page = liveTvRepository.listChannels(
                    groupId = _state.value.selectedGroupId,
                    page = 1,
                    limit = PAGE_SIZE,
                )
                _state.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        channels = page.data,
                        hasMore = page.pagination.page < page.pagination.totalPages,
                        currentPage = 1,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, isRefreshing = false, errorMessage = e.message) }
            }
        }
    }

    fun loadChannels() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val page = liveTvRepository.listChannels(
                    groupId = _state.value.selectedGroupId,
                    page = 1,
                    limit = PAGE_SIZE,
                )
                _state.update {
                    it.copy(
                        isLoading = false,
                        channels = page.data,
                        hasMore = page.pagination.page < page.pagination.totalPages,
                        currentPage = 1,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoadingMore || !current.hasMore) return

        viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true) }
            try {
                val nextPage = current.currentPage + 1
                val page = liveTvRepository.listChannels(
                    groupId = current.selectedGroupId,
                    page = nextPage,
                    limit = PAGE_SIZE,
                )
                _state.update {
                    it.copy(
                        channels = it.channels + page.data,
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

    fun selectGroup(groupId: String?) {
        _state.update { it.copy(selectedGroupId = groupId) }
        loadChannels()
    }

    fun toggleFavorite(channelId: String) {
        viewModelScope.launch {
            try {
                liveTvRepository.toggleChannelFavorite(channelId)
                _state.update { st ->
                    st.copy(
                        channels = st.channels.map { ch ->
                            if (ch.id == channelId) ch.copy(isFavorite = !ch.isFavorite) else ch
                        }
                    )
                }
            } catch (_: Exception) {}
        }
    }

    fun getLogoUrl(logoUrl: String?): String? {
        return liveTvRepository.getLogoUrl(logoUrl)
    }

    companion object {
        private const val PAGE_SIZE = 30
    }
}

data class LiveTvState(
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val channels: List<LiveTvChannelDto> = emptyList(),
    val groups: List<ChannelGroupDto> = emptyList(),
    val selectedGroupId: String? = null,
    val currentPage: Int = 1,
    val hasMore: Boolean = false,
)
