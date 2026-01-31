package com.example.infercore.ui.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.infercore.core.DefaultDispatcherProvider
import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.AndroidLogger
import com.example.infercore.core.logging.Logger
import com.example.infercore.inference.BackendType
import com.example.infercore.inference.EngineResult
import com.example.infercore.inference.InferenceManager
import com.example.infercore.model.HuggingFaceCatalog
import com.example.infercore.model.ModelCatalog
import com.example.infercore.model.ModelDownloadRequest
import com.example.infercore.model.ModelDownloadState
import com.example.infercore.model.ModelDownloader
import com.example.infercore.model.ModelQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ModelController(
    private val inferenceManager: InferenceManager,
    private val scope: CoroutineScope,
    private val catalog: ModelCatalog = HuggingFaceCatalog(),
    private val downloader: ModelDownloader = ModelDownloader.Noop,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider,
    private val logger: Logger = AndroidLogger("ModelController")
) {
    var uiState: ModelUiState by mutableStateOf(
        ModelUiState(
            modelPath = "/data/local/tmp/chat.gguf",
            backendType = BackendType.LLAMA,
            isLoading = false,
            isReady = false,
            statusText = "Idle",
            availableModels = emptyList(),
            isSearching = false,
            searchError = null,
            downloadState = ModelDownloadState.Idle
        )
    )
        private set

    fun updateModelPath(path: String) {
        uiState = uiState.copy(modelPath = path)
    }

    fun updateBackendType(backendType: BackendType) {
        uiState = uiState.copy(backendType = backendType)
    }

    fun loadModel() {
        if (uiState.isLoading) {
            return
        }

        uiState = uiState.copy(isLoading = true, statusText = "Loading...")

        scope.launch(dispatchers.io) {
            val result = inferenceManager.loadBackend(uiState.modelPath, uiState.backendType)
            withContext(dispatchers.main) {
                handleLoadResult(result)
            }
        }
    }

    fun searchModels(query: ModelQuery) {
        if (uiState.isSearching) {
            return
        }

        uiState = uiState.copy(isSearching = true, searchError = null)

        scope.launch(dispatchers.io) {
            val result = catalog.searchModels(query)
            withContext(dispatchers.main) {
                when (result) {
                    is com.example.infercore.model.ModelResult.Success -> {
                        uiState = uiState.copy(
                            isSearching = false, availableModels = result.value, searchError = null
                        )
                    }

                    is com.example.infercore.model.ModelResult.Failure -> {
                        uiState = uiState.copy(
                            isSearching = false, searchError = result.error.message
                        )
                    }
                }
            }
        }
    }

    fun downloadModel(request: ModelDownloadRequest) {
        uiState = uiState.copy(downloadState = ModelDownloadState.Idle)

        scope.launch(dispatchers.io) {
            val result = downloader.download(request)
            withContext(dispatchers.main) {
                when (result) {
                    is com.example.infercore.model.ModelResult.Success -> {
                        uiState = uiState.copy(
                            downloadState = ModelDownloadState.Downloading(result.value)
                        )
                    }

                    is com.example.infercore.model.ModelResult.Failure -> {
                        uiState = uiState.copy(
                            downloadState = ModelDownloadState.Failed(result.error.message)
                        )
                    }
                }
            }
        }
    }

    private fun handleLoadResult(result: EngineResult<Unit>) {
        when (result) {
            is EngineResult.Success -> {
                uiState = uiState.copy(
                    isLoading = false, isReady = true, statusText = "Ready"
                )
            }

            is EngineResult.Failure -> {
                uiState = uiState.copy(
                    isLoading = false,
                    isReady = false,
                    statusText = "Error: ${result.error.message}"
                )
                logger.e("Model load failed: ${result.error.message}")
            }
        }
    }
}
