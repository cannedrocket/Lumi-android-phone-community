package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import com.lumi.app.data.remote.dto.*
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AgentApi @Inject constructor(
    private val trpcClient: TrpcClient,
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    suspend fun listSessions(): List<AgentSessionDto> {
        val result = trpcClient.query("agent.listSessions")
        return json.decodeFromJsonElement(result)
    }

    suspend fun getSession(id: String): AgentSessionDetailDto {
        val input = buildJsonObject { put("id", id) }
        val result = trpcClient.query("agent.getSession", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun createSession(title: String? = null): AgentSessionDto {
        val input = buildJsonObject {
            title?.let { put("title", it) }
        }
        val result = trpcClient.mutate("agent.createSession", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun deleteSession(id: String): JsonElement {
        val input = buildJsonObject { put("id", id) }
        return trpcClient.mutate("agent.deleteSession", input)
    }

    suspend fun sendMessage(
        sessionId: String,
        content: String,
    ): AgentMessageDto {
        val input = buildJsonObject {
            put("sessionId", sessionId)
            put("content", content)
        }
        val result = trpcClient.mutate("agent.sendMessage", input)
        return json.decodeFromJsonElement(result)
    }

    suspend fun quickChat(message: String): AgentMessageDto {
        val input = buildJsonObject {
            put("message", message)
        }
        val result = trpcClient.mutate("agent.quickChat", input)
        return json.decodeFromJsonElement(result)
    }
}
