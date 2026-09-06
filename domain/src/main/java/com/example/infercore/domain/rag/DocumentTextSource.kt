package com.example.infercore.domain.rag

import java.io.IOException
import java.io.InputStream

/**
 * A file the user picked to ingest, abstracted away from Android's `Uri` /
 * `ContentResolver` (which stay in the data/app layer). The ingest pipeline
 * reads [openStream] at most once and treats the stream as owned — it closes it.
 */
interface DocumentTextSource {

    /** File name shown to the user and used as a fallback for [format]. */
    val displayName: String

    /** MIME type reported by the content provider, if any. */
    val declaredMimeType: String?

    /** Size in bytes if known, else `-1`. */
    val sizeBytes: Long

    /** Resolved from [declaredMimeType] then [displayName]; `null` if unsupported. */
    val format: DocumentFormat?
        get() = DocumentFormat.resolve(declaredMimeType, displayName)

    @Throws(IOException::class)
    fun openStream(): InputStream
}
