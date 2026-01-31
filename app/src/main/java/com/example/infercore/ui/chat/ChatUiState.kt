package com.example.infercore.ui.chat

data class ChatUiState(
    val inputText: String,
    val isGenerating: Boolean,
    val lastError: String?
)
