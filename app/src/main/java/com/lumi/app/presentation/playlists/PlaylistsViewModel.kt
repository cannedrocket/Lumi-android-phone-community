package com.lumi.app.presentation.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.PlaylistDetailDto
import com.lumi.app.data.remote.dto.PlaylistSummaryDto
import com.lumi.app.data.repository.PlaylistRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PlaylistsState())
    val state: StateFlow<PlaylistsState> = _state.asStateFlow()

    init {
        loadPlaylists()
    }

    fun loadPlaylists() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val myPage = playlistRepository.list(page = 1, limit = 50)
                val publicPage = playlistRepository.listPublic(page = 1, limit = 50)
                _state.update {
                    it.copy(
                        isLoading = false,
                        myPlaylists = myPage.data,
                        publicPlaylists = publicPage.data,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    fun selectPlaylist(id: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingDetail = true) }
            try {
                val detail = playlistRepository.get(id)
                _state.update {
                    it.copy(
                        isLoadingDetail = false,
                        selectedPlaylist = detail,
                    )
                }
            } catch (_: Exception) {
                _state.update { it.copy(isLoadingDetail = false) }
            }
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedPlaylist = null) }
    }

    fun getCoverUrl(coverPath: String?): String? {
        return playlistRepository.getCoverUrl(coverPath)
    }

    fun getPosterUrl(posterPath: String?): String? {
        return playlistRepository.getPosterUrl(posterPath)
    }
}

data class PlaylistsState(
    val isLoading: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val errorMessage: String? = null,
    val myPlaylists: List<PlaylistSummaryDto> = emptyList(),
    val publicPlaylists: List<PlaylistSummaryDto> = emptyList(),
    val selectedPlaylist: PlaylistDetailDto? = null,
)
