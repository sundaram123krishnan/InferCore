package com.example.infercore.domain.rag

/**
 * Turns a raw [DocumentTextSource] into an [ExtractedDocument]. The data layer
 * provides one implementation per [DocumentFormat] plus a dispatcher that
 * routes by [DocumentTextSource.format].
 */
interface DocumentTextExtractor {

    /** Formats this extractor can handle. */
    val supportedFormats: Set<DocumentFormat>

    /**
     * @throws UnsupportedDocumentFormatException if the source's format is not in [supportedFormats].
     * @throws NoExtractableTextException if the file parsed but yielded no usable text.
     * @throws java.io.IOException if the source could not be read.
     */
    suspend fun extract(source: DocumentTextSource): ExtractedDocument
}

class UnsupportedDocumentFormatException(val format: DocumentFormat?) :
    Exception("Unsupported document format: $format")

class NoExtractableTextException(message: String = "No extractable text in document") :
    Exception(message)
