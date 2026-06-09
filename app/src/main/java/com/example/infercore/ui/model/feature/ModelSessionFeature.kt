package com.example.infercore.ui.model.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.usecase.model.LoadModelUseCase
import com.example.infercore.domain.usecase.model.ObserveInferenceStateUseCase
import com.example.infercore.ui.model.ModelError
import com.example.infercore.ui.util.ModelClassifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// TEMP: demo tool schemas attached to every model so tool calling can be exercised in-place.
// To be replaced by ToolRegistry.openAiToolsJson() in Phase 4.
private val DEMO_TOOLS_JSON = """
    [{"type":"function","function":{"name":"get_current_time","description":"Get the current time in a given timezone","parameters":{"type":"object","properties":{"timezone":{"type":"string","description":"IANA timezone, e.g. America/New_York"}},"required":["timezone"]}}},
     {"type":"function","function":{"name":"calculator","description":"Evaluate a basic arithmetic expression","parameters":{"type":"object","properties":{"expression":{"type":"string","description":"e.g. 13 * 7"}},"required":["expression"]}}}]
""".trimIndent()

data class ModelSessionState(
    val modelPath: String = "",
    val backendType: BackendType = BackendType.LLAMA,
    val inferenceState: InferenceState = InferenceState.Idle,
    val modelError: ModelError? = null,
)

class ModelSessionFeature(
    private val observeInferenceState: ObserveInferenceStateUseCase,
    private val loadModel: LoadModelUseCase,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger
) {
    private val _state = MutableStateFlow(ModelSessionState())
    val state: StateFlow<ModelSessionState> = _state.asStateFlow()

    private var isBound: Boolean = false

    fun bind(scope: CoroutineScope) {
        if (isBound) return
        isBound = true
        scope.launch {
            observeInferenceState().collectLatest { inferenceState ->
                _state.update { current ->
                    val clearedPath =
                        if (inferenceState is InferenceState.Idle) "" else current.modelPath
                    current.copy(
                        inferenceState = inferenceState,
                        modelPath = clearedPath
                    )
                }
            }
        }
    }

    fun selectModel(model: ModelInfo, scope: CoroutineScope) {
        val path = model.localPath
        if (path.isNullOrBlank()) {
            _state.update { it.copy(modelError = ModelError.NoModelSelected) }
            return
        }
        _state.update { it.copy(modelPath = path, modelError = null) }
        load(model, scope)
    }

    private fun load(model: ModelInfo, scope: CoroutineScope) {
        val current = _state.value
        if (current.inferenceState is InferenceState.Loading || current.inferenceState is InferenceState.Switching) return

        scope.launch(dispatchers.io) {
            val enableDraftPrefill = !ModelClassifier.shouldDisableDraftPrefill(model.fileName)
            val result = loadModel(
                BackendConfig(
                    modelPath = model.localPath!!,
                    backendType = current.backendType,
                    enableDraftPrefill = enableDraftPrefill,
                    toolsJson = DEMO_TOOLS_JSON,
                ),
            )
            if (result is InferenceResult.Failure) {
                logger.e("Model load failed: ${result.error.message}")
                _state.update { it.copy(modelError = ModelError.InferenceFailed(result.error)) }
            }
        }
    }
}
