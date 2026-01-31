package com.example.infercore.inference

import com.example.infercore.inference.status.BackendStatus

sealed interface InferenceError {
    val message: String

    data class NativeFailure(val status: BackendStatus) : InferenceError {
        override val message: String = status.message
    }

    data class ExceptionFailure(val throwable: Throwable) : InferenceError {
        override val message: String = throwable.message ?: "Unexpected error occurred."
    }

    data object NotInitialized : InferenceError {
        override val message: String = "Backend is not initialized."
    }

    data class UnsupportedBackend(val backendType: BackendType) : InferenceError {
        override val message: String =
            "Backend ${backendType.displayName} is not supported in this build."
    }
}
