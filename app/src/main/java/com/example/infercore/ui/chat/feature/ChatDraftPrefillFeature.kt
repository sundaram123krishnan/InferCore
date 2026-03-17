package com.example.infercore.ui.chat.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.core.logging.Logger
import com.example.infercore.domain.inference.InferenceResult
import com.example.infercore.domain.usecase.chat.PrefillDraftPromptUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ChatDraftPrefillFeature(
    private val prefillDraftPrompt: PrefillDraftPromptUseCase,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger
) {
    companion object {
        private const val PREFILL_SAMPLE_MS = 120L
        private const val CHURN_WINDOW_MS = 1500L
        private const val CHURN_THRESHOLD = 3
        private const val CHURN_PAUSE_MS = 900L
    }

    private var isBound: Boolean = false
    private var boundScope: CoroutineScope? = null
    private var prefillWorkerJob: Job? = null
    private var lastInputText: String = ""
    private var pausePrefillUntilMs: Long = 0L
    private val nonAppendEditTimestamps = ArrayDeque<Long>()
    private val prefillQueueLock = Any()
    private var queuedPrefillText: String? = null

    fun bind(scope: CoroutineScope) {
        if (isBound) return
        isBound = true
        boundScope = scope
    }

    fun onInputTextChanged(text: String) {
        val scope = boundScope ?: return
        val nowMs = System.currentTimeMillis()

        if (text == lastInputText) {
            return
        }

        if (text.isEmpty()) {
            stopQueuedPrefillWorker()
            nonAppendEditTimestamps.clear()
            pausePrefillUntilMs = 0L
            lastInputText = text
            launchImmediatePrefill(scope, "")
            return
        }

        val isAppendOnly = text.length >= lastInputText.length && text.startsWith(lastInputText)
        if (!isAppendOnly) {
            stopQueuedPrefillWorker()
            registerNonAppendEdit(nowMs)
            lastInputText = text
            // Clear stale speculative KV immediately on any non-append edit.
            launchImmediatePrefill(scope, "")
            return
        }

        lastInputText = text
        if (nowMs < pausePrefillUntilMs) {
            return
        }

        enqueuePrefill(scope, text)
    }

    fun onSendTriggered() {
        nonAppendEditTimestamps.clear()
        pausePrefillUntilMs = 0L
        stopQueuedPrefillWorker()
    }

    private fun registerNonAppendEdit(nowMs: Long) {
        nonAppendEditTimestamps.addLast(nowMs)
        while (nonAppendEditTimestamps.isNotEmpty() &&
            nowMs - nonAppendEditTimestamps.first() > CHURN_WINDOW_MS
        ) {
            nonAppendEditTimestamps.removeFirst()
        }
        if (nonAppendEditTimestamps.size >= CHURN_THRESHOLD) {
            pausePrefillUntilMs = nowMs + CHURN_PAUSE_MS
        }
    }

    private fun enqueuePrefill(scope: CoroutineScope, text: String) {
        synchronized(prefillQueueLock) {
            queuedPrefillText = text
            if (prefillWorkerJob?.isActive == true) {
                return
            }
            prefillWorkerJob = scope.launch(dispatchers.io) {
                runPrefillWorker()
            }
        }
    }

    private fun stopQueuedPrefillWorker() {
        synchronized(prefillQueueLock) {
            queuedPrefillText = null
            prefillWorkerJob?.cancel()
            prefillWorkerJob = null
        }
    }

    private fun launchImmediatePrefill(scope: CoroutineScope, text: String) {
        scope.launch(dispatchers.io) {
            runPrefill(text)
        }
    }

    private suspend fun runPrefillWorker() {
        try {
            while (true) {
                delay(PREFILL_SAMPLE_MS)
                val text = synchronized(prefillQueueLock) {
                    val queued = queuedPrefillText
                    queuedPrefillText = null
                    queued
                } ?: break

                runPrefill(text)
            }
        } finally {
            val scope = boundScope
            synchronized(prefillQueueLock) {
                prefillWorkerJob = null
                if (queuedPrefillText != null && scope != null) {
                    prefillWorkerJob = scope.launch(dispatchers.io) {
                        runPrefillWorker()
                    }
                }
            }
        }
    }

    private suspend fun runPrefill(text: String) {
        val result = prefillDraftPrompt(text)
        if (result is InferenceResult.Failure) {
            logger.e("Draft prefill failed: ${result.error.message}")
        }
    }
}
