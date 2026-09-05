package com.example.infercore.ui.chat.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.usecase.chat.GenerateChatResponseUseCase
import kotlinx.coroutines.withContext

class ChatGenerationFeature(
    private val inferenceGateway: InferenceGateway,
    private val chatResponse: GenerateChatResponseUseCase,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun generate(prompt: String, imageBytes: ByteArray? = null, onUpdate: (GenerationUpdate) -> Unit) {
        withContext(dispatchers.io) {
            val mapper = GenerationEventMapper()
            chatResponse(prompt, imageBytes).collect { event ->
                val update = mapper.map(event) ?: return@collect
                withContext(dispatchers.main) { onUpdate(update) }
            }
        }
    }

    suspend fun cancel() {
        inferenceGateway.cancelGeneration()
    }
}
