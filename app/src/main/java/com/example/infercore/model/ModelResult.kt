package com.example.infercore.model

sealed interface ModelResult<out T> {
    data class Success<T>(val value: T) : ModelResult<T>
    data class Failure(val error: ModelError) : ModelResult<Nothing>

    fun isSuccess(): Boolean = this is Success<*>
}
