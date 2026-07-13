package com.lumi.app.presentation.collections

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.CollectionDto
import com.lumi.app.data.remote.dto.CollectionMovieDto
import com.lumi.app.data.repository.CollectionRepository
import com.lumi.app.data.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val collectionRepository: CollectionRepository,
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CollectionsState())
    val state: StateFlow<CollectionsState> = _state.asStateFlow()

    init {
        loadCollections()
    }

    fun loadCollections() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val page = collectionRepository.list(page = 1, limit = PAGE_SIZE)
                val filtered = page.data.filter { (it.movieCount ?: 0) > 0 }
                _state.update {
                    it.copy(
                        isLoading = false,
                        collections = filtered,
                        hasMore = (page.pagination.page ?: 1) < (page.pagination.totalPages ?: 1),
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
                val page = collectionRepository.list(page = nextPage, limit = PAGE_SIZE)
                val filtered = page.data.filter { (it.movieCount ?: 0) > 0 }
                _state.update {
                    it.copy(
                        collections = it.collections + filtered,
                        hasMore = (page.pagination.page ?: nextPage) < (page.pagination.totalPages ?: 1),
                        currentPage = nextPage,
                        isLoadingMore = false,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    companion object {
        private const val PAGE_SIZE = 24
    }

    fun buildImageUrl(path: String?): String? = mediaRepository.buildImageUrl(path)
}

data class CollectionsState(
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val collections: List<CollectionDto> = emptyList(),
    val currentPage: Int = 1,
    val hasMore: Boolean = false,
)

@HiltViewModel
class CollectionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val collectionRepository: CollectionRepository,
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    private val collectionId: String = savedStateHandle.get<String>("id") ?: ""

    private val _state = MutableStateFlow(CollectionDetailState())
    val state: StateFlow<CollectionDetailState> = _state.asStateFlow()

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val detail = collectionRepository.get(collectionId)
                _state.update {
                    it.copy(
                        isLoading = false,
                        collection = detail,
                        movies = detail.allMovies?.takeIf { movies -> movies.isNotEmpty() }
                            ?: detail.items?.map { item ->
                                val media = item.mediaItem
                                val mediaItemId = media?.id ?: item.mediaItemId
                                CollectionMovieDto(
                                    id = mediaItemId ?: item.id,
                                    title = media?.title ?: item.title,
                                    originalTitle = media?.originalTitle,
                                    posterPath = media?.posterPath ?: item.posterPath,
                                    year = media?.year ?: item.year,
                                    rating = media?.rating ?: item.rating,
                                    overview = media?.overview,
                                    mediaItemId = mediaItemId,
                                    isLocal = mediaItemId != null,
                                    isWatched = media?.isWatched ?: item.isWatched,
                                    isFavorite = media?.isFavorite ?: item.isFavorite,
                                    runtime = media?.runtime,
                                )
                            } ?: emptyList(),
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    fun getMoviePosterUrl(movie: CollectionMovieDto): String? {
        return movie.posterPath?.let { mediaRepository.buildImageUrl(it) }
    }

    fun buildImageUrl(path: String?): String? = mediaRepository.buildImageUrl(path)
}

data class CollectionDetailState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val collection: CollectionDto? = null,
    val movies: List<CollectionMovieDto> = emptyList(),
)
