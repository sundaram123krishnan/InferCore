package com.example.infercore.ui.chat

enum class ChatRole {
    System,
    User,
    Assistant
}

data class ChatMessage(
    val role: ChatRole,
    val content: String
)
