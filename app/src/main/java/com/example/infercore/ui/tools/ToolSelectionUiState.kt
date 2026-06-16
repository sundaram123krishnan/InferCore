package com.example.infercore.ui.tools

import androidx.compose.runtime.Immutable
import com.example.infercore.domain.tools.ToolId

@Immutable
data class ToolUiModel(
    val id: ToolId,
    val description: String,
    val enabled: Boolean,
)

sealed interface ToolReloadStatus {
    data object UpToDate : ToolReloadStatus

    data object Pending : ToolReloadStatus

    data object Reloading : ToolReloadStatus
}

@Immutable
data class ToolSelectionUiState(
    val tools: List<ToolUiModel> = emptyList(),
    val reload: ToolReloadStatus = ToolReloadStatus.UpToDate,
)
