package com.example.infercore.ui.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.model.InstalledModel
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelSource
import com.example.infercore.domain.model.ModelsDownload
import com.example.infercore.domain.rag.EmbeddingGateway
import com.example.infercore.domain.rag.EmbeddingModelRegistry
import com.example.infercore.domain.tools.ToolRegistry
import com.example.infercore.tools.ToolSelectionStore
import com.example.infercore.domain.usecase.model.LoadModelUseCase
import com.example.infercore.domain.usecase.model.ObserveInferenceStateUseCase
import com.example.infercore.ui.model.feature.ModelSessionFeature
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class ModelViewModel @Inject constructor(
    private val inferenceGateway: InferenceGateway,
    private val modelsDownload: ModelsDownload,
    private val embeddingModelRegistry: EmbeddingModelRegistry,
    embeddingGateway: EmbeddingGateway,
    private val dispatchers: DispatcherProvider,
    @param:Named("ModelLogger") private val logger: Logger,
    toolRegistry: ToolRegistry,
    toolSelectionStore: ToolSelectionStore,
) : ViewModel() {

    /** The recommended embedding model (for the "Embedding model" section's download card). */
    val recommendedEmbeddingModel: ModelInfo get() = embeddingModelRegistry.recommended

    private val sessionFeature = ModelSessionFeature(
        observeInferenceState = ObserveInferenceStateUseCase(inferenceGateway),
        loadModel = LoadModelUseCase(inferenceGateway),
        dispatchers = dispatchers,
        logger = logger,
        toolSelectionStore = toolSelectionStore,
        toolsJsonFor = toolRegistry::openAiToolsJson,
    )

    private val query = MutableStateFlow("")

    private val searchState: StateFlow<SearchState> = query
        .debounce(300L)
        .flatMapLatest { q ->
            if (q.isBlank()) {
                flowOf(SearchState.Idle)
            } else {
                modelsDownload.searchModels(q)
                    .map<List<ModelInfo>, SearchState> { SearchState.Loaded(Result.success(it)) }
                    .onStart { emit(SearchState.Loading) }
                    .catch { emit(SearchState.Loaded(Result.failure(it))) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SearchState.Idle)

    val uiState: StateFlow<ModelUiState> = combine(
        sessionFeature.state,
        modelsDownload.installedModels,
        modelsDownload.activeDownloads,
        query,
        searchState,
    ) { session, installed, downloads, q, search ->
        ModelUiState(
            session = session,
            installedModels = installed,
            searchQuery = q,
            searchState = search,
            downloads = downloads,
        )
    }.combine(embeddingGateway.isReady) { state, embeddingReady ->
        state.copy(embeddingModelReady = embeddingReady)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ModelUiState())

    init {
        sessionFeature.bind(viewModelScope)
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun clearSearch() {
        query.value = ""
    }

    fun selectModel(model: InstalledModel.Chat) {
        sessionFeature.selectModel(model, viewModelScope)
    }

    fun reloadCurrentModel() {
        sessionFeature.reload(viewModelScope)
    }

    fun startAcquire(source: ModelSource) {
        modelsDownload.acquire(source)
    }

    fun downloadRecommendedEmbeddingModel() {
        modelsDownload.acquire(ModelSource.Url.HuggingFace(embeddingModelRegistry.recommended))
    }

    fun cancelDownload(id: String) {
        modelsDownload.cancelDownload(id)
    }

    fun resumeDownload(id: String) {
        modelsDownload.resumeDownload(id)
    }

    fun dismissDownload(id: String) {
        modelsDownload.dismissDownload(id)
    }

    fun deleteModel(model: ModelInfo) {
        viewModelScope.launch(dispatchers.io) {
            val isLoaded = uiState.value.session.modelPath == model.localPath && !model.localPath.isNullOrBlank()
            if (isLoaded) inferenceGateway.unload()
            modelsDownload.delete(model)
        }
    }
}
