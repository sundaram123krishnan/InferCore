package com.example.infercore.domain.rag

import kotlinx.coroutines.flow.StateFlow

/**
 * Which side of the retrieval pair a text is being embedded for. Instruction-
 * tuned embedders (EmbeddingGemma included) prepend a different task prompt to
 * documents vs. queries; the data layer maps these to the model's prompt names.
 */
enum class EmbeddingTask {
    RETRIEVAL_DOCUMENT,
    RETRIEVAL_QUERY,
}

/**
 * On-device text embedding, backed by a dedicated small model (EmbeddingGemma)
 * running through the native engine.
 *
 * Deliberately separate from `InferenceGateway`: the chat model and the
 * embedding model are different engines that can be resident at the same time,
 * and retrieval must not stall on the generation lock.
 *
 * Returned vectors are L2-normalised and exactly [dimension] long, so callers
 * can score with a plain dot product.
 */
interface EmbeddingGateway {

    /** Output dimension after Matryoshka truncation (e.g. 256). Meaningful once [isReady] is true. */
    val dimension: Int

    /** Emits `true` while an embedding model is loaded and [embed] will succeed. */
    val isReady: StateFlow<Boolean>

    /**
     * Embed [texts] in a single batch, one vector per input in the same order.
     *
     * @throws EmbeddingUnavailableException if no embedding model is loaded.
     */
    suspend fun embed(texts: List<String>, task: EmbeddingTask): List<FloatArray>
}

/** A single text convenience wrapper around [EmbeddingGateway.embed]. */
suspend fun EmbeddingGateway.embedOne(text: String, task: EmbeddingTask): FloatArray =
    embed(listOf(text), task).first()

class EmbeddingUnavailableException(
    message: String = "No embedding model is loaded",
) : Exception(message)
