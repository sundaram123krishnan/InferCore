package com.example.infercore.ui.navigation.drawer

import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.ModelInfo
/* I think this should be further refactored (not now). For now the drawer only has the model selection as a state, maybe when we have more state definitions,
  we should abstract each state definitions with it's own actions, variables..etc
*/
data class DrawerUiState(
    val installedModels: List<ModelInfo> = emptyList(),
    val selectedModelPath: String? = null,
    val inferenceState: InferenceState = InferenceState.Idle,
)
