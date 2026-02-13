package com.example.infercore.ui.chat.feature

import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.usecase.chat.ObserveChatInferenceStateUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatInferenceStateUi(
    val inferenceState: InferenceState = InferenceState.Idle,
    val lastError: String? = null
)

class ChatInferenceFeature(
    private val observeInferenceState: ObserveChatInferenceStateUseCase
) {
    private val _state = MutableStateFlow(ChatInferenceStateUi())
    val state: StateFlow<ChatInferenceStateUi> = _state.asStateFlow()

    private var isBound: Boolean = false

    fun bind(scope: CoroutineScope) {
        if (isBound) return
        isBound = true
        scope.launch {
            observeInferenceState().collectLatest { inferenceState ->
                when (inferenceState) {
                    is InferenceState.Error -> {
                        _state.update {
                            it.copy(
                                inferenceState = inferenceState,
                                lastError = inferenceState.error.message
                            )
                        }
                    }

                    else -> {
                        _state.update {
                            it.copy(inferenceState = inferenceState)
                        }
                    }
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(lastError = null) }
    }

    fun setError(message: String) {
        _state.update { it.copy(lastError = message) }
    }
}
