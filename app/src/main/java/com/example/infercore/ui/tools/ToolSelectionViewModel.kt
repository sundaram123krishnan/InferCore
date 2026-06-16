package com.example.infercore.ui.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.tools.ToolId
import com.example.infercore.domain.tools.ToolRegistry
import com.example.infercore.domain.usecase.model.ObserveInferenceStateUseCase
import com.example.infercore.tools.ToolSelectionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ToolSelectionViewModel @Inject constructor(
    toolRegistry: ToolRegistry,
    private val selectionStore: ToolSelectionStore,
    inferenceGateway: InferenceGateway,
) : ViewModel() {

    private val definitions = toolRegistry.availableTools()
    private val observeInferenceState = ObserveInferenceStateUseCase(inferenceGateway)

    val uiState: StateFlow<ToolSelectionUiState> = combine(
        selectionStore.enabled,
        selectionStore.applied,
        observeInferenceState(),
    ) { enabled, applied, inferenceState ->
        ToolSelectionUiState(
            tools = toolModels(enabled),
            reload = reloadStatus(applied, enabled, inferenceState),
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ToolSelectionUiState(tools = toolModels(selectionStore.current())),
    )

    fun setEnabled(id: ToolId, enabled: Boolean) = selectionStore.setEnabled(id, enabled)

    private fun reloadStatus(
        applied: Set<ToolId>?, enabled: Set<ToolId>, state: InferenceState,
    ): ToolReloadStatus = when {
        applied == null || enabled == applied -> ToolReloadStatus.UpToDate
        state is InferenceState.Loading || state is InferenceState.Switching -> ToolReloadStatus.Reloading
        else -> ToolReloadStatus.Pending
    }

    private fun toolModels(enabled: Set<ToolId>): List<ToolUiModel> =
        definitions.map { ToolUiModel(it.id, it.description, it.id in enabled) }
}
