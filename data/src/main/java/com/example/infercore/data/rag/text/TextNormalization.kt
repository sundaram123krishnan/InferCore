package com.example.infercore.data.rag.text

private const val BYTE_ORDER_MARK = "\uFEFF"
private val TRAILING_WS_BEFORE_NEWLINE = Regex("[ \t]+\n")
private val BLANK_LINE_RUN = Regex("\n{3,}")

/**
 * Canonicalise raw extracted text before chunking: strip a UTF-8 BOM, unify
 * line endings to `\n`, drop trailing spaces, and collapse runs of blank lines
 * to a single blank line. Character offsets after this point are the ones
 * stored on [com.example.infercore.domain.rag.DocumentChunk].
 */
internal fun String.normalizeExtractedText(): String =
    removePrefix(BYTE_ORDER_MARK)
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace(TRAILING_WS_BEFORE_NEWLINE, "\n")
        .replace(BLANK_LINE_RUN, "\n\n")
        .trim()
