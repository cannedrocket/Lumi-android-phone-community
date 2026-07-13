package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class MediaLibraryDto(
    val id: String,
    val name: String,
    val type: String,
    val totalItems: Int = 0,
    val scanStatus: String = "IDLE",
)
