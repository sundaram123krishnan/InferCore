package com.example.infercore.nativebridge

import com.example.infercore.nativebridge.status.NativeStatus

/**
 * JNI implementation of [NativeEmbeddingEngine]. Shares `libinfercore.so` with
 * [JniInferenceEngine]; the native side keeps the embedding model in its own
 * registry / `llama_context`, separate from the chat engine.
 */
class JniEmbeddingEngine : NativeEmbeddingEngine {

    companion object {
        init {
            System.loadLibrary("infercore")
        }
    }

    override fun loadModel(path: String, outputDim: Int, threads: Int): NativeStatus =
        runCatching { NativeStatus.fromCode(loadEmbeddingModelNative(path, outputDim, threads)) }
            .getOrDefault(NativeStatus.ERROR_JNI_EXCEPTION)

    override fun embed(texts: Array<String>, taskPrefix: String): FloatArray =
        runCatching { embedNative(texts, taskPrefix) }.getOrDefault(FloatArray(0))

    override fun dimension(): Int =
        runCatching { embeddingDimensionNative() }.getOrDefault(0)

    override fun isReady(): Boolean =
        runCatching { isEmbeddingReadyNative() }.getOrDefault(false)

    override fun unload(): NativeStatus =
        runCatching { NativeStatus.fromCode(unloadEmbeddingModelNative()) }
            .getOrDefault(NativeStatus.ERROR_JNI_EXCEPTION)

    private external fun loadEmbeddingModelNative(path: String, outputDim: Int, threads: Int): Int
    private external fun embedNative(texts: Array<String>, taskPrefix: String): FloatArray
    private external fun embeddingDimensionNative(): Int
    private external fun isEmbeddingReadyNative(): Boolean
    private external fun unloadEmbeddingModelNative(): Int
}
