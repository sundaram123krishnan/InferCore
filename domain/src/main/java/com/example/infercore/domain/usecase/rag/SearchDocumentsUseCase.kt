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
import com.example.infercore.domain.rag.asPassage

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
    suspend operator fun invoke(
        query: String,
        scope: Set<DocumentId>? = null,
    ): RetrievalResult {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return RetrievalResult(query, emptyList())

        val cacheable = scope == null
        if (cacheable) cache.exact(trimmed)?.let { return it }

        val config = settings.current()
        val queryEmbedding = runCatching {
            embeddings.embed(listOf(trimmed), EmbeddingTask.RETRIEVAL_QUERY).first()
        }.getOrElse { throw EmbeddingUnavailableException() }

        if (cacheable) {
            cache.nearest(queryEmbedding, config.cache.similarityThreshold)?.let { return it }
        }

        val candidates = index.search(config.requestFor(trimmed, queryEmbedding, scope))
        if (candidates.isEmpty()) return RetrievalResult(trimmed, emptyList())

        val passages = if (config.refinement.enabled) {
            refiner.refine(trimmed, queryEmbedding, candidates, config.refinement)
        } else {
            candidates.map { it.asPassage() }
        }
        val result = RetrievalResult(trimmed, passages)

        if (cacheable) cache.put(trimmed, queryEmbedding, result)
        return result
    }
}
