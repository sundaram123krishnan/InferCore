package com.example.infercore.ui.model.sections

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import com.example.infercore.domain.model.InstalledModel
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.ui.components.SectionHeader
import com.example.infercore.ui.components.SwipeToDismissCard
import com.example.infercore.ui.model.card.InstalledCard

fun LazyListScope.installedModelsSection(
    chatModels: List<InstalledModel.Chat>,
    activeModelPath: String,
    onDelete: (ModelInfo) -> Unit,
) {
    if (chatModels.isEmpty()) return
    item(key = "header_installed") { SectionHeader("Chat Models") }
    items(chatModels, key = { "installed:${it.info.id}" }) { model ->
        SwipeToDismissCard(onDismiss = { onDelete(model.info) }) {
            InstalledCard(
                info = model.info,
                isLoaded = !model.localPath.isNullOrBlank() && model.localPath == activeModelPath,
                onDelete = { onDelete(model.info) },
            )
        }
    }
}
