package com.example.infercore.nativebridge

import com.example.infercore.domain.inference.BackendType
import com.example.infercore.nativebridge.status.NativeStatus

interface NativeInferenceEngine {
    fun interface LoadStateCallback {
        fun onStateChanged(stateCode: Int, statusCode: Int)
    }

    interface GenerateCallback {
        fun onToken(token: String)
        fun onReasoning(text: String)
        fun onToolCall(name: String, argumentsJson: String, id: String)
    }

    fun loadBackend(
        path: String,
        backendType: BackendType,
        enableDraftPrefill: Boolean = true,
        systemSessionCachePath: String? = null,
        toolsJson: String? = null,
        projectorPath: String? = null,
        callback: LoadStateCallback? = null
    ): NativeStatus

    fun prefillDraft(prompt: String): NativeStatus

    fun generate(prompt: String, imageBytes: ByteArray? = null, callback: GenerateCallback): NativeStatus
    fun submitToolResult(toolName: String, toolCallId: String, result: String, callback: GenerateCallback): NativeStatus
    fun cancel(): NativeStatus
    fun unload(): NativeStatus
    fun saveSession(path: String): NativeStatus
    fun loadSession(path: String): NativeStatus
}
