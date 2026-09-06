package com.example.infercore.domain.usecase.rag

import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.DocumentIngestor

/** Removes a document and everything derived from it (chunks, vectors, KV snapshots). */
class RemoveDocumentUseCase(private val ingestor: DocumentIngestor) {
    suspend operator fun invoke(id: DocumentId) = ingestor.remove(id)
}
