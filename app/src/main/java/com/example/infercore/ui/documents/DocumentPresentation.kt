package com.example.infercore.ui.documents

import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.domain.rag.IngestFailure
import com.example.infercore.domain.rag.RagDocument
import com.example.infercore.ui.components.BadgeVariant

/** Short status line for a document row / attachment chip. */
fun DocumentIngestState.statusText(chunkCount: Int): String = when (this) {
    DocumentIngestState.Queued -> "Queued…"
    DocumentIngestState.ExtractingText -> "Reading…"
    DocumentIngestState.Chunking -> "Preparing…"
    is DocumentIngestState.Embedding -> "Indexing $embedded/$total"
    DocumentIngestState.Indexing -> "Finishing…"
    DocumentIngestState.Ready -> "$chunkCount passages"
    is DocumentIngestState.Failed -> reason.message()
}

fun DocumentIngestState.badgeVariant(): BadgeVariant = when (this) {
    DocumentIngestState.Ready -> BadgeVariant.SUCCESS
    is DocumentIngestState.Failed -> BadgeVariant.ERROR
    else -> BadgeVariant.WARNING
}

fun RagDocument.formatLabel(): String = when (format) {
    DocumentFormat.PLAIN_TEXT -> "Text"
    DocumentFormat.MARKDOWN -> "Markdown"
    DocumentFormat.PDF -> "PDF"
}

private fun IngestFailure.message(): String = when (this) {
    IngestFailure.NO_EXTRACTABLE_TEXT -> "No readable text"
    IngestFailure.UNSUPPORTED_FORMAT -> "Unsupported file"
    IngestFailure.EMBEDDING_MODEL_UNAVAILABLE -> "Embedding model needed"
    IngestFailure.UNREADABLE_SOURCE -> "Couldn't read file"
    IngestFailure.EMBEDDING_FAILED -> "Indexing failed"
    IngestFailure.STORAGE_FAILED -> "Storage error"
    IngestFailure.CANCELLED -> "Cancelled"
    IngestFailure.UNKNOWN -> "Failed"
}
