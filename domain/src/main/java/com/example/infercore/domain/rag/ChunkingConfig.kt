package com.example.infercore.domain.rag

/**
 * Sliding-window chunking parameters.
 *
 * Defaults follow the on-device RAG literature (Pocket RAG: ~300-token windows,
 * ~50-token overlap). Token counts are approximated by characters via
 * [charsPerToken] unless a real tokenizer is wired into the chunker.
 *
 * The window advances by `targetTokens - overlapTokens` each step, so adjacent
 * chunks share [overlapTokens] worth of text and a sentence on a boundary still
 * appears whole in at least one chunk.
 */
data class ChunkingConfig(
    val targetTokens: Int = 300,
    val overlapTokens: Int = 50,
    val minTokens: Int = 24,
    val charsPerToken: Int = 4,
    /** Prefer to cut at Markdown headings / blank lines / sentence ends over hard offsets. */
    val preferStructuralBoundaries: Boolean = true,
) {
    init {
        require(targetTokens > 0) { "targetTokens must be > 0" }
        require(overlapTokens in 0 until targetTokens) {
            "overlapTokens must be in 0 until targetTokens (was $overlapTokens / $targetTokens)"
        }
        require(minTokens in 0..targetTokens) { "minTokens must be in 0..targetTokens" }
        require(charsPerToken > 0) { "charsPerToken must be > 0" }
    }

    val targetChars: Int get() = targetTokens * charsPerToken
    val overlapChars: Int get() = overlapTokens * charsPerToken
    val minChars: Int get() = minTokens * charsPerToken
    val strideChars: Int get() = (targetTokens - overlapTokens) * charsPerToken
}
