package com.example.infercore.domain.model

import java.io.File

interface ModelStorage {
    val modelsDir: File

    fun storedName(modelId: String): String

    fun resolve(storedName: String): File

    fun storedAuxPath(modelId: String, part: DownloadPart): String

    fun register(info: ModelInfo)

    fun scan(): List<ModelInfo>

    fun delete(model: ModelInfo): Boolean

    fun partFiles(): List<File>
}
