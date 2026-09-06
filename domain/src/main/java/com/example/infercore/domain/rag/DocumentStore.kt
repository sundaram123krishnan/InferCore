package com.example.infercore.domain.rag

import kotlinx.coroutines.flow.Flow

/**
 * Persistent metadata for the document library — the [RagDocument] records
 * only, not the chunk/vector data (that is [DocumentIndex]). Backed by the same
 * SQLite database as the index in the data layer.
 */
interface DocumentStore {

    /** All documents, newest first, updated live as ingest progresses. */
    fun observeAll(): Flow<List<RagDocument>>

    fun observe(id: DocumentId): Flow<RagDocument?>

    suspend fun get(id: DocumentId): RagDocument?

    /** Look up an existing document by content hash for ingest de-duplication. */
    suspend fun findByContentHash(contentHash: String): RagDocument?

    suspend fun upsert(document: RagDocument, contentHash: String)

    suspend fun updateIngestState(id: DocumentId, state: DocumentIngestState)

    suspend fun updateChunkCount(id: DocumentId, chunkCount: Int)

    suspend fun delete(id: DocumentId)
}
