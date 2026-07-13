package com.lumi.app.presentation.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.*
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

data class TvShowDetailState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val tvShow: MediaItemDto? = null,
    val seasons: List<SeasonDto> = emptyList(),
    val selectedSeasonNumber: Int = 1,
    val episodes: List<EpisodeDto> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val episodeStillPathMap: Map<Int, String> = emptyMap(),
    val similarItems: List<MediaItemDto> = emptyList(),
    val resumeInfo: TvShowResumeInfoDto? = null,
    val isFavorite: Boolean = false,
    val isWatched: Boolean = false,
    val isDeleting: Boolean = false,
    val deleteSuccess: Boolean = false,
    val deleteError: String? = null,
    val deletePartialFilesDeleted: Int? = null,
    val deleteShouldNavigateOnDismiss: Boolean = false,
    val isSearchingMetadata: Boolean = false,
    val metadataSearchResults: List<MetadataSearchResultDto> = emptyList(),
    val isUpdatingMetadata: Boolean = false,
    val metadataUpdateSuccess: Boolean = false,
    val metadataUpdateError: String? = null,
    val readyConvertTasksByEpisode: Map<String, List<ReadyConvertTaskDto>> = emptyMap(),
    val creatingConvertEpisodeId: String? = null,
    val isCreatingSeriesConvert: Boolean = false,
    val convertMessage: String? = null,
)

@HiltViewModel
class TvShowDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val mediaRepository: MediaRepository,
    private val playbackRepository: PlaybackRepository,
    private val convertRepository: ConvertRepository,
) : ViewModel() {

    private val tvShowId: String = savedStateHandle.get<String>("id")!!

    private val _state = MutableStateFlow(TvShowDetailState())
    val state: StateFlow<TvShowDetailState> = _state.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                coroutineScope {
                    val tvShowDeferred = async { mediaRepository.getMediaDetail(tvShowId) }
                    val seasonsDeferred = async { mediaRepository.getSeasons(tvShowId) }
                    val similarDeferred = async {
                        try { mediaRepository.getSimilar(tvShowId) } catch (_: Exception) { emptyList() }
                    }
                    val resumeDeferred = async {
                        try { playbackRepository.getTvShowResumeInfo(tvShowId) } catch (_: Exception) { null }
                    }

                    val tvShow = tvShowDeferred.await()
                    val seasons = seasonsDeferred.await()
                    val similar = similarDeferred.await()
                    val resumeInfo = resumeDeferred.await()

                    val firstSeason = seasons.firstOrNull()?.seasonNumber ?: 1

                    _state.update {
                        it.copy(
                            isLoading = false,
                            tvShow = tvShow,
                            seasons = seasons,
                            selectedSeasonNumber = firstSeason,
                            similarItems = similar,
                            resumeInfo = resumeInfo,
                            isFavorite = tvShow.isFavorite == true,
                            isWatched = tvShow.isWatched == true,
                        )
                    }

                    if (seasons.isNotEmpty()) {
                        loadEpisodes(seasons.first().id ?: tvShowId, firstSeason)
                    }
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to load") }
            }
        }
    }

    fun selectSeason(seasonNumber: Int) {
        val season = _state.value.seasons.find { it.seasonNumber == seasonNumber } ?: return
        _state.update { it.copy(selectedSeasonNumber = seasonNumber) }
        loadEpisodes(season.id ?: tvShowId, seasonNumber)
    }

    private fun loadEpisodes(seasonId: String, seasonNumber: Int) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingEpisodes = true) }
            try {
                val episodes = mediaRepository.getEpisodes(seasonId)
                _state.update { it.copy(episodes = episodes, isLoadingEpisodes = false) }
                loadReadyConvertTasks(episodes)

                loadTmdbSeasonMetadata(seasonNumber)
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingEpisodes = false) }
            }
        }
    }

    private fun loadReadyConvertTasks(episodes: List<EpisodeDto>) {
        val episodeIds = episodes.map { it.id }.distinct()
        if (episodeIds.isEmpty()) {
            _state.update { it.copy(readyConvertTasksByEpisode = emptyMap()) }
            return
        }
        viewModelScope.launch {
            try {
                val tasksByEpisode = convertRepository.listReadyForMediaItems(episodeIds)
                _state.update { it.copy(readyConvertTasksByEpisode = tasksByEpisode) }
            } catch (_: Exception) {
                _state.update { it.copy(readyConvertTasksByEpisode = emptyMap()) }
            }
        }
    }

    fun createEpisodeConvertTask(episode: EpisodeDto) {
        val fileId = episode.bestFile?.id
        if (fileId == null) {
            _state.update { it.copy(convertMessage = "No convertible file is available for this episode") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(creatingConvertEpisodeId = episode.id, convertMessage = null) }
            try {
                convertRepository.createEpisodeTask(episode.id, fileId, ConvertOptionsDto())
                _state.update { it.copy(creatingConvertEpisodeId = null, convertMessage = "Conversion task created") }
            } catch (e: Exception) {
                _state.update { it.copy(creatingConvertEpisodeId = null, convertMessage = e.message ?: "Conversion failed") }
            }
        }
    }

    fun downloadConvertedEpisode(episode: EpisodeDto) {
        val task = _state.value.readyConvertTasksByEpisode[episode.id]?.firstOrNull() ?: return
        val path = task.downloadPath ?: return
        val fileName = task.outputFileName ?: "${task.title}.${task.outputContainer}"
        convertRepository.enqueueDownload(path, fileName)
        _state.update { it.copy(convertMessage = "Added to system downloads") }
    }

    fun createSeriesConvertTasks(seasonNumber: Int?, unwatchedOnly: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(isCreatingSeriesConvert = true, convertMessage = null) }
            try {
                val result = convertRepository.createSeriesTasks(
                    seriesId = tvShowId,
                    seasonNumber = seasonNumber,
                    unwatchedOnly = unwatchedOnly,
                    options = ConvertOptionsDto(),
                )
                _state.update {
                    it.copy(
                        isCreatingSeriesConvert = false,
                        convertMessage = "Created ${result.created} conversion tasks; skipped ${result.skipped} episodes without files",
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isCreatingSeriesConvert = false,
                        convertMessage = e.message ?: "Conversion failed",
                    )
                }
            }
        }
    }

    private suspend fun loadTmdbSeasonMetadata(seasonNumber: Int) {
        val tmdbId = _state.value.tvShow?.tmdbId ?: return
        val language = java.util.Locale.getDefault().let { locale ->
            if (locale.language == "zh") "zh-CN" else "${locale.language}-US"
        }
        try {
            val seasonMetadata = mediaRepository.getSeasonMetadata(
                showId = tmdbId.toString(),
                seasonNumber = seasonNumber,
                language = language,
            )
            if (seasonMetadata != null) {
                val map = mutableMapOf<Int, String>()
                seasonMetadata.episodes?.forEach { ep ->
                    val stillPath = ep.stillPath
                    if (!stillPath.isNullOrEmpty()) {
                        map[ep.episodeNumber] = stillPath
                    }
                }
                _state.update { it.copy(episodeStillPathMap = map) }
            }
        } catch (_: Exception) {
        }
    }

    fun refresh() = loadData()

    fun toggleFavorite() {
        viewModelScope.launch {
            try {
                mediaRepository.toggleFavorite(tvShowId)
                _state.update { it.copy(isFavorite = !it.isFavorite) }
            } catch (_: Exception) {}
        }
    }

    fun toggleWatched() {
        viewModelScope.launch {
            try {
                val current = _state.value.isWatched
                if (current) playbackRepository.markUnwatched(tvShowId)
                else playbackRepository.markWatched(tvShowId)
                _state.update { it.copy(isWatched = !current) }
            } catch (_: Exception) {}
        }
    }

    fun getPosterUrl(item: MediaItemDto): String? = mediaRepository.getPosterUrl(item)
    fun getFanartUrl(item: MediaItemDto): String? = mediaRepository.getFanartUrl(item)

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
                val result = mediaRepository.deleteMediaItem(tvShowId, deleteFiles = true)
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
                val results = mediaRepository.searchTvShowMetadata(query, year)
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
                mediaRepository.updateItemMetadata(tvShowId, externalId, "tv")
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
