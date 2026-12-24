package com.example.infercore.domain.rag

/**
 * A chunk paired with its embedding, ready to be written to the index.
 *
 * Not a `data class`: [embedding] is a `FloatArray` and structural equality of
 * vectors is never wanted here.
 */
class EmbeddedChunk(
    val chunk: DocumentChunk,
    val embedding: FloatArray,
)

/**
 * A chunk returned from retrieval with its fused score and the components that
 * produced it, so ablations (dense-only vs. lexical-only vs. hybrid) are
 * measurable without a separate code path.
 */
data class ScoredChunk(
    val chunk: DocumentChunk,
    val score: Float,
    val denseScore: Float?,
    val lexicalScore: Float?,
)

/**
 * The on-device hybrid index: dense vectors + lexical (BM25) in one store,
 * backed by SQLite (`sqlite-vec` + FTS5) in the data layer. Every operation is
 * safe to call from a background dispatcher and is atomic per call.
 */
interface DocumentIndex {

    /** Insert or replace the given chunks. Callers batch a whole document per call. */
    suspend fun index(chunks: List<EmbeddedChunk>)

    /** Hybrid search. Returns at most [RetrievalRequest.topK] chunks, best first. */
    suspend fun search(request: RetrievalRequest, trace: RetrievalTrace? = null): List<ScoredChunk>

    /** Drop every chunk (and vector) belonging to [id]. */
    suspend fun deleteDocument(id: DocumentId)

    /** Number of indexed chunks for [id], or across the corpus when [id] is null. */
    suspend fun chunkCount(id: DocumentId? = null): Int

    /** Wipe the whole index. */
    suspend fun clear()
}
