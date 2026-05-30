package com.example.infercore.data.model.storage

import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

internal class JsonFileStore<T>(
    private val file: File, private val empty: T,
    private val encode: (Json, T) -> String,
    private val decode: (Json, String) -> T,
    private val json: Json = DEFAULT_JSON,
) {

    private val lock = ReentrantReadWriteLock()

    @Volatile
    private var cached: T? = null

    fun read(): T {
        cached?.let { return it }
        return lock.read {
            cached?.let { return it }
            val loaded = if (file.isFile) {
                runCatching { decode(json, file.readText()) }.getOrElse {
                    file.delete()
                    empty
                }
            } else {
                empty
            }
            cached = loaded
            loaded
        }
    }

    fun write(value: T) {
        lock.write {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(encode(json, value))
            tmp.renameTo(file)
            cached = value
        }
    }

    fun update(transform: (T) -> T) {
        lock.write {
            val current = cached ?: read()
            write(transform(current))
        }
    }

    private companion object {
        private val DEFAULT_JSON = Json { ignoreUnknownKeys = true }
    }
}

internal inline fun <reified T> jsonFileStore(
    file: File, empty: T, json: Json = Json { ignoreUnknownKeys = true }
): JsonFileStore<T> = JsonFileStore(
    file = file,
    empty = empty,
    encode = { j, value -> j.encodeToString(value) },
    decode = { j, text -> j.decodeFromString(text) },
    json = json,
)
