package com.example.infercore.data.rag.extract

import com.example.infercore.data.rag.text.normalizeExtractedText
import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.domain.rag.DocumentTextExtractor
import com.example.infercore.domain.rag.DocumentTextSource
import com.example.infercore.domain.rag.ExtractedDocument
import com.example.infercore.domain.rag.NoExtractableTextException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Reads a UTF-8 text file as-is. No structure recovery. */
internal class PlainTextExtractor @Inject constructor() : DocumentTextExtractor {

    override val supportedFormats = setOf(DocumentFormat.PLAIN_TEXT)

    override suspend fun extract(source: DocumentTextSource): ExtractedDocument =
        withContext(Dispatchers.IO) {
            val raw = source.openStream()
                .use { it.bufferedReader(Charsets.UTF_8).readText() }
                .normalizeExtractedText()
            if (raw.isBlank()) throw NoExtractableTextException("${source.displayName} is empty")
            ExtractedDocument(
                title = source.displayName.titleFromFileName(),
                format = DocumentFormat.PLAIN_TEXT,
                text = raw,
            )
        }
}

/** Drop the extension and tidy separators for a display title. */
internal fun String.titleFromFileName(): String =
    substringAfterLast('/')
        .substringBeforeLast('.')
        .replace('_', ' ')
        .replace('-', ' ')
        .trim()
        .ifBlank { this }
