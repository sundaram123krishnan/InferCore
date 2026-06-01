package com.example.infercore.ui.model.sections

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelsDownload
import com.example.infercore.ui.components.SectionHeader
import com.example.infercore.ui.model.card.CatalogCard
import com.example.infercore.ui.model.card.CatalogStatus
import com.example.infercore.ui.model.card.CatalogVariant
import com.example.infercore.ui.model.card.catalogStatusOf

fun LazyListScope.requiredModelSection(
    installedIds: Set<String>, downloads: Map<String, DownloadState>,
    onDownload: (ModelInfo) -> Unit,
    onResume: (String) -> Unit,
) {
    val tool = ModelsDownload.TOOL_CALL_MODEL
    val status = catalogStatusOf(tool.id, downloads, installedIds)
    if (status is CatalogStatus.Installed) return

    item(key = "header_required") {
        SectionHeader(
            "Required for tool calling",
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
    item(key = "required_tool") {
        CatalogCard(
            info = tool,
            status = status,
            onDownload = { onDownload(tool) },
            onResume = { onResume(tool.id) },
            variant = CatalogVariant.ToolCall,
        )
    }
}
