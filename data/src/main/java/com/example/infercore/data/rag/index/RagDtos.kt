package com.example.infercore.data.rag.index

import com.example.infercore.domain.rag.ChunkId
import com.example.infercore.domain.rag.DocumentChunk
import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.domain.rag.DocumentId
import com.example.infercore.domain.rag.IngestFailure
import com.example.infercore.domain.rag.RagDocument
import kotlinx.serialization.Serializable

@Serializable
internal data class RagDocumentDto(
    val id: String,
    val title: String,
    val format: String,
    val sizeBytes: Long,
    val chunkCount: Int,
    val addedAtEpochMs: Long,
    val contentHash: String,
    val ingest: IngestStateDto,
)

@Serializable
internal data class IngestStateDto(
    val kind: String,
    val embedded: Int = 0,
    val total: Int = 0,
    val failureReason: String? = null,
    val failureDetail: String? = null,
)

@Serializable
internal data class ChunkRecordDto(
    val id: String,
    val ordinal: Int,
    val text: String,
    val charStart: Int,
    val charEnd: Int,
    val heading: String? = null,
)

/** The `<documentId>.json` sidecar; vectors for these chunks live in `<documentId>.vec`. */
@Serializable
internal data class ChunkFileDto(
    val documentId: String,
    val documentTitle: String,
    val dimension: Int,
    val chunks: List<ChunkRecordDto>,
)

// ── mapping ──────────────────────────────────────────────────────────────────

internal fun RagDocument.toDto(contentHash: String): RagDocumentDto = RagDocumentDto(
    id = id.value,
    title = title,
    format = format.name,
    sizeBytes = sizeBytes,
    chunkCount = chunkCount,
    addedAtEpochMs = addedAtEpochMs,
    contentHash = contentHash,
    ingest = ingest.toDto(),
)

internal fun RagDocumentDto.toDomain(): RagDocument = RagDocument(
    id = DocumentId(id),
    title = title,
    format = runCatching { DocumentFormat.valueOf(format) }.getOrDefault(DocumentFormat.PLAIN_TEXT),
    sizeBytes = sizeBytes,
    chunkCount = chunkCount,
    addedAtEpochMs = addedAtEpochMs,
    ingest = ingest.toDomain(),
)

internal fun IngestStateDto.toDomain(): DocumentIngestState = when (kind) {
    "queued" -> DocumentIngestState.Queued
    "extracting" -> DocumentIngestState.ExtractingText
    "chunking" -> DocumentIngestState.Chunking
    "embedding" -> DocumentIngestState.Embedding(embedded, total)
    "indexing" -> DocumentIngestState.Indexing
    "ready" -> DocumentIngestState.Ready
    "failed" -> DocumentIngestState.Failed(
        reason = runCatching { IngestFailure.valueOf(failureReason ?: "") }.getOrDefault(IngestFailure.UNKNOWN),
        detail = failureDetail,
    )
    else -> DocumentIngestState.Queued
}

internal fun DocumentIngestState.toDto(): IngestStateDto = when (this) {
    DocumentIngestState.Queued -> IngestStateDto("queued")
    DocumentIngestState.ExtractingText -> IngestStateDto("extracting")
    DocumentIngestState.Chunking -> IngestStateDto("chunking")
    is DocumentIngestState.Embedding -> IngestStateDto("embedding", embedded = embedded, total = total)
    DocumentIngestState.Indexing -> IngestStateDto("indexing")
    DocumentIngestState.Ready -> IngestStateDto("ready")
    is DocumentIngestState.Failed -> IngestStateDto("failed", failureReason = reason.name, failureDetail = detail)
}

internal fun ChunkRecordDto.toDomain(documentId: DocumentId, documentTitle: String): DocumentChunk = DocumentChunk(
    id = ChunkId(id),
    documentId = documentId,
    documentTitle = documentTitle,
    ordinal = ordinal,
    text = text,
    charStart = charStart,
    charEnd = charEnd,
    heading = heading,
)

internal fun DocumentChunk.toRecordDto(): ChunkRecordDto = ChunkRecordDto(
    id = id.value,
    ordinal = ordinal,
    text = text,
    charStart = charStart,
    charEnd = charEnd,
    heading = heading,
)
