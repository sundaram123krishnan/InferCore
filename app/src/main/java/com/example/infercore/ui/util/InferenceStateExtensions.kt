package com.example.infercore.ui.util
import com.example.infercore.domain.inference.InferenceState

fun InferenceState.toStatusText(): String {
    return when (this) {
        InferenceState.Idle -> "Idle"
        InferenceState.Loading -> "Loading..."
        is InferenceState.Ready -> "Ready"
        InferenceState.Generating -> "Generating..."
        is InferenceState.Error -> "Error: ${error.message}"
    }
}

fun resolveStatusText(
    modelError: String?,
    inferenceState: InferenceState
): String {
    return modelError?.takeIf { it.isNotBlank() } ?: inferenceState.toStatusText()
}
