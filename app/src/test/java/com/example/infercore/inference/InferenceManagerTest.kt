package com.example.infercore.inference

import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.domain.inference.InferenceError
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.nativebridge.NativeInferenceEngine
import com.example.infercore.nativebridge.NativeInferenceGateway
import com.example.infercore.nativebridge.status.NativeEngineState
import com.example.infercore.nativebridge.status.NativeStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InferenceManagerTest {

    @Test
    fun loadBackend_successMarksReady() = runTest {
        val engine = FakeEngine(loadStatus = NativeStatus.OK)
        val gateway = NativeInferenceGateway(engine, FakeLogger())

        val result = gateway.load(BackendConfig("/tmp/model.gguf", BackendType.LLAMA))

        assertTrue(result is InferenceResult.Success)
        assertTrue(gateway.state.value is InferenceState.Ready)
        assertEquals(1, engine.loadCalls)
    }

    @Test
    fun generate_beforeLoadReturnsNotInitialized() = runTest {
        val gateway = NativeInferenceGateway(FakeEngine(), FakeLogger())

        val event = gateway.generateStream("Hello").first()

        assertTrue(event is GenerationEvent.Failed)
        val error = (event as GenerationEvent.Failed).error
        assertEquals(NativeStatus.ERROR_NOT_INITIALIZED.code, error.code)
    }

    @Test
    fun unload_resetsState() = runTest {
        val engine = FakeEngine(loadStatus = NativeStatus.OK)
        val gateway = NativeInferenceGateway(engine, FakeLogger())

        gateway.load(BackendConfig("/tmp/model.gguf", BackendType.LLAMA))
        val result = gateway.unload()

        assertTrue(result is InferenceResult.Success)
        assertTrue(gateway.state.value is InferenceState.Idle)
        assertEquals(1, engine.unloadCalls)
    }

    @Test
    fun loadBackend_toolCallingModeStillMarksReady() = runTest {
        val engine = FakeEngine(loadStatus = NativeStatus.OK)
        val gateway = NativeInferenceGateway(engine, FakeLogger())

        val result = gateway.load(
            BackendConfig(
                modelPath = "/tmp/model.gguf",
                backendType = BackendType.LLAMA,
                inferenceMode = InferenceMode.TOOL_CALLING
            )
        )

        assertTrue(result is InferenceResult.Success)
        assertTrue(gateway.state.value is InferenceState.Ready)
        assertEquals(InferenceMode.TOOL_CALLING, engine.lastLoadMode)
    }

    private class FakeEngine(
        var loadStatus: NativeStatus = NativeStatus.OK,
        var generateStatus: NativeStatus = NativeStatus.OK,
        var unloadStatus: NativeStatus = NativeStatus.OK
    ) : NativeInferenceEngine {
        var loadCalls: Int = 0
        var unloadCalls: Int = 0
        var generateCalls: Int = 0
        var lastLoadMode: InferenceMode = InferenceMode.CHAT

        override fun loadBackend(
            path: String,
            backendType: BackendType,
            inferenceMode: InferenceMode,
            enableDraftPrefill: Boolean,
            callback: NativeInferenceEngine.LoadStateCallback?
        ): NativeStatus {
            loadCalls += 1
            lastLoadMode = inferenceMode
            if (loadStatus == NativeStatus.OK) {
                callback?.onStateChanged(NativeEngineState.LOADING.code, NativeStatus.OK.code)
                callback?.onStateChanged(NativeEngineState.READY.code, NativeStatus.OK.code)
            } else {
                callback?.onStateChanged(NativeEngineState.ERROR.code, loadStatus.code)
            }
            return loadStatus
        }

        override fun generate(prompt: String, callback: (String) -> Unit): NativeStatus {
            generateCalls += 1
            return generateStatus
        }

        override fun prefillDraft(prompt: String): NativeStatus = NativeStatus.OK

        override fun cancel(): NativeStatus = NativeStatus.OK

        override fun unload(): NativeStatus {
            unloadCalls += 1
            return unloadStatus
        }
    }

    private class FakeLogger : Logger {
        override fun i(message: String) = Unit
        override fun e(message: String, throwable: Throwable?) = Unit
    }
}
