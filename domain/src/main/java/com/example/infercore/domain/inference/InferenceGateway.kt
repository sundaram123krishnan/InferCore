package com.example.infercore.domain.inference

import kotlinx.coroutines.flow.StateFlow

interface InferenceGateway {
    val state: StateFlow<InferenceState>

    suspend fun load(config: BackendConfig): InferenceResult<Unit>

    suspend fun prefillDraft(prompt: String): InferenceResult<Unit>

    fun generateStream(prompt: String, imageBytes: ByteArray? = null): kotlinx.coroutines.flow.Flow<GenerationEvent>

    fun submitToolResult(
        toolName: String, toolCallId: String, result: String,
    ): kotlinx.coroutines.flow.Flow<GenerationEvent>

    suspend fun cancelGeneration(): InferenceResult<Unit>

    suspend fun unload(): InferenceResult<Unit>

    fun activeBackend(): BackendType?

    fun activeModelPath(): String?

    suspend fun saveSession(path: String): InferenceResult<Unit>

    suspend fun loadSession(path: String): InferenceResult<Unit>
}
