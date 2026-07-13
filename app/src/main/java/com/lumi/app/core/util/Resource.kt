package com.lumi.app.core.util

sealed class Resource<out T> {
    data object Loading : Resource<Nothing>()

    data class Success<T>(val data: T) : Resource<T>()

    data class Error(val message: String, val cause: Throwable? = null) : Resource<Nothing>()

    val isLoading: Boolean get() = this is Loading

    val isSuccess: Boolean get() = this is Success

    val isError: Boolean get() = this is Error

    fun getOrNull(): T? = (this as? Success)?.data

    fun errorMessage(): String? = (this as? Error)?.message

    companion object {
        inline fun <T> of(block: () -> T): Resource<T> {
            return try {
                Success(block())
            } catch (e: Exception) {
                Error(e.message ?: "Unknown error", e)
            }
        }
    }
}
