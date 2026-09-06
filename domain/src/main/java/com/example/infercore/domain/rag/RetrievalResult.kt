package com.example.infercore.domain.rag

/**
 * Final retrieval output handed to the chat model as a `search_documents` tool
 * result and used to render the answer's citations.
 */
data class RetrievalResult(
    val queryText: String,
    val passages: List<RetrievedPassage>,
) {
    val isEmpty: Boolean get() = passages.isEmpty()
}

/**
 * One passage returned to the model. [text] is the content actually sent to the
 * model — possibly SCR-compressed and shorter than the original chunk.
 * [sourceTitle] + [locationLabel] drive the inline citation and the Sources
 * footer; [chunkId] lets the UI open the document at this passage.
 */
data class RetrievedPassage(
    val documentId: DocumentId,
    val chunkId: ChunkId,
    val sourceTitle: String,
    val locationLabel: String,
    val text: String,
    val score: Float,
)

/** Present a retrieved chunk verbatim (no SCR compression). */
fun ScoredChunk.asPassage(text: String = chunk.text): RetrievedPassage = RetrievedPassage(
    documentId = chunk.documentId,
    chunkId = chunk.id,
    sourceTitle = chunk.documentTitle,
    locationLabel = chunk.locationLabel,
    text = text,
    score = score,
)
