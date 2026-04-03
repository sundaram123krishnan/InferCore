package com.example.infercore.ui.util

import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.ui.model.ModelError

fun InferenceState.toStatusText(): String {
    return when (this) {
        InferenceState.Idle -> "Idle"
        InferenceState.Loading -> "Loading..."
        is InferenceState.Ready -> "Ready"
        InferenceState.Generating -> "Generating..."
        is InferenceState.Error -> "Error: ${error.message}"
    }
}

fun resolveStatusText(modelError: ModelError?, inferenceState: InferenceState): String {
    return modelError?.message ?: inferenceState.toStatusText()
}
