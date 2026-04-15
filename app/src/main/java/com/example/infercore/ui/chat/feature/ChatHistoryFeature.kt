package com.example.infercore.ui.chat.feature

import com.example.infercore.ui.chat.ChatMessage
import com.example.infercore.ui.chat.ChatRole
import com.example.infercore.ui.chat.MessageContent
import com.example.infercore.ui.chat.MessageState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ChatHistoryState(
    val messages: List<ChatMessage> = emptyList(),
)

class ChatHistoryFeature {
    private val _state = MutableStateFlow(ChatHistoryState())
    val state: StateFlow<ChatHistoryState> = _state.asStateFlow()

    fun appendUserAndPendingAssistant(userText: String): Long {
        val userMessage = ChatMessage(role = ChatRole.User, content = MessageContent.Text(userText))
        val assistantMessage = ChatMessage(role = ChatRole.Assistant, content = MessageContent.Text(""), messageState = MessageState.Chat.Thinking)
        _state.update { current ->
            current.copy(messages = current.messages + userMessage + assistantMessage)
        }
        return assistantMessage.id
    }

    fun updateContent(messageId: Long, text: String) {
        _state.update { current ->
            current.copy(messages = current.messages.map { msg ->
                if (msg.id == messageId) msg.copy(content = MessageContent.Text(text)) else msg
            })
        }
    }

    fun updateMessageState(messageId: Long, messageState: MessageState) {
        _state.update { current ->
            current.copy(messages = current.messages.map { msg ->
                if (msg.id == messageId) msg.copy(messageState = messageState) else msg
            })
        }
    }

    fun setToolCall(messageId: Long, toolInvocation: MessageContent.ToolInvocation) {
        _state.update { current ->
            current.copy(messages = current.messages.map { msg ->
                if (msg.id == messageId) msg.copy(content = toolInvocation) else msg
            })
        }
    }

    fun updateToolCallResult(messageId: Long, result: String) {
        _state.update { current ->
            current.copy(messages = current.messages.map { msg ->
                if (msg.id == messageId) {
                    val invocation = msg.content as? MessageContent.ToolInvocation ?: return@map msg
                    msg.copy(content = invocation.copy(result = result))
                } else msg
            })
        }
    }
}
