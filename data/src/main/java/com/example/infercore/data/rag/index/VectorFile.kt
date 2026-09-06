package com.example.infercore.data.rag.index

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/**
 * Per-document vector matrix on disk: `[int32 count][int32 dim][float32 count*dim]`
 * big-endian (`DataOutputStream`). Written atomically (tmp + rename) alongside
 * the chunk metadata JSON so the two never diverge.
 */
internal object VectorFile {

    fun write(file: File, vectors: List<FloatArray>) {
        val dim = vectors.firstOrNull()?.size ?: 0
        require(vectors.all { it.size == dim }) { "ragged vector matrix" }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { out ->
            out.writeInt(vectors.size)
            out.writeInt(dim)
            for (vector in vectors) {
                for (value in vector) out.writeFloat(value)
            }
        }
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    /** Returns `dim to rows`; `(0, emptyList())` when the file is missing or unreadable. */
    fun read(file: File): Pair<Int, List<FloatArray>> {
        if (!file.isFile) return 0 to emptyList()
        return runCatching {
            DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
                val count = input.readInt()
                val dim = input.readInt()
                if (count < 0 || dim <= 0) return@use 0 to emptyList<FloatArray>()
                val rows = ArrayList<FloatArray>(count)
                repeat(count) {
                    val row = FloatArray(dim)
                    for (i in 0 until dim) row[i] = input.readFloat()
                    rows += row
                }
                dim to rows
            }
        }.getOrDefault(0 to emptyList())
    }

    fun delete(file: File) {
        file.delete()
    }
}
