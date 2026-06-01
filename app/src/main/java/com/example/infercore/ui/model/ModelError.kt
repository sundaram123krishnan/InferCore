package com.example.infercore.ui.model

import com.example.infercore.domain.inference.InferenceError

sealed interface ModelError {
    val message: String

    data object NoModelSelected : ModelError {
        override val message: String = "No model selected"
    }

    data class InferenceFailed(val cause: InferenceError) : ModelError {
        override val message: String = cause.message
    }
}
