package com.example.infercore.domain.usecase.chat

import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.domain.inference.InferenceGateway
import com.example.infercore.domain.tools.ToolId
import com.example.infercore.domain.tools.ToolRegistry
import com.example.infercore.domain.tools.ToolResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GenerateChatResponseUseCase(
    private val gateway: InferenceGateway, private val registry: ToolRegistry,
) {
    operator fun invoke(prompt: String, imageBytes: ByteArray? = null): Flow<GenerationEvent> = flow {
        var stream = gateway.generateStream(prompt, imageBytes)
        var round = 0

        while (true) {
            var call: GenerationEvent.ToolCallStarted? = null
            var failed = false

            stream.collect { event ->
                when (event) {
                    is GenerationEvent.ToolCallStarted -> {
                        if (call == null) call = event
                        emit(event)
                    }

                    is GenerationEvent.Failed -> {
                        failed = true
                        emit(event)
                    }

                    is GenerationEvent.Completed -> Unit
                    else -> emit(event)
                }
            }

            val pending = call
            if (failed || pending == null || round >= MAX_ROUNDS) {
                emit(GenerationEvent.Completed)
                return@flow
            }

            round++
            val result = execute(pending)
            emit(GenerationEvent.ToolCallCompleted(pending.toolName, result, pending.id))
            stream = gateway.submitToolResult(pending.toolName, pending.id, result)
        }
    }

    private suspend fun execute(call: GenerationEvent.ToolCallStarted): String {
        val tool = registry.find(ToolId(call.toolName))
            ?: return "Error: unknown tool '${call.toolName}'"
        return when (val outcome = tool.execute(call.argumentsJson)) {
            is ToolResult.Success -> outcome.content
            is ToolResult.Failure -> "Error: ${outcome.message}"
        }
    }

    private companion object {
        const val MAX_ROUNDS = 5
    }
}
