package com.example.infercore.domain.usecase.model

import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceState
import kotlinx.coroutines.flow.Flow

class ObserveInferenceStateUseCase(private val gateway: InferenceGateway) {
    operator fun invoke(): Flow<InferenceState> {
        return gateway.state
    }
}
