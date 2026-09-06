package com.example.infercore.ui.navigation.drawer

import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.InstalledModel

data class DrawerUiState(
    val chatModels: List<InstalledModel.Chat> = emptyList(),
    val selectedModelPath: String? = null,
    val inferenceState: InferenceState = InferenceState.Idle,
    val embeddingModel: InstalledModel.Embedding? = null,
    val embeddingModelReady: Boolean = false,
)
