package com.example.infercore.data.model.transport

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

private const val BUFFER_BYTES = 64 * 1024
private const val EMIT_INTERVAL_MS = 150L

internal data class TransferProgress(
    val bytesDone: Long,
    val totalBytes: Long,
    val mbps: Double,
)

internal suspend fun streamToFile(
    input: InputStream, dest: File, totalBytes: Long, startOffset: Long = 0,
    onProgress: suspend (TransferProgress) -> Unit,
): Long {
    val buffer = ByteArray(BUFFER_BYTES)
    var bytesDone = startOffset
    var lastEmitMs = System.currentTimeMillis()
    var lastEmitBytes = bytesDone
    FileOutputStream(dest, startOffset > 0).use { output ->
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            bytesDone += read

            val now = System.currentTimeMillis()
            val elapsed = now - lastEmitMs
            if (elapsed >= EMIT_INTERVAL_MS) {
                val deltaBytes = bytesDone - lastEmitBytes
                val mbps = (deltaBytes.toDouble() / 1_048_576.0) / (elapsed / 1000.0)
                onProgress(TransferProgress(bytesDone, totalBytes, mbps))
                lastEmitMs = now
                lastEmitBytes = bytesDone
            }
        }
        output.flush()
    }
    onProgress(TransferProgress(bytesDone, totalBytes, 0.0))
    return bytesDone
}
