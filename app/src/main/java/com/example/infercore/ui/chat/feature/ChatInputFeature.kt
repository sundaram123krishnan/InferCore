package com.example.infercore.ui.chat.feature

import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.ui.chat.attachment.AttachmentStatus
import com.example.infercore.ui.chat.attachment.ChatAttachment
import com.example.infercore.ui.chat.attachment.DocumentAttachment
import com.example.infercore.ui.chat.attachment.ImageAttachment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ChatInputState(
    val inputText: String = "",
    val attachment: ChatAttachment? = null,
)

/**
 * Owns the chat input: draft text and the single staged [ChatAttachment].
 * Image bytes are held out of [ChatInputState] (keyed by attachment id) so the
 * UI model never carries raw payloads; document attachments carry only their
 * ingest state, which the ViewModel keeps fresh from the ingest pipeline.
 */
class ChatInputFeature {

    private val _state = MutableStateFlow(ChatInputState())
    val state: StateFlow<ChatInputState> = _state.asStateFlow()

    private val imagePayloads = mutableMapOf<String, ByteArray>()

    fun updateInputText(text: String) {
        _state.update { it.copy(inputText = text) }
    }

    // ── images ───────────────────────────────────────────────────────────────

    fun attachImage(id: String, uri: String) {
        _state.update { it.copy(attachment = ImageAttachment(id = id, uri = uri)) }
    }

    fun markImageReady(id: String, bytes: ByteArray) {
        imagePayloads[id] = bytes
        updateImageStatus(id, AttachmentStatus.READY)
    }

    fun markImageFailed(id: String) = updateImageStatus(id, AttachmentStatus.FAILED)

    fun imagePayload(id: String): ByteArray? = imagePayloads[id]

    // ── documents ────────────────────────────────────────────────────────────

    fun attachDocument(id: String, fileName: String, format: DocumentFormat) {
        _state.update {
            it.copy(
                attachment = DocumentAttachment(
                    id = id,
                    documentId = null,
                    fileName = fileName,
                    format = format,
                    ingest = DocumentIngestState.Queued,
                ),
            )
        }
    }

    fun updateDocument(
        id: String,
        documentId: String? = null,
        fileName: String? = null,
        ingest: DocumentIngestState,
    ) {
        _state.update { current ->
            val existing = current.attachment as? DocumentAttachment ?: return@update current
            if (existing.id != id) return@update current
            current.copy(
                attachment = existing.copy(
                    documentId = documentId ?: existing.documentId,
                    fileName = fileName ?: existing.fileName,
                    ingest = ingest,
                ),
            )
        }
    }

    /** The staged document attachment's document id, if it has one and is this input's attachment. */
    fun stagedDocumentId(): String? = (_state.value.attachment as? DocumentAttachment)?.documentId

    // ── lifecycle ────────────────────────────────────────────────────────────

    fun clearAttachment() {
        (_state.value.attachment as? ImageAttachment)?.let { imagePayloads.remove(it.id) }
        _state.update { it.copy(attachment = null) }
    }

    fun clearInput() {
        clearAttachment()
        _state.update { it.copy(inputText = "") }
    }

    private fun updateImageStatus(id: String, status: AttachmentStatus) {
        _state.update { current ->
            val attachment = current.attachment as? ImageAttachment ?: return@update current
            if (attachment.id != id) return@update current
            current.copy(attachment = attachment.copy(status = status))
        }
    }
}
