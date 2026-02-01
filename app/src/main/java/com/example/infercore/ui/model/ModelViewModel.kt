package com.example.infercore.ui.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.inference.BackendType
import com.example.infercore.inference.EngineResult
import com.example.infercore.inference.InferenceManager
import com.example.infercore.model.ModelCatalog
import com.example.infercore.model.ModelDownloadRequest
import com.example.infercore.model.ModelDownloadState
import com.example.infercore.model.ModelDownloader
import com.example.infercore.model.ModelQuery
import com.example.infercore.model.ModelResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ModelViewModel @Inject constructor(
    private val inferenceManager: InferenceManager,
    private val catalog: ModelCatalog,
    private val downloader: ModelDownloader,
    private val dispatchers: DispatcherProvider,
    @Named("ModelLogger") private val logger: Logger
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ModelUiState(
            modelPath = "/data/local/tmp/chat.gguf",
            backendType = BackendType.LLAMA,
            isLoading = false,
            isReady = false,
            statusText = "Idle",
            availableModels = emptyList(),
            isSearching = false,
//            searchError = null,
//            downloadState = ModelDownloadState.Idle
        )
    )
    val uiState: StateFlow<ModelUiState> = _uiState.asStateFlow()

    fun updateModelPath(path: String) {
        _uiState.update { it.copy(modelPath = path) }
    }

    fun updateBackendType(backendType: BackendType) {
        _uiState.update { it.copy(backendType = backendType) }
    }

    fun loadModel() {
        val state = _uiState.value
        if (state.isLoading) {
            return
        }

        _uiState.update { it.copy(isLoading = true, statusText = "Loading...") }

        viewModelScope.launch(dispatchers.io) {
            val result = inferenceManager.loadBackend(state.modelPath, state.backendType)
            withContext(dispatchers.main) {
                handleLoadResult(result)
            }
        }
    }

    fun searchModels(query: ModelQuery) {
        val state = _uiState.value
        if (state.isSearching) {
            return
        }

//        _uiState.update { it.copy(isSearching = true, searchError = null) }

        viewModelScope.launch(dispatchers.io) {
            val result = catalog.searchModels(query)
            withContext(dispatchers.main) {
                when (result) {
                    is ModelResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                availableModels = result.value,
//                                searchError = null
                            )
                        }
                    }

                    is ModelResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
//                                searchError = result.error.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun downloadModel(request: ModelDownloadRequest) {
//        _uiState.update { it.copy(downloadState = ModelDownloadState.Idle) }

        viewModelScope.launch(dispatchers.io) {
            val result = downloader.download(request)
            withContext(dispatchers.main) {
                when (result) {
                    is ModelResult.Success -> {
//                        _uiState.update {
//                            it.copy(downloadState = ModelDownloadState.Downloading(result.value))
//                        }
                    }

                    is ModelResult.Failure -> {
//                        _uiState.update {
//                            it.copy(downloadState = ModelDownloadState.Failed(result.error.message))
//                        }
                    }
                }
            }
        }
    }

    private fun handleLoadResult(result: EngineResult<Unit>) {
        when (result) {
            is EngineResult.Success -> {
                _uiState.update {
                    it.copy(isLoading = false, isReady = true, statusText = "Ready")
                }
            }

            is EngineResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isReady = false,
                        statusText = "Error: ${result.error.message}"
                    )
                }
                logger.e("Model load failed: ${result.error.message}")
            }
        }
    }
}
