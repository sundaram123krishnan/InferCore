package com.example.infercore.domain.usecase.model

import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceResult

class LoadModelUseCase(private val gateway: InferenceGateway) {
    suspend operator fun invoke(config: BackendConfig): InferenceResult<Unit> {
        return gateway.load(config)
    }
}
