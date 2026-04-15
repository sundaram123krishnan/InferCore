package com.example.infercore.ui.util

import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.ui.model.ModelError

fun InferenceState.toStatusText(): String {
    return when (this) {
        InferenceState.Idle -> "Idle"
        InferenceState.Loading -> "Loading..."
        is InferenceState.Switching -> "Switching (${phase.toStatusText()})"
        is InferenceState.Ready -> "Ready"
        InferenceState.Generating -> "Generating..."
        is InferenceState.Error -> "Error: ${error.message}"
    }
}
