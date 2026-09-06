package com.example.infercore.nativebridge

import com.example.infercore.nativebridge.status.NativeStatus

/**
 * Raw JNI surface for the on-device embedding model (EmbeddingGemma). Mirrors
 * [NativeInferenceEngine] but for the encoder path. Callers must serialise
 * access — see [NativeEmbeddingGateway].
 */
interface NativeEmbeddingEngine {

    /**
     * @param outputDim Matryoshka truncation target; `<= 0` keeps the native dimension.
     * @param threads encode threads (compute-bound; more helps, unlike decode).
     */
    fun loadModel(path: String, outputDim: Int, threads: Int): NativeStatus

    /**
     * Embed every string, each prefixed with [taskPrefix]. Returns a flat
     * `texts.size * dimension()` array (row-major, L2-normalised), or an empty
     * array on failure.
     */
    fun embed(texts: Array<String>, taskPrefix: String): FloatArray

    /** Effective (possibly truncated) output dimension; `0` until a model is loaded. */
    fun dimension(): Int

    fun isReady(): Boolean

    fun unload(): NativeStatus
}
