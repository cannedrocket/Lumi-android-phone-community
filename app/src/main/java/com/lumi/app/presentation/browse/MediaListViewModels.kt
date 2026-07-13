package com.lumi.app.presentation.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.api.AuthApi
import com.lumi.app.data.remote.dto.MediaItemDto
import com.lumi.app.data.remote.dto.MediaLibraryDto
import com.lumi.app.data.remote.dto.SortPreferenceDto
import com.lumi.app.data.remote.dto.SortPreferencesDto
import com.lumi.app.data.remote.dto.UserPreferencesDto
import com.lumi.app.data.repository.MediaLibraryRepository
import com.lumi.app.data.repository.MediaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MediaListState(
    val items: List<MediaItemDto> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val currentPage: Int = 1,
    val hasMore: Boolean = true,

    val libraries: List<MediaLibraryDto> = emptyList(),
    val selectedLibraryId: String? = null,

    val sortBy: String = "addedAt",
    val sortOrder: String = "desc",
    val genre: String? = null,
    val decade: String? = null,
    val region: String? = null,
    val watchStatus: String? = null,
    val resolution: String? = null,
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
)

@HiltViewModel
class MoviesViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val authApi: AuthApi,
) : ViewModel() {

    private val _state = MutableStateFlow(MediaListState())
    val state: StateFlow<MediaListState> = _state.asStateFlow()

    init {
        loadLibraries()
        loadSortPreferenceThenData()
    }

    private fun loadSortPreferenceThenData() {
        viewModelScope.launch {
            try {
                val prefs = authApi.getSettings()
                prefs.sort?.movies?.let { movieSort ->
                    _state.update { it.copy(sortBy = movieSort.sortBy, sortOrder = movieSort.sortOrder) }
                }
            } catch (_: Exception) {}
            loadData()
        }
    }

    private fun loadLibraries() {
        viewModelScope.launch {
            try {
                val libraries = mediaLibraryRepository.getMovieLibraries()
                _state.update { it.copy(libraries = libraries) }
            } catch (_: Exception) {
            }
        }
    }

    fun selectLibrary(libraryId: String?) {
        _state.update { it.copy(selectedLibraryId = libraryId) }
        loadData(page = 1)
    }

    private fun loadData(page: Int = 1) {
        viewModelScope.launch {
            if (page == 1) {
                _state.update { it.copy(isLoading = true, errorMessage = null) }
            } else {
                _state.update { it.copy(isLoadingMore = true) }
            }

            try {
                val s = _state.value
                val yearRange = parseDecade(s.decade)
                val result = mediaRepository.getMovies(
                    page = page,
                    pageSize = PAGE_SIZE,
                    sortBy = s.sortBy,
                    sortOrder = s.sortOrder,
                    genre = s.genre,
                    yearFrom = yearRange?.first,
                    yearTo = yearRange?.second,
                    country = s.region,
                    watchStatus = s.watchStatus,
                    resolution = s.resolution,
                    libraryId = s.selectedLibraryId,
                )
                _state.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        items = if (page == 1) result.data else it.items + result.data,
                        currentPage = page,
                        hasMore = result.data.size >= PAGE_SIZE,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = e.message ?: "Failed to load",
                    )
                }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (!s.isLoadingMore && s.hasMore) {
            loadData(s.currentPage + 1)
        }
    }

    fun refresh() {
        loadData(page = 1)
    }

    fun updateSort(sortBy: String, sortOrder: String) {
        _state.update { it.copy(sortBy = sortBy, sortOrder = sortOrder) }
        loadData(page = 1)
        viewModelScope.launch {
            try {
                authApi.updateSettings(
                    UserPreferencesDto(sort = SortPreferencesDto(
                        movies = SortPreferenceDto(sortBy = sortBy, sortOrder = sortOrder)
                    ))
                )
            } catch (_: Exception) {}
        }
    }

    fun updateFilters(
        genre: String? = _state.value.genre,
        decade: String? = _state.value.decade,
        region: String? = _state.value.region,
        watchStatus: String? = _state.value.watchStatus,
        resolution: String? = _state.value.resolution,
        audioLanguage: String? = _state.value.audioLanguage,
        subtitleLanguage: String? = _state.value.subtitleLanguage,
    ) {
        _state.update {
            it.copy(
                genre = genre,
                decade = decade,
                region = region,
                watchStatus = watchStatus,
                resolution = resolution,
                audioLanguage = audioLanguage,
                subtitleLanguage = subtitleLanguage,
            )
        }
        loadData(page = 1)
    }

    fun clearFilters() {
        _state.update {
            it.copy(
                genre = null, decade = null, region = null,
                watchStatus = null, resolution = null,
                audioLanguage = null, subtitleLanguage = null,
            )
        }
        loadData(page = 1)
    }

    fun getPosterUrl(item: MediaItemDto): String? {
        return mediaRepository.getPosterUrl(item)
    }

    fun getFanartUrl(item: MediaItemDto): String? {
        return mediaRepository.getFanartUrl(item)
    }

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            try {
                mediaRepository.toggleFavorite(id)
                _state.update { state ->
                    state.copy(items = state.items.map { item ->
                        if (item.id == id) item.copy(isFavorite = !(item.isFavorite ?: false))
                        else item
                    })
                }
            } catch (_: Exception) {}
        }
    }

    fun markWatched(id: String) {
        viewModelScope.launch {
            try {
                mediaRepository.markWatched(id)
                _state.update { state ->
                    state.copy(items = state.items.map { item ->
                        if (item.id == id) item.copy(isWatched = true)
                        else item
                    })
                }
            } catch (_: Exception) {}
        }
    }

    private fun parseDecade(decade: String?): Pair<Int?, Int?>? {
        if (decade == null) return null
        if (decade == "older") return Pair(null, 1949)
        val year = decade.removeSuffix("s").toIntOrNull() ?: return null
        return Pair(year, year + 9)
    }

    companion object {
        const val PAGE_SIZE = 30
    }
}

@HiltViewModel
class TvShowsViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val authApi: AuthApi,
) : ViewModel() {

    private val _state = MutableStateFlow(MediaListState())
    val state: StateFlow<MediaListState> = _state.asStateFlow()

    init {
        loadLibraries()
        loadSortPreferenceThenData()
    }

    private fun loadSortPreferenceThenData() {
        viewModelScope.launch {
            try {
                val prefs = authApi.getSettings()
                prefs.sort?.tvShows?.let { tvSort ->
                    _state.update { it.copy(sortBy = tvSort.sortBy, sortOrder = tvSort.sortOrder) }
                }
            } catch (_: Exception) {}
            loadData()
        }
    }

    private fun loadLibraries() {
        viewModelScope.launch {
            try {
                val libraries = mediaLibraryRepository.getTvShowLibraries()
                _state.update { it.copy(libraries = libraries) }
            } catch (_: Exception) {
            }
        }
    }

    fun selectLibrary(libraryId: String?) {
        _state.update { it.copy(selectedLibraryId = libraryId) }
        loadData(page = 1)
    }

    private fun loadData(page: Int = 1) {
        viewModelScope.launch {
            if (page == 1) {
                _state.update { it.copy(isLoading = true, errorMessage = null) }
            } else {
                _state.update { it.copy(isLoadingMore = true) }
            }

            try {
                val s = _state.value
                val yearRange = parseDecade(s.decade)
                val result = mediaRepository.getTvShows(
                    page = page,
                    pageSize = PAGE_SIZE,
                    sortBy = s.sortBy,
                    sortOrder = s.sortOrder,
                    genre = s.genre,
                    year = yearRange?.first,
                    country = s.region,
                    watchStatus = s.watchStatus,
                    libraryId = s.selectedLibraryId,
                )
                _state.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        items = if (page == 1) result.data else it.items + result.data,
                        currentPage = page,
                        hasMore = result.data.size >= PAGE_SIZE,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = e.message ?: "Failed to load",
                    )
                }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (!s.isLoadingMore && s.hasMore) {
            loadData(s.currentPage + 1)
        }
    }

    fun refresh() = loadData(page = 1)

    fun updateSort(sortBy: String, sortOrder: String) {
        _state.update { it.copy(sortBy = sortBy, sortOrder = sortOrder) }
        loadData(page = 1)
        viewModelScope.launch {
            try {
                authApi.updateSettings(
                    UserPreferencesDto(sort = SortPreferencesDto(
                        tvShows = SortPreferenceDto(sortBy = sortBy, sortOrder = sortOrder)
                    ))
                )
            } catch (_: Exception) {}
        }
    }

    fun updateFilters(
        genre: String? = _state.value.genre,
        decade: String? = _state.value.decade,
        region: String? = _state.value.region,
        watchStatus: String? = _state.value.watchStatus,
        audioLanguage: String? = _state.value.audioLanguage,
        subtitleLanguage: String? = _state.value.subtitleLanguage,
    ) {
        _state.update {
            it.copy(
                genre = genre, decade = decade, region = region,
                watchStatus = watchStatus, audioLanguage = audioLanguage,
                subtitleLanguage = subtitleLanguage,
            )
        }
        loadData(page = 1)
    }

    fun clearFilters() {
        _state.update {
            it.copy(
                genre = null, decade = null, region = null,
                watchStatus = null, resolution = null,
                audioLanguage = null, subtitleLanguage = null,
            )
        }
        loadData(page = 1)
    }

    fun getPosterUrl(item: MediaItemDto): String? = mediaRepository.getPosterUrl(item)

    fun getFanartUrl(item: MediaItemDto): String? = mediaRepository.getFanartUrl(item)

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            try {
                mediaRepository.toggleFavorite(id)
                _state.update { state ->
                    state.copy(items = state.items.map { item ->
                        if (item.id == id) item.copy(isFavorite = !(item.isFavorite ?: false))
                        else item
                    })
                }
            } catch (_: Exception) {}
        }
    }

    private fun parseDecade(decade: String?): Pair<Int?, Int?>? {
        if (decade == null) return null
        if (decade == "older") return Pair(null, 1949)
        val year = decade.removeSuffix("s").toIntOrNull() ?: return null
        return Pair(year, year + 9)
    }

    companion object {
        const val PAGE_SIZE = 30
    }
}
