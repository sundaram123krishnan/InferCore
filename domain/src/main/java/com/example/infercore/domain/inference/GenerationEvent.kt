package com.example.infercore.domain.inference

sealed interface GenerationEvent {
    data class TokenBatch(val text: String) : GenerationEvent
    data class ReasoningBatch(val text: String) : GenerationEvent
    data object Completed : GenerationEvent
    data class Failed(val error: InferenceError) : GenerationEvent
    data class ToolCallStarted(
        val toolName: String,
        val parameters: Map<String, String>,
        val argumentsJson: String = "",
        val id: String = "",
    ) : GenerationEvent
    data class ToolCallCompleted(val toolName: String, val result: String, val id: String = "") : GenerationEvent
}
