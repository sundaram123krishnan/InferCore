package com.example.infercore.ui.model.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.DataResult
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
import java.io.File

data class ModelSessionState(
    val modelPath: String = "",
    val backendType: BackendType = BackendType.LLAMA,
    val inferenceState: InferenceState = InferenceState.Idle,
    val modelError: String? = null,
    val localModels: List<LocalModel> = emptyList()
)

class ModelSessionFeature(
    private val observeInferenceState: ObserveInferenceStateUseCase,
    private val getLocalModels: GetLocalModelsUseCase,
    private val loadModel: LoadModelUseCase,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger
) {
    companion object {
        private val TOOL_CALLING_MODEL_REGEX = Regex(
            pattern = "(function[_\\s-]*gemma|gemma[_\\s-]*mobile[_\\s-]*actions)",
            option = RegexOption.IGNORE_CASE
        )
        // separate handling for qwen3, the architecture is different from rest of the models
        private val QWEN35_MODEL_REGEX = Regex(
            pattern = "(qwen\\s*3\\s*[._-]?\\s*5|qwen35)",
            option = RegexOption.IGNORE_CASE
        )
    }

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
                            val resolvedPath = when {
                                current.modelPath.isNotBlank() -> current.modelPath
                                models.isEmpty() -> ""
                                else -> models.first().path
                            }
                            current.copy(localModels = models, modelPath = resolvedPath)
                        }
                    }

                    is DataResult.Failure -> {
                        logger.e("Failed to load local models: ${result.error.message}")
                        _state.update { current -> current.copy(localModels = emptyList()) }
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
        if (current.inferenceState is InferenceState.Loading) {
            return
        }
        if (current.modelPath.isBlank()) {
            _state.update { it.copy(modelError = "Model path is empty") }
            return
        }

        _state.update { it.copy(modelError = null) }
        scope.launch(dispatchers.io) {
            val selectedModelName = resolveSelectedModelName(current)
            val inferenceMode = resolveInferenceMode(selectedModelName)
            val enableDraftPrefill = !isQwen35Model(selectedModelName)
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
            }
        }
    }

    // TODO: Inference model detection shouldn't be based on model name, maybe add some toggle?
    private fun resolveInferenceMode(normalizedModelName: String): InferenceMode {
        return if (TOOL_CALLING_MODEL_REGEX.containsMatchIn(normalizedModelName)) {
            InferenceMode.TOOL_CALLING
        } else {
            InferenceMode.CHAT
        }
    }

    private fun isQwen35Model(normalizedModelName: String): Boolean {
        return QWEN35_MODEL_REGEX.containsMatchIn(normalizedModelName)
    }

    private fun resolveSelectedModelName(current: ModelSessionState): String {
        val selectedModelName =
            current.localModels.firstOrNull { it.path == current.modelPath }?.name
                ?: File(current.modelPath).nameWithoutExtension
        val trimmedName = selectedModelName.trim()
        return trimmedName.substringBeforeLast('.', trimmedName)
    }

    private fun observeInferenceState(scope: CoroutineScope) {
        scope.launch {
            observeInferenceState().collectLatest { inferenceState ->
                _state.update { it.copy(inferenceState = inferenceState) }
            }
        }
    }
}
