package com.example.infercore.domain.usecase.model

import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.LocalModel
import com.example.infercore.domain.model.ModelRepository

class GetLocalModelsUseCase(private val repository: ModelRepository) {
    suspend operator fun invoke(): DataResult<List<LocalModel>> {
        return repository.getLocalModels()
    }
}
