package com.example.infercore.nativebridge

import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.BackendConfig
import com.example.infercore.domain.inference.BackendType
import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.domain.inference.InferenceError
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.nativebridge.status.NativeEngineState
import com.example.infercore.nativebridge.status.NativeStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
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
        private const val TOKEN_CHANNEL_CAPACITY: Int = 256
        private const val TOKEN_FLUSH_INTERVAL_MS: Long = 40L
    }

    private val callbackScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val stateMutex: Mutex = Mutex()
    private val generationMutex: Mutex = Mutex()
    private val _state: MutableStateFlow<InferenceState> = MutableStateFlow(InferenceState.Idle)
    override val state: StateFlow<InferenceState> = _state.asStateFlow()

    private var currentBackend: BackendType? = null
    private var isLoaded: Boolean = false
    private var loadInProgress: Boolean = false

    override suspend fun load(config: BackendConfig): InferenceResult<Unit> {
        // TODO: For now only llama.cpp is supported.
        if (config.backendType != BackendType.LLAMA) {
            val error = InferenceError.UnsupportedBackend(config.backendType)
            stateMutex.withLock {
                _state.value = InferenceState.Error(error)
                isLoaded = false
                loadInProgress = false
                currentBackend = null
            }
            return InferenceResult.Failure(error)
        }

        stateMutex.withLock {
            _state.value = InferenceState.Loading
            isLoaded = false
            loadInProgress = true
            currentBackend = null
        }

        logger.i("Loading ${config.backendType.displayName} backend from ${config.modelPath}")

        val completion = CompletableDeferred<InferenceResult<Unit>>()
        val callback = NativeInferenceEngine.LoadStateCallback { stateCode, statusCode ->
            val engineState = NativeEngineState.fromCode(stateCode)
            val nativeStatus = NativeStatus.fromCode(statusCode)
            callbackScope.launch {
                handleLoadStateUpdate(config.backendType, engineState, nativeStatus, completion)
            }
        }

        val status = withContext(dispatcher) {
            engine.loadBackend(
                path = config.modelPath,
                backendType = config.backendType,
                inferenceMode = config.inferenceMode,
                enableDraftPrefill = config.enableDraftPrefill,
                callback = callback
            )
        }

        if (status != NativeStatus.OK) {
            val result = status.toInferenceResult()
            stateMutex.withLock {
                isLoaded = false
                loadInProgress = false
                currentBackend = null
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

    override fun generateStream(prompt: String): Flow<GenerationEvent> = channelFlow {
        generationMutex.withLock {
            val canGenerate = stateMutex.withLock {
                if (!isLoaded && !loadInProgress) {
                    val error = InferenceError.NotInitialized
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

            val tokenChannel: Channel<String> = Channel(TOKEN_CHANNEL_CAPACITY)
            val tokenCollector = launch {
                val buffer = StringBuilder()
                while (true) {
                    val receiveResult = withTimeoutOrNull(TOKEN_FLUSH_INTERVAL_MS) {
                        tokenChannel.receiveCatching()
                    }

                    if (receiveResult == null) {
                        if (buffer.isNotEmpty()) {
                            val chunk = buffer.toString()
                            buffer.setLength(0)
                            trySend(GenerationEvent.TokenBatch(chunk))
                        }
                        continue
                    }

                    val token: String = receiveResult.getOrNull() ?: break
                    buffer.append(token)
                }
                if (buffer.isNotEmpty()) {
                    val chunk = buffer.toString()
                    buffer.setLength(0)
                    trySend(GenerationEvent.TokenBatch(chunk))
                }
            }

            val status: NativeStatus = withContext(dispatcher) {
                engine.generate(prompt) { token ->
                    val result = tokenChannel.trySendBlocking(token)
                    if (result.isFailure) {
                        logger.e("Token channel closed before token delivery completed")
                    }
                }
            }

            tokenChannel.close()
            tokenCollector.join()

            val result: InferenceResult<Unit> = status.toInferenceResult()
            stateMutex.withLock {
                when (result) {
                    is InferenceResult.Success -> {
                        val backend = currentBackend
                        _state.value = when {
                            isLoaded && backend != null -> InferenceState.Ready(backend)
                            loadInProgress -> InferenceState.Loading
                            else -> InferenceState.Idle
                        }
                        trySend(GenerationEvent.Completed)
                    }

                    is InferenceResult.Failure -> {
                        logger.e("Native generation failed: ${result.error.message}")
                        if (status == NativeStatus.ERROR_BUSY) {
                            val backend = currentBackend
                            _state.value = if (backend != null && isLoaded) {
                                InferenceState.Ready(backend)
                            } else {
                                InferenceState.Loading
                            }
                        } else {
                            _state.value = InferenceState.Error(result.error)
                        }
                        trySend(GenerationEvent.Failed(result.error))
                    }
                }
            }
        }
    }

    override suspend fun cancelGeneration(): InferenceResult<Unit> {
        val status = withContext(dispatcher) { engine.cancel() }
        return status.toInferenceResult()
    }

    override suspend fun unload(): InferenceResult<Unit> {
        val shouldUnload = stateMutex.withLock {
            if (!isLoaded && !loadInProgress) {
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
                    isLoaded = false
                    loadInProgress = false
                    currentBackend = null
                    _state.value = InferenceState.Idle
                } else if (result is InferenceResult.Failure) {
                    logger.e("Native unload failed: ${result.error.message}")
                    _state.value = InferenceState.Error(result.error)
                }
            }
        }
    }

    override fun activeBackend(): BackendType? = currentBackend

    private suspend fun handleLoadStateUpdate(
        backendType: BackendType,
        engineState: NativeEngineState,
        status: NativeStatus,
        completion: CompletableDeferred<InferenceResult<Unit>>
    ) {
        when (engineState) {
            NativeEngineState.UNINITIALIZED -> {
                stateMutex.withLock {
                    isLoaded = false
                    loadInProgress = false
                    currentBackend = null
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
                    isLoaded = false
                    loadInProgress = true
                    currentBackend = null
                    if (_state.value !is InferenceState.Generating) {
                        _state.value = InferenceState.Loading
                    }
                }
            }

            NativeEngineState.PREFILLING -> {
                stateMutex.withLock {
                    // Expose Ready to keep chat seamless while KV prefill runs in background.
                    isLoaded = true
                    loadInProgress = true
                    currentBackend = backendType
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
                    loadInProgress = false
                    isLoaded = true
                    currentBackend = backendType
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
                    isLoaded = false
                    loadInProgress = false
                    currentBackend = null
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

    private fun NativeStatus.toInferenceResult(): InferenceResult<Unit> {
        return when (this) {
            NativeStatus.OK -> InferenceResult.Success(Unit)
            NativeStatus.ERROR_NOT_INITIALIZED -> InferenceResult.Failure(InferenceError.NotInitialized)
            NativeStatus.ERROR_CANCELLED -> InferenceResult.Failure(
                InferenceError.BackendFailure(code, message)
            )

            else -> InferenceResult.Failure(
                InferenceError.BackendFailure(code, message)
            )
        }
    }
}
