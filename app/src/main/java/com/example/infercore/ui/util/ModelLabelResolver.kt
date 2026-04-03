package com.example.infercore.ui.util

import com.example.infercore.domain.model.LocalModel
import java.io.File

fun resolveModelName(localModels: List<LocalModel>, modelPath: String): String {
    val raw = localModels.firstOrNull { it.path == modelPath }?.name
        ?: File(modelPath).nameWithoutExtension
    val trimmed = raw.trim()
    return trimmed.substringBeforeLast('.', trimmed)
}

fun resolveModelLabel(localModels: List<LocalModel>, selectedModelPath: String?): String {
    if (localModels.isEmpty()) {
        return "No models"
    }

    if (selectedModelPath.isNullOrBlank()) {
        return "No Model Selected"
    }

    val selectedModel = localModels.firstOrNull { it.path == selectedModelPath }
    // truncate model name to avoid text overflowing in the picker
    return selectedModel?.name?.let(::truncateModelName) ?: "No Model Selected"
}
