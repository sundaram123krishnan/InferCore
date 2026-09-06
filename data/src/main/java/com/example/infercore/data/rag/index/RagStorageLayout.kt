package com.example.infercore.data.rag.index

import android.content.Context
import com.example.infercore.domain.rag.DocumentId
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-disk layout for the RAG corpus, mirroring `data/model/storage`'s file-store
 * idiom rather than pulling in a database. One JSON manifest for the library,
 * and a `.json` + `.vec` pair per document so adding or removing a document
 * touches only its own files — never a full rewrite.
 */
@Singleton
internal class RagStorageLayout @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    val ragDir: File by lazy { File(context.filesDir, "rag").apply { mkdirs() } }

    val documentsFile: File get() = File(ragDir, "documents.json")

    val chunksDir: File by lazy { File(ragDir, "chunks").apply { mkdirs() } }

    val snapshotsDir: File by lazy { File(ragDir, "kv").apply { mkdirs() } }

    fun chunkMetaFile(id: DocumentId): File = File(chunksDir, "${id.value}.json")

    fun chunkVectorFile(id: DocumentId): File = File(chunksDir, "${id.value}.vec")
}
