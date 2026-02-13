package com.example.infercore.domain.inference

sealed interface InferenceResult<out T> {
    data class Success<T>(val value: T) : InferenceResult<T>
    data class Failure(val error: InferenceError) : InferenceResult<Nothing>
}

fun <T> InferenceResult<T>.getOrNull(): T? = (this as? InferenceResult.Success)?.value
