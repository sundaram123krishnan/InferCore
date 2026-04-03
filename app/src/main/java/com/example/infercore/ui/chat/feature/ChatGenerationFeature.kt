package com.example.infercore.ui.chat.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.domain.usecase.chat.GenerateChatResponseUseCase
import com.example.infercore.ui.chat.MessageState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GenerationUpdate(
    val newState: MessageState? = null,
    val text: String? = null,
    val error: String? = null,
)

class ChatGenerationFeature(
    private val generateChatResponse: GenerateChatResponseUseCase,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) {
    fun generate(
        scope: CoroutineScope,
        prompt: String,
        onUpdate: (GenerationUpdate) -> Unit,
    ) {
        scope.launch(dispatchers.io) {
            val buffer = StringBuilder()
            var currentState: MessageState = MessageState.Thinking

            generateChatResponse(prompt).collectLatest { event ->
                when (event) {
                    is GenerationEvent.TokenBatch -> {
                        buffer.append(event.text)
                        val stateTransition = if (currentState != MessageState.Generating) {
                            currentState = MessageState.Generating
                            MessageState.Generating
                        } else {
                            null
                        }
                        withContext(dispatchers.main) {
                            onUpdate(GenerationUpdate(newState = stateTransition, text = buffer.toString()))
                        }
                    }

                    is GenerationEvent.Completed -> {
                        currentState = MessageState.Idle
                        withContext(dispatchers.main) {
                            onUpdate(GenerationUpdate(newState = MessageState.Idle, text = buffer.toString()))
                        }
                    }

                    is GenerationEvent.Failed -> {
                        currentState = MessageState.Idle
                        logger.e("Generation failed: ${event.error.message}")
                        withContext(dispatchers.main) {
                            onUpdate(GenerationUpdate(newState = MessageState.Idle, error = event.error.message))
                        }
                    }
                }
            }
        }
    }
}
