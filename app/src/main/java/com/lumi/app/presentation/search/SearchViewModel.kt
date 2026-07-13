package com.lumi.app.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.QuickSearchResultDto
import com.lumi.app.data.remote.dto.SearchHistoryItemDto
import com.lumi.app.data.remote.dto.SearchResultDto
import com.lumi.app.data.repository.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private val _queryFlow = MutableStateFlow("")

    private var searchJob: Job? = null

    init {
        loadSearchHistory()

        viewModelScope.launch {
            _queryFlow
                .debounce(300)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.length >= 2) {
                        quickSearch(query)
                    } else {
                        _state.update { it.copy(quickResults = emptyList()) }
                    }
                }
        }
    }

    fun updateQuery(query: String) {
        _state.update { it.copy(query = query) }
        _queryFlow.value = query
    }

    private suspend fun quickSearch(query: String) {
        try {
            val results = searchRepository.quickSearch(query)
            _state.update { it.copy(quickResults = results) }
        } catch (e: Exception) {
        }
    }

    fun performSearch(query: String = _state.value.query) {
        if (query.isBlank()) return

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    query = query,
                    searchResults = emptyList(),
                    currentPage = 1,
                    hasMore = true,
                    isSearching = true,
                    quickResults = emptyList(),
                )
            }

            try {
                val result = searchRepository.search(
                    query = query,
                    page = 1,
                    limit = PAGE_SIZE,
                )
                _state.update {
                    it.copy(
                        searchResults = result.data,
                        hasMore = result.page < result.totalPages,
                        currentPage = 1,
                        isSearching = false,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isSearching = false, errorMessage = e.message) }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoadingMore || !current.hasMore || current.query.isBlank()) return

        viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true) }
            try {
                val nextPage = current.currentPage + 1
                val result = searchRepository.search(
                    query = current.query,
                    page = nextPage,
                    limit = PAGE_SIZE,
                )
                _state.update {
                    it.copy(
                        searchResults = it.searchResults + result.data,
                        hasMore = result.page < result.totalPages,
                        currentPage = nextPage,
                        isLoadingMore = false,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    private fun loadSearchHistory() {
        viewModelScope.launch {
            try {
                val history = searchRepository.getHistory()
                _state.update { it.copy(searchHistory = history) }
            } catch (_: Exception) {}
        }
    }

    fun searchFromHistory(query: String) {
        updateQuery(query)
        performSearch(query)
    }

    fun clearHistory() {
        viewModelScope.launch {
            try {
                searchRepository.clearHistory()
                _state.update { it.copy(searchHistory = emptyList()) }
            } catch (_: Exception) {}
        }
    }

    fun getPosterUrl(item: SearchResultDto): String? = searchRepository.getPosterUrl(item)

    companion object {
        private const val PAGE_SIZE = 24
    }
}

data class SearchState(
    val query: String = "",
    val isSearching: Boolean = false,
    val isLoadingMore: Boolean = false,
    val searchResults: List<SearchResultDto> = emptyList(),
    val quickResults: List<QuickSearchResultDto> = emptyList(),
    val searchHistory: List<SearchHistoryItemDto> = emptyList(),
    val currentPage: Int = 1,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
)
