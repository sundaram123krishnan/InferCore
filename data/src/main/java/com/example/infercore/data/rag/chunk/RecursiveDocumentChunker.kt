package com.example.infercore.data.rag.chunk

import com.example.infercore.domain.rag.ChunkDraft
import com.example.infercore.domain.rag.ChunkingConfig
import com.example.infercore.domain.rag.DocumentChunker
import com.example.infercore.domain.rag.ExtractedDocument
import javax.inject.Inject
import kotlin.math.abs

/**
 * Recursive sliding-window chunker.
 *
 * Two passes:
 *  1. **Regions** — split the document into one region per recovered heading
 *     section (or a single region for the whole text when there is no
 *     structure). A chunk never crosses a region boundary, so every chunk has
 *     one stable [ChunkDraft.heading].
 *  2. **Windows** — slide a ~[ChunkingConfig.targetChars] window across each
 *     region, advancing by [ChunkingConfig.strideChars] so neighbours overlap
 *     by ~[ChunkingConfig.overlapChars]. Each cut is snapped to the nearest
 *     natural boundary using a separator hierarchy (paragraph break › line
 *     break › sentence end › clause end › space) so passages neither start nor
 *     end mid-thought. Overlap starts are snapped forward past whitespace so a
 *     window never begins mid-word.
 *
 * Pure and deterministic — re-ingesting an unchanged file yields identical drafts.
 */
internal class RecursiveDocumentChunker @Inject constructor() : DocumentChunker {

    override fun chunk(document: ExtractedDocument, config: ChunkingConfig): List<ChunkDraft> {
        val text = document.text
        if (text.isBlank()) return emptyList()

        val drafts = ArrayList<ChunkDraft>()
        for (region in regionsOf(document, config)) {
            var cursor = region.start
            while (cursor < region.end) {
                val end = windowEnd(text, cursor, region.end, config)
                appendDraft(drafts, text, cursor, end, region.heading, config)
                if (end >= region.end) break
                cursor = nextCursor(text, cursor, end, config)
            }
        }
        return drafts.mapIndexed { i, d -> if (d.ordinal == i) d else d.copy(ordinal = i) }
    }

    // ── Regions ──────────────────────────────────────────────────────────────

    private class Region(val start: Int, val end: Int, val heading: String?)

    private fun regionsOf(document: ExtractedDocument, config: ChunkingConfig): List<Region> {
        val whole = listOf(Region(0, document.text.length, null))
        if (!config.preferStructuralBoundaries || document.sections.isEmpty()) return whole
        return document.sections
            .filter { it.charStart in 0..document.text.length && it.charEnd in (it.charStart + 1)..document.text.length }
            .map { Region(it.charStart, it.charEnd, it.headingPath.ifBlank { null }) }
            .ifEmpty { whole }
    }

    // ── Windowing ────────────────────────────────────────────────────────────

    private fun windowEnd(text: String, start: Int, regionEnd: Int, config: ChunkingConfig): Int {
        val target = start + config.targetChars
        if (target >= regionEnd) return regionEnd
        val low = minOf(maxOf(start + config.minChars, target - config.overlapChars), regionEnd)
        val high = minOf(target + config.overlapChars, regionEnd)
        return bestBoundary(text, low, target, high) ?: target
    }

    /** Advance the cursor to `overlapChars` before [end], then forward to a clean word start. */
    private fun nextCursor(text: String, prevStart: Int, end: Int, config: ChunkingConfig): Int {
        val raw = maxOf(end - config.overlapChars, prevStart + 1)
        var i = raw
        val limit = minOf(end, raw + config.overlapChars)
        while (i in 1 until limit && !text[i - 1].isWhitespace()) i++
        return if (i in (prevStart + 1) until end) i else raw
    }

    /**
     * Nearest boundary to [target] within `[low, high]`, trying separators in
     * priority order; the returned index is *after* the separator.
     */
    private fun bestBoundary(text: String, low: Int, target: Int, high: Int): Int? {
        if (low >= high) return null
        for (separator in SEPARATORS) {
            var best = -1
            var bestDistance = Int.MAX_VALUE
            var match = text.indexOf(separator, startIndex = low)
            while (match in low..(high - separator.length)) {
                val cut = match + separator.length
                val distance = abs(cut - target)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = cut
                }
                match = text.indexOf(separator, startIndex = match + 1)
            }
            if (best >= 0) return best
        }
        return null
    }

    // ── Drafts ───────────────────────────────────────────────────────────────

    private fun appendDraft(
        drafts: MutableList<ChunkDraft>,
        text: String,
        rawStart: Int,
        rawEnd: Int,
        heading: String?,
        config: ChunkingConfig,
    ) {
        var start = rawStart
        var end = rawEnd
        while (start < end && text[start].isWhitespace()) start++
        while (end > start && text[end - 1].isWhitespace()) end--
        if (end <= start) return

        val previous = drafts.lastOrNull()
        if (end - start < config.minChars && previous != null && previous.heading == heading) {
            // Absorb a runt tail into the previous chunk rather than emit a stub.
            drafts[drafts.lastIndex] = previous.copy(
                text = text.substring(previous.charStart, end),
                charEnd = end,
            )
        } else {
            drafts += ChunkDraft(drafts.size, text.substring(start, end), start, end, heading)
        }
    }

    private companion object {
        /** Highest-priority separator first; the cut lands just after the match. */
        val SEPARATORS = listOf("\n\n", "\n", ". ", "? ", "! ", "; ", ": ", ", ", " ")
    }
}
