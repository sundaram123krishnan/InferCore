package com.example.infercore.nativebridge

import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.nativebridge.status.NativeEngineState
import com.example.infercore.nativebridge.status.NativeStatus
import com.example.infercore.nativebridge.status.toInferenceError
import com.example.infercore.nativebridge.status.toInferenceResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class NativeInferenceGateway(
    private val engine: NativeInferenceEngine,
    private val logger: Logger,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
) : InferenceGateway {
    companion object {
        private const val STREAM_CHANNEL_CAPACITY: Int = 256
        private const val STREAM_FLUSH_INTERVAL_MS: Long = 40L
    }

    private enum class Phase { VACANT, LOADING, PREFILLING, READY }

    private val callbackScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val stateMutex: Mutex = Mutex()
    private val generationMutex: Mutex = Mutex()
    private val _state: MutableStateFlow<InferenceState> = MutableStateFlow(InferenceState.Idle)
    override val state: StateFlow<InferenceState> = _state.asStateFlow()

    private var phase: Phase = Phase.VACANT
    private var activeBackendType: BackendType? = null
    private var activeModelPathValue: String? = null

    private fun setVacant() {
        phase = Phase.VACANT
        activeBackendType = null
        activeModelPathValue = null
    }

    private fun setPhase(p: Phase, backend: BackendType) {
        phase = p
        activeBackendType = backend
    }

    private fun resolveInferenceState(): InferenceState {
        val backend = activeBackendType
        return when (phase) {
            Phase.VACANT -> InferenceState.Idle
            Phase.LOADING -> InferenceState.Loading
            Phase.PREFILLING, Phase.READY -> if (backend != null) InferenceState.Ready(backend) else InferenceState.Idle
        }
    }

    override suspend fun load(config: BackendConfig): InferenceResult<Unit> {
        if (config.backendType != BackendType.LLAMA) {
            val error = NativeStatus.ERROR_UNSUPPORTED_BACKEND.toInferenceError()
            stateMutex.withLock {
                setVacant()
                _state.value = InferenceState.Error(error)
            }
            return InferenceResult.Failure(error)
        }

        stateMutex.withLock {
            setPhase(Phase.LOADING, config.backendType)
            activeModelPathValue = config.modelPath
            _state.value = InferenceState.Loading
        }

        logger.i("Loading ${config.backendType.displayName} backend from ${config.modelPath}")

        val completion = CompletableDeferred<InferenceResult<Unit>>()
        val callback = NativeInferenceEngine.LoadStateCallback { stateCode, statusCode ->
            val engineState = NativeEngineState.fromCode(stateCode)
            val nativeStatus = NativeStatus.fromCode(statusCode)
            callbackScope.launch {
                handleLoadStateUpdate(
                    config.backendType,
                    engineState,
                    nativeStatus,
                    completion
                )
            }
        }

        val status = withContext(dispatcher) {
            engine.loadBackend(
                path = config.modelPath,
                backendType = config.backendType,
                enableDraftPrefill = config.enableDraftPrefill,
                systemSessionCachePath = config.systemSessionCachePath,
                toolsJson = config.toolsJson,
                projectorPath = config.projectorPath,
                callback = callback
            )
        }

        if (status != NativeStatus.OK) {
            val result = status.toInferenceResult()
            stateMutex.withLock {
                setVacant()
                if (result is InferenceResult.Failure) {
                    logger.e("Native async load failed to start: ${result.error.message}")
                    _state.value = InferenceState.Error(result.error)
                } else {
                    _state.value = InferenceState.Idle
                }
            }
            if (!completion.isCompleted) {
                completion.complete(result)
            }
            return result
        }

        return completion.await()
    }

    override suspend fun prefillDraft(prompt: String): InferenceResult<Unit> {
        val status = withContext(dispatcher) { engine.prefillDraft(prompt) }
        return when (status) {
            NativeStatus.OK,
            NativeStatus.ERROR_BUSY,
            NativeStatus.ERROR_NOT_INITIALIZED -> InferenceResult.Success(Unit)

            else -> {
                val result = status.toInferenceResult()
                if (result is InferenceResult.Failure) {
                    logger.e("Draft prefill failed: ${result.error.message}")
                }
                result
            }
        }
    }

    override fun generateStream(prompt: String, imageBytes: ByteArray?): Flow<GenerationEvent> =
        runGeneration { callback -> engine.generate(prompt, imageBytes, callback) }

    override fun submitToolResult(
        toolName: String, toolCallId: String, result: String,
    ): Flow<GenerationEvent> =
        runGeneration { callback ->
            engine.submitToolResult(
                toolName,
                toolCallId,
                result,
                callback
            )
        }

    private fun ProducerScope<GenerationEvent>.launchBatchingCollector(
        channel: Channel<String>,
        toEvent: (String) -> GenerationEvent,
    ): Job = launch {
        val buffer = StringBuilder()
        fun flush() {
            if (buffer.isEmpty()) return
            trySend(toEvent(buffer.toString()))
            buffer.setLength(0)
        }
        while (true) {
            val received = withTimeoutOrNull(STREAM_FLUSH_INTERVAL_MS) { channel.receiveCatching() }
            if (received == null) {
                flush()
                continue
            }
            buffer.append(received.getOrNull() ?: break)
        }
        flush()
    }

    private fun runGeneration(
        nativeCall: (NativeInferenceEngine.GenerateCallback) -> NativeStatus,
    ): Flow<GenerationEvent> = channelFlow {
        generationMutex.withLock {
            val canGenerate = stateMutex.withLock {
                if (phase == Phase.VACANT) {
                    val error = NativeStatus.ERROR_NOT_INITIALIZED.toInferenceError()
                    _state.value = InferenceState.Error(error)
                    trySend(GenerationEvent.Failed(error))
                    return@withLock false
                }
                _state.value = InferenceState.Generating
                true
            }
            if (!canGenerate) {
                return@withLock
            }

            val contentChannel = Channel<String>(STREAM_CHANNEL_CAPACITY)
            val contentCollector = launchBatchingCollector(contentChannel) { GenerationEvent.TokenBatch(it) }

            val reasoningChannel = Channel<String>(STREAM_CHANNEL_CAPACITY)
            val reasoningCollector =
                launchBatchingCollector(reasoningChannel) { GenerationEvent.ReasoningBatch(it) }

            val generateCallback = object : NativeInferenceEngine.GenerateCallback {
                override fun onToken(token: String) {
                    val result = contentChannel.trySendBlocking(token)
                    if (result.isFailure) {
                        logger.e("Token channel closed before token delivery completed")
                    }
                }

                override fun onReasoning(text: String) {
                    val result = reasoningChannel.trySendBlocking(text)
                    if (result.isFailure) {
                        logger.e("Reasoning channel closed before delivery completed")
                    }
                }

                override fun onToolCall(name: String, argumentsJson: String, id: String) {
                    trySend(
                        GenerationEvent.ToolCallStarted(
                            toolName = name,
                            parameters = emptyMap(),
                            argumentsJson = argumentsJson,
                            id = id,
                        )
                    )
                }
            }

            val status: NativeStatus = withContext(dispatcher) {
                nativeCall(generateCallback)
            }

            contentChannel.close()
            reasoningChannel.close()
            contentCollector.join()
            reasoningCollector.join()

            val result: InferenceResult<Unit> = status.toInferenceResult()
            stateMutex.withLock {
                when (result) {
                    is InferenceResult.Success -> {
                        _state.value = resolveInferenceState()
                        trySend(GenerationEvent.Completed)
                    }

                    is InferenceResult.Failure -> {
                        _state.value =
                            if (status == NativeStatus.ERROR_BUSY || status == NativeStatus.ERROR_CANCELLED) {
                                resolveInferenceState()
                            } else {
                                InferenceState.Error(result.error)
                            }
                        if (status != NativeStatus.ERROR_CANCELLED) {
                            trySend(GenerationEvent.Failed(result.error))
                        }
                    }
                }
            }
        }
    }

    override suspend fun cancelGeneration(): InferenceResult<Unit> {
        val status = withContext(Dispatchers.IO) { engine.cancel() }
        return status.toInferenceResult()
    }

    override suspend fun unload(): InferenceResult<Unit> {
        val shouldUnload = stateMutex.withLock {
            if (phase == Phase.VACANT) {
                _state.value = InferenceState.Idle
                false
            } else {
                true
            }
        }

        if (!shouldUnload) {
            return InferenceResult.Success(Unit)
        }

        val status = withContext(dispatcher) { engine.unload() }
        return status.toInferenceResult().also { result ->
            stateMutex.withLock {
                if (result is InferenceResult.Success) {
                    setVacant()
                    _state.value = InferenceState.Idle
                } else if (result is InferenceResult.Failure) {
                    logger.e("Native unload failed: ${result.error.message}")
                    _state.value = InferenceState.Error(result.error)
                }
            }
        }
    }

    override fun activeBackend(): BackendType? = activeBackendType

    override fun activeModelPath(): String? = activeModelPathValue

    override suspend fun saveSession(path: String): InferenceResult<Unit> {
        val status = withContext(dispatcher) { engine.saveSession(path) }
        return if (status == NativeStatus.OK) {
            InferenceResult.Success(Unit)
        } else {
            val result = status.toInferenceResult()
            if (result is InferenceResult.Failure) logger.e("saveSession failed: ${result.error.message}")
            result
        }
    }

    override suspend fun loadSession(path: String): InferenceResult<Unit> {
        val status = withContext(dispatcher) { engine.loadSession(path) }
        return if (status == NativeStatus.OK) {
            InferenceResult.Success(Unit)
        } else {
            val result = status.toInferenceResult()
            if (result is InferenceResult.Failure) logger.e("loadSession failed: ${result.error.message}")
            result
        }
    }

    private suspend fun handleLoadStateUpdate(
        backendType: BackendType,
        engineState: NativeEngineState,
        status: NativeStatus,
        completion: CompletableDeferred<InferenceResult<Unit>>
    ) {
        when (engineState) {
            NativeEngineState.UNINITIALIZED -> {
                stateMutex.withLock {
                    setVacant()
                    if (_state.value !is InferenceState.Generating) {
                        _state.value = InferenceState.Idle
                    }
                }
                if (!completion.isCompleted) {
                    completion.complete(InferenceResult.Success(Unit))
                }
            }

            NativeEngineState.LOADING -> {
                stateMutex.withLock {
                    setPhase(Phase.LOADING, backendType)
                    if (_state.value !is InferenceState.Generating) {
                        _state.value = InferenceState.Loading
                    }
                }
            }

            NativeEngineState.PREFILLING -> {
                stateMutex.withLock {
                    setPhase(Phase.PREFILLING, backendType)
                    if (_state.value !is InferenceState.Generating) {
                        _state.value = InferenceState.Ready(backendType)
                    }
                }
                if (!completion.isCompleted) {
                    completion.complete(InferenceResult.Success(Unit))
                }
            }

            NativeEngineState.READY -> {
                stateMutex.withLock {
                    setPhase(Phase.READY, backendType)
                    if (_state.value !is InferenceState.Generating) {
                        _state.value = InferenceState.Ready(backendType)
                    }
                }
                if (!completion.isCompleted) {
                    completion.complete(InferenceResult.Success(Unit))
                }
            }

            NativeEngineState.ERROR -> {
                val result = (if (status == NativeStatus.OK) {
                    NativeStatus.ERROR_UNKNOWN
                } else {
                    status
                }).toInferenceResult()

                stateMutex.withLock {
                    setVacant()
                    if (result is InferenceResult.Failure) {
                        logger.e("Native load failed: ${result.error.message}")
                        _state.value = InferenceState.Error(result.error)
                    }
                }

                if (!completion.isCompleted) {
                    completion.complete(result)
                }
            }
        }
    }

}
