package com.example.infercore.domain.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ModelsDownload {

    val installedModels: StateFlow<List<ModelInfo>>
    val activeDownloads: StateFlow<Map<String, DownloadState>>

    fun searchModels(query: String): Flow<List<ModelInfo>>

    fun acquire(source: ModelSource)

    fun cancelDownload(id: String)

    fun resumeDownload(id: String)

    fun dismissDownload(id: String)

    fun delete(info: ModelInfo): Boolean

    companion object {
        val TOOL_CALL_MODEL: ModelInfo = ModelInfo(
            id = "limcheekin/functiongemma-mobile-actions-GGUF/blob/main/functiongemma-270m-it.BF16.gguf",
            displayName = "Gemma 3 270M Mobile Actions (BF16)",
            fileName = "functiongemma-270m-it.BF16.gguf",
            sizeBytes = null,
            sourceType = ModelSourceType.HUGGINGFACE,
            downloadUrl = "https://huggingface.co/limcheekin/functiongemma-mobile-actions-GGUF/blob/main/functiongemma-270m-it.BF16.gguf",
            quantization = "BF16",
            localPath = null,
        )
    }
}
