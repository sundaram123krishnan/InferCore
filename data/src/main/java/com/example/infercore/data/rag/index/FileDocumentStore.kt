package com.example.infercore.data.rag.index

import com.example.infercore.data.model.storage.jsonFileStore
import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.domain.rag.DocumentStore
import com.example.infercore.domain.rag.RagDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The document library manifest — a single JSON file (same idiom as
 * `ManifestStore`) fronted by a [MutableStateFlow] so the Documents screen and
 * the chat attachment chip update live as ingest progresses.
 */
@Singleton
internal class FileDocumentStore @Inject constructor(
    layout: RagStorageLayout,
) : DocumentStore {

    private val store = jsonFileStore<Map<String, RagDocumentDto>>(
        file = layout.documentsFile,
        empty = emptyMap(),
    )
    private val mutex = Mutex()
    private val documents = MutableStateFlow(snapshot())

    override fun observeAll(): Flow<List<RagDocument>> = documents.asStateFlow()

    override fun observe(id: DocumentId): Flow<RagDocument?> =
        documents.map { list -> list.firstOrNull { it.id == id } }.distinctUntilChanged()

    override suspend fun get(id: DocumentId): RagDocument? =
        withContext(Dispatchers.IO) { store.read()[id.value]?.toDomain() }

    override suspend fun findByContentHash(contentHash: String): RagDocument? =
        withContext(Dispatchers.IO) {
            store.read().values.firstOrNull { it.contentHash == contentHash }?.toDomain()
        }

    override suspend fun upsert(document: RagDocument, contentHash: String) = mutate { current ->
        current + (document.id.value to document.toDto(contentHash))
    }

    override suspend fun updateIngestState(id: DocumentId, state: DocumentIngestState) = mutate { current ->
        val existing = current[id.value] ?: return@mutate current
        current + (id.value to existing.copy(ingest = state.toDto()))
    }

    override suspend fun updateChunkCount(id: DocumentId, chunkCount: Int) = mutate { current ->
        val existing = current[id.value] ?: return@mutate current
        current + (id.value to existing.copy(chunkCount = chunkCount))
    }

    override suspend fun delete(id: DocumentId) = mutate { it - id.value }

    private suspend fun mutate(transform: (Map<String, RagDocumentDto>) -> Map<String, RagDocumentDto>) {
        mutex.withLock {
            withContext(Dispatchers.IO) { store.update(transform) }
            documents.value = snapshot()
        }
    }

    private fun snapshot(): List<RagDocument> =
        store.read().values.map { it.toDomain() }.sortedByDescending { it.addedAtEpochMs }
}
