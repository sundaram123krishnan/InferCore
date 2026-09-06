package com.example.infercore.ui.chat

import android.content.Context
import android.provider.OpenableColumns
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.ModelsDownload
import com.example.infercore.domain.model.chatModels
import com.example.infercore.domain.model.classified
import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.domain.rag.EmbeddingGateway
import com.example.infercore.domain.rag.IngestFailure
import com.example.infercore.domain.tools.ToolRegistry
import com.example.infercore.domain.usecase.chat.GenerateChatResponseUseCase
import com.example.infercore.domain.usecase.chat.ObserveChatInferenceStateUseCase
import com.example.infercore.domain.usecase.chat.PrefillDraftPromptUseCase
import com.example.infercore.domain.usecase.rag.AddDocumentUseCase
import com.example.infercore.domain.usecase.rag.ObserveDocumentUseCase
import com.example.infercore.ui.chat.attachment.AttachmentAffordance
import com.example.infercore.ui.chat.attachment.AttachmentStatus
import com.example.infercore.ui.chat.attachment.ChatAttachment
import com.example.infercore.ui.chat.attachment.DocumentAttachment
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val inferenceGateway: InferenceGateway,
    private val modelsDownload: ModelsDownload,
    private val embeddingGateway: EmbeddingGateway,
    private val addDocument: AddDocumentUseCase,
    private val observeDocument: ObserveDocumentUseCase,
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
        logger = logger,
    )

    val uiState: StateFlow<ChatUiState> = combine(
        inputFeature.state,
        historyFeature.state,
        inferenceFeature.state,
        modelsDownload.installedModels,
        embeddingGateway.isReady,
    ) { input, history, inference, installedModels, embeddingReady ->
        val activeChatModel = installedModels.classified().chatModels
            .firstOrNull { it.localPath == inferenceGateway.activeModelPath() }
        ChatUiState(
            inputText = input.inputText,
            attachment = input.attachment,
            attachmentAffordance = AttachmentAffordance.from(activeChatModel, embeddingReady),
            lastError = inference.lastError,
            inferenceState = inference.inferenceState,
            messages = history.messages,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ChatUiState(
            inputText = "",
            attachment = null,
            attachmentAffordance = AttachmentAffordance.None,
            lastError = null,
            inferenceState = InferenceState.Idle,
            messages = emptyList(),
        ),
    )

    // image bytes: started at attach-time, awaited (not blocked on) at send-time
    private var imageBytesJob: Deferred<ByteArray?>? = null

    // document ingest: tracked so removing the chip stops the progress collector
    private var documentIngestJob: Job? = null

    init {
        inferenceFeature.bind(viewModelScope)
        draftPrefillFeature.bind(viewModelScope)
    }

    fun updateInputText(text: String) {
        inputFeature.updateInputText(text)
        draftPrefillFeature.onInputTextChanged(text.trim())
    }

    fun attachImage(uri: String) {
        cancelPendingAttachment()
        val id = UUID.randomUUID().toString()
        inputFeature.attachImage(id, uri)
        imageBytesJob = viewModelScope.async(dispatchers.io) {
            runCatching { ImageDownscaler.downscale(context, uri) }.getOrNull().also { bytes ->
                if (bytes != null) inputFeature.markImageReady(id, bytes) else inputFeature.markImageFailed(id)
            }
        }
    }

    fun attachDocument(uri: String) {
        cancelPendingAttachment()
        val id = UUID.randomUUID().toString()
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri.toUri(),
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val (name, format) = resolveDocumentMeta(uri)
        inputFeature.attachDocument(id, name, format)

        documentIngestJob = viewModelScope.launch(dispatchers.io) {
            val documentId = runCatching { addDocument(uri) }.getOrElse {
                logger.e("document attach failed", it)
                inputFeature.updateDocument(id, ingest = DocumentIngestState.Failed(IngestFailure.UNSUPPORTED_FORMAT))
                return@launch
            }
            observeDocument(documentId)
                .filterNotNull()
                .transformWhile { document ->
                    emit(document)
                    document.ingest.isInFlight
                }
                .collect { document ->
                    inputFeature.updateDocument(
                        id = id,
                        documentId = document.id.value,
                        fileName = document.title,
                        ingest = document.ingest,
                    )
                }
        }
    }

    fun removeAttachment() {
        // The document (once ingesting) stays in the library — the chip is just unstaged.
        cancelPendingAttachment()
        inputFeature.clearAttachment()
    }

    fun sendMessage() {
        val state = uiState.value
        val text = state.inputText.trim()
        if (text.isBlank() || state.inferenceState !is InferenceState.Ready) return

        draftPrefillFeature.onSendTriggered()

        val staged = state.attachment
        val imageJob = imageBytesJob.takeIf { staged is ImageAttachment }
        imageBytesJob = null
        documentIngestJob = null

        val assistantId = historyFeature.appendUserAndPendingAssistant(text, staged?.asMessageAttachment())
        inputFeature.clearInput()
        inferenceFeature.clearError()

        viewModelScope.launch(dispatchers.io) {
            generationFeature.generate(
                prompt = promptWithAttachmentHint(text, staged),
                imageBytes = imageJob?.await(),
                onUpdate = makeOnUpdate(assistantId),
            )
        }
    }

    fun cancelGeneration() {
        viewModelScope.launch(dispatchers.io) { generationFeature.cancel() }
    }

    // ── attachments ──────────────────────────────────────────────────────────

    private fun cancelPendingAttachment() {
        imageBytesJob?.cancel()
        imageBytesJob = null
        documentIngestJob?.cancel()
        documentIngestJob = null
    }

    private fun ChatAttachment.asMessageAttachment(): MessageAttachment = when (this) {
        is ImageAttachment -> MessageAttachment.Image(uri)
        is DocumentAttachment -> MessageAttachment.Document(fileName, format)
    }

    private fun promptWithAttachmentHint(text: String, attachment: ChatAttachment?): String =
        when (attachment) {
            is DocumentAttachment ->
                if (attachment.status == AttachmentStatus.FAILED) text
                else text + "\n\n[The user attached the document \"${attachment.fileName}\". " +
                    "If the question concerns it, call search_documents with focus_document " +
                    "\"${attachment.fileName}\".]"

            is ImageAttachment, null -> text
        }

    private fun resolveDocumentMeta(uri: String): Pair<String, DocumentFormat> {
        val resolver = context.contentResolver
        val parsed = uri.toUri()
        val displayName = resolver
            .query(parsed, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: parsed.lastPathSegment?.substringAfterLast('/')
            ?: "Document"
        val format = DocumentFormat.resolve(resolver.getType(parsed), displayName) ?: DocumentFormat.PLAIN_TEXT
        return displayName.substringBeforeLast('.') to format
    }

    // ── generation → history ─────────────────────────────────────────────────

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

            update.contentDelta != null -> historyFeature.appendContent(assistantId, update.contentDelta)
        }
    }
}
