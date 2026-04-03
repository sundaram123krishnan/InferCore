package com.example.infercore.ui.chat.feature

import com.example.infercore.ui.chat.MessageState
import com.example.infercore.ui.chat.ChatMessage
import com.example.infercore.ui.chat.ChatRole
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
        val userMessage = ChatMessage(role = ChatRole.User, content = userText)
        val assistantMessage = ChatMessage(role = ChatRole.Assistant, content = "", messageState = MessageState.Thinking)
        _state.update { current ->
            current.copy(messages = current.messages + userMessage + assistantMessage)
        }
        return assistantMessage.id
    }

    fun updateContent(messageId: Long, text: String) {
        _state.update { current ->
            current.copy(messages = current.messages.map { msg ->
                if (msg.id == messageId) msg.copy(content = text) else msg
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
}
