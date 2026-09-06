package com.example.infercore.domain.rag

/**
 * Lightweight record for a document in the user's on-device corpus, shown in
 * the Documents library and used for lifecycle. The passage text and vectors
 * live in the [DocumentIndex]; this holds only metadata.
 */
data class RagDocument(
    val id: DocumentId,
    val title: String,
    val format: DocumentFormat,
    val sizeBytes: Long,
    val chunkCount: Int,
    val addedAtEpochMs: Long,
    val ingest: DocumentIngestState,
) {
    val isSearchable: Boolean get() = ingest is DocumentIngestState.Ready && chunkCount > 0
}
