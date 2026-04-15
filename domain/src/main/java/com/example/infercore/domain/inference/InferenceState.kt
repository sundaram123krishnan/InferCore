package com.example.infercore.domain.inference

sealed interface InferenceState {
    data object Idle : InferenceState
    data object Loading : InferenceState
    data class Ready(val backendType: BackendType, val inferenceMode: InferenceMode = InferenceMode.CHAT) : InferenceState
    data object Generating : InferenceState
    data class Error(val error: InferenceError) : InferenceState
    data class Switching(val phase: InferenceState = Idle) : InferenceState // switching requires inference state, it contains the full generation pipeline
}
