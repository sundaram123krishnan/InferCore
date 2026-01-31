package com.example.infercore.inference

import com.example.infercore.inference.status.BackendStatus

class InferenceEngine : NativeInferenceEngine {
    companion object {
        init {
            System.loadLibrary("infercore")
        }
    }

    fun interface GenerateCallback {
        fun onToken(token: String)
    }

    override fun loadBackend(path: String, backendType: BackendType): BackendStatus {
        val statusCode = loadBackendNative(path, backendType.id)
        return BackendStatus.fromCode(statusCode)
    }

    override fun generate(prompt: String, callback: (String) -> Unit): EngineResult<Unit> {
        return try {
            val listener = GenerateCallback { token -> callback(token) }
            generateResponseNative(prompt, listener)
            EngineResult.Success(Unit)
        } catch (throwable: Throwable) {
            EngineResult.Failure(InferenceError.ExceptionFailure(throwable))
        }
    }

    override fun unload(): EngineResult<Unit> {
        return try {
            unloadNative()
            EngineResult.Success(Unit)
        } catch (throwable: Throwable) {
            EngineResult.Failure(InferenceError.ExceptionFailure(throwable))
        }
    }

    private external fun loadBackendNative(path: String, backendId: Int): Int
    private external fun generateResponseNative(prompt: String, callback: GenerateCallback)
    private external fun unloadNative()
}