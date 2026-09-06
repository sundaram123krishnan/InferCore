package com.example.infercore.domain.rag

/**
 * Selective Content Reduction (MobileRAG). Given the raw retrieved chunks,
 * re-scores sentence windows against the query, keeps only the most relevant
 * span of each chunk plus a little surrounding context, and reorders by best
 * span. Trims prompt tokens and adds a rerank effect while reusing the
 * embedding model — no second scorer on the device.
 *
 * The implementation lives in the data layer (it needs sentence segmentation
 * and the [EmbeddingGateway]); this contract keeps the retrieval use case
 * model-agnostic and lets the whole step be ablated via [RefinementConfig.enabled].
 */
interface RetrievalRefiner {

    suspend fun refine(
        queryText: String,
        queryEmbedding: FloatArray,
        chunks: List<ScoredChunk>,
        config: RefinementConfig = RefinementConfig(),
    ): List<RetrievedPassage>
}

/**
 * SCR window parameters. Defaults are MobileRAG's
 * (`sliding_window_size = 3`, `overlap = 2`, `context_extension = 1`).
 */
data class RefinementConfig(
    val enabled: Boolean = true,
    val sentencesPerWindow: Int = 3,
    val windowOverlapSentences: Int = 2,
    val contextExtensionSentences: Int = 1,
) {
    init {
        require(sentencesPerWindow > 0) { "sentencesPerWindow must be > 0" }
        require(windowOverlapSentences in 0 until sentencesPerWindow) {
            "windowOverlapSentences must be in 0 until sentencesPerWindow"
        }
        require(contextExtensionSentences >= 0) { "contextExtensionSentences must be >= 0" }
    }
}
