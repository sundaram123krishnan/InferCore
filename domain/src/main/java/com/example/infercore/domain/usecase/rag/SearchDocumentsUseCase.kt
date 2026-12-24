package com.example.infercore.domain.usecase.rag

import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.DocumentIndex
import com.example.infercore.domain.rag.EmbeddingGateway
import com.example.infercore.domain.rag.EmbeddingTask
import com.example.infercore.domain.rag.EmbeddingUnavailableException
import com.example.infercore.domain.rag.RagSettingsProvider
import com.example.infercore.domain.rag.RetrievalCache
import com.example.infercore.domain.rag.RetrievalRefiner
import com.example.infercore.domain.rag.RetrievalResult
import com.example.infercore.domain.rag.RetrievalStage
import com.example.infercore.domain.rag.RetrievalTrace
import com.example.infercore.domain.rag.asPassage
import com.example.infercore.domain.rag.mark
import com.example.infercore.domain.rag.timed

/**
 * The retrieval half of RAG, invoked by the `search_documents` tool:
 * `retrieval-result cache → embed query → hybrid search → SCR refine`.
 *
 * The chat model decides *when* to call this (agentic gating, contribution C1);
 * a repeated or paraphrased query is served from [RetrievalCache], skipping the
 * pipeline (contribution C2, retrieval-result reuse). Scoped queries (a
 * just-attached document) always run fresh.
 */
class SearchDocumentsUseCase(
    private val embeddings: EmbeddingGateway,
    private val index: DocumentIndex,
    private val refiner: RetrievalRefiner,
    private val settings: RagSettingsProvider,
    private val cache: RetrievalCache,
) {
    /**
     * @param trace optional per-stage timing sink (benchmark harness only); `null`
     *   in production, in which case behaviour and cost are unchanged.
     */
    suspend operator fun invoke(
        query: String,
        scope: Set<DocumentId>? = null,
        trace: RetrievalTrace? = null,
    ): RetrievalResult {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return RetrievalResult(query, emptyList())

        val cacheable = scope == null
        if (cacheable) {
            trace.timed(RetrievalStage.CACHE_EXACT) { cache.exact(trimmed) }?.let {
                trace.mark(RetrievalStage.OUTCOME_EXACT_HIT)
                return it
            }
        }

        val config = settings.current()
        val queryEmbedding = trace.timed(RetrievalStage.EMBED_QUERY) {
            runCatching {
                embeddings.embed(listOf(trimmed), EmbeddingTask.RETRIEVAL_QUERY).first()
            }.getOrElse { throw EmbeddingUnavailableException() }
        }

        if (cacheable) {
            trace.timed(RetrievalStage.CACHE_SEMANTIC) {
                cache.nearest(queryEmbedding, config.cache.similarityThreshold)
            }?.let {
                trace.mark(RetrievalStage.OUTCOME_SEMANTIC_HIT)
                return it
            }
        }
        trace.mark(if (cacheable) RetrievalStage.OUTCOME_MISS else RetrievalStage.OUTCOME_UNCACHEABLE)

        val candidates = trace.timed(RetrievalStage.SEARCH_TOTAL) {
            index.search(config.requestFor(trimmed, queryEmbedding, scope), trace)
        }
        if (candidates.isEmpty()) return RetrievalResult(trimmed, emptyList())

        val passages = trace.timed(RetrievalStage.SCR) {
            if (config.refinement.enabled) {
                refiner.refine(trimmed, queryEmbedding, candidates, config.refinement)
            } else {
                candidates.map { it.asPassage() }
            }
        }
        val result = RetrievalResult(trimmed, passages)

        if (cacheable) trace.timed(RetrievalStage.CACHE_PUT) { cache.put(trimmed, queryEmbedding, result) }
        return result
    }
}
