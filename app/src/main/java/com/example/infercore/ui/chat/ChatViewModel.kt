package com.example.infercore.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.usecase.chat.GenerateChatResponseUseCase
import com.example.infercore.domain.usecase.chat.ObserveChatInferenceStateUseCase
import com.example.infercore.domain.usecase.chat.PrefillDraftPromptUseCase
import com.example.infercore.ui.chat.feature.ChatDraftPrefillFeature
import com.example.infercore.ui.chat.feature.ChatGenerationFeature
import com.example.infercore.ui.chat.feature.ChatHistoryFeature
import com.example.infercore.ui.chat.feature.ChatInferenceFeature
import com.example.infercore.ui.chat.feature.ChatInputFeature
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ChatViewModel @Inject constructor(
    inferenceGateway: InferenceGateway,
    private val dispatchers: DispatcherProvider,
    @param:Named("ChatLogger") private val logger: Logger
) : ViewModel() {

    private val inputFeature = ChatInputFeature()
    private val historyFeature = ChatHistoryFeature()
    private val inferenceFeature = ChatInferenceFeature(
        observeInferenceState = ObserveChatInferenceStateUseCase(inferenceGateway),
    )
    private val generationFeature = ChatGenerationFeature(
        generateChatResponse = GenerateChatResponseUseCase(inferenceGateway),
        dispatchers = dispatchers,
        logger = logger
    )
    private val draftPrefillFeature = ChatDraftPrefillFeature(
        prefillDraftPrompt = PrefillDraftPromptUseCase(inferenceGateway),
        dispatchers = dispatchers,
        logger = logger
    )

    val uiState: StateFlow<ChatUiState> = combine(
        inputFeature.state,
        historyFeature.state,
        inferenceFeature.state
    ) { input, history, inference ->
        ChatUiState(
            inputText = input.inputText,
            lastError = inference.lastError,
            inferenceState = inference.inferenceState,
            messages = history.messages
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ChatUiState(
            inputText = "",
            lastError = null,
            inferenceState = InferenceState.Idle,
            messages = emptyList()
        ),
    )

    init {
        inferenceFeature.bind(viewModelScope)
        draftPrefillFeature.bind(viewModelScope)
    }

    fun updateInputText(text: String) {
        inputFeature.updateInputText(text)
        draftPrefillFeature.onInputTextChanged(text.trim())
    }

    fun sendMessage() {
        val state = uiState.value
        val messageText = state.inputText.trim()
        if (messageText.isBlank() || state.inferenceState !is InferenceState.Ready) {
            return
        }

        draftPrefillFeature.onSendTriggered()
        val assistantId = historyFeature.appendUserAndPendingAssistant(messageText)
        inputFeature.clearInput()
        inferenceFeature.clearError() // TODO: Rethink this behavior, i get an error and it would stay until new input is sent

        generationFeature.generate(
            scope = viewModelScope,
            prompt = messageText,
            onUpdate = { update ->
                update.newState?.let { historyFeature.updateMessageState(assistantId, it) }
                when {
                    update.error != null -> {
                        historyFeature.updateContent(assistantId, "")
                        inferenceFeature.setError(update.error)
                    }
                    update.text != null -> {
                        historyFeature.updateContent(assistantId, update.text)
                    }
                }
            },
        )
    }
}
