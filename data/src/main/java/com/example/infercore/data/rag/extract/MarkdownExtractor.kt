package com.example.infercore.data.rag.extract

import com.example.infercore.data.rag.text.normalizeExtractedText
import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.domain.rag.DocumentSection
import com.example.infercore.domain.rag.DocumentTextExtractor
import com.example.infercore.domain.rag.DocumentTextSource
import com.example.infercore.domain.rag.ExtractedDocument
import com.example.infercore.domain.rag.NoExtractableTextException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Reads Markdown, keeping the raw text (embedding models handle Markdown well)
 * and recovering ATX heading structure so chunking can stay within a section
 * and tag each chunk with its heading path (`"H1 › H2 › H3"`).
 *
 * A lightweight line scanner rather than a full CommonMark parse: it only needs
 * heading offsets, and this avoids an AST-to-source-offset mapping and a
 * dependency. Fenced code blocks are skipped so `#comment` lines inside them
 * are not mistaken for headings.
 */
internal class MarkdownExtractor @Inject constructor() : DocumentTextExtractor {

    override val supportedFormats = setOf(DocumentFormat.MARKDOWN)

    override suspend fun extract(source: DocumentTextSource): ExtractedDocument =
        withContext(Dispatchers.IO) {
            val text = source.openStream()
                .use { it.bufferedReader(Charsets.UTF_8).readText() }
                .normalizeExtractedText()
            if (text.isBlank()) throw NoExtractableTextException("${source.displayName} is empty")
            ExtractedDocument(
                title = documentTitle(text) ?: source.displayName.titleFromFileName(),
                format = DocumentFormat.MARKDOWN,
                text = text,
                sections = sectionsOf(text),
            )
        }

    private fun documentTitle(text: String): String? =
        text.lineSequence()
            .map { ATX_HEADING.matchEntire(it.trimEnd()) }
            .firstOrNull { it != null }
            ?.groupValues?.get(2)?.trim()
            ?.takeIf { it.isNotEmpty() }

    /**
     * One [DocumentSection] per heading, its body running from just after the
     * heading line to the start of the next heading of the same or higher level.
     */
    private fun sectionsOf(text: String): List<DocumentSection> {
        data class Open(val level: Int, val path: String, val bodyStart: Int)

        val sections = ArrayList<DocumentSection>()
        val stack = ArrayDeque<Open>()
        var offset = 0
        var inFence = false

        fun close(open: Open, end: Int) {
            if (end > open.bodyStart) sections += DocumentSection(open.path, open.bodyStart, end)
        }

        for (line in text.split('\n')) {
            val lineStart = offset
            val lineEnd = offset + line.length
            offset = lineEnd + 1 // + '\n'

            if (FENCE.containsMatchIn(line.trimStart())) {
                inFence = !inFence
                continue
            }
            if (inFence) continue

            val heading = ATX_HEADING.matchEntire(line.trimEnd()) ?: continue
            val level = heading.groupValues[1].length
            val title = heading.groupValues[2].trim()

            while (stack.isNotEmpty() && stack.last().level >= level) close(stack.removeLast(), lineStart)
            val parentPath = stack.lastOrNull()?.path
            val path = if (parentPath.isNullOrEmpty()) title else "$parentPath › $title"
            stack.addLast(Open(level, path, (lineEnd + 1).coerceAtMost(text.length)))
        }
        while (stack.isNotEmpty()) close(stack.removeLast(), text.length)

        return sections.sortedBy { it.charStart }
    }

    private companion object {
        val ATX_HEADING = Regex("""(#{1,6})\s+(.+?)\s*#*\s*""")
        val FENCE = Regex("""^(```|~~~)""")
    }
}
