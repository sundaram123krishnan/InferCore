package com.example.infercore.model

sealed interface ModelError {
    val message: String

    data class NetworkFailure(val detail: String) : ModelError {
        override val message: String = detail
    }

    data class Unauthorized(val detail: String) : ModelError {
        override val message: String = detail
    }

    data class NotFound(val detail: String) : ModelError {
        override val message: String = detail
    }

    data class InvalidResponse(val detail: String) : ModelError {
        override val message: String = detail
    }

    data class Unknown(val detail: String) : ModelError {
        override val message: String = detail
    }
}
