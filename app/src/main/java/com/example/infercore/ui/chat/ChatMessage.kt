package com.example.infercore.ui.chat

enum class ChatRole {
    User,
    Assistant,
}

sealed interface MessageState {
    data object Idle : MessageState

    sealed interface Chat : MessageState {
        data object Thinking : Chat
        data object Generating : Chat
    }

    sealed interface Tool : MessageState {
        data object Executing : Tool
    }
}

sealed interface MessageContent {
    data class Text(val body: String) : MessageContent
    data class ToolInvocation(
        val toolName: String,
        val parameters: Map<String, String> = emptyMap(),
        val result: String? = null,
    ) : MessageContent
}

private var nextMessageId: Long = 0L
    get() = field++

data class ChatMessage(
    val id: Long = nextMessageId,
    val role: ChatRole,
    val content: MessageContent,
    val messageState: MessageState = MessageState.Idle,
)
