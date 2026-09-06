package com.example.infercore.data.rag.extract

import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.domain.rag.DocumentTextExtractor
import com.example.infercore.domain.rag.DocumentTextSource
import com.example.infercore.domain.rag.ExtractedDocument
import com.example.infercore.domain.rag.UnsupportedDocumentFormatException
import javax.inject.Inject

/**
 * Routes a source to the extractor for its [DocumentTextSource.format]. This is
 * the [DocumentTextExtractor] the ingest pipeline depends on; adding a format
 * (DOCX, …) is one constructor parameter and one branch.
 */
internal class DocumentTextExtractors @Inject constructor(
    private val plainText: PlainTextExtractor,
    private val markdown: MarkdownExtractor,
    private val pdf: PdfDocumentExtractor,
) : DocumentTextExtractor {

    override val supportedFormats: Set<DocumentFormat> = DocumentFormat.entries.toSet()

    override suspend fun extract(source: DocumentTextSource): ExtractedDocument =
        when (source.format) {
            DocumentFormat.PLAIN_TEXT -> plainText
            DocumentFormat.MARKDOWN -> markdown
            DocumentFormat.PDF -> pdf
            null -> throw UnsupportedDocumentFormatException(null)
        }.extract(source)
}
