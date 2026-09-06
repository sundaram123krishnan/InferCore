package com.example.infercore.ui.model

import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.InstalledModel
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.chatModels
import com.example.infercore.domain.model.classified
import com.example.infercore.domain.model.embeddingModel
import com.example.infercore.ui.model.feature.ModelSessionState

data class ModelUiState(
    val session: ModelSessionState = ModelSessionState(),
    val installedModels: List<ModelInfo> = emptyList(),
    val searchQuery: String = "",
    val searchState: SearchState = SearchState.Idle,
    val downloads: Map<String, DownloadState> = emptyMap(),
    val embeddingModelReady: Boolean = false,
) {
    private val classified: List<InstalledModel> get() = installedModels.classified()

    val chatModels: List<InstalledModel.Chat> get() = classified.chatModels
    val embeddingModel: InstalledModel.Embedding? get() = classified.embeddingModel
}
