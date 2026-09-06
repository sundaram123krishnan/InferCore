package com.example.infercore.domain.rag

import kotlinx.coroutines.flow.Flow

/**
 * Runs the full ingest pipeline for one document:
 * `extract text -> chunk -> embed -> index -> record`.
 *
 * Implementations must:
 *  - be safe to call while generation is in progress (embedding is a separate engine);
 *  - deduplicate by content hash — re-adding an already-indexed file returns the existing id;
 *  - make ingest cancellable, and on cancel/failure leave no partial rows behind.
 */
interface DocumentIngestor {

    /**
     * Begin ingesting [source]. Suspends only until the [RagDocument] row exists
     * and work is scheduled, then returns the id; observe [progress] for
     * completion. A file whose content is already indexed is returned as-is.
     *
     * @throws UnsupportedDocumentFormatException if [DocumentTextSource.format] is null/unsupported.
     */
    suspend fun ingest(source: DocumentTextSource): DocumentId

    /** Live ingest state for [id]; completes after emitting a terminal state. */
    fun progress(id: DocumentId): Flow<DocumentIngestState>

    suspend fun cancel(id: DocumentId)

    /** Remove the document and everything derived from it (chunks, vectors, KV snapshots). */
    suspend fun remove(id: DocumentId)
}
