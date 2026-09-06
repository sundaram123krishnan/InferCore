package com.example.infercore.domain.rag

/** Stable identifier for a document the user has added to their on-device corpus. */
@JvmInline
value class DocumentId(val value: String)

/** Stable identifier for a single retrievable passage within a document. */
@JvmInline
value class ChunkId(val value: String)
