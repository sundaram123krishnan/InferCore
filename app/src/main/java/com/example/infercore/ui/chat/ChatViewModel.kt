package com.example.infercore.ui.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.ModelModality
import com.example.infercore.domain.model.ModelsDownload
import com.example.infercore.domain.model.modality
import com.example.infercore.domain.tools.ToolRegistry
import com.example.infercore.domain.usecase.chat.GenerateChatResponseUseCase
import com.example.infercore.domain.usecase.chat.ObserveChatInferenceStateUseCase
import com.example.infercore.domain.usecase.chat.PrefillDraftPromptUseCase
import com.example.infercore.ui.chat.attachment.ImageAttachment
import com.example.infercore.ui.chat.attachment.ImageDownscaler
import com.example.infercore.ui.chat.feature.ChatDraftPrefillFeature
import com.example.infercore.ui.chat.feature.ChatGenerationFeature
import com.example.infercore.ui.chat.feature.ChatHistoryFeature
import com.example.infercore.ui.chat.feature.ChatInferenceFeature
import com.example.infercore.ui.chat.feature.ChatInputFeature
import com.example.infercore.ui.chat.feature.GenerationUpdate
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val inferenceGateway: InferenceGateway,
    private val modelsDownload: ModelsDownload,
    private val dispatchers: DispatcherProvider,
    @param:Named("ChatLogger") private val logger: Logger,
    @param:ApplicationContext private val context: Context,
    toolRegistry: ToolRegistry,
) : ViewModel() {

    private val inputFeature = ChatInputFeature()
    private val historyFeature = ChatHistoryFeature()
    private val inferenceFeature = ChatInferenceFeature(
        observeInferenceState = ObserveChatInferenceStateUseCase(inferenceGateway),
    )
    private val generationFeature = ChatGenerationFeature(
        inferenceGateway = inferenceGateway,
        chatResponse = GenerateChatResponseUseCase(inferenceGateway, toolRegistry),
        dispatchers = dispatchers,
    )
    private val draftPrefillFeature = ChatDraftPrefillFeature(
        prefillDraftPrompt = PrefillDraftPromptUseCase(inferenceGateway),
        dispatchers = dispatchers,
        logger = logger
    )

    val uiState: StateFlow<ChatUiState> = combine(
        inputFeature.state,
        historyFeature.state,
        inferenceFeature.state,
        modelsDownload.installedModels,
    ) { input, history, inference, installedModels ->
        val activeModel = installedModels.firstOrNull { it.localPath == inferenceGateway.activeModelPath() }
        ChatUiState(
            inputText = input.inputText,
            attachment = input.attachment,
            canAttachImage = activeModel?.modality == ModelModality.VISION,
            lastError = inference.lastError,
            inferenceState = inference.inferenceState,
            messages = history.messages
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ChatUiState(
            inputText = "",
            attachment = null,
            canAttachImage = false,
            lastError = null,
            inferenceState = InferenceState.Idle,
            messages = emptyList()
        ),
    )

    // started at attach-time, awaited (not blocked on) at send-time
    private var pendingAttachmentJob: Deferred<ByteArray?>? = null

    init {
        inferenceFeature.bind(viewModelScope)
        draftPrefillFeature.bind(viewModelScope)
    }

    fun updateInputText(text: String) {
        inputFeature.updateInputText(text)
        draftPrefillFeature.onInputTextChanged(text.trim())
    }

    fun attachImage(uri: String) {
        pendingAttachmentJob?.cancel()
        val id = UUID.randomUUID().toString()
        inputFeature.attachImage(id, uri)
        pendingAttachmentJob = viewModelScope.async(dispatchers.io) {
            val bytes = runCatching { ImageDownscaler.downscale(context, uri) }.getOrNull()
            if (bytes != null) {
                inputFeature.markAttachmentReady(id, bytes)
            } else {
                inputFeature.markAttachmentFailed(id)
            }
            bytes
        }
    }

    fun removeAttachment() {
        pendingAttachmentJob?.cancel()
        pendingAttachmentJob = null
        inputFeature.clearAttachment()
    }

    fun sendMessage() {
        val state = uiState.value
        val messageText = state.inputText.trim()
        if (messageText.isBlank() || state.inferenceState !is InferenceState.Ready) return

        draftPrefillFeature.onSendTriggered()
        val imageUri = (state.attachment as? ImageAttachment)?.uri
        val attachmentJob = pendingAttachmentJob
        pendingAttachmentJob = null

        val assistantId = historyFeature.appendUserAndPendingAssistant(messageText, imageUri)
        inputFeature.clearInput()
        inferenceFeature.clearError()

        viewModelScope.launch(dispatchers.io) {
            val imageBytes = attachmentJob?.await()
            generationFeature.generate(
                prompt = messageText,
                imageBytes = imageBytes,
                onUpdate = makeOnUpdate(assistantId),
            )
        }
    }

    fun cancelGeneration() {
        viewModelScope.launch(dispatchers.io) {
            generationFeature.cancel()
        }
    }

    private fun makeOnUpdate(assistantId: Long): (GenerationUpdate) -> Unit = { update ->
        update.newState?.let { historyFeature.updateMessageState(assistantId, it) }
        update.reasoningDelta?.let { historyFeature.appendReasoning(assistantId, it) }
        update.toolCallStarted?.let { info ->
            historyFeature.appendToolSection(
                assistantId,
                ToolSection(id = info.id, toolName = info.toolName, parameters = info.parameters),
            )
        }
        update.toolCallCompleted?.let { info ->
            historyFeature.setToolSectionState(assistantId, info.id, ToolCallState.Completed(info.result))
        }
        when {
            update.error != null -> {
                historyFeature.clearContent(assistantId)
                inferenceFeature.setError(update.error)
            }
            update.contentDelta != null -> {
                historyFeature.appendContent(assistantId, update.contentDelta)
            }
        }
    }
}
