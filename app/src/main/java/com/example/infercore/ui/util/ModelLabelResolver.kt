package com.example.infercore.ui.util

import com.example.infercore.domain.model.LocalModel

fun resolveModelLabel(
    localModels: List<LocalModel>,
    selectedModelPath: String?
): String {
    if (localModels.isEmpty()) {
        return "No models"
    }

    if (selectedModelPath.isNullOrBlank()) {
        return "No Model Selected"
    }

    val selectedModel = localModels.firstOrNull { it.path == selectedModelPath }
    return selectedModel?.name ?: "No Model Selected"
}
