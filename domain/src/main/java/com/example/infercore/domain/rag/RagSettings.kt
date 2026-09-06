package com.example.infercore.domain.rag

/**
 * Every tunable of the RAG pipeline in one immutable place, so the research
 * ablations (embedding dimension, hybrid weights, SCR on/off, retrieval depth)
 * are a single config swap rather than constants scattered across modules.
 *
 * Supplied through [RagSettingsProvider] so a settings screen / DataStore can
 * drive it without the use cases knowing.
 */
data class RagSettings(
    val embeddingDimension: EmbeddingDimension = EmbeddingDimension.D256,
    val chunking: ChunkingConfig = ChunkingConfig(),
    val retrieval: RetrievalTuning = RetrievalTuning(),
    val refinement: RefinementConfig = RefinementConfig(),
    val cache: RetrievalCacheConfig = RetrievalCacheConfig(),
) {
    fun requestFor(queryText: String, queryEmbedding: FloatArray, scope: Set<DocumentId>? = null) =
        RetrievalRequest(
            queryText = queryText,
            queryEmbedding = queryEmbedding,
            topK = retrieval.topK,
            candidatePoolSize = retrieval.candidatePoolSize,
            denseWeight = retrieval.denseWeight,
            lexicalWeight = retrieval.lexicalWeight,
            documentScope = scope,
        )
}

/**
 * EmbeddingGemma's Matryoshka-supported output sizes. 256 is the speed / memory
 * / accuracy knee; 128 for low-RAM devices, 768 for maximum accuracy.
 */
enum class EmbeddingDimension(val value: Int) {
    D128(128),
    D256(256),
    D768(768),
}

data class RetrievalTuning(
    val topK: Int = 4,
    val candidatePoolSize: Int = 64,
    val denseWeight: Float = 0.6f,
    val lexicalWeight: Float = 0.4f,
) {
    init {
        require(topK in 1..candidatePoolSize) { "topK must be in 1..candidatePoolSize" }
    }
}

/**
 * Retrieval-result cache ([RetrievalCache]) tuning. `enabled = false` isolates
 * the pipeline for the "cold retrieval" measurement.
 */
data class RetrievalCacheConfig(
    val enabled: Boolean = true,
    val capacity: Int = 32,
    val similarityThreshold: Float = 0.96f,
    val ttlMillis: Long = 10 * 60 * 1000,
) {
    init {
        require(capacity > 0) { "capacity must be > 0" }
        require(similarityThreshold in 0f..1f) { "similarityThreshold must be in 0f..1f" }
    }
}

/** Source of the current [RagSettings]. Implemented in the data/app layer. */
fun interface RagSettingsProvider {
    fun current(): RagSettings
}
