package com.example.infercore.domain.usecase.rag

import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.domain.rag.DocumentIngestor
import kotlinx.coroutines.flow.Flow

/** Live ingest progress for the chat attachment chip and the library row. */
class ObserveIngestProgressUseCase(private val ingestor: DocumentIngestor) {
    operator fun invoke(id: DocumentId): Flow<DocumentIngestState> = ingestor.progress(id)
}
