package com.example.infercore.ui.model.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.DownloadPart
import com.example.infercore.domain.model.InstalledModel
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.tools.ToolId
import com.example.infercore.domain.usecase.model.LoadModelUseCase
import com.example.infercore.domain.usecase.model.ObserveInferenceStateUseCase
import com.example.infercore.tools.ToolSelectionStore
import com.example.infercore.ui.model.ModelError
import com.example.infercore.ui.util.ModelClassifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ModelSessionState(
    val loadedModel: ModelInfo? = null,
    val backendType: BackendType = BackendType.LLAMA,
    val inferenceState: InferenceState = InferenceState.Idle,
    val modelError: ModelError? = null,
) {
    val modelPath: String get() = loadedModel?.localPath.orEmpty()
}

class ModelSessionFeature(
    private val observeInferenceState: ObserveInferenceStateUseCase,
    private val loadModel: LoadModelUseCase,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
    private val toolSelectionStore: ToolSelectionStore,
    private val toolsJsonFor: (Set<ToolId>) -> String,
) {
    private val _state = MutableStateFlow(ModelSessionState())
    val state: StateFlow<ModelSessionState> = _state.asStateFlow()

    private var isBound: Boolean = false

    fun bind(scope: CoroutineScope) {
        if (isBound) return
        isBound = true
        scope.launch {
            observeInferenceState().collectLatest { inferenceState ->
                if (inferenceState is InferenceState.Idle) toolSelectionStore.markUnloaded()
                _state.update { current ->
                    current.copy(
                        inferenceState = inferenceState,
                        loadedModel = if (inferenceState is InferenceState.Idle) null else current.loadedModel,
                    )
                }
            }
        }
    }

    fun selectModel(model: InstalledModel.Chat, scope: CoroutineScope) {
        if (model.localPath.isNullOrBlank()) {
            _state.update { it.copy(modelError = ModelError.NoModelSelected) }
            return
        }
        _state.update { it.copy(loadedModel = model.info, modelError = null) }
        load(model.info, scope)
    }

    fun reload(scope: CoroutineScope) {
        val model = _state.value.loadedModel ?: return
        if (_state.value.inferenceState !is InferenceState.Ready) return
        load(model, scope)
    }

    private fun load(model: ModelInfo, scope: CoroutineScope) {
        val current = _state.value
        if (current.inferenceState is InferenceState.Loading) return

        scope.launch(dispatchers.io) {
            val selection = toolSelectionStore.current()
            val enableDraftPrefill = !ModelClassifier.shouldDisableDraftPrefill(model.fileName)
            val result = loadModel(
                BackendConfig(
                    modelPath = model.localPath!!,
                    backendType = current.backendType,
                    enableDraftPrefill = enableDraftPrefill,
                    toolsJson = toolsJsonFor(selection).ifBlank { null },
                    projectorPath = model.auxiliaryPaths[DownloadPart.Projector],
                ),
            )
            if (result is InferenceResult.Failure) {
                logger.e("Model load failed: ${result.error.message}")
                _state.update { it.copy(modelError = ModelError.InferenceFailed(result.error)) }
            } else {
                toolSelectionStore.markApplied(selection)
            }
        }
    }
}
