package com.example.infercore.domain.usecase.rag

import com.example.infercore.domain.rag.DocumentStore
import com.example.infercore.domain.rag.RagDocument
import kotlinx.coroutines.flow.Flow

/** Streams the document library for the Documents screen, newest first. */
class ObserveDocumentLibraryUseCase(private val store: DocumentStore) {
    operator fun invoke(): Flow<List<RagDocument>> = store.observeAll()
}
