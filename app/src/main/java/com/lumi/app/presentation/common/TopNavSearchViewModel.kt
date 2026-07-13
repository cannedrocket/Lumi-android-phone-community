package com.lumi.app.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.QuickSearchResultDto
import com.lumi.app.data.repository.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class TopNavSearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
) : ViewModel() {

    private val _quickResults = MutableStateFlow<List<QuickSearchResultDto>>(emptyList())
    val quickResults: StateFlow<List<QuickSearchResultDto>> = _quickResults.asStateFlow()

    private val _queryFlow = MutableStateFlow("")

    init {
        viewModelScope.launch {
            _queryFlow
                .debounce(300)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.length >= 2) {
                        try {
                            val results = searchRepository.quickSearch(query, limit = 6)
                            _quickResults.value = results
                        } catch (_: Exception) {
                            _quickResults.value = emptyList()
                        }
                    } else {
                        _quickResults.value = emptyList()
                    }
                }
        }
    }

    fun updateQuery(query: String) {
        _queryFlow.value = query
    }

    fun clearResults() {
        _queryFlow.value = ""
        _quickResults.value = emptyList()
    }
}
