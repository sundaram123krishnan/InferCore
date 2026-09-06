package com.example.infercore.domain.usecase.rag

import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.DocumentStore
import com.example.infercore.domain.rag.RagDocument
import kotlinx.coroutines.flow.Flow

/** Streams a single document (title + live ingest state) for the attachment chip. */
class ObserveDocumentUseCase(private val store: DocumentStore) {
    operator fun invoke(id: DocumentId): Flow<RagDocument?> = store.observe(id)
}
