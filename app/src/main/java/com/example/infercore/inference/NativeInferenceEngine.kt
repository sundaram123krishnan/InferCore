package com.example.infercore.inference

import com.example.infercore.inference.status.BackendStatus

interface NativeInferenceEngine {
    fun loadBackend(path: String, backendType: BackendType): BackendStatus
    fun generate(prompt: String, callback: (String) -> Unit): EngineResult<Unit>
    fun unload(): EngineResult<Unit>
}
