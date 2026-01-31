package com.example.infercore.ui.model

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.inference.BackendType
import com.example.infercore.inference.EngineResult
import com.example.infercore.inference.InferenceManager
import com.example.infercore.inference.NativeInferenceEngine
import com.example.infercore.inference.status.BackendStatus
import com.example.infercore.model.ModelDownloader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelControllerTest {

    @Test
    fun loadModel_successMarksReady() = runBlocking {
        val engine = FakeEngine(BackendStatus.OK)
        val manager = InferenceManager(engine, FakeLogger())
        val controller = ModelController(
            inferenceManager = manager,
            scope = this,
            downloader = ModelDownloader.Noop,
            dispatchers = TestDispatcherProvider
        )

        controller.updateModelPath("/tmp/model.gguf")
        controller.updateBackendType(BackendType.LLAMA)
        controller.loadModel()

        assertTrue(controller.uiState.isReady)
    }

    private class FakeEngine(
        private val loadStatus: BackendStatus
    ) : NativeInferenceEngine {
        override fun loadBackend(path: String, backendType: BackendType): BackendStatus {
            return loadStatus
        }

        override fun generate(prompt: String, callback: (String) -> Unit): EngineResult<Unit> {
            return EngineResult.Success(Unit)
        }

        override fun unload(): EngineResult<Unit> {
            return EngineResult.Success(Unit)
        }
    }

    private class FakeLogger : Logger {
        override fun i(message: String) = Unit
        override fun e(message: String, throwable: Throwable?) = Unit
    }

    private object TestDispatcherProvider : DispatcherProvider {
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
    }
}
