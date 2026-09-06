package com.example.infercore.data.rag

/**
 * Dot product of two vectors. Embedding vectors from [com.example.infercore.domain.rag.EmbeddingGateway]
 * are L2-normalised, so this is their cosine similarity.
 */
internal fun dotProduct(a: FloatArray, b: FloatArray): Float {
    var sum = 0f
    val n = if (a.size < b.size) a.size else b.size
    for (i in 0 until n) sum += a[i] * b[i]
    return sum
}
