package com.example.infercore.ui.chat.feature

import com.example.infercore.ui.chat.ChatMessage
import com.example.infercore.ui.chat.ChatRole
import com.example.infercore.ui.chat.MessageAttachment
import com.example.infercore.ui.chat.MessageSegment
import com.example.infercore.ui.chat.MessageState
import com.example.infercore.ui.chat.ToolCallState
import com.example.infercore.ui.chat.ToolSection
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

    fun appendUserAndPendingAssistant(userText: String, attachment: MessageAttachment? = null): Long {
        val userMessage = ChatMessage(
            role = ChatRole.User,
            segments = listOf(MessageSegment.Content(userText)),
            attachment = attachment,
        )
        val assistantMessage =
            ChatMessage(role = ChatRole.Assistant, messageState = MessageState.Chat.Thinking)
        _state.update { current ->
            current.copy(messages = current.messages + userMessage + assistantMessage)
        }
        return assistantMessage.id
    }

    fun appendContent(messageId: Long, delta: String) =
        appendText(messageId, delta) { MessageSegment.Content(it) }

    fun appendReasoning(messageId: Long, delta: String) =
        appendText(messageId, delta) { MessageSegment.Reasoning(it) }

    private inline fun <reified T : MessageSegment.Text> appendText(
        messageId: Long, delta: String, create: (String) -> T,
    ) = mutateSegments(messageId) { segments ->
        val last = segments.lastOrNull()
        if (last is T) {
            segments.dropLast(1) + last.withText(last.text + delta)
        } else {
            segments + create(delta)
        }
    }

    fun clearContent(messageId: Long) = mutateSegments(messageId) { segments ->
        segments.filterNot { it is MessageSegment.Content }
    }

    fun updateMessageState(messageId: Long, messageState: MessageState) {
        _state.update { current ->
            current.copy(messages = current.messages.map { msg ->
                if (msg.id == messageId) msg.copy(messageState = messageState) else msg
            })
        }
    }

    fun appendToolSection(messageId: Long, section: ToolSection) =
        mutateSegments(messageId) { segments ->
            val index = segments.indexOfFirst {
                it is MessageSegment.ToolCall && it.section.id == section.id
            }
            if (index >= 0) {
                segments.toMutableList().also { it[index] = MessageSegment.ToolCall(section) }
            } else {
                segments + MessageSegment.ToolCall(section)
            }
        }

    fun setToolSectionState(messageId: Long, toolCallId: String, state: ToolCallState) =
        mutateSegments(messageId) { segments ->
            segments.map { segment ->
                if (segment is MessageSegment.ToolCall && segment.section.id == toolCallId) {
                    MessageSegment.ToolCall(segment.section.copy(state = state))
                } else {
                    segment
                }
            }
        }

    private inline fun mutateSegments(
        messageId: Long, transform: (List<MessageSegment>) -> List<MessageSegment>,
    ) {
        _state.update { current ->
            current.copy(messages = current.messages.map { msg ->
                if (msg.id == messageId) msg.copy(segments = transform(msg.segments)) else msg
            })
        }
    }
}
