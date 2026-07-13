package com.lumi.app.presentation.person

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.LibraryCheckItemDto
import com.lumi.app.data.remote.dto.PersonDto
import com.lumi.app.data.remote.dto.TmdbFilmographyItemDto
import com.lumi.app.data.repository.PersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PersonDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val personRepository: PersonRepository,
) : ViewModel() {

    private val personId: String = savedStateHandle.get<String>("id") ?: ""

    private val _state = MutableStateFlow(PersonDetailState())
    val state: StateFlow<PersonDetailState> = _state.asStateFlow()

    init {
        loadPerson()
    }

    fun loadPerson() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val language = java.util.Locale.getDefault().let { loc ->
                    if (loc.language == "zh") "zh-CN" else "en-US"
                }
                val person = personRepository.getPerson(personId, language)
                val deduped = deduplicateFilmography(person.filmography.orEmpty())
                _state.update {
                    it.copy(
                        isLoading = false,
                        person = person,
                        deduplicatedFilmography = deduped,
                        photoUrl = personRepository.resolveProfileUrl(person.profilePath),
                    )
                }
                loadLibraryStatus(deduped)
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    private suspend fun loadLibraryStatus(items: List<TmdbFilmographyItemDto>) {
        if (items.isEmpty()) return
        try {
            val tmdbIds = items.take(500).map { item ->
                mapOf("id" to item.id.toString(), "type" to item.type)
            }
            val result = personRepository.checkByTmdbIds(tmdbIds)
            _state.update { it.copy(libraryMap = result) }
        } catch (_: Exception) {
        }
    }

    private fun deduplicateFilmography(
        items: List<TmdbFilmographyItemDto>,
    ): List<TmdbFilmographyItemDto> {
        val map = mutableMapOf<String, TmdbFilmographyItemDto>()
        for (item in items) {
            val key = "${item.type}-${item.id}"
            val existing = map[key]
            if (existing == null || (item.popularity ?: 0.0) > (existing.popularity ?: 0.0)) {
                map[key] = item
            }
        }
        return map.values.toList()
    }


    fun setFilmFilter(type: String?) {
        _state.update { it.copy(filmFilter = type) }
    }

    fun toggleSort() {
        _state.update { it.copy(sortNewest = !it.sortNewest) }
    }

    fun toggleShowOnlyInLibrary() {
        _state.update { it.copy(showOnlyInLibrary = !it.showOnlyInLibrary) }
    }


    fun getFilteredFilmography(state: PersonDetailState): List<TmdbFilmographyItemDto> {
        var list = state.deduplicatedFilmography

        state.filmFilter?.let { type ->
            list = list.filter { it.type == type }
        }

        if (state.showOnlyInLibrary) {
            list = list.filter { item ->
                val key = "${item.type}-${item.id}"
                state.libraryMap.containsKey(key)
            }
        }

        list = if (state.sortNewest) {
            list.sortedByDescending { it.releaseDate ?: "" }
        } else {
            list.sortedBy { it.releaseDate ?: "" }
        }

        return list
    }

    fun getFilmographyCounts(state: PersonDetailState): Map<String, Int> {
        val all = state.deduplicatedFilmography
        return mapOf(
            "all" to all.size,
            "movie" to all.count { it.type == "movie" },
            "tv" to all.count { it.type == "tv" },
        )
    }

    fun resolveImageUrl(path: String?): String? {
        return personRepository.resolveImageUrl(path)
    }
}

data class PersonDetailState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val person: PersonDto? = null,
    val photoUrl: String? = null,
    val deduplicatedFilmography: List<TmdbFilmographyItemDto> = emptyList(),
    val libraryMap: Map<String, LibraryCheckItemDto> = emptyMap(),
    val filmFilter: String? = null,
    val sortNewest: Boolean = true,
    val showOnlyInLibrary: Boolean = false,
)
