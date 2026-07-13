package com.lumi.app.data.repository

import com.lumi.app.data.remote.api.AgentApi
import com.lumi.app.data.remote.dto.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI Agent Repository
 */
@Singleton
class AgentRepository @Inject constructor(
    private val agentApi: AgentApi,
) {
    suspend fun listSessions(): List<AgentSessionDto> {
        return agentApi.listSessions()
    }

    suspend fun getSession(id: String): AgentSessionDetailDto {
        return agentApi.getSession(id)
    }

    suspend fun createSession(title: String? = null): AgentSessionDto {
        return agentApi.createSession(title)
    }

    suspend fun deleteSession(id: String) {
        agentApi.deleteSession(id)
    }

    suspend fun sendMessage(
        sessionId: String,
        content: String,
    ): AgentMessageDto {
        return agentApi.sendMessage(sessionId, content)
    }

    suspend fun quickChat(message: String): AgentMessageDto {
        return agentApi.quickChat(message)
    }
}
