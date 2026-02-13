package com.example.infercore.domain.usecase.chat

import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceState
import kotlinx.coroutines.flow.Flow

class ObserveChatInferenceStateUseCase(private val gateway: InferenceGateway) {
    operator fun invoke(): Flow<InferenceState> {
        return gateway.state
    }
}
