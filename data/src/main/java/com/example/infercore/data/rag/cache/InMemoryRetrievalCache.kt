package com.example.infercore.data.rag.cache

import com.example.infercore.data.rag.dotProduct
import com.example.infercore.domain.rag.CacheStats
import com.example.infercore.domain.rag.RagSettingsProvider
import com.example.infercore.domain.rag.RetrievalCache
import com.example.infercore.domain.rag.RetrievalResult
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bounded LRU retrieval-result cache. Small, in-memory, thread-safe; wiped when
 * the corpus changes. See [RetrievalCache].
 */
@Singleton
internal class InMemoryRetrievalCache @Inject constructor(
    private val settings: RagSettingsProvider,
) : RetrievalCache {

    private class Entry(
        val queryText: String,
        val queryEmbedding: FloatArray,
        val result: RetrievalResult,
        val storedAtMs: Long,
    )

    private val lock = Any()
    private val entries = LinkedHashMap<String, Entry>(16, 0.75f, /* accessOrder = */ true)
    private val hits = AtomicLong()
    private val misses = AtomicLong()

    override fun exact(queryText: String): RetrievalResult? {
        val config = settings.current().cache
        if (!config.enabled) return null
        val key = normalise(queryText)
        return synchronized(lock) {
            val entry = entries[key]?.takeUnless { it.isStale(config.ttlMillis) }
            if (entry == null) entries.remove(key)
            entry?.result
        }.recordOutcome()
    }

    override fun nearest(queryEmbedding: FloatArray, threshold: Float): RetrievalResult? {
        val config = settings.current().cache
        if (!config.enabled) return null
        return synchronized(lock) {
            entries.values
                .filterNot { it.isStale(config.ttlMillis) }
                .maxByOrNull { dotProduct(queryEmbedding, it.queryEmbedding) }
                ?.takeIf { dotProduct(queryEmbedding, it.queryEmbedding) >= threshold }
                ?.result
        }.recordOutcome()
    }

    override fun put(queryText: String, queryEmbedding: FloatArray, result: RetrievalResult) {
        val config = settings.current().cache
        if (!config.enabled) return
        synchronized(lock) {
            entries[normalise(queryText)] = Entry(queryText, queryEmbedding, result, now())
            while (entries.size > config.capacity) {
                val oldest = entries.keys.iterator().next()
                entries.remove(oldest)
            }
        }
    }

    override fun invalidateAll() {
        synchronized(lock) { entries.clear() }
    }

    override fun stats(): CacheStats = CacheStats(hits.get(), misses.get())

    private fun <T> T?.recordOutcome(): T? {
        if (this == null) misses.incrementAndGet() else hits.incrementAndGet()
        return this
    }

    private fun Entry.isStale(ttlMillis: Long): Boolean =
        ttlMillis > 0 && now() - storedAtMs > ttlMillis

    private fun normalise(query: String): String = query.trim().lowercase().replace(WHITESPACE, " ")

    private fun now(): Long = System.currentTimeMillis()

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}
