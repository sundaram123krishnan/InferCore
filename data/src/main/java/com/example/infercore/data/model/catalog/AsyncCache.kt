package com.example.infercore.data.model.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap


internal class AsyncCache<K : Any, V : Any> {
    private val entries = ConcurrentHashMap<K, V>()

    operator fun get(key: K): V? = entries[key]

    suspend fun preload(
        keys: Collection<K>, fetch: (K) -> V,
        onEach: suspend (K, V) -> Unit = { _, _ -> },
    ) {
        val missing = keys.filter { !entries.containsKey(it) }
        if (missing.isEmpty()) return

        withContext(Dispatchers.IO) {
            coroutineScope {
                missing.map { key ->
                    async {
                        val value = fetch(key)
                        entries[key] = value
                        onEach(key, value)
                    }
                }.awaitAll()
            }
        }
    }
}
