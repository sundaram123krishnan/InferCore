package com.example.infercore.ui.navigation.topbar

import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.inference.InferenceState

data class TopBarUiState(
    val modelName: String? = null,
    val inferenceState: InferenceState = InferenceState.Idle,
    val inferenceMode: InferenceMode = InferenceMode.CHAT,
)
