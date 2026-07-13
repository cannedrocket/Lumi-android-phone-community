package com.lumi.app.presentation.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.ProwlarrIndexerDto
import com.lumi.app.data.remote.dto.ProwlarrStatusDto
import com.lumi.app.data.remote.dto.TorrentResultDto
import com.lumi.app.data.repository.ExploreRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val exploreRepository: ExploreRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ExploreState())
    val state: StateFlow<ExploreState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        loadStatus()
        loadIndexers()
    }

    private fun loadStatus() {
        viewModelScope.launch {
            try {
                val status = exploreRepository.getProwlarrStatus()
                _state.update { it.copy(prowlarrStatus = status) }
            } catch (_: Exception) {}
        }
    }

    private fun loadIndexers() {
        viewModelScope.launch {
            try {
                val indexers = exploreRepository.getProwlarrIndexers()
                _state.update { it.copy(indexers = indexers) }
            } catch (_: Exception) {}
        }
    }

    fun updateQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.length >= 2) {
            searchJob = viewModelScope.launch {
                delay(500)
                performSearch()
            }
        }
    }

    fun setCategory(category: ExploreCategory) {
        _state.update { it.copy(selectedCategory = category) }
        if (_state.value.searchQuery.isNotEmpty()) {
            performSearch()
        }
    }

    fun performSearch() {
        val query = _state.value.searchQuery
        if (query.isBlank()) return

        viewModelScope.launch {
            _state.update { it.copy(isSearching = true, errorMessage = null) }
            try {
                val categories = when (_state.value.selectedCategory) {
                    ExploreCategory.ALL -> null
                    ExploreCategory.MOVIES -> listOf(2000)
                    ExploreCategory.TV -> listOf(5000)
                    ExploreCategory.ANIME -> listOf(5070)
                    ExploreCategory.MUSIC -> listOf(3000)
                }
                val result = exploreRepository.search(
                    query = query,
                    categories = categories,
                    limit = 50,
                )
                _state.update {
                    it.copy(
                        isSearching = false,
                        results = result.results,
                        totalResults = result.total,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isSearching = false, errorMessage = e.message) }
            }
        }
    }

    fun formatSize(bytes: Long): String {
        return exploreRepository.formatSize(bytes)
    }
}

enum class ExploreCategory { ALL, MOVIES, TV, ANIME, MUSIC }

data class ExploreState(
    val prowlarrStatus: ProwlarrStatusDto? = null,
    val indexers: List<ProwlarrIndexerDto> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: ExploreCategory = ExploreCategory.ALL,
    val isSearching: Boolean = false,
    val errorMessage: String? = null,
    val results: List<TorrentResultDto> = emptyList(),
    val totalResults: Int? = null,
)
