package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement


@Serializable
data class AgentSessionDto(
    val id: String,
    val userId: String? = null,
    val title: String? = null,
    val isActive: Boolean = true,
    val createdAt: String = "",
    val updatedAt: String = "",
    val messageCount: Int? = null,
)

@Serializable
data class AgentSessionDetailDto(
    val id: String,
    val userId: String? = null,
    val title: String? = null,
    val isActive: Boolean = true,
    val createdAt: String = "",
    val updatedAt: String = "",
    val messageCount: Int? = null,
    val messages: List<AgentMessageDto> = emptyList(),
)

@Serializable
data class AgentMessageDto(
    val id: String,
    val sessionId: String = "",
    val role: String = "", // "user" | "assistant" | "tool"
    val content: String = "",
    val toolCalls: List<ToolCallDto>? = null,
    val toolResults: List<ToolCallResultDto>? = null,
    val createdAt: String = "",
)

@Serializable
data class ToolCallDto(
    val id: String,
    val name: String,
    val arguments: JsonElement? = null, // JSON object
)

@Serializable
data class ToolCallResultDto(
    val toolCallId: String,
    val name: String,
    val result: ToolResultDto = ToolResultDto(),
)

@Serializable
data class ToolResultDto(
    val success: Boolean = false,
    val data: JsonElement? = null,
    val error: String? = null,
)
