package com.example.infercore.domain.inference

sealed interface InferenceState {
    data object Idle : InferenceState
    data object Loading : InferenceState
    data class Ready(val backendType: BackendType) : InferenceState
    data object Generating : InferenceState
    data class Error(val error: InferenceError) : InferenceState
}
