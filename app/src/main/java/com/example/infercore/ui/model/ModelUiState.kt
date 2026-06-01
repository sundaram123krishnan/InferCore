package com.example.infercore.ui.model

import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.ui.model.feature.ModelSessionState

data class ModelUiState(
    val session: ModelSessionState = ModelSessionState(),
    val installedModels: List<ModelInfo> = emptyList(),
    val searchQuery: String = "",
    val searchState: SearchState = SearchState.Idle,
    val downloads: Map<String, DownloadState> = emptyMap(),
)
