package com.example.infercore.domain.inference

sealed interface GenerationEvent {
    data class TokenBatch(val text: String) : GenerationEvent
    data object Completed : GenerationEvent
    data class Failed(val error: InferenceError) : GenerationEvent
}
