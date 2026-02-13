package com.example.infercore.domain.model

sealed interface DataResult<out T> {
    data class Success<T>(val value: T) : DataResult<T>
    data class Failure(val error: DataError) : DataResult<Nothing>

    fun isSuccess(): Boolean = this is Success<*>
}

fun <T> DataResult<T>.getOrNull(): T? = (this as? DataResult.Success)?.value
