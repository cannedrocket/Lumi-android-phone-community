package com.lumi.app.presentation.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.ChannelGroupDto
import com.lumi.app.data.remote.dto.EpgProgramDto
import com.lumi.app.data.remote.dto.LiveTvChannelDto
import com.lumi.app.data.repository.LiveTvRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class ScheduleViewModel @Inject constructor(
    private val liveTvRepository: LiveTvRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ScheduleState())
    val state: StateFlow<ScheduleState> = _state.asStateFlow()

    init {
        loadChannels()
    }

    fun loadChannels() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val channelPage = liveTvRepository.listChannels(page = 1, limit = 100)
                _state.update {
                    it.copy(
                        isLoading = false,
                        channels = channelPage.data,
                    )
                }
                loadEpgForDate(_state.value.selectedDate)
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.message) }
            }
        }
    }

    fun selectDate(date: LocalDate) {
        _state.update { it.copy(selectedDate = date) }
        loadEpgForDate(date)
    }

    fun selectChannel(channel: LiveTvChannelDto?) {
        _state.update { it.copy(selectedChannel = channel) }
        if (channel != null) {
            loadChannelPrograms(channel.id)
        }
    }

    private fun loadEpgForDate(date: LocalDate) {
        val channels = _state.value.channels
        if (channels.isEmpty()) return

        viewModelScope.launch {
            _state.update { it.copy(isLoadingEpg = true) }
            try {
                val zone = ZoneId.systemDefault()
                val startTime = date.atStartOfDay(zone).toInstant().toString()
                val endTime = date.plusDays(1).atStartOfDay(zone).toInstant().toString()

                val channelIds = channels.take(20).map { it.id }
                val epgData = liveTvRepository.getMultiChannelEpg(channelIds, startTime, endTime)

                val programMap = mutableMapOf<String, List<EpgProgramDto>>()
                channels.forEach { ch ->
                    val programs = try {
                        liveTvRepository.getChannelPrograms(ch.id, startTime, endTime)
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (programs.isNotEmpty()) {
                        programMap[ch.id] = programs
                    }
                }

                _state.update {
                    it.copy(
                        isLoadingEpg = false,
                        channelPrograms = programMap,
                    )
                }
            } catch (_: Exception) {
                _state.update { it.copy(isLoadingEpg = false) }
            }
        }
    }

    private fun loadChannelPrograms(channelId: String) {
        viewModelScope.launch {
            try {
                val zone = ZoneId.systemDefault()
                val today = _state.value.selectedDate
                val startTime = today.atStartOfDay(zone).toInstant().toString()
                val endTime = today.plusDays(1).atStartOfDay(zone).toInstant().toString()

                val programs = liveTvRepository.getChannelPrograms(channelId, startTime, endTime)
                _state.update { st ->
                    st.copy(
                        channelPrograms = st.channelPrograms + (channelId to programs),
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    fun getLogoUrl(channel: LiveTvChannelDto): String? {
        return liveTvRepository.getLogoUrl(channel.logoUrl ?: channel.localLogoPath)
    }
}

fun getAvailableDates(): List<LocalDate> {
    val today = LocalDate.now()
    return listOf(today, today.plusDays(1), today.plusDays(2))
}

data class ScheduleState(
    val isLoading: Boolean = false,
    val isLoadingEpg: Boolean = false,
    val errorMessage: String? = null,
    val channels: List<LiveTvChannelDto> = emptyList(),
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedChannel: LiveTvChannelDto? = null,
    val channelPrograms: Map<String, List<EpgProgramDto>> = emptyMap(),
)
