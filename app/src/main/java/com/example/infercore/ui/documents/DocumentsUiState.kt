package com.example.infercore.ui.documents

import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.InstalledModel
import com.example.infercore.domain.rag.RagDocument

data class DocumentsUiState(
    val documents: List<RagDocument> = emptyList(),
    val embeddingModel: InstalledModel.Embedding? = null,
    val embeddingModelReady: Boolean = false,
    val embeddingDownload: DownloadState? = null,
    val totalPassages: Int = 0,
) {
    val isEmpty: Boolean get() = documents.isEmpty()
    val hasEmbeddingModel: Boolean get() = embeddingModel != null
}
