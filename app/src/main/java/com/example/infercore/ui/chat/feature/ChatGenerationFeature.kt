package com.example.infercore.ui.chat.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.domain.usecase.chat.GenerateChatResponseUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatGenerationFeature(
    private val generateChatResponse: GenerateChatResponseUseCase,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger
) {
    fun generate(
        scope: CoroutineScope,
        prompt: String,
        onTokenBatch: (String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        scope.launch(dispatchers.io) {
            val buffer = StringBuilder()
            generateChatResponse(prompt).collectLatest { event ->
                when (event) {
                    is GenerationEvent.TokenBatch -> {
                        buffer.append(event.text)
                        withContext(dispatchers.main) {
                            onTokenBatch(buffer.toString())
                        }
                    }

                    is GenerationEvent.Completed -> {
                        withContext(dispatchers.main) {
                            onTokenBatch(buffer.toString())
                        }
                    }

                    is GenerationEvent.Failed -> {
                        logger.e("Generation failed: ${event.error.message}")
                        withContext(dispatchers.main) {
                            onFailure(event.error.message)
                        }
                    }
                }
            }
        }
    }
}
