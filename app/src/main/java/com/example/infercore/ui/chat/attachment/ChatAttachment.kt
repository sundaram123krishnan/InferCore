package com.example.infercore.ui.chat.attachment

enum class AttachmentStatus { PROCESSING, READY, FAILED }

// image is the only kind for now; a doc/RAG variant will join this later
sealed interface ChatAttachment {
    val id: String
    val status: AttachmentStatus
}

data class ImageAttachment(
    override val id: String,
    val uri: String,
    override val status: AttachmentStatus = AttachmentStatus.PROCESSING,
) : ChatAttachment
