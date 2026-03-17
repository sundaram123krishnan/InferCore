package com.example.infercore.ui.chat.feature

import com.example.infercore.ui.chat.ChatMessage
import com.example.infercore.ui.chat.ChatRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ChatHistoryState(
    val messages: List<ChatMessage> = listOf(
        ChatMessage(ChatRole.System, "You are a helpful assistant.")
    )
)

class ChatHistoryFeature {
    private val _state = MutableStateFlow(ChatHistoryState())
    val state: StateFlow<ChatHistoryState> = _state.asStateFlow()

    fun appendUserMessageWithAssistantPlaceholder(messageText: String): Int {
        var assistantIndex = -1
        _state.update { current ->
            val updated = current.messages.toMutableList().apply {
                add(ChatMessage(ChatRole.User, messageText))
                add(
                    ChatMessage(
                        ChatRole.Assistant,
                        ChatMessage.AssistantThinkingPlaceholder
                    )
                )
            }
            assistantIndex = updated.lastIndex
            current.copy(messages = updated)
        }
        return assistantIndex
    }

    fun updateAssistantMessage(index: Int, text: String) {
        _state.update { current ->
            if (index !in current.messages.indices) {
                current
            } else {
                val updated = current.messages.toMutableList()
                updated[index] = updated[index].copy(content = text)
                current.copy(messages = updated)
            }
        }
    }
}
