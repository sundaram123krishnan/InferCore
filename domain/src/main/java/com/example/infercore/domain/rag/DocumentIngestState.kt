package com.example.infercore.domain.rag

/**
 * Progress of one document through the ingest pipeline:
 * `extract text -> chunk -> embed every chunk -> index`.
 *
 * Emitted as a stream ([DocumentIngestor.progress]) so the library UI can show
 * a live bar, and persisted on [RagDocument.ingest] so state survives process
 * death and a partially-ingested document can be resumed or cleaned up.
 */
sealed interface DocumentIngestState {

    data object Queued : DocumentIngestState

    data object ExtractingText : DocumentIngestState

    data object Chunking : DocumentIngestState

    /** [embedded] of [total] chunks vectorised. */
    data class Embedding(val embedded: Int, val total: Int) : DocumentIngestState {
        val fraction: Float get() = if (total <= 0) 0f else embedded.toFloat() / total
    }

    data object Indexing : DocumentIngestState

    data object Ready : DocumentIngestState

    data class Failed(val reason: IngestFailure, val detail: String? = null) : DocumentIngestState

    val isTerminal: Boolean get() = this is Ready || this is Failed
    val isInFlight: Boolean get() = !isTerminal
}

enum class IngestFailure {
    UNREADABLE_SOURCE,
    UNSUPPORTED_FORMAT,
    /** e.g. a scanned/image-only PDF with no text layer. */
    NO_EXTRACTABLE_TEXT,
    EMBEDDING_MODEL_UNAVAILABLE,
    EMBEDDING_FAILED,
    STORAGE_FAILED,
    CANCELLED,
    UNKNOWN,
}
