package com.example.infercore.ui.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.LocalModel
import com.example.infercore.domain.model.ModelDownloadRequest
import com.example.infercore.domain.model.ModelQuery
import com.example.infercore.domain.model.ModelRepository
import com.example.infercore.domain.usecase.model.DownloadModelUseCase
import com.example.infercore.domain.usecase.model.GetLocalModelsUseCase
import com.example.infercore.domain.usecase.model.LoadModelUseCase
import com.example.infercore.domain.usecase.model.ObserveInferenceStateUseCase
import com.example.infercore.domain.usecase.model.SearchModelsUseCase
import com.example.infercore.ui.model.feature.ModelDownloadFeature
import com.example.infercore.ui.model.feature.ModelSearchFeature
import com.example.infercore.ui.model.feature.ModelSessionFeature
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ModelViewModel @Inject constructor(
    private val inferenceGateway: InferenceGateway,
    private val repository: ModelRepository,
    private val dispatchers: DispatcherProvider,
    @param:Named("ModelLogger") private val logger: Logger
) : ViewModel() {

    private val sessionFeature = ModelSessionFeature(
        observeInferenceState = ObserveInferenceStateUseCase(inferenceGateway),
        getLocalModels = GetLocalModelsUseCase(repository),
        loadModel = LoadModelUseCase(inferenceGateway),
        dispatchers = dispatchers,
        logger = logger
    )
    private val searchFeature = ModelSearchFeature(
        searchModels = SearchModelsUseCase(repository),
        dispatchers = dispatchers
    )
    private val downloadFeature = ModelDownloadFeature(
        downloadModel = DownloadModelUseCase(repository),
        dispatchers = dispatchers
    )

    val uiState: StateFlow<ModelUiState> = combine(
        sessionFeature.state,
        searchFeature.state,
        downloadFeature.state
    ) { session, search, download ->
        ModelUiState(
            modelPath = session.modelPath,
            backendType = session.backendType,
            inferenceState = session.inferenceState,
            inferenceMode = session.inferenceMode,
            modelError = session.modelError,
            localModels = session.localModels,
            availableModels = search.availableModels,
            searchState = search.searchState,
            downloadState = download.downloadState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ModelUiState(
            modelPath = "",
            backendType = BackendType.LLAMA,
            inferenceState = InferenceState.Idle,
            inferenceMode = InferenceMode.CHAT,
            modelError = null,
            localModels = emptyList(),
            availableModels = emptyList(),
            searchState = SearchState.Idle,
            downloadState = DownloadState.Idle
        )
    )

    init {
        sessionFeature.bind(viewModelScope)
    }

    fun updateModelPath(path: String) {
        sessionFeature.updateModelPath(path)
    }

    fun selectLocalModel(model: LocalModel) {
        sessionFeature.selectLocalModel(model, viewModelScope)
    }

    fun refreshLocalModels() {
        sessionFeature.refreshLocalModels(viewModelScope)
    }

    fun updateBackendType(backendType: BackendType) {
        sessionFeature.updateBackendType(backendType)
    }

    fun loadModel() {
        sessionFeature.loadModel(viewModelScope)
    }

    fun searchModels(query: ModelQuery) {
        searchFeature.searchModels(query, viewModelScope)
    }

    fun downloadModel(request: ModelDownloadRequest) {
        downloadFeature.downloadModel(request, viewModelScope)
    }
}
