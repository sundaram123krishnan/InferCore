package com.example.infercore.data.rag.index

import com.example.infercore.domain.rag.ChunkId
import com.example.infercore.domain.rag.DocumentChunk
import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.DocumentIndex
import com.example.infercore.domain.rag.EmbeddedChunk
import com.example.infercore.domain.rag.RetrievalRequest
import com.example.infercore.domain.rag.RetrievalStage
import com.example.infercore.domain.rag.RetrievalTrace
import com.example.infercore.domain.rag.timed
import com.example.infercore.domain.rag.ScoredChunk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The hybrid [DocumentIndex]: chunk vectors + a [Bm25Index] held in memory,
 * durably backed by one `.json` + `.vec` pair per document.
 *
 * Brute-force is deliberate. At a personal-corpus scale (hundreds–low-thousands
 * of 256-dim vectors) a full scan is well under a millisecond and beats an ANN
 * index on build cost and accuracy — see RAG_PLAN.md. If a corpus ever outgrows
 * this, the swap point is here behind the same [DocumentIndex] contract.
 *
 * Retrieval: score every in-scope chunk by cosine (vectors are L2-normalised)
 * and by BM25, min-max normalise each within the candidate set, fuse
 * `denseWeight·cos + lexicalWeight·bm25`, return the top-k with both components
 * exposed for ablation.
 */
@Singleton
internal class InMemoryDocumentIndex @Inject constructor(
    private val layout: RagStorageLayout,
) : DocumentIndex {

    private class Indexed(val chunk: DocumentChunk, val vector: FloatArray)

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val entries = LinkedHashMap<ChunkId, Indexed>()
    private val bm25 = Bm25Index()
    private var dimension = 0
    private var loaded = false

    // ── writes ───────────────────────────────────────────────────────────────

    override suspend fun index(chunks: List<EmbeddedChunk>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            ensureLoadedLocked()
            chunks.groupBy { it.chunk.documentId }.forEach { (documentId, group) ->
                writeDocumentLocked(documentId, group)
            }
        }
    }

    override suspend fun deleteDocument(id: DocumentId) = mutex.withLock {
        withContext(Dispatchers.IO) {
            ensureLoadedLocked()
            removeDocumentLocked(id)
            layout.chunkMetaFile(id).delete()
            VectorFile.delete(layout.chunkVectorFile(id))
        }
    }

    override suspend fun clear() = mutex.withLock {
        withContext(Dispatchers.IO) {
            entries.clear()
            bm25.clear()
            dimension = 0
            layout.chunksDir.listFiles()?.forEach { it.delete() }
            loaded = true
        }
    }

    override suspend fun chunkCount(id: DocumentId?): Int = mutex.withLock {
        ensureLoadedLocked()
        if (id == null) entries.size else entries.values.count { it.chunk.documentId == id }
    }

    // ── search ───────────────────────────────────────────────────────────────

    override suspend fun search(request: RetrievalRequest, trace: RetrievalTrace?): List<ScoredChunk> = mutex.withLock {
        ensureLoadedLocked()
        val pool = entries.values.filter { indexed ->
            request.documentScope?.contains(indexed.chunk.documentId) ?: true
        }
        if (pool.isEmpty()) return@withLock emptyList()

        val denseUsable = dimension > 0 && request.queryEmbedding.size == dimension && request.denseWeight > 0f
        val dense: Map<ChunkId, Float> = trace.timed(RetrievalStage.DENSE) {
            if (denseUsable) {
                pool.asSequence()
                    .map { it.chunk.id to cosine(request.queryEmbedding, it.vector) }
                    .sortedByDescending { it.second }
                    .take(request.candidatePoolSize)
                    .toMap()
            } else {
                emptyMap()
            }
        }

        val lexical: Map<ChunkId, Float> = trace.timed(RetrievalStage.BM25) {
            if (request.lexicalWeight > 0f) {
                val scoped = request.documentScope
                bm25.topChunks(lexicalTokens(request.queryText), request.candidatePoolSize * 2)
                    .asSequence()
                    .filter { (id, _) -> scoped == null || entries[id]?.chunk?.documentId in scoped }
                    .take(request.candidatePoolSize)
                    .toMap()
            } else {
                emptyMap()
            }
        }

        trace.timed(RetrievalStage.FUSE) { fuse(request, pool, dense, lexical) }
    }

    private fun fuse(
        request: RetrievalRequest,
        pool: List<Indexed>,
        dense: Map<ChunkId, Float>,
        lexical: Map<ChunkId, Float>,
    ): List<ScoredChunk> {
        val candidateIds = (dense.keys + lexical.keys).ifEmpty {
            // Nothing matched lexically and dense is disabled: fall back to the whole pool.
            pool.map { it.chunk.id }.toSet()
        }

        val denseNorm = minMaxNormalise(candidateIds, dense)
        val lexicalNorm = minMaxNormalise(candidateIds, lexical)

        return candidateIds
            .mapNotNull { id -> entries[id]?.let { id to it } }
            .map { (id, indexed) ->
                val d = denseNorm[id] ?: 0f
                val l = lexicalNorm[id] ?: 0f
                ScoredChunk(
                    chunk = indexed.chunk,
                    score = request.denseWeight * d + request.lexicalWeight * l,
                    denseScore = dense[id],
                    lexicalScore = lexical[id],
                )
            }
            .sortedByDescending { it.score }
            .take(request.topK)
    }

    // ── internals ────────────────────────────────────────────────────────────

    private fun ensureLoadedLocked() {
        if (loaded) return
        loaded = true
        val metaFiles = layout.chunksDir.listFiles { file -> file.extension == "json" } ?: return
        for (metaFile in metaFiles) {
            val dto = runCatching { json.decodeFromString<ChunkFileDto>(metaFile.readText()) }.getOrNull() ?: continue
            val documentId = DocumentId(dto.documentId)
            val (_, vectors) = VectorFile.read(layout.chunkVectorFile(documentId))
            if (vectors.size != dto.chunks.size) continue
            if (dimension == 0 && dto.dimension > 0) dimension = dto.dimension
            dto.chunks.forEachIndexed { i, record ->
                val chunk = record.toDomain(documentId, dto.documentTitle)
                entries[chunk.id] = Indexed(chunk, vectors[i])
            }
            bm25.add(dto.chunks.map { it.toDomain(documentId, dto.documentTitle) })
        }
    }

    private fun writeDocumentLocked(documentId: DocumentId, group: List<EmbeddedChunk>) {
        val ordered = group.sortedBy { it.chunk.ordinal }
        val vectors = ordered.map { it.embedding }
        if (dimension == 0) dimension = vectors.firstOrNull()?.size ?: 0

        val dto = ChunkFileDto(
            documentId = documentId.value,
            documentTitle = ordered.firstOrNull()?.chunk?.documentTitle.orEmpty(),
            dimension = dimension,
            chunks = ordered.map { it.chunk.toRecordDto() },
        )
        writeTextAtomically(layout.chunkMetaFile(documentId), json.encodeToString(dto))
        VectorFile.write(layout.chunkVectorFile(documentId), vectors)

        removeDocumentLocked(documentId)
        ordered.forEachIndexed { i, embedded ->
            entries[embedded.chunk.id] = Indexed(embedded.chunk, vectors[i])
        }
        bm25.add(ordered.map { it.chunk })
    }

    private fun removeDocumentLocked(documentId: DocumentId) {
        entries.entries.removeAll { it.value.chunk.documentId == documentId }
        bm25.removeDocument(documentId)
    }

    private fun writeTextAtomically(file: java.io.File, text: String) {
        val tmp = java.io.File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) {
            file.writeText(text)
            tmp.delete()
        }
    }

    private companion object {
        fun cosine(a: FloatArray, b: FloatArray): Float {
            var sum = 0f
            val n = minOf(a.size, b.size)
            for (i in 0 until n) sum += a[i] * b[i]
            return sum
        }

        fun minMaxNormalise(ids: Set<ChunkId>, scores: Map<ChunkId, Float>): Map<ChunkId, Float> {
            if (scores.isEmpty()) return emptyMap()
            val present = ids.mapNotNull { id -> scores[id]?.let { id to it } }
            if (present.isEmpty()) return emptyMap()
            val min = present.minOf { it.second }
            val max = present.maxOf { it.second }
            val range = (max - min).takeIf { it > 1e-6f } ?: return present.associate { it.first to 1f }
            return present.associate { it.first to (it.second - min) / range }
        }
    }
}
