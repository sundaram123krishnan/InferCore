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
        data object Tooling : Chat
    }
}

sealed interface ToolCallState {
    data object Executing : ToolCallState
    data class Completed(val result: String) : ToolCallState
    data class Failed(val error: String) : ToolCallState
}

data class ToolSection(
    val id: String,
    val toolName: String,
    val parameters: Map<String, String> = emptyMap(),
    val state: ToolCallState = ToolCallState.Executing,
)

sealed interface MessageSegment {
    sealed interface Text : MessageSegment {
        val text: String
        fun withText(text: String): Text
    }

    data class Reasoning(override val text: String) : Text {
        override fun withText(text: String): Text = copy(text = text)
    }

    data class Content(override val text: String) : Text {
        override fun withText(text: String): Text = copy(text = text)
    }

    data class ToolCall(val section: ToolSection) : MessageSegment
}

private var nextMessageId: Long = 0L
    get() = field++

data class ChatMessage(
    val id: Long = nextMessageId,
    val role: ChatRole,
    val segments: List<MessageSegment> = emptyList(),
    val messageState: MessageState = MessageState.Idle,
    val attachment: MessageAttachment? = null,
)

fun ChatMessage.contentText(): String =
    segments.filterIsInstance<MessageSegment.Content>().joinToString("") { it.text }
