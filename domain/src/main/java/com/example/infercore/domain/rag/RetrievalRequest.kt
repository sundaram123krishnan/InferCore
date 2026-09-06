package com.example.infercore.domain.rag

/**
 * A hybrid-retrieval request handed to [DocumentIndex.search].
 *
 * [queryEmbedding] is supplied by the caller (already embedded with
 * [EmbeddingTask.RETRIEVAL_QUERY]) so the index never depends on the embedding
 * model directly. Not a `data class` — it carries a `FloatArray`.
 *
 * Scoring: `denseWeight * cosine  +  lexicalWeight * bm25_normalised`, computed
 * over the top [candidatePoolSize] lexical matches, returning the top [topK].
 */
class RetrievalRequest(
    val queryText: String,
    val queryEmbedding: FloatArray,
    val topK: Int = 4,
    val candidatePoolSize: Int = 64,
    val denseWeight: Float = 0.6f,
    val lexicalWeight: Float = 0.4f,
    /** Restrict retrieval to these documents; `null` = the whole corpus. */
    val documentScope: Set<DocumentId>? = null,
) {
    init {
        require(topK in 1..candidatePoolSize) { "topK must be in 1..candidatePoolSize" }
        require(denseWeight >= 0f && lexicalWeight >= 0f && denseWeight + lexicalWeight > 0f) {
            "weights must be non-negative and not both zero"
        }
    }
}
