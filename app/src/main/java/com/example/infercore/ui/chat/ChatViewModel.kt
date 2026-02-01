package com.example.infercore.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.inference.BackendType
import com.example.infercore.inference.EngineResult
import com.example.infercore.inference.InferenceManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Named
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val inferenceManager: InferenceManager,
    private val dispatchers: DispatcherProvider,
    @Named("ChatLogger") private val logger: Logger
) : ViewModel() {

    private val initialMessages = listOf(
        ChatMessage(ChatRole.System, "You are a helpful assistant.")
    )

    private val _uiState = MutableStateFlow(
        ChatUiState(
            isGenerating = false,
            inputText = "",
            lastError = null,
            isModelReady = inferenceManager.isReady(),
            messages = initialMessages,
            availableModels = emptyList(),
            selectedModelPath = null,
            isModelLoading = false
        )
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    init {
        refreshLocalModels()
    }

    fun refreshReadyState() {
        _uiState.update { state -> state.copy(isModelReady = inferenceManager.isReady()) }
    }

    fun refreshLocalModels() {
        viewModelScope.launch(dispatchers.io) {
            val models = loadLocalModels()
            withContext(dispatchers.main) {
                _uiState.update { state ->
                    val selectedPath = state.selectedModelPath
                    val resolvedSelection = when {
                        models.isEmpty() -> null
                        selectedPath != null && models.any { it.path == selectedPath } -> selectedPath
                        else -> models.first().path
                    }
                    state.copy(
                        availableModels = models,
                        selectedModelPath = resolvedSelection,
                        isModelReady = inferenceManager.isReady()
                    )
                }
            }
        }
    }

    fun updateInputText(text: String) {
        _uiState.update { state -> state.copy(inputText = text) }
    }

    fun selectModel(path: String) {
        val state = _uiState.value
        if (state.isModelLoading) {
            return
        }

        _uiState.update {
            it.copy(
                selectedModelPath = path, isModelLoading = true, lastError = null
            )
        }

        viewModelScope.launch(dispatchers.io) {
            val result = inferenceManager.loadBackend(path, BackendType.LLAMA)
            withContext(dispatchers.main) {
                when (result) {
                    is EngineResult.Success -> {
                        _uiState.update {
                            it.copy(isModelLoading = false, isModelReady = true)
                        }
                    }

                    is EngineResult.Failure -> {
                        logger.e("Model load failed: ${result.error.message}")
                        _uiState.update {
                            it.copy(
                                isModelLoading = false,
                                isModelReady = false,
                                lastError = result.error.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun sendMessage() {
        val state = _uiState.value
        val messageText = state.inputText.trim()
        val isReady = inferenceManager.isReady()

        if (messageText.isBlank() || state.isGenerating || !isReady) {
            _uiState.update { it.copy(isModelReady = isReady) }
            return
        }

        val newMessages = state.messages.toMutableList().apply {
            add(ChatMessage(ChatRole.User, messageText))
            add(ChatMessage(ChatRole.Assistant, ""))
        }
        val assistantIndex = newMessages.lastIndex

        _uiState.value = state.copy(
            inputText = "",
            isGenerating = true,
            lastError = null,
            isModelReady = isReady,
            messages = newMessages
        )

        val buffer = StringBuilder()
        var hasError = false

        viewModelScope.launch(dispatchers.io) {
            val result = inferenceManager.generate(messageText) { token ->
                try {
                    if (token.startsWith("[Error")) {
                        hasError = true
                    }
                    buffer.append(token)
                    val currentText = buffer.toString()
                    viewModelScope.launch(dispatchers.main) {
                        updateAssistantMessage(assistantIndex, currentText)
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

    private fun loadLocalModels(): List<LocalModel> {
        // TODO: This is just for testing load it from Context
        val directory = File(
            "/data/data/com.example.infercore/files"
        )
        if (!directory.exists() || !directory.isDirectory) {
            return emptyList()
        }

        return directory.listFiles { file ->
            file.isFile && file.name.contains(".gguf", ignoreCase = true)
        }?.sortedBy { it.name.lowercase() }?.map { file ->
            LocalModel(name = file.name, path = file.absolutePath)
        } ?: emptyList()
    }

    private fun updateAssistantMessage(index: Int, text: String) {
        _uiState.update { state ->
            if (index !in state.messages.indices) {
                state
            } else {
                val updated = state.messages.toMutableList()
                updated[index] = updated[index].copy(content = text)
                state.copy(messages = updated)
            }
        }
    }

    private fun handleGenerateResult(
        result: EngineResult<Unit>, hasError: Boolean, messageText: String
    ) {
        _uiState.update { state -> state.copy(isGenerating = false) }

        when (result) {
            is EngineResult.Success -> {
                if (hasError) {
                    _uiState.update { state -> state.copy(lastError = messageText) }
                }
            }

            is EngineResult.Failure -> {
                logger.e("Generation failed: ${result.error.message}")
                _uiState.update { state -> state.copy(lastError = result.error.message) }
            }
        }
    }
}
