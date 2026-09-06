package com.example.infercore.data.rag.ingest

import com.example.infercore.domain.rag.DocumentTextSource
import java.security.MessageDigest

/**
 * SHA-256 of the raw bytes of [source], hex-encoded. Used to dedupe ingest:
 * re-adding a file whose content is already indexed returns the existing id.
 */
internal fun DocumentTextSource.contentHash(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    openStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
