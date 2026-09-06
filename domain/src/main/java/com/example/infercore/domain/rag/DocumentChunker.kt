package com.example.infercore.domain.rag

/**
 * A chunk before it has been assigned a [ChunkId] or embedded — the chunker's
 * output. [ordinal] is 0-based reading order; [charStart]/[charEnd] index into
 * [ExtractedDocument.text].
 */
data class ChunkDraft(
    val ordinal: Int,
    val text: String,
    val charStart: Int,
    val charEnd: Int,
    val heading: String? = null,
)

/**
 * Splits an [ExtractedDocument] into overlapping passages. Implementations are
 * pure and deterministic so re-ingesting an unchanged file is a no-op.
 */
interface DocumentChunker {
    fun chunk(document: ExtractedDocument, config: ChunkingConfig = ChunkingConfig()): List<ChunkDraft>
}
