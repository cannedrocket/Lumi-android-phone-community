package com.lumi.app.presentation.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.AllFavoritesDto
import com.lumi.app.data.remote.dto.FavoriteLiveTvChannelDto
import com.lumi.app.data.remote.dto.FavoriteMediaItemDto
import com.lumi.app.data.repository.FavoriteRepository
import com.lumi.app.data.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val favoriteRepository: FavoriteRepository,
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(FavoritesState())
    val state: StateFlow<FavoritesState> = _state.asStateFlow()

    init {
        loadFavorites()
    }

    fun loadFavorites() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val allFavorites = favoriteRepository.getAll()
                _state.update {
                    it.copy(
                        isLoading = false,
                        allFavorites = allFavorites,
                        movies = allFavorites.movies,
                        tvShows = allFavorites.tvShows,
                        liveTvChannels = allFavorites.liveTvChannels,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    fun selectTab(tab: FavoriteTab) {
        _state.update { it.copy(selectedTab = tab) }
    }

    fun getPosterUrl(item: FavoriteMediaItemDto): String? {
        return item.posterPath?.let { mediaRepository.buildImageUrl(it) }
    }
}

data class FavoritesState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val selectedTab: FavoriteTab = FavoriteTab.ALL,
    val allFavorites: AllFavoritesDto? = null,
    val movies: List<FavoriteMediaItemDto> = emptyList(),
    val tvShows: List<FavoriteMediaItemDto> = emptyList(),
    val liveTvChannels: List<FavoriteLiveTvChannelDto> = emptyList(),
)

enum class FavoriteTab {
    ALL, MOVIES, TV_SHOWS, LIVE_TV
}
