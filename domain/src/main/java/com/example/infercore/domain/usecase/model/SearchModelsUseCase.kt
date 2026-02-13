package com.example.infercore.domain.usecase.model

import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelQuery
import com.example.infercore.domain.model.ModelRepository

class SearchModelsUseCase(private val repository: ModelRepository) {
    suspend operator fun invoke(query: ModelQuery): DataResult<List<ModelInfo>> {
        return repository.searchModels(query)
    }
}
