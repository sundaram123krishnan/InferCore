package com.example.infercore.ui.model.sections

import androidx.compose.foundation.lazy.LazyListScope
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.InstalledModel
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.ui.components.SectionHeader
import com.example.infercore.ui.model.card.EmbeddingModelCard
import com.example.infercore.ui.model.card.catalogStatusOf

/**
 * The "Embedding Model" section — one card, download / retry / delete only.
 * Shows the installed embedding model, or the recommended one to download.
 * Shared by the Models screen and the Documents screen.
 */
fun LazyListScope.embeddingModelSection(
    installed: InstalledModel.Embedding?,
    recommended: ModelInfo,
    ready: Boolean,
    download: DownloadState?,
    onDownload: () -> Unit,
    onDelete: ((ModelInfo) -> Unit)? = null,
    header: String = "Embedding Model",
) {
    val model = installed?.info ?: recommended
    val status = catalogStatusOf(download, installed = installed != null)

    item(key = "header_embedding") { SectionHeader(header) }
    item(key = "embedding_card") {
        EmbeddingModelCard(
            model = model,
            status = status,
            ready = ready,
            onDownload = onDownload,
            onRetry = onDownload,
            onDelete = if (installed != null && onDelete != null) {
                { onDelete(installed.info) }
            } else {
                null
            },
        )
    }
}
