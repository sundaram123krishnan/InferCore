package com.example.infercore.ui.chat.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.usecase.chat.GenerateChatResponseUseCase
import com.example.infercore.domain.usecase.model.GetLocalModelsUseCase
import com.example.infercore.ui.util.ModelClassifier
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

class ChatGenerationFeature(
    private val inferenceGateway: InferenceGateway,
    private val generateChatResponse: GenerateChatResponseUseCase,
    private val getLocalModels: GetLocalModelsUseCase,
    private val dispatchers: DispatcherProvider,
    private val modelSwitcher: ChatModelSwitcher,
) {
    suspend fun generate(
        prompt: String, requiredMode: InferenceMode,
        onUpdate: (GenerationUpdate) -> Unit,
    ) {
        val loadedMode = inferenceGateway.activeInferenceMode() ?: InferenceMode.CHAT

        if (requiredMode == InferenceMode.TOOL_CALLING && loadedMode == InferenceMode.CHAT) {
            val localModels = getLocalModels().let {
                if (it is DataResult.Success) it.value else emptyList()
            }
            val toolModel = localModels.firstOrNull {
                ModelClassifier.resolveInferenceMode(it.name) == InferenceMode.TOOL_CALLING
            }

            if (toolModel == null) {
                // TODO: map error to backend status and show in UI, do not run the chat model without letting the user know
                runGeneration(prompt, InferenceMode.CHAT, onUpdate)
                return
            }

            val snapshot = modelSwitcher.snapshotAndSwitch(toolModel)
            runGeneration(prompt, InferenceMode.TOOL_CALLING, onUpdate)
            snapshot?.let { modelSwitcher.restoreSnapshot(it) }
        } else {
            runGeneration(prompt, loadedMode, onUpdate)
        }
    }

    suspend fun cancel() {
        inferenceGateway.cancelGeneration()
    }

    private suspend fun runGeneration(
        prompt: String, mode: InferenceMode,
        onUpdate: (GenerationUpdate) -> Unit,
    ) {
        withContext(dispatchers.io) {
            val mapper = GenerationEventMapper(mode)
            generateChatResponse(prompt).collectLatest { event ->
                val update = mapper.map(event) ?: return@collectLatest
                withContext(dispatchers.main) { onUpdate(update) }
            }
        }
    }
}
