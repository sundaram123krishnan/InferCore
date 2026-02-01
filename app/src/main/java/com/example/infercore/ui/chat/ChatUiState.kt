package com.example.infercore.ui.chat

data class ChatUiState(
    val inputText: String,
    val isGenerating: Boolean,
    val lastError: String?,
    val isModelReady: Boolean,
    val messages: List<ChatMessage>,
    val availableModels: List<LocalModel>,
    val selectedModelPath: String?,
    val isModelLoading: Boolean
)
// TODO: Just for testing
data class LocalModel(
    val name: String,
    val path: String
)
