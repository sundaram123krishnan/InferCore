package com.example.infercore.domain.usecase.chat

import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.domain.inference.InferenceGateway
import kotlinx.coroutines.flow.Flow

class GenerateChatResponseUseCase(private val gateway: InferenceGateway) {
    operator fun invoke(prompt: String): Flow<GenerationEvent> {
        return gateway.generateStream(prompt)
    }
}
