package com.example.infercore.domain.usecase.rag

import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.DocumentIngestor
import com.example.infercore.domain.rag.DocumentSourceFactory
import com.example.infercore.domain.rag.UnsupportedDocumentFormatException

/**
 * Adds a picked file to the on-device corpus. Returns immediately with the id;
 * observe [ObserveDocumentUseCase] or [ObserveIngestProgressUseCase] for
 * completion. Idempotent by content — re-adding a file returns its existing id.
 */
class AddDocumentUseCase(
    private val ingestor: DocumentIngestor,
    private val sources: DocumentSourceFactory,
) {
    suspend operator fun invoke(uri: String): DocumentId {
        val source = sources.fromUri(uri) ?: throw UnsupportedDocumentFormatException(null)
        return ingestor.ingest(source)
    }
}
