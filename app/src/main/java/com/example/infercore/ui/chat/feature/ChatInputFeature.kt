package com.example.infercore.ui.chat.feature

import com.example.infercore.ui.chat.attachment.AttachmentStatus
import com.example.infercore.ui.chat.attachment.ChatAttachment
import com.example.infercore.ui.chat.attachment.ImageAttachment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ChatInputState(
    val inputText: String = "",
    val attachment: ChatAttachment? = null,
)

class ChatInputFeature {
    private val _state = MutableStateFlow(ChatInputState())
    val state: StateFlow<ChatInputState> = _state.asStateFlow()

    // keyed by attachment id; kept out of ChatInputState so the UI model doesn't carry raw bytes
    private val payloads = mutableMapOf<String, ByteArray>()

    fun updateInputText(text: String) {
        _state.update { it.copy(inputText = text) }
    }

    fun attachImage(id: String, uri: String) {
        _state.update { it.copy(attachment = ImageAttachment(id = id, uri = uri)) }
    }

    fun markAttachmentReady(id: String, bytes: ByteArray) {
        payloads[id] = bytes
        updateStatus(id, AttachmentStatus.READY)
    }

    fun markAttachmentFailed(id: String) {
        updateStatus(id, AttachmentStatus.FAILED)
    }

    fun payloadFor(id: String): ByteArray? = payloads[id]

    fun clearAttachment() {
        _state.value.attachment?.let { payloads.remove(it.id) }
        _state.update { it.copy(attachment = null) }
    }

    fun clearInput() {
        clearAttachment()
        _state.update { it.copy(inputText = "") }
    }

    private fun updateStatus(id: String, status: AttachmentStatus) {
        _state.update { current ->
            val attachment = current.attachment ?: return@update current
            if (attachment.id != id) return@update current
            val updated = when (attachment) {
                is ImageAttachment -> attachment.copy(status = status)
            }
            current.copy(attachment = updated)
        }
    }
}
