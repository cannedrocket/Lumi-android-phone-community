package com.lumi.app.presentation.agent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.app.data.remote.dto.AgentMessageDto
import com.lumi.app.data.remote.dto.AgentSessionDto
import com.lumi.app.data.remote.dto.AgentSessionDetailDto
import com.lumi.app.data.repository.AgentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AgentViewModel @Inject constructor(
    private val agentRepository: AgentRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AgentState())
    val state: StateFlow<AgentState> = _state.asStateFlow()

    init {
        loadSessions()
    }

    fun loadSessions() {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingSessions = true) }
            try {
                val sessions = agentRepository.listSessions()
                _state.update {
                    it.copy(
                        isLoadingSessions = false,
                        sessions = sessions,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingSessions = false, errorMessage = e.message) }
            }
        }
    }

    fun selectSession(sessionId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMessages = true, activeSessionId = sessionId) }
            try {
                val detail = agentRepository.getSession(sessionId)
                _state.update {
                    it.copy(
                        isLoadingMessages = false,
                        messages = detail.messages,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingMessages = false, errorMessage = e.message) }
            }
        }
    }

    fun createSession() {
        viewModelScope.launch {
            try {
                val session = agentRepository.createSession()
                _state.update {
                    it.copy(
                        sessions = listOf(session) + it.sessions,
                        activeSessionId = session.id,
                        messages = emptyList(),
                    )
                }
            } catch (_: Exception) {}
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            try {
                agentRepository.deleteSession(sessionId)
                _state.update { st ->
                    st.copy(
                        sessions = st.sessions.filter { it.id != sessionId },
                        activeSessionId = if (st.activeSessionId == sessionId) null else st.activeSessionId,
                        messages = if (st.activeSessionId == sessionId) emptyList() else st.messages,
                    )
                }
            } catch (_: Exception) {}
        }
    }

    fun updateInput(text: String) {
        _state.update { it.copy(inputText = text) }
    }

    fun sendMessage() {
        val content = _state.value.inputText.trim()
        if (content.isEmpty()) return

        val sessionId = _state.value.activeSessionId

        viewModelScope.launch {
            val userMessage = AgentMessageDto(
                id = "temp_${System.currentTimeMillis()}",
                sessionId = sessionId ?: "",
                role = "user",
                content = content,
            )
            _state.update {
                it.copy(
                    inputText = "",
                    messages = it.messages + userMessage,
                    isSending = true,
                )
            }

            try {
                val response = if (sessionId != null) {
                    agentRepository.sendMessage(sessionId, content)
                } else {
                    val session = agentRepository.createSession()
                    _state.update {
                        it.copy(
                            activeSessionId = session.id,
                            sessions = listOf(session) + it.sessions,
                        )
                    }
                    agentRepository.sendMessage(session.id, content)
                }

                _state.update {
                    it.copy(
                        isSending = false,
                        messages = it.messages + response,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSending = false,
                        errorMessage = e.message,
                    )
                }
            }
        }
    }
}

data class AgentState(
    val isLoadingSessions: Boolean = false,
    val isLoadingMessages: Boolean = false,
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val sessions: List<AgentSessionDto> = emptyList(),
    val activeSessionId: String? = null,
    val messages: List<AgentMessageDto> = emptyList(),
    val inputText: String = "",
)
