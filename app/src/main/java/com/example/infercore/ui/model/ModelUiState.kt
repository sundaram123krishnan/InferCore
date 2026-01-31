package com.example.infercore.ui.model

import com.example.infercore.inference.BackendType
import com.example.infercore.model.ModelDownloadState
import com.example.infercore.model.ModelInfo

data class ModelUiState(
    val modelPath: String,
    val backendType: BackendType,
    val isLoading: Boolean,
    val isReady: Boolean,
    val statusText: String,
    val availableModels: List<ModelInfo>,
    val isSearching: Boolean,
    val searchError: String?,
    val downloadState: ModelDownloadState
)
