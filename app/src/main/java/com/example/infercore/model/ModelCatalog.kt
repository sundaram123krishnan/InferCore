package com.example.infercore.model

interface ModelCatalog {
    suspend fun searchModels(query: ModelQuery): ModelResult<List<ModelInfo>>
}
