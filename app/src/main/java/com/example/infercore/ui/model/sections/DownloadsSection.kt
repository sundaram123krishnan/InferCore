package com.example.infercore.ui.model.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.ui.components.SectionHeader
import com.example.infercore.ui.model.card.DownloadCard

fun LazyListScope.downloadsSection(
    downloads: Map<String, DownloadState>, onCancel: (String) -> Unit,
    onResume: (String) -> Unit,
    onDismissRequested: (String) -> Unit,
) {
    if (downloads.isEmpty()) return
    item(key = "header_downloads") { SectionHeader("Downloads") }
    items(downloads.values.toList(), key = { "dl:${it.id}" }) { state ->
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            DownloadCard(
                state = state,
                onCancel = { onCancel(state.id) },
                onResume = { onResume(state.id) },
                onDismiss = { onDismissRequested(state.id) },
            )
        }
    }
}
