package com.example.infercore.domain.inference

import kotlinx.coroutines.flow.StateFlow

interface InferenceGateway {
    val state: StateFlow<InferenceState>

    suspend fun load(config: BackendConfig): InferenceResult<Unit>

    suspend fun prefillDraft(prompt: String): InferenceResult<Unit>

    fun generateStream(prompt: String): kotlinx.coroutines.flow.Flow<GenerationEvent>

    suspend fun cancelGeneration(): InferenceResult<Unit>

    suspend fun unload(): InferenceResult<Unit>

    fun notifySwitching()

    fun activeBackend(): BackendType?

    fun activeInferenceMode(): InferenceMode?

    fun activeModelPath(): String?

    suspend fun saveSession(path: String): InferenceResult<Unit>

    suspend fun loadSession(path: String): InferenceResult<Unit>
}
