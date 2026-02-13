package com.example.infercore.domain.model

interface LocalModelDataSource {
    suspend fun getLocalModels(): DataResult<List<LocalModel>>
}
