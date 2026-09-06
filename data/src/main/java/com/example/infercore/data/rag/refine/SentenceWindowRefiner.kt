package com.example.infercore.data.rag.refine

import com.example.infercore.data.rag.dotProduct
import com.example.infercore.data.rag.text.sentenceSpans
import com.example.infercore.domain.rag.EmbeddingGateway
import com.example.infercore.domain.rag.EmbeddingTask
import com.example.infercore.domain.rag.RefinementConfig
import com.example.infercore.domain.rag.RetrievalRefiner
import com.example.infercore.domain.rag.RetrievedPassage
import com.example.infercore.domain.rag.ScoredChunk
import com.example.infercore.domain.rag.asPassage
import javax.inject.Inject

/**
 * Selective Content Reduction (MobileRAG). For each retrieved chunk:
 *  1. slice it into overlapping sentence windows;
 *  2. embed every window (one batched call across all chunks) and score against the query;
 *  3. keep the best window plus [RefinementConfig.contextExtensionSentences] each side;
 *  4. reorder chunks by their best-window score.
 *
 * Reuses the embedding model — no second scorer on the device — and shortens
 * the prompt. Disabled via [RefinementConfig.enabled] for the ablation, in
 * which case chunks pass through verbatim.
 */
internal class SentenceWindowRefiner @Inject constructor(
    private val embeddings: EmbeddingGateway,
) : RetrievalRefiner {

    private class Window(val chunkIndex: Int, val firstSentence: Int, val lastSentence: Int, val text: String)

    override suspend fun refine(
        queryText: String,
        queryEmbedding: FloatArray,
        chunks: List<ScoredChunk>,
        config: RefinementConfig,
    ): List<RetrievedPassage> {
        if (!config.enabled || chunks.isEmpty()) return chunks.map { it.asPassage() }

        val sentencesByChunk = chunks.map { sentenceSpans(it.chunk.text) }
        val windows = buildWindows(chunks, sentencesByChunk, config)
        if (windows.isEmpty()) return chunks.map { it.asPassage() }

        val windowVectors = runCatching {
            embeddings.embed(windows.map { it.text }, EmbeddingTask.RETRIEVAL_DOCUMENT)
        }.getOrElse { return chunks.map { it.asPassage() } }

        val bestWindow = HashMap<Int, Pair<Window, Float>>()
        windows.forEachIndexed { i, window ->
            val score = dotProduct(queryEmbedding, windowVectors[i])
            val current = bestWindow[window.chunkIndex]
            if (current == null || score > current.second) bestWindow[window.chunkIndex] = window to score
        }

        return chunks.indices
            .map { chunkIndex ->
                val best = bestWindow[chunkIndex]
                val passage = if (best == null) {
                    chunks[chunkIndex].asPassage()
                } else {
                    chunks[chunkIndex].asPassage(
                        expandToText(chunks[chunkIndex], sentencesByChunk[chunkIndex], best.first, config),
                    )
                }
                passage to (best?.second ?: chunks[chunkIndex].score)
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    private fun buildWindows(
        chunks: List<ScoredChunk>,
        sentencesByChunk: List<List<IntRange>>,
        config: RefinementConfig,
    ): List<Window> {
        val step = (config.sentencesPerWindow - config.windowOverlapSentences).coerceAtLeast(1)
        val windows = ArrayList<Window>()
        chunks.forEachIndexed { chunkIndex, scored ->
            val sentences = sentencesByChunk[chunkIndex]
            if (sentences.isEmpty()) {
                windows += Window(chunkIndex, 0, 0, scored.chunk.text)
                return@forEachIndexed
            }
            var start = 0
            while (start < sentences.size) {
                val end = minOf(start + config.sentencesPerWindow, sentences.size)
                val text = scored.chunk.text.substring(sentences[start].first, sentences[end - 1].last + 1)
                windows += Window(chunkIndex, start, end - 1, text)
                if (end >= sentences.size) break
                start += step
            }
        }
        return windows
    }

    private fun expandToText(
        scored: ScoredChunk,
        sentences: List<IntRange>,
        window: Window,
        config: RefinementConfig,
    ): String {
        if (sentences.isEmpty()) return scored.chunk.text
        val lo = (window.firstSentence - config.contextExtensionSentences).coerceAtLeast(0)
        val hi = (window.lastSentence + config.contextExtensionSentences).coerceAtMost(sentences.lastIndex)
        return scored.chunk.text.substring(sentences[lo].first, sentences[hi].last + 1).trim()
    }
}
