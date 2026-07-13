package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable


@Serializable
data class SearchPresetDto(
    val id: String = "",
    val name: String = "",
    val filters: kotlinx.serialization.json.JsonObject? = null,
    val sortBy: String? = null,
    val sortOrder: String? = null,
    val isDefault: Boolean = false,
    val displayOrder: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
)
