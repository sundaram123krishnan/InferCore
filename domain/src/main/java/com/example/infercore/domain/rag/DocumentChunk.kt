package com.example.infercore.domain.rag

/**
 * One retrievable passage of a document.
 *
 * [ordinal] is the 0-based position in reading order. [charStart]/[charEnd]
 * index into the document's extracted plain text so the UI can show provenance
 * and open the source at the right place. Adjacent chunks overlap by roughly
 * [ChunkingConfig.overlapTokens] worth of text. [documentTitle] is denormalised
 * onto the chunk so retrieval can build citations without a second lookup.
 */
data class DocumentChunk(
    val id: ChunkId,
    val documentId: DocumentId,
    val documentTitle: String,
    val ordinal: Int,
    val text: String,
    val charStart: Int,
    val charEnd: Int,
    /** Heading path this chunk sits under, e.g. `"Setup > Building"`, when known. */
    val heading: String? = null,
)

/** Human-readable location of a chunk within its document, for citations. */
val DocumentChunk.locationLabel: String
    get() = heading?.takeIf { it.isNotBlank() } ?: "Part ${ordinal + 1}"
