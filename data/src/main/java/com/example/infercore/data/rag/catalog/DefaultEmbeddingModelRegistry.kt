package com.example.infercore.data.rag.catalog

import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.rag.EmbeddingModelRegistry
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class DefaultEmbeddingModelRegistry @Inject constructor() : EmbeddingModelRegistry {
    override val recommended: ModelInfo get() = EmbeddingModelCatalog.default
    override val all: List<ModelInfo> get() = EmbeddingModelCatalog.all
}
