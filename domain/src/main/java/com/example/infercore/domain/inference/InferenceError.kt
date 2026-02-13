package com.example.infercore.domain.inference

sealed interface InferenceError {
    val message: String

    data class BackendFailure(val code: Int, val detail: String) : InferenceError {
        override val message: String = detail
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
