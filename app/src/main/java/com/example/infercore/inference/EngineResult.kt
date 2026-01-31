package com.example.infercore.inference

sealed interface EngineResult<out T> {
    data class Success<T>(val value: T) : EngineResult<T>
    data class Failure(val error: InferenceError) : EngineResult<Nothing>
}

fun <T> EngineResult<T>.getOrNull(): T? = (this as? EngineResult.Success)?.value
