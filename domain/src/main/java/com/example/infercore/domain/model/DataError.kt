package com.example.infercore.domain.model

sealed interface DataError {
    val message: String

    data class NetworkFailure(val detail: String) : DataError {
        override val message: String = detail
    }

    data class Unauthorized(val detail: String) : DataError {
        override val message: String = detail
    }

    data class NotFound(val detail: String) : DataError {
        override val message: String = detail
    }

    data class InvalidResponse(val detail: String) : DataError {
        override val message: String = detail
    }

    data class Unknown(val detail: String) : DataError {
        override val message: String = detail
    }
}
