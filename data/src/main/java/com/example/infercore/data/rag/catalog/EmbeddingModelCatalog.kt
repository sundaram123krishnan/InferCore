package com.example.infercore.data.rag.catalog

import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelModality
import com.example.infercore.domain.model.ModelSourceType

/**
 * Curated on-device embedding models. Exactly one is needed for document
 * search, so it is offered as a fixed catalog entry flagged
 * [ModelModality.EMBEDDING] and downloaded through the normal model pipeline.
 * Surfaced to the UI via [com.example.infercore.data.rag.catalog.DefaultEmbeddingModelRegistry].
 */
internal object EmbeddingModelCatalog {

    val default: ModelInfo = ModelInfo(
        id = "rag/embeddinggemma-300m-q8",
        displayName = "EmbeddingGemma 300M",
        fileName = "embeddinggemma-300M-Q8_0.gguf",
        sizeBytes = 334_000_000L,
        sourceType = ModelSourceType.HUGGINGFACE,
        downloadUrl =
            "https://huggingface.co/ggml-org/embeddinggemma-300M-GGUF/resolve/main/embeddinggemma-300M-Q8_0.gguf",
        quantization = "Q8_0",
        declaredModality = ModelModality.EMBEDDING,
    )

    val all: List<ModelInfo> = listOf(default)
}
