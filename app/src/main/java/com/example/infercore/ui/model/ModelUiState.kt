package com.example.infercore.ui.model

import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.LocalModel
import com.example.infercore.domain.model.ModelInfo

data class ModelUiState(
    val modelPath: String,
    val backendType: BackendType,
    val inferenceState: InferenceState,
    val inferenceMode: InferenceMode,
    val modelError: ModelError?,
    val localModels: List<LocalModel>,
    val availableModels: List<ModelInfo>,
    val searchState: SearchState,
    val downloadState: DownloadState
)

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Failed(val message: String) : SearchState
}

sealed interface DownloadState {
    data object Idle : DownloadState
    data class InProgress(val downloadId: Long) : DownloadState
    data class Failed(val message: String) : DownloadState
    data class Completed(val filePath: String) : DownloadState
}
