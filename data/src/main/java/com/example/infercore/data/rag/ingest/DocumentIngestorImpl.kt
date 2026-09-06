package com.example.infercore.data.rag.ingest

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.data.rag.index.RagStorageLayout
import com.example.infercore.data.rag.index.VectorFile
import com.example.infercore.domain.rag.ChunkId
import com.example.infercore.domain.rag.DocumentChunk
import com.example.infercore.domain.rag.DocumentChunker
import com.example.infercore.domain.rag.DocumentIndex
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.domain.rag.DocumentIngestor
import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.DocumentStore
import com.example.infercore.domain.rag.DocumentTextExtractor
import com.example.infercore.domain.rag.DocumentTextSource
import com.example.infercore.domain.rag.EmbeddedChunk
import com.example.infercore.domain.rag.EmbeddingGateway
import com.example.infercore.domain.rag.EmbeddingTask
import com.example.infercore.domain.rag.EmbeddingUnavailableException
import com.example.infercore.domain.rag.IngestFailure
import com.example.infercore.domain.rag.NoExtractableTextException
import com.example.infercore.domain.rag.RagDocument
import com.example.infercore.domain.rag.RagSettingsProvider
import com.example.infercore.domain.rag.RetrievalCache
import com.example.infercore.domain.rag.UnsupportedDocumentFormatException
import com.example.infercore.data.rag.extract.titleFromFileName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates the ingest pipeline: `hash → dedupe → extract → chunk → embed →
 * index → record`. Work runs on a long-lived scope so [ingest] returns as soon
 * as the [RagDocument] row exists; progress is observed through [DocumentStore],
 * which is already reactive.
 */
@Singleton
internal class DocumentIngestorImpl @Inject constructor(
    private val extractor: DocumentTextExtractor,
    private val chunker: DocumentChunker,
    private val embeddings: EmbeddingGateway,
    private val index: DocumentIndex,
    private val store: DocumentStore,
    private val settings: RagSettingsProvider,
    private val layout: RagStorageLayout,
    private val retrievalCache: RetrievalCache,
    dispatchers: DispatcherProvider,
) : DocumentIngestor {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val jobs = ConcurrentHashMap<String, Job>()

    override suspend fun ingest(source: DocumentTextSource): DocumentId {
        val format = source.format ?: throw UnsupportedDocumentFormatException(null)

        val hash = withContext(scope.coroutineContext) { source.contentHash() }
        store.findByContentHash(hash)?.let { return it.id }

        val id = DocumentId(UUID.randomUUID().toString())
        store.upsert(
            RagDocument(
                id = id,
                title = source.displayName.titleFromFileName(),
                format = format,
                sizeBytes = source.sizeBytes.coerceAtLeast(0),
                chunkCount = 0,
                addedAtEpochMs = System.currentTimeMillis(),
                ingest = DocumentIngestState.Queued,
            ),
            contentHash = hash,
        )
        jobs[id.value] = scope.launch { runPipeline(id, source) }
        return id
    }

    override fun progress(id: DocumentId): Flow<DocumentIngestState> =
        store.observe(id)
            .map { it?.ingest ?: DocumentIngestState.Queued }
            .distinctUntilChanged()
            .transformWhile { state ->
                emit(state)
                state.isInFlight
            }

    override suspend fun cancel(id: DocumentId) {
        jobs.remove(id.value)?.cancelAndJoin()
        if (store.get(id)?.ingest?.isInFlight == true) {
            index.deleteDocument(id)
            store.updateIngestState(id, DocumentIngestState.Failed(IngestFailure.CANCELLED))
        }
    }

    override suspend fun remove(id: DocumentId) {
        jobs.remove(id.value)?.cancelAndJoin()
        index.deleteDocument(id)
        retrievalCache.invalidateAll()
        store.delete(id)
        layout.chunkMetaFile(id).delete()
        VectorFile.delete(layout.chunkVectorFile(id))
    }

    private suspend fun runPipeline(id: DocumentId, source: DocumentTextSource) {
        try {
            store.updateIngestState(id, DocumentIngestState.ExtractingText)
            val extracted = extractor.extract(source)

            store.updateIngestState(id, DocumentIngestState.Chunking)
            val drafts = chunker.chunk(extracted, settings.current().chunking)
            if (drafts.isEmpty()) {
                store.updateIngestState(id, DocumentIngestState.Failed(IngestFailure.NO_EXTRACTABLE_TEXT))
                return
            }
            if (!embeddings.isReady.value) {
                store.updateIngestState(id, DocumentIngestState.Failed(IngestFailure.EMBEDDING_MODEL_UNAVAILABLE))
                return
            }

            store.updateIngestState(id, DocumentIngestState.Embedding(0, drafts.size))
            val title = store.get(id)?.title ?: extracted.title
            val embedded = ArrayList<EmbeddedChunk>(drafts.size)
            for (batch in drafts.chunked(EMBED_BATCH)) {
                val vectors = embeddings.embed(batch.map { it.text }, EmbeddingTask.RETRIEVAL_DOCUMENT)
                batch.forEachIndexed { i, draft ->
                    embedded += EmbeddedChunk(
                        chunk = DocumentChunk(
                            id = ChunkId("${id.value}#${draft.ordinal}"),
                            documentId = id,
                            documentTitle = title,
                            ordinal = draft.ordinal,
                            text = draft.text,
                            charStart = draft.charStart,
                            charEnd = draft.charEnd,
                            heading = draft.heading,
                        ),
                        embedding = vectors[i],
                    )
                }
                store.updateIngestState(id, DocumentIngestState.Embedding(embedded.size, drafts.size))
            }

            store.updateIngestState(id, DocumentIngestState.Indexing)
            index.index(embedded)
            retrievalCache.invalidateAll()
            store.updateChunkCount(id, embedded.size)
            store.updateIngestState(id, DocumentIngestState.Ready)
        } catch (cancellation: CancellationException) {
            runCatching { index.deleteDocument(id) }
            throw cancellation
        } catch (t: Throwable) {
            store.updateIngestState(id, DocumentIngestState.Failed(t.toIngestFailure(), t.message))
        } finally {
            jobs.remove(id.value)
        }
    }

    private fun Throwable.toIngestFailure(): IngestFailure = when (this) {
        is NoExtractableTextException -> IngestFailure.NO_EXTRACTABLE_TEXT
        is UnsupportedDocumentFormatException -> IngestFailure.UNSUPPORTED_FORMAT
        is EmbeddingUnavailableException -> IngestFailure.EMBEDDING_MODEL_UNAVAILABLE
        is IOException -> IngestFailure.UNREADABLE_SOURCE
        else -> IngestFailure.UNKNOWN
    }

    private companion object {
        const val EMBED_BATCH = 48
    }
}
