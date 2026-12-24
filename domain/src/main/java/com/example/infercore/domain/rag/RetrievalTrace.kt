package com.example.infercore.domain.rag

/**
 * Optional per-stage timing sink for the retrieval path.
 *
 * Production callers pass nothing (`null`), so retrieval behaves exactly as
 * before and pays no timing cost. The debug benchmark harness passes a
 * collector to break a retrieval call down into embedding, dense search, BM25,
 * fusion, SCR and cache-lookup time.
 */
fun interface RetrievalTrace {
    fun record(stage: String, nanos: Long)
}

/** Stage names recorded by [RetrievalTrace] callers. */
object RetrievalStage {
    const val CACHE_EXACT = "cache_exact"
    const val EMBED_QUERY = "embed_query"
    const val CACHE_SEMANTIC = "cache_semantic"
    const val SEARCH_TOTAL = "search_total"
    const val DENSE = "dense"
    const val BM25 = "bm25"
    const val FUSE = "fuse"
    const val SCR = "scr"
    const val CACHE_PUT = "cache_put"

    /** Zero-duration markers recording how the call was served. */
    const val OUTCOME_EXACT_HIT = "outcome_exact_hit"
    const val OUTCOME_SEMANTIC_HIT = "outcome_semantic_hit"
    const val OUTCOME_MISS = "outcome_miss"
    const val OUTCOME_UNCACHEABLE = "outcome_uncacheable"
}

/** Times [block] under [stage] when a trace is attached; otherwise just runs it. */
inline fun <T> RetrievalTrace?.timed(stage: String, block: () -> T): T {
    if (this == null) return block()
    val start = System.nanoTime()
    val result = block()
    record(stage, System.nanoTime() - start)
    return result
}

fun RetrievalTrace?.mark(stage: String) {
    this?.record(stage, 0L)
}
