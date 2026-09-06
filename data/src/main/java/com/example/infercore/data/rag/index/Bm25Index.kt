package com.example.infercore.data.rag.index

import com.example.infercore.domain.rag.ChunkId
import com.example.infercore.domain.rag.DocumentChunk
import com.example.infercore.domain.rag.DocumentId
import kotlin.math.ln

private val TOKEN_SPLIT = Regex("[^\\p{L}\\p{Nd}]+")

internal fun lexicalTokens(text: String): List<String> =
    text.lowercase().split(TOKEN_SPLIT).filter { it.length >= 2 }

/**
 * In-memory BM25 over chunk text. Small enough to rebuild from the corpus on
 * first search (a personal corpus is hundreds–low-thousands of chunks) and
 * updated incrementally as documents are added or removed. Not thread-safe —
 * [InMemoryDocumentIndex] owns the lock.
 */
internal class Bm25Index(
    private val k1: Float = 1.2f,
    private val b: Float = 0.75f,
) {
    private class Entry(val documentId: DocumentId, val length: Int, val termFrequencies: Map<String, Int>)

    private val entries = LinkedHashMap<ChunkId, Entry>()
    private val documentFrequency = HashMap<String, Int>()
    private var totalLength = 0L

    val size: Int get() = entries.size

    fun clear() {
        entries.clear()
        documentFrequency.clear()
        totalLength = 0L
    }

    fun add(chunks: List<DocumentChunk>) {
        for (chunk in chunks) {
            if (entries.containsKey(chunk.id)) continue
            val tokens = lexicalTokens(chunk.text)
            val tf = tokens.groupingBy { it }.eachCount()
            entries[chunk.id] = Entry(chunk.documentId, tokens.size, tf)
            totalLength += tokens.size
            for (term in tf.keys) documentFrequency.merge(term, 1, Int::plus)
        }
    }

    fun removeDocument(documentId: DocumentId) {
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next().value
            if (entry.documentId != documentId) continue
            totalLength -= entry.length
            for (term in entry.termFrequencies.keys) {
                val next = (documentFrequency[term] ?: 1) - 1
                if (next <= 0) documentFrequency.remove(term) else documentFrequency[term] = next
            }
            iterator.remove()
        }
    }

    /** Highest-scoring chunk ids for [queryTerms], score descending, at most [limit]. */
    fun topChunks(queryTerms: List<String>, limit: Int): List<Pair<ChunkId, Float>> {
        if (entries.isEmpty() || queryTerms.isEmpty() || limit <= 0) return emptyList()
        val n = entries.size
        val avgLength = if (n == 0) 0f else totalLength.toFloat() / n
        val idf = queryTerms.distinct().associateWith { term ->
            val df = documentFrequency[term] ?: 0
            ln(1f + (n - df + 0.5f) / (df + 0.5f))
        }

        return entries.entries
            .map { (id, entry) ->
                var score = 0f
                for (term in queryTerms) {
                    val tf = entry.termFrequencies[term] ?: continue
                    val weight = idf[term] ?: continue
                    val denominator = tf + k1 * (1f - b + b * (entry.length / avgLength.coerceAtLeast(1f)))
                    score += weight * (tf * (k1 + 1f)) / denominator
                }
                id to score
            }
            .filter { it.second > 0f }
            .sortedByDescending { it.second }
            .take(limit)
    }
}
