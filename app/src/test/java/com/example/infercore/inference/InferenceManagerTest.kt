package com.example.infercore.inference

import com.example.infercore.core.logging.Logger
import com.example.infercore.inference.status.BackendStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InferenceManagerTest {

    @Test
    fun loadBackend_successMarksReady() {
        val engine = FakeEngine(loadStatus = BackendStatus.OK)
        val manager = InferenceManager(engine, FakeLogger())

        val result = manager.loadBackend("/tmp/model.gguf", BackendType.LLAMA)

        assertTrue(result is EngineResult.Success)
        assertTrue(manager.isReady())
        assertEquals(1, engine.loadCalls)
    }

    @Test
    fun generate_beforeLoadReturnsNotInitialized() {
        val manager = InferenceManager(FakeEngine(), FakeLogger())

        val result = manager.generate("Hello") { }

        assertTrue(result is EngineResult.Failure)
        val error = (result as EngineResult.Failure).error
        assertTrue(error is InferenceError.NotInitialized)
    }

    @Test
    fun switchBackend_unloadsAndLoads() {
        val engine = FakeEngine(loadStatus = BackendStatus.OK)
        val manager = InferenceManager(engine, FakeLogger())

        manager.loadBackend("/tmp/model.gguf", BackendType.LLAMA)
        manager.switchBackend("/tmp/other.gguf", BackendType.SD)

        assertEquals(2, engine.loadCalls)
        assertEquals(1, engine.unloadCalls)
    }

    private class FakeEngine(
        var loadStatus: BackendStatus = BackendStatus.OK,
        var generateResult: EngineResult<Unit> = EngineResult.Success(Unit),
        var unloadResult: EngineResult<Unit> = EngineResult.Success(Unit)
    ) : NativeInferenceEngine {
        var loadCalls: Int = 0
        var unloadCalls: Int = 0
        var generateCalls: Int = 0

        override fun loadBackend(path: String, backendType: BackendType): BackendStatus {
            loadCalls += 1
            return loadStatus
        }

        override fun generate(prompt: String, callback: (String) -> Unit): EngineResult<Unit> {
            generateCalls += 1
            return generateResult
        }

        override fun unload(): EngineResult<Unit> {
            unloadCalls += 1
            return unloadResult
        }
    }

    private class FakeLogger : Logger {
        override fun i(message: String) = Unit
        override fun e(message: String, throwable: Throwable?) = Unit
    }
}
