package com.example.infercore.inference

import com.example.infercore.core.logging.AndroidLogger
import com.example.infercore.core.logging.Logger

class InferenceManager(
    private val engine: NativeInferenceEngine = InferenceEngine(),
    private val logger: Logger = AndroidLogger("InferenceManager")
) {
    private var currentBackend: BackendType? = null
    private var isLoaded: Boolean = false

    fun loadBackend(path: String, backendType: BackendType): EngineResult<Unit> {
        logger.i("Loading ${backendType.displayName} backend from $path")
        val status = engine.loadBackend(path, backendType)
        return if (status.isSuccess()) {
            currentBackend = backendType
            isLoaded = true
            EngineResult.Success(Unit)
        } else {
            isLoaded = false
            EngineResult.Failure(InferenceError.NativeFailure(status))
        }
    }

    fun generate(prompt: String, onToken: (String) -> Unit): EngineResult<Unit> {
        if (!isLoaded) {
            return EngineResult.Failure(InferenceError.NotInitialized)
        }
        return engine.generate(prompt, onToken)
    }

    fun unload(): EngineResult<Unit> {
        if (!isLoaded) {
            return EngineResult.Success(Unit)
        }
        val result = engine.unload()
        if (result is EngineResult.Success) {
            isLoaded = false
            currentBackend = null
        }
        return result
    }

    fun switchBackend(path: String, backendType: BackendType): EngineResult<Unit> {
        val unloadResult = unload()
        if (unloadResult is EngineResult.Failure) {
            return unloadResult
        }
        return loadBackend(path, backendType)
    }

    fun activeBackend(): BackendType? = currentBackend

    fun isReady(): Boolean = isLoaded
}
