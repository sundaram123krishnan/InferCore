package com.example.infercore.ui.chat.attachment

import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.domain.rag.IngestFailure

enum class AttachmentStatus { PROCESSING, READY, FAILED }

/** Something staged in the chat input, above the text field. One at a time. */
sealed interface ChatAttachment {
    val id: String
    val status: AttachmentStatus
}

data class ImageAttachment(
    override val id: String,
    val uri: String,
    override val status: AttachmentStatus = AttachmentStatus.PROCESSING,
) : ChatAttachment

/**
 * A document being (or already) ingested into the corpus. [documentId] is null
 * until ingest starts; [ingest] tracks it live so the chip can show progress.
 */
data class DocumentAttachment(
    override val id: String,
    val documentId: String?,
    val fileName: String,
    val format: DocumentFormat,
    val ingest: DocumentIngestState,
) : ChatAttachment {

    override val status: AttachmentStatus
        get() = when (ingest) {
            is DocumentIngestState.Ready -> AttachmentStatus.READY
            is DocumentIngestState.Failed -> AttachmentStatus.FAILED
            else -> AttachmentStatus.PROCESSING
        }

    val embedProgress: DocumentIngestState.Embedding?
        get() = ingest as? DocumentIngestState.Embedding

    val failure: IngestFailure?
        get() = (ingest as? DocumentIngestState.Failed)?.reason
}
