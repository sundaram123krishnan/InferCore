package com.example.infercore.ui.model.sections

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.ui.components.SectionHeader
import com.example.infercore.ui.components.SwipeToDismissCard
import com.example.infercore.ui.model.card.InstalledCard

fun LazyListScope.installedModelsSection(
    installedModels: List<ModelInfo>, activeModelPath: String,
    onDelete: (ModelInfo) -> Unit,
) {
    if (installedModels.isEmpty()) return
    item(key = "header_installed") { SectionHeader("Installed") }
    items(installedModels, key = { "installed:${it.id}" }) { info ->
        SwipeToDismissCard(onDismiss = { onDelete(info) }) {
            InstalledCard(
                info = info,
                isLoaded = !info.localPath.isNullOrBlank() && info.localPath == activeModelPath,
                onDelete = { onDelete(info) },
            )
        }
    }
}
