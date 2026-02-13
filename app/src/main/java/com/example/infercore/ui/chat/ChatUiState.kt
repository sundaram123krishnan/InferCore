package com.example.infercore.ui.chat

import com.example.infercore.domain.inference.InferenceState

data class ChatUiState(
    val inputText: String,
    val lastError: String?,
    val inferenceState: InferenceState,
    val messages: List<ChatMessage>
)
