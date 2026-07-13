package com.lumi.app.data.remote.dto

import kotlinx.serialization.Serializable

// ===== Auth DTOs =====

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
)

@Serializable
data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String,
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String,
)

@Serializable
data class AuthResponse(
    val user: UserDto,
    val tokens: TokensDto,
)

@Serializable
data class TvLoginAuthorizationResponse(
    val status: String,
    val expiresAt: String? = null,
    val user: UserDto? = null,
)

@Serializable
data class TokensDto(
    val accessToken: String,
    val refreshToken: String,
)

@Serializable
data class UserDto(
    val id: String,
    val username: String,
    val email: String? = null,
    val firstName: String? = null,
    val lastName: String? = null,
    val role: String = "USER", // "USER" | "ADMIN"
    val avatarPath: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    /** Whether this user can create media conversion jobs. */
    val allowConvert: Boolean? = null,
    /** Whether this user can download converted outputs and DVR files. */
    val allowDownload: Boolean? = null,
)

// ===== User Preference DTOs =====

@Serializable
data class SortPreferenceDto(
    val sortBy: String,
    val sortOrder: String,
)

@Serializable
data class SortPreferencesDto(
    val movies: SortPreferenceDto? = null,
    val tvShows: SortPreferenceDto? = null,
)

@Serializable
data class UserPreferencesDto(
    val sort: SortPreferencesDto? = null,
)
