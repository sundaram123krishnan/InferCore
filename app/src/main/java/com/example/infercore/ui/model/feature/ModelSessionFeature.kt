package com.example.infercore.ui.model.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.DataResult
import com.example.infercore.ui.model.ModelError
import com.example.infercore.ui.util.ModelClassifier
import com.example.infercore.ui.util.resolveModelName
import com.example.infercore.domain.model.LocalModel
import com.example.infercore.domain.usecase.model.GetLocalModelsUseCase
import com.example.infercore.domain.usecase.model.LoadModelUseCase
import com.example.infercore.domain.usecase.model.ObserveInferenceStateUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


data class ModelSessionState(
    val modelPath: String = "",
    val backendType: BackendType = BackendType.LLAMA,
    val inferenceState: InferenceState = InferenceState.Idle,
    val inferenceMode: InferenceMode = InferenceMode.CHAT,
    val modelError: ModelError? = null,
    val localModels: List<LocalModel> = emptyList(),
)

class ModelSessionFeature(
    private val observeInferenceState: ObserveInferenceStateUseCase,
    private val getLocalModels: GetLocalModelsUseCase,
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
        observeInferenceState(scope)
        refreshLocalModels(scope)
    }

    fun updateModelPath(path: String) {
        _state.update { it.copy(modelPath = path, modelError = null) }
    }

    fun selectLocalModel(model: LocalModel, scope: CoroutineScope) {
        _state.update { it.copy(modelPath = model.path, modelError = null) }
        loadModel(scope)
    }

    fun refreshLocalModels(scope: CoroutineScope) {
        scope.launch(dispatchers.io) {
            val result = getLocalModels()
            withContext(dispatchers.main) {
                when (result) {
                    is DataResult.Success -> {
                        val models = result.value
                        _state.update { current ->
                            current.copy(localModels = models)
                        }
                    }

                    is DataResult.Failure -> {
                        logger.e("Failed to load local models: ${result.error.message}")
                        _state.update { current ->
                            current.copy(
                                localModels = emptyList(),
                                modelError = ModelError.DataFailed(result.error),
                            )
                        }
                    }
                }
            }
        }
    }

    fun updateBackendType(backendType: BackendType) {
        _state.update { it.copy(backendType = backendType) }
    }

    fun loadModel(scope: CoroutineScope) {
        val current = _state.value
        if (current.inferenceState is InferenceState.Loading || current.inferenceState is InferenceState.Switching) {
            return
        }
        if (current.modelPath.isBlank()) {
            _state.update { it.copy(modelError = ModelError.NoModelSelected) }
            return
        }

        _state.update { it.copy(modelError = null) }
        scope.launch(dispatchers.io) {
            val selectedModelName = resolveModelName(current.localModels, current.modelPath)
            val inferenceMode = ModelClassifier.resolveInferenceMode(selectedModelName)
            val enableDraftPrefill = !ModelClassifier.shouldDisableDraftPrefill(selectedModelName)
            _state.update { it.copy(inferenceMode = inferenceMode) }
            val result = loadModel(
                BackendConfig(
                    modelPath = current.modelPath,
                    backendType = current.backendType,
                    inferenceMode = inferenceMode,
                    enableDraftPrefill = enableDraftPrefill
                )
            )
            if (result is InferenceResult.Failure) {
                logger.e("Model load failed: ${result.error.message}")
                _state.update { it.copy(modelError = ModelError.InferenceFailed(result.error)) }
            }
        }
    }

    private fun observeInferenceState(scope: CoroutineScope) {
        scope.launch {
            observeInferenceState().collectLatest { inferenceState ->
                _state.update { current ->
                    val updatedMode = when (inferenceState) {
                        is InferenceState.Ready -> inferenceState.inferenceMode
                        is InferenceState.Switching -> (inferenceState.phase as? InferenceState.Ready)?.inferenceMode ?: current.inferenceMode
                        else -> current.inferenceMode
                    }
                    current.copy(inferenceState = inferenceState, inferenceMode = updatedMode)
                }
            }
        }
    }
}
