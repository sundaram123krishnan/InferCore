package com.example.infercore.data.rag.extract

import android.content.Context
import com.example.infercore.data.rag.text.normalizeExtractedText
import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.domain.rag.DocumentTextExtractor
import com.example.infercore.domain.rag.DocumentTextSource
import com.example.infercore.domain.rag.ExtractedDocument
import com.example.infercore.domain.rag.NoExtractableTextException
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

/**
 * Extracts a PDF's text layer with PdfBox-Android (Apache-2.0, pure-JVM, no NDK).
 *
 * PDF text is not laid out for reading, so a cleanup pass runs after extraction:
 *  - page-by-page so repeated headers/footers can be detected and dropped;
 *  - de-hyphenation of words split across a line break;
 *  - re-flow of hard-wrapped lines within a paragraph.
 *
 * Scanned / image-only PDFs have no text layer and raise
 * [NoExtractableTextException]; OCR is out of scope.
 */
internal class PdfDocumentExtractor @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : DocumentTextExtractor {

    override val supportedFormats = setOf(DocumentFormat.PDF)

    override suspend fun extract(source: DocumentTextSource): ExtractedDocument {
        PDFBoxResourceLoader.init(context.applicationContext)
        val pages = readPages(source)
        val body = assemble(pages).normalizeExtractedText()
        if (body.isBlank()) {
            throw NoExtractableTextException("No selectable text in ${source.displayName} (scanned PDF?)")
        }
        return ExtractedDocument(
            title = source.displayName.titleFromFileName(),
            format = DocumentFormat.PDF,
            text = body,
        )
    }

    private suspend fun readPages(source: DocumentTextSource): List<String> =
        withContext(Dispatchers.IO) {
            try {
                source.openStream().use { stream ->
                    PDDocument.load(stream).use { document ->
                        val stripper = PDFTextStripper().apply {
                            sortByPosition = true
                            lineSeparator = "\n"
                            paragraphStart = ""
                            paragraphEnd = "\n"
                        }
                        (1..document.numberOfPages).map { page ->
                            coroutineContext.ensureActive()
                            stripper.startPage = page
                            stripper.endPage = page
                            stripper.getText(document).trim()
                        }
                    }
                }
            } catch (e: InvalidPasswordException) {
                throw NoExtractableTextException("${source.displayName} is password-protected")
            }
        }

    /** Merge pages, dropping boilerplate lines and re-flowing wrapped text. */
    private fun assemble(pages: List<String>): String {
        if (pages.isEmpty()) return ""
        val boilerplate = repeatedLines(pages)
        return pages.joinToString("\n\n") { page ->
            page.lineSequence()
                .map(String::trim)
                .filter { it.isNotEmpty() && it !in boilerplate }
                .joinToString("\n")
        }.let(::reflow)
    }

    private fun repeatedLines(pages: List<String>): Set<String> {
        if (pages.size < MIN_PAGES_FOR_BOILERPLATE) return emptySet()
        val counts = HashMap<String, Int>()
        for (page in pages) {
            page.lineSequence()
                .map(String::trim)
                .filter { it.length in 1..MAX_BOILERPLATE_LINE_LENGTH }
                .toHashSet()
                .forEach { counts.merge(it, 1, Int::plus) }
        }
        val threshold = (pages.size * BOILERPLATE_PAGE_FRACTION).toInt().coerceAtLeast(3)
        return counts.filterValues { it >= threshold }.keys
    }

    private fun reflow(text: String): String =
        text
            .replace(HYPHENATED_LINE_BREAK, "$1$2")
            .replace(SOFT_WRAP, " ")

    private companion object {
        const val MIN_PAGES_FOR_BOILERPLATE = 4
        const val MAX_BOILERPLATE_LINE_LENGTH = 80
        const val BOILERPLATE_PAGE_FRACTION = 0.6

        val HYPHENATED_LINE_BREAK = Regex("""(\p{L})-\n(\p{L})""")

        /** A single newline that continues a sentence: not after terminal punctuation, before lowercase. */
        val SOFT_WRAP = Regex("""(?<=[^\n.!?:;)\]"])\n(?=[\p{Ll}(\[])""")
    }
}
