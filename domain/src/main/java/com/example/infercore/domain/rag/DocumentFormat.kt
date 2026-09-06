package com.example.infercore.domain.rag

/**
 * Document types the RAG ingest pipeline understands, cheapest to parse first.
 *
 * [PLAIN_TEXT] and [MARKDOWN] are read as-is; [PDF] needs a text-extraction
 * backend (see the data layer). Anything else is rejected at pick time so the
 * user gets immediate feedback instead of a failed ingest.
 */
enum class DocumentFormat {
    PLAIN_TEXT,
    MARKDOWN,
    PDF;

    companion object {
        private val BY_EXTENSION: Map<String, DocumentFormat> = mapOf(
            "txt" to PLAIN_TEXT,
            "text" to PLAIN_TEXT,
            "log" to PLAIN_TEXT,
            "md" to MARKDOWN,
            "markdown" to MARKDOWN,
            "mdown" to MARKDOWN,
            "mkd" to MARKDOWN,
            "pdf" to PDF,
        )

        private val BY_MIME_TYPE: Map<String, DocumentFormat> = mapOf(
            "text/plain" to PLAIN_TEXT,
            "text/markdown" to MARKDOWN,
            "text/x-markdown" to MARKDOWN,
            "application/pdf" to PDF,
        )

        /** MIME types to hand the Storage Access Framework picker. */
        val PICKABLE_MIME_TYPES: List<String> = listOf("text/plain", "text/markdown", "application/pdf")

        fun fromExtension(extension: String?): DocumentFormat? =
            extension?.lowercase()?.substringAfterLast('.')?.trim()?.let(BY_EXTENSION::get)

        fun fromMimeType(mimeType: String?): DocumentFormat? =
            mimeType?.lowercase()?.substringBefore(';')?.trim()?.let(BY_MIME_TYPE::get)

        /** Best-effort resolution, trusting the declared MIME type over the file name. */
        fun resolve(mimeType: String?, fileName: String?): DocumentFormat? =
            fromMimeType(mimeType) ?: fromExtension(fileName)
    }
}
