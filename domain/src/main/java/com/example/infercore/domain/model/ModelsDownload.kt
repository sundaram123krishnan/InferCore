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
}
