package com.example.infercore.ui.chat

import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.ui.chat.attachment.AttachmentAffordance
import com.example.infercore.ui.chat.attachment.ChatAttachment

data class ChatUiState(
    val inputText: String,
    val attachment: ChatAttachment?,
    val attachmentAffordance: AttachmentAffordance,
    val lastError: String?,
    val inferenceState: InferenceState,
    val messages: List<ChatMessage>,
)
