package com.example.infercore.domain.model

interface ModelRepository {
    suspend fun searchModels(query: ModelQuery): DataResult<List<ModelInfo>>
    suspend fun getLocalModels(): DataResult<List<LocalModel>>
    suspend fun downloadModel(request: ModelDownloadRequest): DataResult<ModelDownloadTicket>
}
