package com.example.infercore.ui.chat

import com.example.infercore.domain.rag.DocumentFormat

/**
 * What the user attached to a turn, rendered inside the user bubble. One case
 * per attachment type so the bubble can pattern-match exhaustively instead of
 * juggling parallel nullable fields.
 */
sealed interface MessageAttachment {
    data class Image(val uri: String) : MessageAttachment
    data class Document(val name: String, val format: DocumentFormat) : MessageAttachment
}
