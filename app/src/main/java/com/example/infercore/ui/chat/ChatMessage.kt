package com.example.infercore.ui.chat

enum class ChatRole {
    User,
    Assistant,
}

sealed interface MessageState {
    data object Idle : MessageState
    data object Thinking : MessageState
    data object Generating : MessageState
    data object ExecutingTool : MessageState
}

private var nextMessageId: Long = 0L
    get() = field++

data class ChatMessage(
    val id: Long = nextMessageId,
    val role: ChatRole,
    val content: String,
    val messageState: MessageState = MessageState.Idle,
)
