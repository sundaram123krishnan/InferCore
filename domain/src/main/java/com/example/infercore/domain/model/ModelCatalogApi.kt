package com.example.infercore.domain.model

import kotlinx.coroutines.flow.Flow

interface ModelCatalogApi {
    val sourceType: ModelSourceType

    fun search(query: String): Flow<List<ModelInfo>>
}
