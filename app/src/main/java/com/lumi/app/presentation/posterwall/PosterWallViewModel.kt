package com.lumi.app.presentation.posterwall

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.MediaItemDto
import com.lumi.app.data.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PosterWallViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PosterWallState())
    val state: StateFlow<PosterWallState> = _state.asStateFlow()

    init {
        loadMedia()
    }

    fun loadMedia() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val movies = mediaRepository.getMovies(page = 1, pageSize = 50)
                val tvShows = mediaRepository.getTvShows(page = 1, pageSize = 50)

                val allItems = (movies.data + tvShows.data).shuffled()

                _state.update {
                    it.copy(
                        isLoading = false,
                        allItems = allItems,
                        displayedItems = allItems,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    fun setFilter(filter: PosterFilter) {
        _state.update { st ->
            val filtered = when (filter) {
                PosterFilter.ALL -> st.allItems
                PosterFilter.MOVIES -> st.allItems.filter { it.type.equals("movie", ignoreCase = true) }
                PosterFilter.TV_SHOWS -> st.allItems.filter { it.type.equals("series", ignoreCase = true) || it.type.equals("tv_show", ignoreCase = true) }
            }
            st.copy(currentFilter = filter, displayedItems = filtered)
        }
    }

    fun getPosterUrl(item: MediaItemDto): String? {
        return mediaRepository.getPosterUrl(item)
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoadingMore) return

        viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true) }
            try {
                val nextPage = current.currentPage + 1
                val movies = mediaRepository.getMovies(page = nextPage, pageSize = 50)
                val tvShows = mediaRepository.getTvShows(page = nextPage, pageSize = 50)
                val newItems = (movies.data + tvShows.data).shuffled()

                _state.update { st ->
                    val all = st.allItems + newItems
                    val filtered = when (st.currentFilter) {
                        PosterFilter.ALL -> all
                        PosterFilter.MOVIES -> all.filter { it.type.equals("movie", ignoreCase = true) }
                        PosterFilter.TV_SHOWS -> all.filter { it.type.equals("series", ignoreCase = true) || it.type.equals("tv_show", ignoreCase = true) }
                    }
                    st.copy(
                        allItems = all,
                        displayedItems = filtered,
                        currentPage = nextPage,
                        isLoadingMore = false,
                    )
                }
            } catch (_: Exception) {
                _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }
}

enum class PosterFilter { ALL, MOVIES, TV_SHOWS }

data class PosterWallState(
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val allItems: List<MediaItemDto> = emptyList(),
    val displayedItems: List<MediaItemDto> = emptyList(),
    val currentFilter: PosterFilter = PosterFilter.ALL,
    val currentPage: Int = 1,
)
