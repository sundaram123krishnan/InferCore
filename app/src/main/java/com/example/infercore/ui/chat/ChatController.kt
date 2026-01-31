package com.example.infercore.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.infercore.core.DefaultDispatcherProvider
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.AndroidLogger
import com.example.infercore.core.logging.Logger
import com.example.infercore.inference.EngineResult
import com.example.infercore.inference.InferenceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatController(
    private val inferenceManager: InferenceManager,
    private val isModelReady: () -> Boolean,
    private val scope: CoroutineScope,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider,
    private val logger: Logger = AndroidLogger("ChatController")
) {
    var uiState: ChatUiState by mutableStateOf(
        ChatUiState(
            isGenerating = false,
            inputText = "",
            lastError = null
        )
    )
        private set

    val messages = mutableStateListOf(
        ChatMessage(ChatRole.System, "You are a helpful assistant.")
    )

    fun updateInputText(text: String) {
        uiState = uiState.copy(inputText = text)
    }

    fun sendMessage() {
        val messageText = uiState.inputText.trim()
        if (messageText.isBlank() || uiState.isGenerating || !isModelReady()) {
            return
        }

        uiState = uiState.copy(
            inputText = "",
            isGenerating = true,
            lastError = null
        )

        messages.add(ChatMessage(ChatRole.User, messageText))
        messages.add(ChatMessage(ChatRole.Assistant, ""))
        val assistantIndex = messages.lastIndex
        val buffer = StringBuilder()
        var hasError = false

        scope.launch(dispatchers.io) {
            val result = inferenceManager.generate(messageText) { token ->
                try {
                    if (token.startsWith("[Error")) {
                        hasError = true
                    }
                    buffer.append(token)
                    val currentText = buffer.toString()
                    scope.launch(dispatchers.main) {
                        if (assistantIndex in messages.indices) {
                            messages[assistantIndex] =
                                messages[assistantIndex].copy(content = currentText)
                        }
                    }
                } catch (throwable: Throwable) {
                    logger.e("Token handling failed", throwable)
                }
            }

            withContext(dispatchers.main) {
                handleGenerateResult(result, hasError, buffer.toString())
            }
        }
    }

    private fun handleGenerateResult(
        result: EngineResult<Unit>,
        hasError: Boolean,
        messageText: String
    ) {
        uiState = uiState.copy(isGenerating = false)

        when (result) {
            is EngineResult.Success -> {
                if (hasError) {
                    uiState = uiState.copy(
                        lastError = messageText
                    )
                }
            }

            is EngineResult.Failure -> {
                logger.e("Generation failed: ${result.error.message}")
                uiState = uiState.copy(
                    lastError = result.error.message
                )
            }
        }
    }
}
