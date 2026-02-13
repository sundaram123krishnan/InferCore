package com.example.infercore.domain.model

interface ModelCatalog {
    suspend fun searchModels(query: ModelQuery): DataResult<List<ModelInfo>>
}
