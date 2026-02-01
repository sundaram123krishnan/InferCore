package com.example.infercore.ui.model

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.inference.BackendType
import com.example.infercore.inference.EngineResult
import com.example.infercore.inference.InferenceManager
import com.example.infercore.inference.NativeInferenceEngine
import com.example.infercore.inference.status.BackendStatus
import com.example.infercore.model.ModelDownloader
import com.example.infercore.model.ModelResult
import com.example.infercore.model.ModelCatalog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ModelViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadModel_successMarksReady() = runTest {
        val engine = FakeEngine(BackendStatus.OK)
        val manager = InferenceManager(engine, FakeLogger())
        val viewModel = ModelViewModel(
            inferenceManager = manager,
            catalog = FakeCatalog,
            downloader = ModelDownloader.Noop,
            dispatchers = TestDispatcherProvider,
            logger = FakeLogger()
        )

        viewModel.updateModelPath("/tmp/model.gguf")
        viewModel.updateBackendType(BackendType.LLAMA)
        viewModel.loadModel()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isReady)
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

    private object FakeCatalog : ModelCatalog {
        override fun searchModels(query: com.example.infercore.model.ModelQuery): ModelResult<List<com.example.infercore.model.ModelInfo>> {
            return ModelResult.Success(emptyList())
        }
    }

    private object TestDispatcherProvider : DispatcherProvider {
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val main: CoroutineDispatcher = Dispatchers.Main
    }
}
