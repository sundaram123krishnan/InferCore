package com.example.infercore.data.rag.text

import java.text.BreakIterator
import java.util.Locale

/**
 * Split [text] into sentence spans (`[start, end)` char ranges into [text])
 * using the JVM's locale-aware [BreakIterator] — no dependency, and better than
 * a punctuation regex on abbreviations and decimals. Blank spans are dropped.
 */
internal fun sentenceSpans(text: String): List<IntRange> {
    if (text.isBlank()) return emptyList()
    val iterator = BreakIterator.getSentenceInstance(Locale.ROOT).apply { setText(text) }
    val spans = ArrayList<IntRange>()
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
        if (text.substring(start, end).isNotBlank()) spans += start until end
        start = end
        end = iterator.next()
    }
    return spans
}
