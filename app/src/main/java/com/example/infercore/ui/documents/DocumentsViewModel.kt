package com.example.infercore.ui.documents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelSource
import com.example.infercore.domain.model.ModelsDownload
import com.example.infercore.domain.model.classified
import com.example.infercore.domain.model.embeddingModel
import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.EmbeddingGateway
import com.example.infercore.domain.rag.EmbeddingModelRegistry
import com.example.infercore.domain.usecase.rag.ObserveDocumentLibraryUseCase
import com.example.infercore.domain.usecase.rag.RemoveDocumentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DocumentsViewModel @Inject constructor(
    observeLibrary: ObserveDocumentLibraryUseCase,
    embeddingGateway: EmbeddingGateway,
    private val modelsDownload: ModelsDownload,
    private val embeddingModelRegistry: EmbeddingModelRegistry,
    private val removeDocument: RemoveDocumentUseCase,
) : ViewModel() {

    val recommendedEmbeddingModel: ModelInfo get() = embeddingModelRegistry.recommended

    val uiState: StateFlow<DocumentsUiState> = combine(
        observeLibrary(),
        embeddingGateway.isReady,
        modelsDownload.installedModels,
        modelsDownload.activeDownloads,
    ) { documents, ready, installed, downloads ->
        DocumentsUiState(
            documents = documents,
            embeddingModel = installed.classified().embeddingModel,
            embeddingModelReady = ready,
            embeddingDownload = downloads[embeddingModelRegistry.recommended.id],
            totalPassages = documents.sumOf { it.chunkCount },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DocumentsUiState(),
    )

    fun downloadEmbeddingModel() {
        modelsDownload.acquire(ModelSource.Url.HuggingFace(embeddingModelRegistry.recommended))
    }

    fun remove(id: DocumentId) {
        viewModelScope.launch { removeDocument(id) }
    }
}
