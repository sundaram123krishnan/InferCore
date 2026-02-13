package com.example.infercore.nativebridge

import com.example.infercore.domain.inference.BackendType
import com.example.infercore.nativebridge.status.NativeStatus

class JniInferenceEngine : NativeInferenceEngine {
    companion object {
        init {
            System.loadLibrary("infercore")
        }
    }

    fun interface GenerateCallback {
        fun onToken(token: String)
    }

    override fun loadBackend(path: String, backendType: BackendType): NativeStatus {
        val statusCode = loadBackendNative(path, backendType.id)
        return NativeStatus.fromCode(statusCode)
    }

    override fun generate(prompt: String, callback: (String) -> Unit): NativeStatus {
        return try {
            val listener = GenerateCallback { token -> callback(token) }
            val statusCode = generateResponseNative(prompt, listener)
            NativeStatus.fromCode(statusCode)
        } catch (_: Throwable) {
            NativeStatus.ERROR_UNKNOWN
        }
    }

    override fun unload(): NativeStatus {
        return try {
            val statusCode = unloadNative()
            NativeStatus.fromCode(statusCode)
        } catch (_: Throwable) {
            NativeStatus.ERROR_UNKNOWN
        }
    }

    private external fun loadBackendNative(path: String, backendId: Int): Int
    private external fun generateResponseNative(prompt: String, callback: GenerateCallback): Int
    private external fun cancelNative(): Int
    private external fun unloadNative(): Int

    override fun cancel(): NativeStatus {
        return try {
            NativeStatus.fromCode(cancelNative())
        } catch (_: Throwable) {
            NativeStatus.ERROR_UNKNOWN
        }
    }
}
