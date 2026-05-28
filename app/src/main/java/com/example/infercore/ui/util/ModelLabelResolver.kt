package com.example.infercore.ui.util

import com.example.infercore.domain.model.ModelInfo
import java.io.File

fun resolveModelName(installedModels: List<ModelInfo>, modelPath: String): String {
    val match = installedModels.firstOrNull { it.localPath == modelPath }
    val raw = match?.fileName ?: File(modelPath).name
    val trimmed = raw.trim()
    return trimmed.substringBeforeLast('.', trimmed)
}

fun resolveModelLabel(installedModels: List<ModelInfo>, selectedModelPath: String?): String {
    if (installedModels.isEmpty()) return "No models"
    if (selectedModelPath.isNullOrBlank()) return "No Model Selected"
    val match = installedModels.firstOrNull { it.localPath == selectedModelPath }
    return match?.displayName?.let(::truncateModelName) ?: "No Model Selected"
}
