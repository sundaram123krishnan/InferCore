package com.example.infercore.nativebridge

import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.nativebridge.status.NativeStatus

interface NativeInferenceEngine {
    fun loadBackend(path: String, backendType: BackendType, inferenceMode: InferenceMode): NativeStatus
    fun generate(prompt: String, callback: (String) -> Unit): NativeStatus
    fun cancel(): NativeStatus
    fun unload(): NativeStatus
}
