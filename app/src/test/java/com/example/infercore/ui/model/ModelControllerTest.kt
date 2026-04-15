package com.example.infercore.ui.model

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.DataError
import com.example.infercore.domain.model.LocalModel
import com.example.infercore.domain.model.ModelDownloadRequest
import com.example.infercore.domain.model.ModelDownloadTicket
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelQuery
import com.example.infercore.domain.model.ModelRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
        val gateway = FakeInferenceGateway()
        val viewModel = ModelViewModel(
            inferenceGateway = gateway,
            repository = FakeRepository,
            dispatchers = TestDispatcherProvider(testDispatcher),
            logger = FakeLogger()
        )

        viewModel.updateModelPath("/tmp/model.gguf")
        viewModel.updateBackendType(BackendType.LLAMA)
        viewModel.loadModel()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.inferenceState is InferenceState.Ready)
    }

    private class FakeInferenceGateway : InferenceGateway {
        private val _state = MutableStateFlow<InferenceState>(InferenceState.Idle)
        override val state: StateFlow<InferenceState> = _state

        override suspend fun load(config: BackendConfig): InferenceResult<Unit> {
            _state.value = InferenceState.Loading
            _state.value = InferenceState.Ready(config.backendType, config.inferenceMode)
            return InferenceResult.Success(Unit)
        }

        override suspend fun prefillDraft(prompt: String): InferenceResult<Unit> {
            return InferenceResult.Success(Unit)
        }

        override fun generateStream(prompt: String) = kotlinx.coroutines.flow.flow {
            emit(GenerationEvent.Completed)
        }

        override suspend fun cancelGeneration(): InferenceResult<Unit> = InferenceResult.Success(Unit)

        override suspend fun unload(): InferenceResult<Unit> = InferenceResult.Success(Unit)

        override fun activeBackend(): BackendType? = BackendType.LLAMA

        override fun activeInferenceMode(): InferenceMode? = InferenceMode.CHAT
    }

    private class FakeLogger : Logger {
        override fun i(message: String) = Unit
        override fun e(message: String, throwable: Throwable?) = Unit
    }

    private object FakeRepository : ModelRepository {
        override suspend fun searchModels(query: ModelQuery): DataResult<List<ModelInfo>> {
            return DataResult.Success(emptyList())
        }

        override suspend fun getLocalModels(): DataResult<List<LocalModel>> {
            return DataResult.Success(emptyList())
        }

        override suspend fun downloadModel(
            request: ModelDownloadRequest
        ): DataResult<ModelDownloadTicket> {
            return DataResult.Failure(DataError.Unknown("Not configured"))
        }
    }

    private class TestDispatcherProvider(
        private val dispatcher: CoroutineDispatcher
    ) : DispatcherProvider {
        override val io: CoroutineDispatcher = dispatcher
        override val main: CoroutineDispatcher = dispatcher
    }
}
