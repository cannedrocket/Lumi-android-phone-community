package com.lumi.app.presentation.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.MediaItemDto
import com.lumi.app.data.remote.dto.ReadyConvertTaskDto
import com.lumi.app.data.remote.dto.ConvertOptionsDto
import com.lumi.app.data.repository.ConvertRepository
import com.lumi.app.data.repository.MediaRepository
import com.lumi.app.data.repository.PlaybackRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MovieDetailState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val movie: MediaItemDto? = null,
    val similarItems: List<MediaItemDto> = emptyList(),
    val isFavorite: Boolean = false,
    val isWatched: Boolean = false,
    val audioTracks: List<com.lumi.app.data.remote.dto.AudioTrackDto> = emptyList(),
    val subtitleTracks: List<com.lumi.app.data.remote.dto.SubtitleTrackDto> = emptyList(),
    val isLoadingTracks: Boolean = false,
    val isDeleting: Boolean = false,
    val deleteSuccess: Boolean = false,
    val deleteError: String? = null,
    val deletePartialFilesDeleted: Int? = null,
    val deleteShouldNavigateOnDismiss: Boolean = false,
    val isSearchingMetadata: Boolean = false,
    val metadataSearchResults: List<com.lumi.app.data.remote.dto.MetadataSearchResultDto> = emptyList(),
    val isUpdatingMetadata: Boolean = false,
    val metadataUpdateSuccess: Boolean = false,
    val metadataUpdateError: String? = null,
    val readyConvertTasks: List<ReadyConvertTaskDto> = emptyList(),
    val isCreatingConvert: Boolean = false,
    val convertMessage: String? = null,
)

@HiltViewModel
class MovieDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val mediaRepository: MediaRepository,
    private val playbackRepository: PlaybackRepository,
    private val convertRepository: ConvertRepository,
) : ViewModel() {

    private val movieId: String = savedStateHandle.get<String>("id")!!

    private val _state = MutableStateFlow(MovieDetailState())
    val state: StateFlow<MovieDetailState> = _state.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                coroutineScope {
                    val movieDeferred = async { mediaRepository.getMediaDetail(movieId) }
                    val similarDeferred = async {
                        try { mediaRepository.getSimilar(movieId) } catch (_: Exception) { emptyList() }
                    }

                    val movie = movieDeferred.await()
                    val similar = similarDeferred.await()

                    _state.update {
                        it.copy(
                            isLoading = false,
                            movie = movie,
                            similarItems = similar,
                            isFavorite = movie.isFavorite == true,
                            isWatched = movie.isWatched == true,
                        )
                    }

                    val firstFile = movie.files?.filter { it.filePath != null }?.firstOrNull()
                    firstFile?.id?.let { loadTracksForFile(it) }
                    firstFile?.id?.let { loadReadyConvertTasks(it) }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load")
                }
            }
        }
    }

    fun loadReadyConvertTasks(fileId: String) {
        viewModelScope.launch {
            try {
                val tasks = convertRepository.listReadyForMedia(mediaItemId = movieId, mediaFileId = fileId)
                _state.update { it.copy(readyConvertTasks = tasks) }
            } catch (_: Exception) {
                _state.update { it.copy(readyConvertTasks = emptyList()) }
            }
        }
    }

    fun createConvertTask(fileId: String?) {
        if (fileId == null) return
        viewModelScope.launch {
            _state.update { it.copy(isCreatingConvert = true, convertMessage = null) }
            try {
                convertRepository.createMovieTask(movieId, fileId, ConvertOptionsDto())
                _state.update { it.copy(isCreatingConvert = false, convertMessage = "Conversion task created") }
            } catch (e: Exception) {
                _state.update { it.copy(isCreatingConvert = false, convertMessage = e.message ?: "Conversion failed") }
            }
        }
    }

    fun downloadLatestConverted() {
        val task = _state.value.readyConvertTasks.firstOrNull() ?: return
        val path = task.downloadPath ?: return
        val fileName = task.outputFileName ?: "${task.title}.${task.outputContainer}"
        convertRepository.enqueueDownload(path, fileName)
        _state.update { it.copy(convertMessage = "Added to system downloads") }
    }

    fun loadTracksForFile(fileId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingTracks = true, audioTracks = emptyList(), subtitleTracks = emptyList()) }
            try {
                coroutineScope {
                    val audioDeferred = async {
                        try { playbackRepository.getAudioTracks(fileId) } catch (_: Exception) { emptyList() }
                    }
                    val subtitleDeferred = async {
                        try { playbackRepository.getSubtitleTracks(fileId) } catch (_: Exception) { emptyList() }
                    }
                    val audio = audioDeferred.await()
                    val subtitle = subtitleDeferred.await()
                    _state.update {
                        it.copy(
                            isLoadingTracks = false,
                            audioTracks = audio,
                            subtitleTracks = subtitle,
                        )
                    }
                }
            } catch (_: Exception) {
                _state.update { it.copy(isLoadingTracks = false) }
            }
        }
    }

    fun refresh() = loadData()

    fun toggleFavorite() {
        viewModelScope.launch {
            try {
                mediaRepository.toggleFavorite(movieId)
                _state.update { it.copy(isFavorite = !it.isFavorite) }
            } catch (_: Exception) {}
        }
    }

    fun toggleWatched() {
        viewModelScope.launch {
            try {
                val currentWatched = _state.value.isWatched
                if (currentWatched) {
                    playbackRepository.markUnwatched(movieId)
                } else {
                    playbackRepository.markWatched(movieId)
                }
                _state.update { it.copy(isWatched = !currentWatched) }
            } catch (_: Exception) {}
        }
    }

    fun getPosterUrl(item: MediaItemDto): String? = mediaRepository.getPosterUrl(item)
    fun getFanartUrl(item: MediaItemDto): String? = mediaRepository.getFanartUrl(item)

    fun getPlayFileId(): String? = _state.value.movie?.files?.firstOrNull()?.id

    fun buildImageUrl(path: String?): String? = mediaRepository.buildImageUrl(path)


    fun deleteMediaItem() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isDeleting = true,
                    deleteError = null,
                    deletePartialFilesDeleted = null,
                    deleteShouldNavigateOnDismiss = false,
                )
            }
            try {
                val result = mediaRepository.deleteMediaItem(movieId, deleteFiles = true)
                val errors = result.errors.filter { error -> error.isNotBlank() }
                when {
                    errors.isNotEmpty() -> _state.update {
                        it.copy(
                            isDeleting = false,
                            deleteError = errors.joinToString("\n"),
                            deletePartialFilesDeleted = result.filesDeleted,
                            deleteShouldNavigateOnDismiss = true,
                        )
                    }
                    result.success -> _state.update {
                        it.copy(isDeleting = false, deleteSuccess = true)
                    }
                    else -> _state.update {
                        it.copy(isDeleting = false, deleteError = "")
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isDeleting = false,
                        deleteError = e.message ?: "",
                        deletePartialFilesDeleted = null,
                        deleteShouldNavigateOnDismiss = false,
                    )
                }
            }
        }
    }

    fun dismissDeleteError() {
        _state.update {
            val shouldNavigate = it.deleteShouldNavigateOnDismiss
            it.copy(
                deleteError = null,
                deletePartialFilesDeleted = null,
                deleteShouldNavigateOnDismiss = false,
                deleteSuccess = it.deleteSuccess || shouldNavigate,
            )
        }
    }


    fun searchMetadata(query: String, year: Int? = null) {
        viewModelScope.launch {
            _state.update { it.copy(isSearchingMetadata = true, metadataSearchResults = emptyList()) }
            try {
                val results = mediaRepository.searchMovieMetadata(query, year)
                _state.update { it.copy(isSearchingMetadata = false, metadataSearchResults = results) }
            } catch (e: Exception) {
                _state.update { it.copy(isSearchingMetadata = false) }
            }
        }
    }

    fun applyMetadata(externalId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isUpdatingMetadata = true, metadataUpdateError = null) }
            try {
                mediaRepository.updateItemMetadata(movieId, externalId, "movie")
                _state.update { it.copy(isUpdatingMetadata = false, metadataUpdateSuccess = true) }
                loadData()
            } catch (e: Exception) {
                _state.update {
                    it.copy(isUpdatingMetadata = false, metadataUpdateError = e.message ?: "Update failed")
                }
            }
        }
    }

    fun clearMetadataSearch() {
        _state.update {
            it.copy(
                metadataSearchResults = emptyList(),
                metadataUpdateSuccess = false,
                metadataUpdateError = null,
            )
        }
    }
}
