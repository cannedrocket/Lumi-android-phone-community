package com.lumi.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.util.ImageUrlBuilder
import com.lumi.app.data.remote.dto.ContinueWatchingDto
import com.lumi.app.data.remote.dto.HeroItemDto
import com.lumi.app.data.remote.dto.LiveTvChannelDto
import com.lumi.app.data.remote.dto.MediaItemDto
import com.lumi.app.data.repository.LiveTvRepository
import com.lumi.app.data.repository.MediaLibraryRepository
import com.lumi.app.data.repository.MediaRepository
import com.lumi.app.data.repository.PlaybackRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val heroItems: List<HeroItemDto> = emptyList(),
    val currentHeroIndex: Int = 0,
    val continueWatching: List<ContinueWatchingDto> = emptyList(),
    val popular: List<MediaItemDto> = emptyList(),
    val recentlyAdded: List<MediaItemDto> = emptyList(),
    val liveChannels: List<LiveTvChannelDto> = emptyList(),
) {
    val currentHeroItem: HeroItemDto?
        get() = heroItems.getOrNull(currentHeroIndex)
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val playbackRepository: PlaybackRepository,
    private val liveTvRepository: LiveTvRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val apiConfig: ApiConfig,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private var heroCarouselJob: Job? = null

    companion object {
        private const val HERO_CAROUSEL_INTERVAL_MS = 8_000L
    }

    init {
        loadData()

        viewModelScope.launch {
            apiConfig.baseUrl
                .drop(1)
                .collect { loadData() }
        }
    }

    private fun loadData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                val heroDeferred = async { safeCall { mediaRepository.getHeroItems() } }
                val continueDeferred = async { safeCall { playbackRepository.getContinueWatching() } }
                val popularDeferred = async { safeCall { mediaRepository.getPopular() } }
                val recentDeferred = async { safeCall { mediaRepository.getRecentlyAdded() } }
                val liveDeferred = async { safeCall { loadLiveChannels() } }

                val heroItems = heroDeferred.await() ?: emptyList()
                val continueWatching = continueDeferred.await() ?: emptyList()
                val popular = popularDeferred.await() ?: emptyList()
                val recentlyAdded = recentDeferred.await() ?: emptyList()
                val liveChannels = liveDeferred.await() ?: emptyList()

                _state.update {
                    it.copy(
                        isLoading = false,
                        heroItems = heroItems,
                        currentHeroIndex = 0,
                        continueWatching = continueWatching,
                        popular = popular,
                        recentlyAdded = recentlyAdded,
                        liveChannels = liveChannels,
                    )
                }

                if (heroItems.size > 1) {
                    startHeroCarousel()
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to load",
                    )
                }
            }
        }
    }

    private fun startHeroCarousel() {
        heroCarouselJob?.cancel()
        heroCarouselJob = viewModelScope.launch {
            while (true) {
                delay(HERO_CAROUSEL_INTERVAL_MS)
                val heroCount = _state.value.heroItems.size
                if (heroCount > 1) {
                    _state.update {
                        it.copy(currentHeroIndex = (it.currentHeroIndex + 1) % heroCount)
                    }
                }
            }
        }
    }

    fun setHeroIndex(index: Int) {
        val heroCount = _state.value.heroItems.size
        if (heroCount == 0) return
        _state.update { it.copy(currentHeroIndex = index.coerceIn(0, heroCount - 1)) }
        if (heroCount > 1) {
            startHeroCarousel()
        }
    }

    fun nextHero() {
        val heroCount = _state.value.heroItems.size
        if (heroCount <= 1) return
        setHeroIndex((_state.value.currentHeroIndex + 1) % heroCount)
    }

    fun previousHero() {
        val heroCount = _state.value.heroItems.size
        if (heroCount <= 1) return
        setHeroIndex((_state.value.currentHeroIndex - 1 + heroCount) % heroCount)
    }

    fun refresh() {
        loadData()
    }

    fun getPosterUrl(item: MediaItemDto): String? {
        return mediaRepository.getPosterUrl(item)
    }

    fun getFanartUrl(item: MediaItemDto): String? {
        return mediaRepository.getFanartUrl(item)
    }

    fun getHeroImageUrl(item: HeroItemDto): String? {
        return ImageUrlBuilder.buildUrl(item.fanartPath, apiConfig)
            ?: ImageUrlBuilder.buildUrl(item.posterPath, apiConfig)
    }

    fun getContinueWatchingImageUrl(item: ContinueWatchingDto): String? {
        val mediaItem = item.mediaItem ?: return null
        return ImageUrlBuilder.buildUrl(mediaItem.showFanartPath, apiConfig)
            ?: ImageUrlBuilder.buildUrl(mediaItem.fanartPath, apiConfig)
            ?: ImageUrlBuilder.buildUrl(mediaItem.posterPath, apiConfig)
    }

    private suspend fun loadLiveChannels(): List<LiveTvChannelDto> {
        val libraries = mediaLibraryRepository.getLibraries()
        val liveTvLib = libraries.firstOrNull { it.type == "LIVE_TV" } ?: return emptyList()
        val response = liveTvRepository.listChannels(libraryId = liveTvLib.id, limit = 20)
        val channels = response.data
        val favorites = channels.filter { it.isFavorite }
        return if (favorites.isNotEmpty()) favorites else channels.take(10)
    }

    fun getChannelLogoUrl(channel: LiveTvChannelDto): String? {
        return liveTvRepository.getLogoUrl(channel.logoUrl)
    }

    private suspend fun <T> safeCall(block: suspend () -> T): T? {
        return try {
            block()
        } catch (e: Exception) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        heroCarouselJob?.cancel()
    }
}