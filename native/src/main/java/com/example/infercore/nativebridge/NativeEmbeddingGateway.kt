package com.example.infercore.nativebridge

import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.rag.EmbeddingGateway
import com.example.infercore.domain.rag.EmbeddingTask
import com.example.infercore.domain.rag.EmbeddingUnavailableException
import com.example.infercore.nativebridge.status.NativeStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Adapts the callback-free [NativeEmbeddingEngine] to the coroutine
 * [EmbeddingGateway] contract. All native calls are serialised onto a single
 * thread and guarded by a mutex — the engine is single-flight, like the chat
 * engine, but on its own dispatcher so embedding never blocks generation.
 */
class NativeEmbeddingGateway(
    private val engine: NativeEmbeddingEngine,
    private val logger: Logger,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : EmbeddingGateway {

    private val mutex = Mutex()
    private val _isReady = MutableStateFlow(false)
    override val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    @Volatile
    private var effectiveDimension: Int = 0
    override val dimension: Int get() = effectiveDimension

    /** Load [modelPath], truncating vectors to [targetDimension] (Matryoshka). */
    suspend fun load(modelPath: String, targetDimension: Int, threads: Int = DEFAULT_THREADS): NativeStatus =
        mutex.withLock {
            withContext(dispatcher) {
                val status = engine.loadModel(modelPath, targetDimension, threads)
                val ready = status == NativeStatus.OK && engine.isReady()
                if (ready) {
                    effectiveDimension = engine.dimension().takeIf { it > 0 } ?: targetDimension
                    logger.i("embedding model ready (dim=$effectiveDimension): $modelPath")
                } else {
                    effectiveDimension = 0
                    logger.e("embedding model load failed: $status")
                }
                _isReady.value = ready
                status
            }
        }

    suspend fun unload() {
        mutex.withLock {
            withContext(dispatcher) {
                engine.unload()
                _isReady.value = false
                effectiveDimension = 0
            }
        }
    }

    override suspend fun embed(texts: List<String>, task: EmbeddingTask): List<FloatArray> {
        if (texts.isEmpty()) return emptyList()
        return mutex.withLock {
            withContext(dispatcher) {
                if (!engine.isReady()) throw EmbeddingUnavailableException()
                val dim = effectiveDimension.takeIf { it > 0 }
                    ?: engine.dimension().also { effectiveDimension = it }
                if (dim <= 0) throw EmbeddingUnavailableException("Embedding dimension unknown")

                val flat = engine.embed(texts.toTypedArray(), task.prefix)
                val expected = texts.size * dim
                if (flat.size != expected) {
                    throw EmbeddingUnavailableException(
                        "Embedding produced ${flat.size} floats, expected $expected",
                    )
                }
                List(texts.size) { i -> flat.copyOfRange(i * dim, (i + 1) * dim) }
            }
        }
    }

    private val EmbeddingTask.prefix: String
        get() = when (this) {
            EmbeddingTask.RETRIEVAL_QUERY -> QUERY_PREFIX
            EmbeddingTask.RETRIEVAL_DOCUMENT -> DOCUMENT_PREFIX
        }

    private companion object {
        const val DEFAULT_THREADS = 4

        // EmbeddingGemma retrieval task instructions (from the model card).
        const val QUERY_PREFIX = "task: search result | query: "
        const val DOCUMENT_PREFIX = "title: none | text: "
    }
}
