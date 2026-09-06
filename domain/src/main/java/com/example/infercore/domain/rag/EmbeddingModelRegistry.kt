package com.example.infercore.domain.rag

import com.example.infercore.domain.model.ModelInfo

/**
 * The curated set of on-device embedding models. Unlike chat models these are
 * not free-searched from HuggingFace — exactly one is needed for document
 * search, so it is offered as a fixed recommendation.
 */
interface EmbeddingModelRegistry {

    /** The recommended default (currently EmbeddingGemma-300M). */
    val recommended: ModelInfo

    val all: List<ModelInfo>

    /** True if [modelId] is one of the curated embedding models. */
    fun isEmbeddingModelId(modelId: String): Boolean = all.any { it.id == modelId }
}
