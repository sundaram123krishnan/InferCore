package com.example.infercore.domain.rag

/**
 * Caches the *result* of retrieval — the SCR-refined passage set — keyed by the
 * query, so a repeated or paraphrased question skips re-embedding, hybrid
 * search, and sentence-window re-ranking. This is the on-device analogue of
 * PerCache (arXiv:2601.11553): the dominant cost on turns that re-ask the same
 * thing is the retrieval pipeline, not the search itself.
 *
 * Two match tiers:
 *  - **exact** — normalised query string equality (free, catches literal repeats);
 *  - **semantic** — cosine ≥ [RetrievalCacheConfig.similarityThreshold] against a
 *    cached query embedding (still pays the query embed, but skips search + SCR).
 *
 * Invalidated wholesale whenever the corpus changes.
 */
interface RetrievalCache {

    /** Exact-match lookup by query text. Returns null on miss. */
    fun exact(queryText: String): RetrievalResult?

    /** Semantic lookup by an already-computed query embedding. Returns null on miss. */
    fun nearest(queryEmbedding: FloatArray, threshold: Float): RetrievalResult?

    fun put(queryText: String, queryEmbedding: FloatArray, result: RetrievalResult)

    /** Drop everything — called when a document is added or removed. */
    fun invalidateAll()

    fun stats(): CacheStats
}

data class CacheStats(val hits: Long, val misses: Long) {
    val hitRate: Float get() = if (hits + misses == 0L) 0f else hits.toFloat() / (hits + misses)
}
