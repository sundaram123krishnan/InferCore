package com.example.infercore.ui.util

import com.example.infercore.domain.model.ModelInfo
import java.io.File

fun resolveModelName(installedModels: List<ModelInfo>, modelPath: String): String {
    val match = installedModels.firstOrNull { it.localPath == modelPath }
    val raw = match?.fileName ?: File(modelPath).name
    val trimmed = raw.trim()
    return trimmed.substringBeforeLast('.', trimmed)
}

fun ModelInfo.shortName(): String {
    val name = fileName.trim()
    return name.substringBeforeLast('.', name)
}
